package com.musicplayer.phptv.ui

import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.musicplayer.phptv.data.VideoAspectMode
import com.musicplayer.phptv.data.VideoChapter
import com.musicplayer.phptv.data.formatTimeSeconds
import com.musicplayer.phptv.player.MtvBannerInfo
import com.musicplayer.phptv.player.TvMediaManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun TvVideoPlayerScreen(
    mediaManager: TvMediaManager,
    isAdmin: Boolean,
    isWatched: Boolean = false,
    onToggleWatched: () -> Unit = {},
    onClose: () -> Unit
) {
    val state by mediaManager.videoState.collectAsState()
    val video = state.currentVideo ?: return

    var controlsVisible by remember { mutableStateOf(true) }
    var chaptersDrawerOpen by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showMarkChapterDialog by remember { mutableStateOf(false) }
    var newChapterTitle by remember { mutableStateOf("") }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var activeMtvBanner by remember { mutableStateOf<MtvBannerInfo?>(null) }
    var mtvCardVisible by remember { mutableStateOf(false) }

    val playButtonFocus = remember { FocusRequester() }
    val rootFocus = remember { FocusRequester() }

    fun wakeControls() {
        controlsVisible = true
        lastInteractionMs = System.currentTimeMillis()
    }

    LaunchedEffect(video.file) {
        mtvCardVisible = false
        activeMtvBanner = null
    }

    LaunchedEffect(state.mtvBanner?.triggerId, video.file) {
        val banner = state.mtvBanner
        if (banner != null && banner.triggerId > 0L) {
            activeMtvBanner = banner
            mtvCardVisible = true
            delay(6400)
            mtvCardVisible = false
        }
    }

    LaunchedEffect(controlsVisible, chaptersDrawerOpen, state.isPlaying, lastInteractionMs) {
        if (controlsVisible && !chaptersDrawerOpen && !showAudioDialog && !showMarkChapterDialog && state.isPlaying) {
            delay(5500)
            if (System.currentTimeMillis() - lastInteractionMs >= 5400) {
                controlsVisible = false
            }
        }
    }

    LaunchedEffect(controlsVisible) {
        if (controlsVisible) {
            runCatching { playButtonFocus.requestFocus() }
        } else {
            runCatching { rootFocus.requestFocus() }
        }
    }

    val resizeMode = when (state.aspectMode) {
        VideoAspectMode.ORIGINAL -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        VideoAspectMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        VideoAspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode

                when (code) {
                    KeyEvent.KEYCODE_BACK -> {
                        when {
                            showMarkChapterDialog -> showMarkChapterDialog = false
                            showAudioDialog -> showAudioDialog = false
                            chaptersDrawerOpen -> {
                                chaptersDrawerOpen = false
                                wakeControls()
                            }
                            controlsVisible -> controlsVisible = false
                            else -> onClose()
                        }
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        mediaManager.toggleVideoPlayPause()
                        wakeControls()
                        true
                    }
                    KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_MEDIA_NEXT -> {
                        if (state.chapters.isNotEmpty()) mediaManager.jumpAdjacentChapter(1)
                        else mediaManager.playAdjacentVideo(1)
                        true
                    }
                    KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                        if (state.chapters.isNotEmpty()) mediaManager.jumpAdjacentChapter(-1)
                        else mediaManager.playAdjacentVideo(-1)
                        true
                    }
                    KeyEvent.KEYCODE_CAPTIONS -> {
                        if (state.hasAnySubtitles) mediaManager.toggleVideoSubtitles()
                        true
                    }
                    KeyEvent.KEYCODE_INFO -> {
                        mediaManager.triggerCurrentMtvBanner()
                        true
                    }
                    else -> {
                        if (!controlsVisible && !chaptersDrawerOpen) {
                            when (code) {
                                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                                    mediaManager.toggleVideoPlayPause()
                                    wakeControls()
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_LEFT -> {
                                    mediaManager.seekVideoBy(-10.0)
                                    mediaManager.showVideoToast("-10s")
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                    mediaManager.seekVideoBy(10.0)
                                    mediaManager.showVideoToast("+10s")
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_MENU -> {
                                    wakeControls()
                                    true
                                }
                                else -> false
                            }
                        } else {
                            lastInteractionMs = System.currentTimeMillis()
                            false
                        }
                    }
                }
            }
    ) {
        // Player de vídeo nativo ExoPlayer
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = mediaManager.videoPlayer
                    useController = false
                    this.resizeMode = resizeMode
                    keepScreenOn = true
                }
            },
            update = { view ->
                if (view.player !== mediaManager.videoPlayer) {
                    view.player = mediaManager.videoPlayer
                }
                view.resizeMode = resizeMode
            }
        )

        // Buffering Spinner
        if (state.isBuffering) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TvColors.Cyan, strokeWidth = 4.dp)
            }
        }

        // Toast flutuante superior (capítulo, proporção, legenda, seek)
        AnimatedVisibility(
            visible = !state.toastMessage.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xD9070B14),
                border = BorderStroke(1.dp, TvColors.Cyan.copy(alpha = 0.5f))
            ) {
                Text(
                    text = state.toastMessage.orEmpty(),
                    color = TvColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        }

        // Legenda sincronizada sobre o vídeo (Show Inteiro + Capítulos)
        if (state.subtitlesEnabled && state.activeSubtitleText.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = 48.dp,
                        end = if (chaptersDrawerOpen) 390.dp else 48.dp,
                        bottom = if (controlsVisible) 168.dp else 36.dp
                    )
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xCC000000),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                ) {
                    Text(
                        text = state.activeSubtitleText,
                        color = Color.White,
                        fontSize = 24.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Mensagem de erro
        if (!state.error.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xE61E0A12),
                    border = BorderStroke(1.dp, TvColors.Rose)
                ) {
                    Text(
                        text = state.error.orEmpty(),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }

        // OSD Superior e Inferior (Controles TV D-Pad)
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Barra Superior
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color(0xE6050811), Color.Transparent))
                        )
                        .padding(horizontal = 32.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (video.type == "shows") TvColors.Violet.copy(alpha = 0.28f) else TvColors.Cyan.copy(alpha = 0.25f),
                                border = BorderStroke(1.dp, if (video.type == "shows") TvColors.Violet else TvColors.Cyan)
                            ) {
                                Text(
                                    text = if (video.type == "shows") "SHOW" else "CLIPE",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = video.title,
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        val activeChapter = state.chapters.getOrNull(state.activeChapterIndex)
                        val subtitleLine = buildString {
                            append(video.artist)
                            if (activeChapter != null) {
                                append("  •  Cap. ${(state.activeChapterIndex + 1).toString().padStart(2, '0')}: ${activeChapter.title}")
                            }
                            if (state.transcodeMode != "direct") {
                                append("  •  FFmpeg AC-3 → AAC")
                            }
                        }
                        Text(
                            text = subtitleLine,
                            color = TvColors.TextSecondary,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TvActionButton(
                            label = "MTV",
                            icon = Icons.Default.Info,
                            accent = Color(0xFFFFE600),
                            active = mtvCardVisible,
                            compact = true,
                            onClick = {
                                mediaManager.triggerCurrentMtvBanner()
                                controlsVisible = false
                            }
                        )
                        TvActionButton(
                            label = if (isWatched) "Visto" else "Marcar visto",
                            icon = Icons.Default.CheckCircle,
                            accent = TvColors.Emerald,
                            active = isWatched,
                            compact = true,
                            onClick = {
                                wakeControls()
                                onToggleWatched()
                            }
                        )
                        TvActionButton(
                            label = "Fechar",
                            icon = Icons.Default.Close,
                            accent = TvColors.Rose,
                            compact = true,
                            onClick = onClose
                        )
                    }
                }

                // Barra Inferior de Controles + Progresso
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color(0xF0050811)))
                        )
                        .padding(
                            start = 32.dp,
                            end = if (chaptersDrawerOpen) 390.dp else 32.dp,
                            top = 26.dp,
                            bottom = 24.dp
                        )
                ) {
                    val progress = if (state.durationSec > 0.0) {
                        (state.positionSec / state.durationSec).toFloat().coerceIn(0f, 1f)
                    } else 0f

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatTimeSeconds(state.positionSec),
                            color = TvColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp)
                                .height(6.dp),
                            color = TvColors.Cyan,
                            trackColor = Color.White.copy(alpha = 0.22f)
                        )
                        Text(
                            text = formatTimeSeconds(state.durationSec),
                            color = TvColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Controles principais de transporte
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (state.chapters.isNotEmpty()) {
                                TvActionButton(
                                    label = "Cap. Ant.",
                                    icon = Icons.Default.SkipPrevious,
                                    accent = TvColors.Violet,
                                    compact = true,
                                    onClick = {
                                        wakeControls()
                                        mediaManager.jumpAdjacentChapter(-1)
                                    }
                                )
                            }
                            TvActionButton(
                                label = "-15s",
                                icon = Icons.Default.FastRewind,
                                compact = true,
                                onClick = {
                                    wakeControls()
                                    mediaManager.seekVideoBy(-15.0)
                                }
                            )
                            TvActionButton(
                                label = if (state.isPlaying) "Pausar" else "Tocar",
                                icon = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                accent = TvColors.Cyan,
                                active = true,
                                modifier = Modifier.focusRequester(playButtonFocus),
                                onClick = {
                                    wakeControls()
                                    mediaManager.toggleVideoPlayPause()
                                }
                            )
                            TvActionButton(
                                label = "+15s",
                                icon = Icons.Default.FastForward,
                                compact = true,
                                onClick = {
                                    wakeControls()
                                    mediaManager.seekVideoBy(15.0)
                                }
                            )
                            if (state.chapters.isNotEmpty()) {
                                TvActionButton(
                                    label = "Próx. Cap.",
                                    icon = Icons.Default.SkipNext,
                                    accent = TvColors.Violet,
                                    compact = true,
                                    onClick = {
                                        wakeControls()
                                        mediaManager.jumpAdjacentChapter(1)
                                    }
                                )
                            }
                        }

                        // Recursos avançados: Capítulos, Legendas, Proporção, Áudio/FFmpeg
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (video.type == "shows") {
                                TvActionButton(
                                    label = "Capítulos (${state.chapters.size})",
                                    icon = Icons.Default.FormatListNumbered,
                                    accent = TvColors.Violet,
                                    active = chaptersDrawerOpen,
                                    compact = true,
                                    onClick = {
                                        chaptersDrawerOpen = !chaptersDrawerOpen
                                        wakeControls()
                                    }
                                )
                            }
                            if (state.hasAnySubtitles) {
                                TvActionButton(
                                    label = if (state.subtitlesEnabled) "CC ON" else "CC OFF",
                                    icon = if (state.subtitlesEnabled) Icons.Default.ClosedCaption else Icons.Default.SubtitlesOff,
                                    accent = TvColors.Cyan,
                                    active = state.subtitlesEnabled,
                                    compact = true,
                                    onClick = {
                                        wakeControls()
                                        mediaManager.toggleVideoSubtitles()
                                    }
                                )
                            }
                            TvActionButton(
                                label = state.aspectMode.label,
                                icon = Icons.Default.AspectRatio,
                                accent = TvColors.Emerald,
                                active = state.aspectMode != VideoAspectMode.ORIGINAL,
                                compact = true,
                                onClick = {
                                    wakeControls()
                                    mediaManager.cycleVideoAspectMode()
                                }
                            )
                            if ((state.videoInfo?.audioTracks?.size ?: 0) > 1 || state.videoInfo?.ffmpegAvailable == true) {
                                TvActionButton(
                                    label = if (state.transcodeMode != "direct") "AC-3→AAC" else "Áudio",
                                    icon = Icons.Default.Audiotrack,
                                    accent = TvColors.Amber,
                                    active = state.transcodeMode != "direct",
                                    compact = true,
                                    onClick = {
                                        wakeControls()
                                        showAudioDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Efeito estilo MTV (Lower-Third) no canto inferior esquerdo (Shows, Capítulos e Clipes) — sempre acima do OSD
        AnimatedVisibility(
            visible = mtvCardVisible && activeMtvBanner != null,
            enter = slideInHorizontally(
                animationSpec = tween(360, easing = FastOutSlowInEasing),
                initialOffsetX = { -it / 2 }
            ) + fadeIn(animationSpec = tween(260)),
            exit = slideOutHorizontally(
                animationSpec = tween(420, easing = FastOutSlowInEasing),
                targetOffsetX = { -it / 2 }
            ) + fadeOut(animationSpec = tween(340)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .zIndex(20f)
                .padding(
                    start = 42.dp,
                    end = if (chaptersDrawerOpen) 390.dp else 48.dp,
                    bottom = if (controlsVisible) 188.dp else 44.dp
                )
        ) {
            activeMtvBanner?.let { banner ->
                MtvLowerThirdCard(banner = banner)
            }
        }

        // Painel Lateral Direito de Capítulos (D-Pad friendly)
        AnimatedVisibility(
            visible = chaptersDrawerOpen,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(370.dp)
        ) {
            Surface(
                color = Color(0xF5080E1C),
                border = BorderStroke(1.dp, TvColors.CardBorder),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CAPÍTULOS DO SHOW",
                                color = TvColors.Violet,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "${state.chapters.size} capítulo(s)" +
                                    if (state.showSubtitleFile.isNotBlank()) " • ${state.showSubtitleFile}" else "",
                                color = TvColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TvActionButton(
                            label = "",
                            icon = Icons.Default.Close,
                            compact = true,
                            onClick = { chaptersDrawerOpen = false }
                        )
                    }

                    if (isAdmin) {
                        Spacer(Modifier.height(10.dp))
                        TvActionButton(
                            label = "Marcar capítulo em ${formatTimeSeconds(state.positionSec)}",
                            icon = Icons.Default.Add,
                            accent = TvColors.Violet,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                newChapterTitle = "Música ${state.chapters.size + 1}"
                                showMarkChapterDialog = true
                            }
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    if (state.chaptersLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = TvColors.Violet)
                        }
                    } else if (state.chapters.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Nenhum capítulo cadastrado para este show.",
                                color = TvColors.TextSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(state.chapters) { idx, ch ->
                                ChapterRowTv(
                                    index = idx,
                                    chapter = ch,
                                    isActive = idx == state.activeChapterIndex,
                                    onClick = {
                                        mediaManager.jumpToChapter(idx)
                                        chaptersDrawerOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Diálogo de seleção de faixa de áudio / FFmpeg AC-3
        if (showAudioDialog) {
            val tracks = state.videoInfo?.audioTracks.orEmpty()
            AlertDialog(
                onDismissRequest = { showAudioDialog = false },
                containerColor = TvColors.Surface,
                title = { Text("Áudio e Transcodificação", color = Color.White, fontWeight = FontWeight.Black) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        tracks.forEach { tr ->
                            TvActionButton(
                                label = tr.displayLabel,
                                active = tr.index == state.audioTrackIndex,
                                accent = TvColors.Cyan,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    mediaManager.switchVideoAudioTrack(tr.index)
                                    showAudioDialog = false
                                }
                            )
                        }
                        if (state.videoInfo?.ffmpegAvailable == true) {
                            Spacer(Modifier.height(6.dp))
                            TvActionButton(
                                label = if (state.transcodeMode == "direct") "Forçar FFmpeg (AC-3 → AAC)" else "Voltar para Stream Direto",
                                accent = TvColors.Amber,
                                active = state.transcodeMode != "direct",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    mediaManager.toggleFfmpegAudioTranscode()
                                    showAudioDialog = false
                                }
                            )
                        }
                    }
                },
                confirmButton = {
                    TvActionButton(label = "Fechar", compact = true, onClick = { showAudioDialog = false })
                }
            )
        }

        // Diálogo Admin para marcar capítulo no tempo atual
        if (showMarkChapterDialog) {
            AlertDialog(
                onDismissRequest = { showMarkChapterDialog = false },
                containerColor = TvColors.Surface,
                title = {
                    Text(
                        "Novo Capítulo (${formatTimeSeconds(state.positionSec)})",
                        color = Color.White,
                        fontWeight = FontWeight.Black
                    )
                },
                text = {
                    OutlinedTextField(
                        value = newChapterTitle,
                        onValueChange = { newChapterTitle = it },
                        label = { Text("Nome da música ou capítulo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TvActionButton(
                        label = "Salvar Capítulo",
                        accent = TvColors.Violet,
                        compact = true,
                        onClick = {
                            val titleToSave = newChapterTitle
                            showMarkChapterDialog = false
                            mediaManager.markCurrentTimeAsChapter(titleToSave) { _, _ -> }
                        }
                    )
                },
                dismissButton = {
                    TvActionButton(
                        label = "Cancelar",
                        compact = true,
                        onClick = { showMarkChapterDialog = false }
                    )
                }
            )
        }
    }
}

@Composable
private fun ChapterRowTv(
    index: Int,
    chapter: VideoChapter,
    isActive: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> TvColors.Violet.copy(alpha = 0.35f)
        isActive -> TvColors.Violet.copy(alpha = 0.22f)
        else -> TvColors.SurfaceElevated
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) Color.White else if (isActive) TvColors.Violet else TvColors.CardBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = (index + 1).toString().padStart(2, '0'),
                color = if (isActive || focused) TvColors.Cyan else TvColors.TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(26.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chapter.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = formatTimeSeconds(chapter.timeSeconds),
                        color = TvColors.Violet,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (chapter.subtitle.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = TvColors.Cyan.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, TvColors.Cyan.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "CC",
                                color = TvColors.Cyan,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = if (focused || isActive) Color.White else TvColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MtvLowerThirdCard(
    banner: MtvBannerInfo,
    modifier: Modifier = Modifier
) {
    val mtvYellow = Color(0xFFFFE600)
    val mtvAmber = Color(0xFFF59E0B)
    val replayKey = banner.triggerId

    val barScale = remember(replayKey) { Animatable(0.05f) }
    val kickerProgress = remember(replayKey) { Animatable(0f) }
    val artistProgress = remember(replayKey) { Animatable(0f) }
    val titleProgress = remember(replayKey) { Animatable(0f) }
    val showProgress = remember(replayKey) { Animatable(0f) }

    LaunchedEffect(replayKey) {
        launch {
            barScale.animateTo(1f, animationSpec = tween(280, easing = FastOutSlowInEasing))
        }
        launch {
            delay(50)
            kickerProgress.animateTo(1f, animationSpec = tween(300, easing = FastOutSlowInEasing))
        }
        launch {
            delay(110)
            artistProgress.animateTo(1f, animationSpec = tween(360, easing = FastOutSlowInEasing))
        }
        launch {
            delay(180)
            titleProgress.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            delay(250)
            showProgress.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "mtvEq")
    val eq1 by infiniteTransition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val eq2 by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val eq3 by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq3"
    )

    val broadcastShadow = remember {
        Shadow(
            color = Color.Black,
            offset = Offset(3f, 3f),
            blurRadius = 8f
        )
    }

    val tagLabel = banner.tag.trim().ifBlank { "CLIPE" }
    val timeLabel = banner.timeLabel.trim()
    val cleanArtist = banner.artist.trim()
    val cleanTitle = banner.title.trim().ifBlank { tagLabel }
    val cleanSub = banner.subTitle.trim()

    Row(
        modifier = modifier
            .widthIn(min = 320.dp, max = 680.dp)
            .heightIn(min = 74.dp)
            .height(IntrinsicSize.Min)
            .background(
                Brush.horizontalGradient(
                    0.0f to Color(0xE6000000),
                    0.74f to Color(0xB3000000),
                    1.0f to Color.Transparent
                )
            )
            .padding(start = 12.dp, end = 36.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Barra vertical amarela clássica estilo MTV
        Box(
            modifier = Modifier
                .width(7.dp)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleY = barScale.value
                    alpha = barScale.value
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .background(Brush.verticalGradient(listOf(mtvYellow, mtvAmber)))
        )

        Spacer(Modifier.width(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            // Linha Kicker: Tag amarela (CAP. XX / CLIPE / SHOW) + Equalizador + Tempo
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = kickerProgress.value
                    translationX = (1f - kickerProgress.value) * -22f
                }
            ) {
                Box(
                    modifier = Modifier
                        .background(mtvYellow)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = tagLabel,
                        color = Color(0xFF050505),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.6.sp
                    )
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.height(12.dp)
                ) {
                    listOf(eq1, eq2, eq3).forEach { level ->
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight(level)
                                .background(mtvYellow)
                        )
                    }
                }
                if (timeLabel.isNotBlank()) {
                    Text(
                        text = timeLabel,
                        style = TextStyle(
                            color = Color.White.copy(alpha = 0.88f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            shadow = broadcastShadow
                        )
                    )
                }
            }

            // Artista em caixa alta branco
            if (cleanArtist.isNotBlank()) {
                Text(
                    text = cleanArtist.uppercase(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp,
                        shadow = broadcastShadow
                    ),
                    modifier = Modifier.graphicsLayer {
                        alpha = artistProgress.value
                        translationX = (1f - artistProgress.value) * -28f
                    }
                )
            }

            // Título entre aspas em amarelo MTV
            Text(
                text = "\"$cleanTitle\"",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    color = mtvYellow,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    shadow = broadcastShadow
                ),
                modifier = Modifier.graphicsLayer {
                    alpha = titleProgress.value
                    translationX = (1f - titleProgress.value) * -32f
                }
            )

            // Subtítulo (Nome do Show ou Pasta)
            if (cleanSub.isNotBlank() &&
                !cleanSub.equals(cleanTitle, ignoreCase = true) &&
                !cleanSub.equals(cleanArtist, ignoreCase = true)
            ) {
                Text(
                    text = cleanSub.uppercase(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        color = Color(0xFFE2E8F0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.3.sp,
                        shadow = broadcastShadow
                    ),
                    modifier = Modifier.graphicsLayer {
                        alpha = showProgress.value
                        translationX = (1f - showProgress.value) * -24f
                    }
                )
            }
        }
    }
}

