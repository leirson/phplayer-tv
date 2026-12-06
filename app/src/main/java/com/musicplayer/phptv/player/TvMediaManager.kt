@file:OptIn(UnstableApi::class)

package com.musicplayer.phptv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.musicplayer.phptv.data.PhPlayerApi
import com.musicplayer.phptv.data.RadioStation
import com.musicplayer.phptv.data.RepeatModeTv
import com.musicplayer.phptv.data.SubtitleCue
import com.musicplayer.phptv.data.SubtitleParser
import com.musicplayer.phptv.data.Track
import com.musicplayer.phptv.data.VideoAspectMode
import com.musicplayer.phptv.data.VideoChapter
import com.musicplayer.phptv.data.VideoInfo
import com.musicplayer.phptv.data.VideoItem
import com.musicplayer.phptv.data.formatTimeSeconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioPlaybackState(
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val activeRadio: RadioStation? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val shuffle: Boolean = false,
    val repeatMode: RepeatModeTv = RepeatModeTv.OFF,
    val error: String? = null
) {
    val currentTrack: Track?
        get() = queue.getOrNull(currentIndex)
    val hasActiveMedia: Boolean
        get() = currentTrack != null || activeRadio != null
}

data class MtvBannerInfo(
    val tag: String,
    val timeLabel: String,
    val artist: String,
    val title: String,
    val subTitle: String,
    val triggerId: Long
)

data class VideoPlaybackState(
    val isOpen: Boolean = false,
    val playlist: List<VideoItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val seekOffsetSec: Double = 0.0,
    val transcodeMode: String = "direct", // "direct" | "audio" | "full"
    val audioTrackIndex: Int = 0,
    val videoInfo: VideoInfo? = null,
    val chapters: List<VideoChapter> = emptyList(),
    val chaptersLoading: Boolean = false,
    val activeChapterIndex: Int = -1,
    val chapterBannerIndex: Int = -1,
    val chapterBannerTrigger: Long = 0L,
    val mtvBanner: MtvBannerInfo? = null,
    val showSubtitleFile: String = "",
    val showCues: List<SubtitleCue> = emptyList(),
    val chapterCues: List<SubtitleCue> = emptyList(),
    val subtitlesEnabled: Boolean = true,
    val activeSubtitleText: String = "",
    val aspectMode: VideoAspectMode = VideoAspectMode.ORIGINAL,
    val toastMessage: String? = null,
    val error: String? = null
) {
    val currentVideo: VideoItem?
        get() = playlist.getOrNull(currentIndex)
    val hasAnySubtitles: Boolean
        get() = showCues.isNotEmpty() || chapterCues.isNotEmpty()
}

