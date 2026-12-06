package com.musicplayer.phptv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.musicplayer.phptv.data.formatTimeSeconds
import com.musicplayer.phptv.player.AudioPlaybackState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun TvScreensaverOverlay(
    style: TvScreensaverStyle,
    audioState: AudioPlaybackState,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = true) {
        onDismiss()
    }

    val spectrumBands by viewModel.mediaManager.spectrumBands.collectAsState()
    var clockText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEEE, dd 'de' MMMM", Locale("pt", "BR"))
        while (true) {
            val now = Date()
            clockText = timeFmt.format(now)
            dateText = dateFmt.format(now).replaceFirstChar { it.uppercase() }
            delay(1000L)
        }
    }

    val infinite = rememberInfiniteTransition(label = "tvScreensaverMotion")
    // Movimento suave contínuo para evitar retenção/burn-in em TVs OLED/QLED
    val driftPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "driftPhase"
    )
    val vinylRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vinylRotation"
    )

    val track = audioState.currentTrack
    val radio = audioState.activeRadio
    val isPlaying = audioState.isPlaying && !audioState.isBuffering

    val artistName = when {
        radio != null -> "RÁDIO AO VIVO"
        track != null -> track.artist.ifBlank { "Artista Desconhecido" }
        else -> "PHPLAYER TV"
    }
    val songTitle = when {
        radio != null -> radio.name
        track != null -> track.title.ifBlank { "Faixa sem título" }
        else -> "Nenhuma música tocando"
    }
    val albumSubtitle = when {
        radio != null -> "Transmissão Online"
        track != null -> track.album
        else -> dateText
    }
    val coverUrl = track?.coverUrl.orEmpty()
    val progress = if (audioState.durationSec > 0.0 && radio == null) {
        (audioState.positionSec / audioState.durationSec).toFloat().coerceIn(0f, 1f)
    } else 0f

    val driftX = (sin(driftPhase.toDouble()) * 36.0).roundToInt()
    val driftY = (cos(driftPhase.toDouble() * 0.75) * 24.0).roundToInt()

    val bgBrush = when (style) {
        TvScreensaverStyle.MINIMAL_DRIFT -> Brush.verticalGradient(listOf(Color.Black, Color.Black))
        TvScreensaverStyle.SPECTRUM -> Brush.radialGradient(
            colors = listOf(TvColors.SurfaceElevated.copy(alpha = 0.55f), Color(0xFF020409))
        )
        TvScreensaverStyle.VINYL_DISC -> Brush.radialGradient(
            colors = listOf(TvColors.Surface.copy(alpha = 0.7f), Color(0xFF020308))
        )
        TvScreensaverStyle.CLOCK_AMBIENT -> Brush.verticalGradient(
            colors = listOf(TvColors.Background, Color(0xFF020308))
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
            .background(bgBrush)
            .clickable(onClick = onDismiss)
            .padding(42.dp)
    ) {
        // Relógio discreto no topo direito (exceto nos estilos que já exibem relógio central grande)
        if (style == TvScreensaverStyle.SPECTRUM || style == TvScreensaverStyle.VINYL_DISC) {
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(-driftX / 2, driftY / 2) }
            ) {
                Text(
                    text = clockText,
                    color = TvColors.TextPrimary.copy(alpha = 0.85f),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = dateText,
                    color = TvColors.TextSecondary.copy(alpha = 0.7f),
                    fontSize = 12.sp
                )
            }
        }

        // Conteúdo principal conforme o estilo de proteção de tela escolhido
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset { IntOffset(driftX, driftY) }
        ) {
            when (style) {
                TvScreensaverStyle.SPECTRUM -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.widthIn(max = 760.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(26.dp)
                        ) {
                            TvCoverImage(
                                url = coverUrl,
                                contentDescription = songTitle,
                                fallbackIcon = if (radio != null) Icons.Default.Radio else Icons.Default.MusicNote,
                                accent = TvColors.Cyan,
                                modifier = Modifier.size(168.dp)
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = TvColors.Cyan.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, TvColors.Cyan.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = if (isPlaying) "TOCANDO AGORA" else "EM PAUSA",
                                        color = TvColors.Cyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.4.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = artistName,
                                    color = TvColors.Cyan,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = songTitle,
                                    color = TvColors.TextPrimary,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (albumSubtitle.isNotBlank()) {
                                    Text(
                                        text = albumSubtitle,
                                        color = TvColors.TextSecondary,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        TvAudioSpectrumBars(
                            bands = spectrumBands,
                            isPlaying = isPlaying,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        )

                        if (radio == null && track != null) {
                            ScreensaverProgressBar(
                                progress = progress,
                                posSec = audioState.positionSec,
                                durSec = audioState.durationSec
                            )
                        }
                    }
                }

                TvScreensaverStyle.CLOCK_AMBIENT -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.widthIn(max = 720.dp)
                    ) {
                        Text(
                            text = clockText,
                            color = TvColors.TextPrimary,
                            fontSize = 86.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 4.sp
                        )
                        Text(
                            text = dateText,
                            color = TvColors.Cyan,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = TvColors.Surface.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, TvColors.Cyan.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                modifier = Modifier.padding(18.dp)
                            ) {
                                TvCoverImage(
                                    url = coverUrl,
                                    contentDescription = songTitle,
                                    fallbackIcon = if (radio != null) Icons.Default.Radio else Icons.Default.MusicNote,
                                    accent = TvColors.Cyan,
                                    modifier = Modifier.size(92.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = artistName.uppercase(),
                                        color = TvColors.Cyan,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.2.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = songTitle,
                                        color = TvColors.TextPrimary,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (albumSubtitle.isNotBlank()) {
                                        Text(
                                            text = albumSubtitle,
                                            color = TvColors.TextSecondary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (radio == null && track != null) {
                                        Spacer(Modifier.height(4.dp))
                                        ScreensaverProgressBar(
                                            progress = progress,
                                            posSec = audioState.positionSec,
                                            durSec = audioState.durationSec
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                TvScreensaverStyle.VINYL_DISC -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(36.dp),
                        modifier = Modifier.widthIn(max = 820.dp)
                    ) {
                        // Disco de vinil animado girando suavemente
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(250.dp)
                                .graphicsLayer {
                                    rotationZ = if (isPlaying) vinylRotation else 0f
                                }
                        ) {
                            val accentColor = TvColors.Cyan
                            val secondaryColor = TvColors.Violet
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r = size.minDimension / 2f
                                val center = Offset(size.width / 2f, size.height / 2f)
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(Color(0xFF1A1E28), Color(0xFF07090F), Color(0xFF141822)),
                                        center = center,
                                        radius = r
                                    ),
                                    radius = r,
                                    center = center
                                )
                                // Sulcos do vinil
                                listOf(0.92f, 0.84f, 0.76f, 0.68f, 0.60f).forEachIndexed { idx, ratio ->
                                    drawCircle(
                                        color = if (idx % 2 == 0) Color.White.copy(alpha = 0.08f) else accentColor.copy(alpha = 0.14f),
                                        radius = r * ratio,
                                        center = center,
                                        style = Stroke(width = 1.5f)
                                    )
                                }
                                drawCircle(
                                    color = secondaryColor.copy(alpha = 0.4f),
                                    radius = r * 0.98f,
                                    center = center,
                                    style = Stroke(width = 3f)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(116.dp)
                                    .clip(CircleShape)
                            ) {
                                TvCoverImage(
                                    url = coverUrl,
                                    contentDescription = songTitle,
                                    fallbackIcon = if (radio != null) Icons.Default.Radio else Icons.Default.MusicNote,
                                    accent = TvColors.Cyan,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            // Furo central do vinil
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF050811))
                            )
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = artistName.uppercase(),
                                color = TvColors.Cyan,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.6.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = songTitle,
                                color = TvColors.TextPrimary,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (albumSubtitle.isNotBlank()) {
                                Text(
                                    text = albumSubtitle,
                                    color = TvColors.TextSecondary,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            TvAudioSpectrumBars(
                                bands = spectrumBands,
                                isPlaying = isPlaying,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                            )
                            if (radio == null && track != null) {
                                ScreensaverProgressBar(
                                    progress = progress,
                                    posSec = audioState.positionSec,
                                    durSec = audioState.durationSec
                                )
                            }
                        }
                    }
                }

                TvScreensaverStyle.MINIMAL_DRIFT -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.widthIn(max = 700.dp)
                    ) {
                        Text(
                            text = clockText,
                            color = TvColors.TextMuted.copy(alpha = 0.8f),
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(TvColors.Cyan)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = artistName.uppercase(),
                            color = TvColors.Cyan,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = songTitle,
                            color = TvColors.TextPrimary.copy(alpha = 0.92f),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (albumSubtitle.isNotBlank()) {
                            Text(
                                text = albumSubtitle,
                                color = TvColors.TextMuted,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Dica discreta na base
        Text(
            text = "Pressione qualquer tecla do controle para sair da proteção de tela",
            color = TvColors.TextMuted.copy(alpha = 0.55f),
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp)
        )
    }
}

@Composable
private fun ScreensaverProgressBar(
    progress: Float,
    posSec: Double,
    durSec: Double
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(
            progress = { progress },
            color = TvColors.Cyan,
            trackColor = TvColors.CardBorder.copy(alpha = 0.6f),
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(4.dp))
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatTimeSeconds(posSec),
                color = TvColors.TextSecondary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = formatTimeSeconds(durSec),
                color = TvColors.TextSecondary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
