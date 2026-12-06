@file:OptIn(UnstableApi::class)

package com.musicplayer.phptv.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * AudioProcessor não-destrutivo acoplado ao pipeline PCM do ExoPlayer.
 * Captura o áudio real decodificado (sem precisar de permissão RECORD_AUDIO)
 * e calcula 24 bandas de espectro em tempo real via filtro de Goertzel.
 */
class SpectrumAudioProcessor(
    val bandCount: Int = 24
) : BaseAudioProcessor() {

    private val _bands = MutableStateFlow(FloatArray(bandCount))
    val bands: StateFlow<FloatArray> = _bands.asStateFlow()

    private var sampleRateHz: Int = 44100
    private var channelCount: Int = 2
    private var encoding: Int = C.ENCODING_PCM_16BIT

    // Janela de análise mono (256 amostras ~ 5.8 ms a 44.1 kHz)
    private val windowSize = 256
    private val ringBuffer = FloatArray(windowSize)
    private val hannWindow = FloatArray(windowSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (windowSize - 1)))).toFloat()
    }
    private val bandFreqs = FloatArray(bandCount) { i ->
        // Distribuição logarítmica de 60 Hz até 11.5 kHz
        (60.0 * (11500.0 / 60.0).pow(i.toDouble() / (bandCount - 1).coerceAtLeast(1))).toFloat()
    }
    private val goertzelCoeff = FloatArray(bandCount)
    private val smoothed = FloatArray(bandCount)
    private var ringPos = 0
    private var lastEmitMs = 0L

    init {
        recomputeCoefficients(44100)
    }

    private fun recomputeCoefficients(sr: Int) {
        val safeSr = sr.coerceAtLeast(8000)
        for (b in 0 until bandCount) {
            val freq = bandFreqs[b].coerceAtMost(safeSr * 0.45f)
            val omega = (2.0 * PI * freq) / safeSr
            goertzelCoeff[b] = (2.0 * cos(omega)).toFloat()
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        if (enc != C.ENCODING_PCM_16BIT && enc != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRateHz = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        encoding = enc
        recomputeCoefficients(sampleRateHz)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val startPos = inputBuffer.position()
        val limit = inputBuffer.limit()

        // Copia direta sem alterar nenhum byte do áudio reproduzido
        val out = replaceOutputBuffer(remaining)
        out.put(inputBuffer)
        out.flip()

        // Restaura posição temporariamente para ler amostras PCM para o analisador
        inputBuffer.position(startPos)
        analyzePcmBuffer(inputBuffer, remaining)
        inputBuffer.position(limit)
    }

    private fun analyzePcmBuffer(buf: ByteBuffer, byteCount: Int) {
        val ch = channelCount
        if (encoding == C.ENCODING_PCM_16BIT) {
            val bytesPerFrame = ch * 2
            if (bytesPerFrame <= 0) return
            val frameCount = byteCount / bytesPerFrame
            val step = (frameCount / 128).coerceAtLeast(1)
            val basePos = buf.position()
            var f = 0
            while (f < frameCount) {
                var mono = 0f
                val frameOffset = basePos + f * bytesPerFrame
                for (c in 0 until ch) {
                    val sample = buf.getShort(frameOffset + c * 2)
                    mono += sample / 32768f
                }
                ringBuffer[ringPos] = mono / ch
                ringPos = (ringPos + 1) % windowSize
                f += step
            }
        } else if (encoding == C.ENCODING_PCM_FLOAT) {
            val bytesPerFrame = ch * 4
            if (bytesPerFrame <= 0) return
            val frameCount = byteCount / bytesPerFrame
            val step = (frameCount / 128).coerceAtLeast(1)
            val basePos = buf.position()
            var f = 0
            while (f < frameCount) {
                var mono = 0f
                val frameOffset = basePos + f * bytesPerFrame
                for (c in 0 until ch) {
                    mono += buf.getFloat(frameOffset + c * 4)
                }
                ringBuffer[ringPos] = (mono / ch).coerceIn(-1f, 1f)
                ringPos = (ringPos + 1) % windowSize
                f += step
            }
        }

        val nowMs = System.currentTimeMillis()
        if (nowMs - lastEmitMs < 33L) return
        lastEmitMs = nowMs

        val snapshot = FloatArray(bandCount)
        val n = windowSize
        val start = ringPos

        for (b in 0 until bandCount) {
            val coeff = goertzelCoeff[b]
            var sPrev = 0f
            var sPrev2 = 0f
            for (i in 0 until n) {
                val sample = ringBuffer[(start + i) % n] * hannWindow[i]
                val s = sample + coeff * sPrev - sPrev2
                sPrev2 = sPrev
                sPrev = s
            }
            val power = (sPrev2 * sPrev2 + sPrev * sPrev - coeff * sPrev * sPrev2).coerceAtLeast(0f)
            val rms = sqrt(power) / (n * 0.25f)

            // Compensação perceptiva: agudos têm naturalmente menos energia que graves
            val tiltBoost = 1.0f + (b.toFloat() / bandCount) * 2.2f
            val normalized = (ln(1.0 + (rms * tiltBoost * 7.5).toDouble()) / ln(8.5)).toFloat().coerceIn(0f, 1f)

            // Envelope suave (ataque rápido, decaimento fluido)
            val prev = smoothed[b]
            val next = if (normalized > prev) {
                prev + (normalized - prev) * 0.62f
            } else {
                prev * 0.80f + normalized * 0.20f
            }
            smoothed[b] = next.coerceIn(0f, 1f)
            snapshot[b] = smoothed[b]
        }

        _bands.value = snapshot
    }

    fun resetLevels() {
        for (i in 0 until bandCount) {
            smoothed[i] = 0f
        }
        _bands.value = FloatArray(bandCount)
    }

    override fun onFlush() {
        resetLevels()
    }

    override fun onReset() {
        resetLevels()
    }
}