class TvMediaManager(
    context: Context,
    private val api: PhPlayerApi
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val audioAttrs = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    private val httpDataSourceFactory = DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(20_000)
        .setReadTimeoutMs(30_000)
        .setUserAgent("PHPlayerTV/1.9 (Linux; Android TV) ExoPlayer")

    private val spectrumAudioProcessor = SpectrumAudioProcessor(bandCount = 24)
    val spectrumBands: StateFlow<FloatArray> = spectrumAudioProcessor.bands

    private val audioRenderersFactory = object : DefaultRenderersFactory(context.applicationContext) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean
        ): AudioSink {
            return DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf<AudioProcessor>(spectrumAudioProcessor))
                .build()
        }
    }

    @OptIn(UnstableApi::class)
    val audioPlayer: ExoPlayer = ExoPlayer.Builder(context.applicationContext, audioRenderersFactory)
        .setMediaSourceFactory(DefaultMediaSourceFactory(httpDataSourceFactory))
        .setAudioAttributes(audioAttrs, true)
        .setHandleAudioBecomingNoisy(true)
        .build()

    val videoPlayer: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setMediaSourceFactory(DefaultMediaSourceFactory(httpDataSourceFactory))
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true
        )
        .build()

    private val _audioState = MutableStateFlow(AudioPlaybackState())
    val audioState: StateFlow<AudioPlaybackState> = _audioState.asStateFlow()

    private val _videoState = MutableStateFlow(VideoPlaybackState())
    val videoState: StateFlow<VideoPlaybackState> = _videoState.asStateFlow()

    private var radioProxyRetried = false
    private var trackFallbackUrls: List<String> = emptyList()
    private var trackFallbackIndex = 0
    private var videoFallbackTried = false
    private var toastJob: Job? = null
    private var videoSessionId = 0
    private var watchedReportedForSession = -1
    private var clipIntroShown = false
    private var clipOutroShown = false
    private var showIntroShown = false
    private var lastBannerChapterIdx = -1

    var onVideoWatched: ((VideoItem) -> Unit)? = null

    init {
        audioPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _audioState.update { it.copy(isPlaying = isPlaying) }
                if (!isPlaying) {
                    spectrumAudioProcessor.resetLevels()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                val dur = (audioPlayer.duration.takeIf { it > 0 } ?: 0L) / 1000.0
                _audioState.update { st ->
                    st.copy(
                        isBuffering = buffering,
                        durationSec = if (dur > 0) dur else (st.currentTrack?.duration ?: st.durationSec)
                    )
                }
                if (playbackState == Player.STATE_ENDED) {
                    handleAudioTrackEnded()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val st = _audioState.value
                val radio = st.activeRadio
                val track = st.currentTrack
                if (radio != null && !radioProxyRetried) {
                    radioProxyRetried = true
                    val proxyUrl = api.buildRadioStreamUrl(radio, useProxy = true)
                    audioPlayer.setMediaItem(MediaItem.fromUri(proxyUrl))
                    audioPlayer.prepare()
                    audioPlayer.playWhenReady = true
                } else if (track != null && trackFallbackIndex < trackFallbackUrls.size) {
                    val nextUrl = trackFallbackUrls[trackFallbackIndex++]
                    _audioState.update { it.copy(isBuffering = true, error = null) }
                    audioPlayer.setMediaItem(MediaItem.fromUri(nextUrl))
                    audioPlayer.prepare()
                    audioPlayer.playWhenReady = true
                } else {
                    val httpCode = findHttpStatusCode(error)
                    val reason = if (httpCode != null) "HTTP $httpCode" else error.errorCodeName
                    _audioState.update { it.copy(isBuffering = false, error = "Falha na reprodução ($reason)") }
                }
            }
        })

        videoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _videoState.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) {
                    reportCurrentVideoWatchedIfNeeded()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                val nativeDur = (videoPlayer.duration.takeIf { it > 0 } ?: 0L) / 1000.0
                _videoState.update { st ->
                    val infoDur = st.videoInfo?.duration ?: 0.0
                    st.copy(
                        isBuffering = buffering,
                        durationSec = when {
                            infoDur > 1.0 -> infoDur
                            nativeDur > 1.0 -> nativeDur
                            else -> st.durationSec
                        }
                    )
                }
                if (playbackState == Player.STATE_READY && videoPlayer.playWhenReady) {
                    reportCurrentVideoWatchedIfNeeded()
                }
                if (playbackState == Player.STATE_ENDED && _videoState.value.isOpen) {
                    reportCurrentVideoWatchedIfNeeded()
                    playAdjacentVideo(1)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val st = _videoState.value
                val item = st.currentVideo ?: return
                val info = st.videoInfo
                if (!videoFallbackTried && info != null && info.ffmpegAvailable && st.transcodeMode != "full") {
                    videoFallbackTried = true
                    val nextMode = if (st.transcodeMode == "direct") "audio" else "full"
                    attachVideoStream(item, nextMode, st.audioTrackIndex, st.positionSec)
                    showVideoToast("Convertendo áudio/vídeo via FFmpeg...")
                } else {
                    _videoState.update { it.copy(error = "Erro ao reproduzir vídeo (${error.errorCodeName})") }
                }
            }
        })

        // Ticker de progresso, capítulos e legendas sincronizadas (200ms)
        scope.launch {
            while (isActive) {
                if (_audioState.value.hasActiveMedia && _audioState.value.activeRadio == null) {
                    val pos = (audioPlayer.currentPosition.coerceAtLeast(0L)) / 1000.0
                    val dur = (audioPlayer.duration.takeIf { it > 0 } ?: 0L) / 1000.0
                    _audioState.update { st ->
                        st.copy(
                            positionSec = pos,
                            durationSec = if (dur > 0) dur else (st.currentTrack?.duration ?: st.durationSec)
                        )
                    }
                }
                val vst = _videoState.value
                if (vst.isOpen) {
                    val rawPos = (videoPlayer.currentPosition.coerceAtLeast(0L)) / 1000.0
                    val absPos = if (vst.transcodeMode == "direct") rawPos else (vst.seekOffsetSec + rawPos)
                    val activeCh = findActiveChapterIndex(vst.chapters, absPos)
                    val activeSub = if (vst.subtitlesEnabled && vst.hasAnySubtitles) {
                        SubtitleParser.findActiveText(vst.showCues, vst.chapterCues, absPos)
                    } else {
                        ""
                    }

                    val item = vst.currentVideo
                    val nativeDur = (videoPlayer.duration.takeIf { it > 0 } ?: 0L) / 1000.0
                    val effectiveDur = when {
                        vst.durationSec > 1.0 -> vst.durationSec
                        nativeDur > 1.0 -> nativeDur
                        else -> 0.0
                    }

                    var newBanner: MtvBannerInfo? = null
                    var newChapterBannerIdx = vst.chapterBannerIndex
                    var newChapterBannerTrigger = vst.chapterBannerTrigger
                    val nowMs = System.currentTimeMillis()
                    val isActivelyPlaying = vst.isPlaying && !vst.isBuffering

                    if (item != null && isActivelyPlaying) {
                        if (item.type == "shows" && vst.chapters.isNotEmpty()) {
                            if (activeCh >= 0 && activeCh != lastBannerChapterIdx) {
                                lastBannerChapterIdx = activeCh
                                val ch = vst.chapters[activeCh]
                                val num = (activeCh + 1).toString().padStart(2, '0')
                                newChapterBannerIdx = activeCh
                                newChapterBannerTrigger = nowMs
                                newBanner = MtvBannerInfo(
                                    tag = "CAP. $num",
                                    timeLabel = formatTimeSeconds(ch.timeSeconds),
                                    artist = item.artist,
                                    title = ch.title.ifBlank { "Capítulo $num" },
                                    subTitle = item.title,
                                    triggerId = nowMs
                                )
                            }
                        } else if (item.type == "shows" && !vst.chaptersLoading && vst.chapters.isEmpty()) {
                            if (!showIntroShown && absPos >= 0.8) {
                                showIntroShown = true
                                val timeLbl = if (effectiveDur > 0.0) formatTimeSeconds(effectiveDur) else item.ext.uppercase()
                                newBanner = MtvBannerInfo(
                                    tag = "SHOW",
                                    timeLabel = timeLbl,
                                    artist = item.artist,
                                    title = item.title.ifBlank { item.fileName },
                                    subTitle = item.subfolder,
                                    triggerId = nowMs
                                )
                            }
                        } else if (item.type == "clips") {
                            if (!clipIntroShown && absPos >= 0.8) {
                                clipIntroShown = true
                                val timeLbl = if (effectiveDur > 0.0) formatTimeSeconds(effectiveDur) else item.ext.uppercase()
                                newBanner = MtvBannerInfo(
                                    tag = "CLIPE",
                                    timeLabel = timeLbl,
                                    artist = item.artist,
                                    title = item.title.ifBlank { item.fileName },
                                    subTitle = item.subfolder,
                                    triggerId = nowMs
                                )
                            } else if (!clipOutroShown && effectiveDur > 25.0 && (effectiveDur - absPos) <= 12.0 && (effectiveDur - absPos) > 4.0) {
                                clipOutroShown = true
                                newBanner = MtvBannerInfo(
                                    tag = "CLIPE",
                                    timeLabel = formatTimeSeconds(effectiveDur),
                                    artist = item.artist,
                                    title = item.title.ifBlank { item.fileName },
                                    subTitle = item.subfolder,
                                    triggerId = nowMs
                                )
                            }
                        }
                    }

                    if (absPos != vst.positionSec || activeCh != vst.activeChapterIndex || activeSub != vst.activeSubtitleText || newBanner != null) {
                        _videoState.update {
                            it.copy(
                                positionSec = absPos,
                                activeChapterIndex = activeCh,
                                activeSubtitleText = activeSub,
                                chapterBannerIndex = newChapterBannerIdx,
                                chapterBannerTrigger = newChapterBannerTrigger,
                                mtvBanner = newBanner ?: it.mtvBanner
                            )
                        }
                    }
                }
                delay(200)
            }
        }
    }

    // ==================== ÁUDIO / MÚSICAS / RÁDIOS / PODCASTS ====================

    fun playTrackQueue(tracks: List<Track>, startIndex: Int, username: String) {
        if (tracks.isEmpty()) return
        val idx = startIndex.coerceIn(0, tracks.lastIndex)
        stopVideoInternal()
        radioProxyRetried = false
        val track = tracks[idx]

        val streamUrl = api.buildTrackStreamUrl(track.id)
        val directRemote = track.remoteUrl.ifBlank {
            if (track.fileName.startsWith("http://", ignoreCase = true) ||
                track.fileName.startsWith("https://", ignoreCase = true)
            ) track.fileName else ""
        }
        val staticFileUrl = if (track.fileName.isNotBlank() &&
            !track.fileName.startsWith("http://", ignoreCase = true) &&
            !track.fileName.startsWith("https://", ignoreCase = true)
        ) {
            api.buildMediaUrl(track.fileName)
        } else ""

        val candidates = buildList {
            if (track.isPodcast && directRemote.isNotBlank()) {
                // Para podcasts remotos: tenta stream do servidor primeiro, depois direto da TV, arquivo estático e proxy
                add(streamUrl)
                add(directRemote)
                if (staticFileUrl.isNotBlank()) add(staticFileUrl)
                add(api.buildProxyAudioUrl(directRemote, track.title))
            } else {
                add(streamUrl)
                if (directRemote.isNotBlank()) add(directRemote)
                if (staticFileUrl.isNotBlank()) add(staticFileUrl)
                if (directRemote.isNotBlank()) add(api.buildProxyAudioUrl(directRemote, track.title))
            }
        }.filter { it.isNotBlank() }.distinct()

        val primaryUrl = candidates.firstOrNull() ?: streamUrl
        trackFallbackUrls = candidates.drop(1)
        trackFallbackIndex = 0

        _audioState.update {
            it.copy(
                queue = tracks,
                currentIndex = idx,
                activeRadio = null,
                isBuffering = true,
                positionSec = 0.0,
                durationSec = track.duration,
                error = null
            )
        }
        audioPlayer.setMediaItem(MediaItem.fromUri(primaryUrl))
        audioPlayer.prepare()
        audioPlayer.playWhenReady = true
        scope.launch { api.logPlay(username, track.id) }
    }

    private fun findHttpStatusCode(error: Throwable?): Int? {
        var cur = error
        var depth = 0
        while (cur != null && depth < 8) {
            if (cur is HttpDataSource.InvalidResponseCodeException) {
                return cur.responseCode
            }
            cur = cur.cause
            depth++
        }
        return null
    }

    fun playRadio(station: RadioStation) {
        stopVideoInternal()
        radioProxyRetried = false
        _audioState.update {
            it.copy(
                activeRadio = station,
                positionSec = 0.0,
                durationSec = 0.0,
                error = null
            )
        }
        val url = api.buildRadioStreamUrl(station, useProxy = false)
        audioPlayer.setMediaItem(MediaItem.fromUri(url))
        audioPlayer.prepare()
        audioPlayer.playWhenReady = true
    }

    fun toggleAudioPlayPause() {
        if (audioPlayer.isPlaying) audioPlayer.pause() else audioPlayer.play()
    }

    fun seekAudioBy(deltaSec: Double) {
        val dur = audioPlayer.duration
        if (dur <= 0L) return
        val target = (audioPlayer.currentPosition + (deltaSec * 1000).toLong()).coerceIn(0L, dur)
        audioPlayer.seekTo(target)
    }

    fun seekAudioTo(targetSec: Double) {
        val targetMs = (targetSec * 1000.0).toLong().coerceAtLeast(0L)
        audioPlayer.seekTo(targetMs)
    }

    fun toggleShuffle() {
        _audioState.update { it.copy(shuffle = !it.shuffle) }
    }

    fun cycleRepeatMode() {
        _audioState.update {
            val next = when (it.repeatMode) {
                RepeatModeTv.OFF -> RepeatModeTv.ALL
                RepeatModeTv.ALL -> RepeatModeTv.ONE
                RepeatModeTv.ONE -> RepeatModeTv.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    fun nextTrack(username: String) {
        val st = _audioState.value
        if (st.queue.isEmpty()) return
        val nextIdx = when {
            st.shuffle && st.queue.size > 1 -> {
                var r = st.currentIndex
                while (r == st.currentIndex) r = st.queue.indices.random()
                r
            }
            st.currentIndex + 1 < st.queue.size -> st.currentIndex + 1
            st.repeatMode == RepeatModeTv.ALL -> 0
            else -> return
        }
        playTrackQueue(st.queue, nextIdx, username)
    }

    fun previousTrack(username: String) {
        val st = _audioState.value
        if (st.queue.isEmpty()) return
        if (audioPlayer.currentPosition > 4000L) {
            audioPlayer.seekTo(0L)
            return
        }
        val prevIdx = if (st.currentIndex > 0) st.currentIndex - 1 else st.queue.lastIndex
        playTrackQueue(st.queue, prevIdx, username)
    }

    private fun handleAudioTrackEnded() {
        val st = _audioState.value
        if (st.activeRadio != null) return
        if (st.repeatMode == RepeatModeTv.ONE) {
            audioPlayer.seekTo(0L)
            audioPlayer.playWhenReady = true
            return
        }
        nextTrack(api.currentUsername)
    }

    // ==================== VÍDEOS (SHOWS & CLIPES) COM CAPÍTULOS E LEGENDAS ====================

    fun openVideoPlaylist(playlist: List<VideoItem>, startIndex: Int) {
        if (playlist.isEmpty()) return
        val idx = startIndex.coerceIn(0, playlist.lastIndex)
        if (audioPlayer.isPlaying) audioPlayer.pause()

        val mySession = ++videoSessionId
        videoFallbackTried = false
        clipIntroShown = false
        clipOutroShown = false
        showIntroShown = false
        lastBannerChapterIdx = -1
        val item = playlist[idx]

        _videoState.value = VideoPlaybackState(
            isOpen = true,
            playlist = playlist,
            currentIndex = idx,
            chaptersLoading = (item.type == "shows"),
            subtitlesEnabled = _videoState.value.subtitlesEnabled,
            aspectMode = _videoState.value.aspectMode
        )

        // Carregar capítulos + legenda geral em paralelo (Shows)
        if (item.type == "shows") {
            scope.launch {
                val res = api.getVideoChapters(item.file)
                if (videoSessionId != mySession) return@launch
                val showCues = if (res.showSubtitle.isNotBlank()) {
                    SubtitleParser.parseSubtitle(res.showSubtitle, 0.0, null, applyChapterOffset = false)
                } else emptyList()
                val chCues = SubtitleParser.buildChapterCues(res.chapters)
                _videoState.update {
                    it.copy(
                        chapters = res.chapters,
                        chaptersLoading = false,
                        showSubtitleFile = res.showSubtitleFile,
                        showCues = showCues,
                        chapterCues = chCues
                    )
                }
            }
        }

        // Sondar faixas de áudio / AC-3 e iniciar stream
        scope.launch {
            val info = api.getVideoInfo(item.type, item.file)
            if (videoSessionId != mySession) return@launch
            _videoState.update {
                it.copy(
                    videoInfo = info,
                    durationSec = info?.duration?.takeIf { d -> d > 0 } ?: it.durationSec
                )
            }
            val initialMode = if (info != null && info.ffmpegAvailable && info.defaultAudioIsAc3) {
                if (info.needsVideoTranscode) "full" else "audio"
            } else {
                "direct"
            }
            attachVideoStream(item, initialMode, 0, 0.0)
        }
    }

    private fun attachVideoStream(item: VideoItem, mode: String, audioTrack: Int, startSec: Double) {
        val url = api.buildVideoStreamUrl(item, mode, audioTrack, startSec)
        _videoState.update {
            it.copy(
                transcodeMode = mode,
                audioTrackIndex = audioTrack,
                seekOffsetSec = if (mode == "direct") 0.0 else startSec,
                error = null
            )
        }
        videoPlayer.setMediaItem(MediaItem.fromUri(url))
        videoPlayer.prepare()
        if (mode == "direct" && startSec > 0.5) {
            videoPlayer.seekTo((startSec * 1000.0).toLong())
        }
        videoPlayer.playWhenReady = true
    }

    fun toggleVideoPlayPause() {
        if (videoPlayer.isPlaying) videoPlayer.pause() else videoPlayer.play()
    }

    fun seekVideoBy(deltaSec: Double) {
        val st = _videoState.value
        val maxDur = st.durationSec.takeIf { it > 0 } ?: 86400.0
        val target = (st.positionSec + deltaSec).coerceIn(0.0, maxDur)
        seekVideoTo(target)
    }

    fun seekVideoTo(targetSec: Double) {
        val st = _videoState.value
        val item = st.currentVideo ?: return
        val safeSec = targetSec.coerceAtLeast(0.0)
        if (st.transcodeMode == "direct") {
            videoPlayer.seekTo((safeSec * 1000.0).toLong())
        } else {
            attachVideoStream(item, st.transcodeMode, st.audioTrackIndex, safeSec)
        }
    }

    fun jumpToChapter(index: Int) {
        val st = _videoState.value
        val ch = st.chapters.getOrNull(index) ?: return
        val item = st.currentVideo
        seekVideoTo(ch.timeSeconds)
        val nowMs = System.currentTimeMillis()
        lastBannerChapterIdx = index
        val num = (index + 1).toString().padStart(2, '0')
        val banner = MtvBannerInfo(
            tag = "CAP. $num",
            timeLabel = formatTimeSeconds(ch.timeSeconds),
            artist = item?.artist.orEmpty(),
            title = ch.title.ifBlank { "Capítulo $num" },
            subTitle = item?.title.orEmpty(),
            triggerId = nowMs
        )
        _videoState.update {
            it.copy(
                activeChapterIndex = index,
                chapterBannerIndex = index,
                chapterBannerTrigger = nowMs,
                mtvBanner = banner
            )
        }
    }

    fun triggerCurrentMtvBanner() {
        val st = _videoState.value
        val item = st.currentVideo ?: return
        val nowMs = System.currentTimeMillis()
        val ch = st.chapters.getOrNull(st.activeChapterIndex)
        val banner = if (item.type == "shows" && ch != null) {
            val num = (st.activeChapterIndex + 1).toString().padStart(2, '0')
            MtvBannerInfo(
                tag = "CAP. $num",
                timeLabel = formatTimeSeconds(ch.timeSeconds),
                artist = item.artist,
                title = ch.title.ifBlank { "Capítulo $num" },
                subTitle = item.title,
                triggerId = nowMs
            )
        } else {
            val timeLbl = if (st.durationSec > 0.0) formatTimeSeconds(st.durationSec) else item.ext.uppercase()
            MtvBannerInfo(
                tag = if (item.type == "shows") "SHOW" else "CLIPE",
                timeLabel = timeLbl,
                artist = item.artist,
                title = item.title.ifBlank { item.fileName },
                subTitle = item.subfolder,
                triggerId = nowMs
            )
        }
        _videoState.update { it.copy(mtvBanner = banner) }
    }

    fun jumpAdjacentChapter(delta: Int) {
        val st = _videoState.value
        if (st.chapters.isEmpty()) return
        val cur = st.activeChapterIndex
        val target = when {
            cur < 0 -> if (delta > 0) 0 else st.chapters.lastIndex
            else -> (cur + delta).coerceIn(0, st.chapters.lastIndex)
        }
        jumpToChapter(target)
    }

    fun playAdjacentVideo(delta: Int) {
        val st = _videoState.value
        val target = st.currentIndex + delta
        if (target in st.playlist.indices) {
            openVideoPlaylist(st.playlist, target)
        }
    }

    fun toggleVideoSubtitles() {
        _videoState.update { st ->
            val next = !st.subtitlesEnabled
            showVideoToast(if (next) "Legendas: Ativadas" else "Legendas: Desativadas")
            st.copy(subtitlesEnabled = next, activeSubtitleText = if (next) st.activeSubtitleText else "")
        }
    }

    fun cycleVideoAspectMode() {
        val modes = VideoAspectMode.entries
        val cur = _videoState.value.aspectMode
        val next = modes[(modes.indexOf(cur) + 1) % modes.size]
        _videoState.update { it.copy(aspectMode = next) }
        showVideoToast("Proporção: ${next.label}")
    }

    fun switchVideoAudioTrack(trackIndex: Int) {
        val st = _videoState.value
        val item = st.currentVideo ?: return
        val track = st.videoInfo?.audioTracks?.getOrNull(trackIndex)
        val mode = when {
            trackIndex == 0 && track?.isStrictAc3 != true -> "direct"
            st.videoInfo?.needsVideoTranscode == true -> "full"
            else -> "audio"
        }
        attachVideoStream(item, mode, trackIndex, st.positionSec)
        showVideoToast("Áudio: ${track?.displayLabel ?: "Faixa ${trackIndex + 1}"}")
    }

    fun toggleFfmpegAudioTranscode() {
        val st = _videoState.value
        val item = st.currentVideo ?: return
        val nextMode = if (st.transcodeMode == "direct") "audio" else "direct"
        attachVideoStream(item, nextMode, st.audioTrackIndex, st.positionSec)
        showVideoToast(if (nextMode == "audio") "Conversão FFmpeg AC-3 → AAC ativada" else "Stream direto ativado")
    }

    fun markCurrentTimeAsChapter(title: String, onDone: (Boolean, String) -> Unit) {
        val st = _videoState.value
        val item = st.currentVideo ?: return
        if (item.type != "shows") return
        val cleanTitle = title.trim().ifBlank { "Capítulo ${st.chapters.size + 1}" }
        val newList = (st.chapters + VideoChapter(0, cleanTitle, st.positionSec, "")).sortedBy { it.timeSeconds }
        scope.launch {
            val res = api.saveVideoChapters(item.file, newList)
            res.onSuccess { saved ->
                val chCues = SubtitleParser.buildChapterCues(saved)
                _videoState.update { it.copy(chapters = saved, chapterCues = chCues) }
                showVideoToast("Capítulo salvo: $cleanTitle")
                onDone(true, "Capítulo salvo com sucesso!")
            }.onFailure { err ->
                onDone(false, err.message ?: "Erro ao salvar capítulo")
            }
        }
    }

    fun closeVideoPlayer() {
        stopVideoInternal()
    }

    private fun reportCurrentVideoWatchedIfNeeded() {
        val st = _videoState.value
        val current = st.currentVideo ?: return
        if (!st.isOpen || watchedReportedForSession == videoSessionId) return
        watchedReportedForSession = videoSessionId
        onVideoWatched?.invoke(current)
    }

    private fun stopVideoInternal() {
        videoSessionId++
        clipIntroShown = false
        clipOutroShown = false
        showIntroShown = false
        lastBannerChapterIdx = -1
        videoPlayer.stop()
        videoPlayer.clearMediaItems()
        _videoState.update { VideoPlaybackState(subtitlesEnabled = it.subtitlesEnabled, aspectMode = it.aspectMode) }
    }

    private fun findActiveChapterIndex(chapters: List<VideoChapter>, curSec: Double): Int {
        if (chapters.isEmpty()) return -1
        var active = -1
        for (i in chapters.indices) {
            if (chapters[i].timeSeconds <= curSec + 0.5) active = i else break
        }
        return active
    }

    fun showVideoToast(msg: String) {
        toastJob?.cancel()
        _videoState.update { it.copy(toastMessage = msg) }
        toastJob = scope.launch {
            delay(2200)
            _videoState.update { it.copy(toastMessage = null) }
        }
    }

    fun release() {
        toastJob?.cancel()
        audioPlayer.release()
        videoPlayer.release()
    }
}
