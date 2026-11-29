package com.musicplayer.phptv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicVideo
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musicplayer.phptv.data.AlbumGroup
import com.musicplayer.phptv.data.ArtistGroup
import com.musicplayer.phptv.data.Playlist
import com.musicplayer.phptv.data.PodcastShow
import com.musicplayer.phptv.data.RadioStation
import com.musicplayer.phptv.data.RepeatModeTv
import com.musicplayer.phptv.data.Track
import com.musicplayer.phptv.data.VideoItem
import com.musicplayer.phptv.data.formatFileSizeBytes
import com.musicplayer.phptv.data.formatTimeSeconds
import com.musicplayer.phptv.player.AudioPlaybackState
import java.text.Normalizer

@Composable
fun TvMainShell(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val audioState by viewModel.mediaManager.audioState.collectAsState()
    val videoState by viewModel.mediaManager.videoState.collectAsState()

    if (videoState.isOpen) {
        TvVideoPlayerScreen(
            mediaManager = viewModel.mediaManager,
            isAdmin = uiState.user?.isAdmin == true,
            onClose = { viewModel.mediaManager.closeVideoPlayer() }
        )
        return
    }

    if (!uiState.isConnected) {
        TvLoginSetupScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    val hasDetailOpen = uiState.selectedAlbumKey != null ||
        uiState.selectedArtistName != null ||
        uiState.selectedPlaylistId != null ||
        uiState.selectedPodcastName != null

    BackHandler(enabled = uiState.showNowPlayingOverlay || hasDetailOpen || uiState.activeTab != TvNavTab.HOME) {
        when {
            uiState.showNowPlayingOverlay -> viewModel.setNowPlayingOverlay(false)
            hasDetailOpen -> viewModel.closeDetailView()
            uiState.activeTab != TvNavTab.HOME -> viewModel.selectTab(TvNavTab.HOME)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvColors.Background)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            TvNavigationRail(
                uiState = uiState,
                onSelectTab = { viewModel.selectTab(it) }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                if (uiState.statusBanner != null) {
                    Surface(
                        color = TvColors.Rose.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, TvColors.Rose.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = uiState.statusBanner ?: "",
                            color = TvColors.TextPrimary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    TvContentRouter(uiState = uiState, audioState = audioState, viewModel = viewModel)
                }

                if (audioState.hasActiveMedia) {
                    TvMiniPlayerBar(
                        audioState = audioState,
                        onOpenFull = { viewModel.setNowPlayingOverlay(true) },
                        onPlayPause = { viewModel.mediaManager.toggleAudioPlayPause() },
                        onPrev = { viewModel.mediaManager.previousTrack(uiState.user?.username.orEmpty()) },
                        onNext = { viewModel.mediaManager.nextTrack(uiState.user?.username.orEmpty()) }
                    )
                }
            }
        }

        if (uiState.showNowPlayingOverlay && audioState.hasActiveMedia) {
            TvNowPlayingOverlay(
                uiState = uiState,
                audioState = audioState,
                viewModel = viewModel,
                onClose = { viewModel.setNowPlayingOverlay(false) }
            )
        }
    }
}

@Composable
private fun TvLoginSetupScreen(
    uiState: TvAppUiState,
    viewModel: MainViewModel
) {
    var serverUrl by remember { mutableStateOf(uiState.serverUrl) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.serverUrl) {
        if (uiState.serverUrl.isNotBlank() && uiState.serverUrl != serverUrl) {
            serverUrl = uiState.serverUrl
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0F2140), TvColors.Background)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TvColors.Surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, TvColors.CardBorder),
            shadowElevation = 20.dp,
            modifier = Modifier
                .width(640.dp)
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(32.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(TvColors.Cyan, TvColors.Violet))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tv,
                            contentDescription = "PHPlayer TV",
                            tint = Color(0xFF040914),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "PHPlayer Android TV",
                            color = TvColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "Músicas, Artistas, Álbuns, Shows & Clipes com Capítulos via API",
                            color = TvColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }

                HorizontalDivider(color = TvColors.CardBorder)

                Text(
                    text = "ENDEREÇO DO SERVIDOR PHP (API)",
                    color = TvColors.Cyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        singleLine = true,
                        label = { Text("URL do Servidor (ex: http://192.168.1.10/phplayer)") },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrect = false,
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next
                        ),
                        colors = tvTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        label = "Testar API",
                        icon = Icons.Default.Refresh,
                        accent = TvColors.Cyan,
                        onClick = { viewModel.testServerConnection(serverUrl) }
                    )
                }

                val ping = uiState.pingResult
                if (ping != null && ping.online) {
                    Surface(
                        color = TvColors.Emerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, TvColors.Emerald.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "API Online v${ping.version} • ${ping.tracksCount} músicas • ${ping.artistsCount} artistas • ${ping.albumsCount} álbuns",
                            color = TvColors.Emerald,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (uiState.authError != null) {
                    Surface(
                        color = TvColors.Rose.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, TvColors.Rose.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.authError,
                            color = Color(0xFFFDA4AF),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        singleLine = true,
                        label = { Text("Usuário") },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrect = false,
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next
                        ),
                        colors = tvTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        singleLine = true,
                        label = { Text("Senha") },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (passwordVisible) "Ocultar senha" else "Mostrar senha",
                                    tint = TvColors.TextSecondary
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrect = false,
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { viewModel.login(serverUrl, username, password) }
                        ),
                        colors = tvTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvActionButton(
                        label = if (uiState.isConnecting) "Conectando..." else "Entrar com Conta",
                        icon = Icons.Default.PlayArrow,
                        accent = TvColors.Emerald,
                        onClick = { viewModel.login(serverUrl, username, password) },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        label = "Entrar como Visitante",
                        icon = Icons.Default.Person,
                        accent = TvColors.Violet,
                        onClick = { viewModel.enterAsGuest(serverUrl) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TvNavigationRail(
    uiState: TvAppUiState,
    onSelectTab: (TvNavTab) -> Unit
) {
    Column(
        modifier = Modifier
            .width(216.dp)
            .fillMaxHeight()
            .background(Color(0xFF080E1B))
            .padding(vertical = 16.dp, horizontal = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(TvColors.Cyan, TvColors.Violet))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Tv,
                    contentDescription = null,
                    tint = Color(0xFF040914),
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = "PHPlayer TV",
                    color = TvColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = uiState.user?.username ?: "visitante",
                    color = TvColors.Cyan,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = TvColors.CardBorder)
        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(TvNavTab.entries) { tab ->
                val badge = when (tab) {
                    TvNavTab.ARTISTS -> uiState.artists.size.takeIf { it > 0 }?.toString()
                    TvNavTab.ALBUMS -> uiState.albums.size.takeIf { it > 0 }?.toString()
                    TvNavTab.FAVORITES -> uiState.favoriteIds.size.takeIf { it > 0 }?.toString()
                    TvNavTab.SHOWS -> uiState.shows.size.takeIf { it > 0 }?.toString()
                    TvNavTab.CLIPS -> uiState.clips.size.takeIf { it > 0 }?.toString()
                    TvNavTab.RADIOS -> uiState.radios.size.takeIf { it > 0 }?.toString()
                    TvNavTab.PODCASTS -> uiState.podcasts.size.takeIf { it > 0 }?.toString()
                    else -> null
                }
                TvNavRailItem(
                    tab = tab,
                    selected = uiState.activeTab == tab,
                    badge = badge,
                    onClick = { onSelectTab(tab) }
                )
            }
        }
    }
}

@Composable
private fun TvNavRailItem(
    tab: TvNavTab,
    selected: Boolean,
    badge: String?,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val icon = when (tab) {
        TvNavTab.HOME -> Icons.Default.Home
        TvNavTab.ARTISTS -> Icons.Default.Person
        TvNavTab.ALBUMS -> Icons.Default.Album
        TvNavTab.FAVORITES -> Icons.Default.Favorite
        TvNavTab.PLAYLISTS -> Icons.Default.PlaylistPlay
        TvNavTab.SHOWS -> Icons.Default.Movie
        TvNavTab.CLIPS -> Icons.Default.MusicVideo
        TvNavTab.RADIOS -> Icons.Default.Radio
        TvNavTab.PODCASTS -> Icons.Default.Podcasts
        TvNavTab.SEARCH -> Icons.Default.Search
        TvNavTab.SETTINGS -> Icons.Default.Settings
    }
    val accent = when (tab) {
        TvNavTab.SHOWS -> TvColors.Violet
        TvNavTab.CLIPS -> TvColors.Rose
        TvNavTab.FAVORITES -> TvColors.Rose
        TvNavTab.RADIOS -> TvColors.Emerald
        TvNavTab.PODCASTS -> TvColors.Amber
        else -> TvColors.Cyan
    }

    val bg = when {
        focused -> accent
        selected -> accent.copy(alpha = 0.18f)
        else -> Color.Transparent
    }
    val fg = when {
        focused -> Color(0xFF040914)
        selected -> TvColors.TextPrimary
        else -> TvColors.TextSecondary
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = if (focused) BorderStroke(2.dp, Color.White) else if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.55f)) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = tab.title,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = tab.title,
                color = fg,
                fontSize = 13.sp,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (badge != null) {
                Text(
                    text = badge,
                    color = if (focused) Color(0xFF040914) else TvColors.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TvContentRouter(
    uiState: TvAppUiState,
    audioState: AudioPlaybackState,
    viewModel: MainViewModel
) {
    if (uiState.isLoadingLibrary && uiState.tracks.isEmpty() && uiState.shows.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                CircularProgressIndicator(color = TvColors.Cyan)
                Text("Sincronizando catálogo via API...", color = TvColors.TextSecondary, fontSize = 15.sp)
            }
        }
        return
    }

    // Visualizações de detalhe (álbum, artista, playlist, podcast)
    val selAlbum = uiState.selectedAlbumKey
    if (selAlbum != null) {
        val album = uiState.albums.firstOrNull {
            it.artist.equals(selAlbum.first, ignoreCase = true) && it.name.equals(selAlbum.second, ignoreCase = true)
        }
        if (album != null) {
            AlbumDetailView(album = album, uiState = uiState, audioState = audioState, viewModel = viewModel)
            return
        }
    }

    val selArtist = uiState.selectedArtistName
    if (selArtist != null && uiState.activeTab == TvNavTab.ARTISTS) {
        val artist = uiState.artists.firstOrNull { it.name.equals(selArtist, ignoreCase = true) }
        if (artist != null) {
            ArtistDetailView(artist = artist, uiState = uiState, audioState = audioState, viewModel = viewModel)
            return
        }
    }

    when (uiState.activeTab) {
        TvNavTab.HOME -> HomeTab(uiState = uiState, audioState = audioState, viewModel = viewModel)
        TvNavTab.ARTISTS -> ArtistsTab(uiState = uiState, viewModel = viewModel)
        TvNavTab.ALBUMS -> AlbumsTab(uiState = uiState, viewModel = viewModel)
        TvNavTab.FAVORITES -> TracksTab(
            title = "Músicas Favoritas",
            subtitle = "${uiState.favoriteTracks.size} faixas favoritadas na sua conta",
            tracks = uiState.favoriteTracks,
            uiState = uiState,
            audioState = audioState,
            viewModel = viewModel
        )
        TvNavTab.PLAYLISTS -> PlaylistsTab(uiState = uiState, audioState = audioState, viewModel = viewModel)
        TvNavTab.SHOWS -> VideosTab(
            title = "Shows em Vídeo",
            subtitle = "Reprodução HD com capítulos navegáveis, legendas sincronizadas e áudio multi-faixa",
            videos = uiState.shows,
            accent = TvColors.Violet,
            selectedArtist = uiState.videoArtistFilter,
            onSelectArtist = { viewModel.setVideoArtistFilter(it) },
            onPlayVideo = { list, idx -> viewModel.openVideo(list, idx) }
        )
        TvNavTab.CLIPS -> VideosTab(
            title = "Videoclipes",
            subtitle = "Clipes musicais em alta definição via streaming direto da API",
            videos = uiState.clips,
            accent = TvColors.Rose,
            selectedArtist = uiState.videoArtistFilter,
            onSelectArtist = { viewModel.setVideoArtistFilter(it) },
            onPlayVideo = { list, idx -> viewModel.openVideo(list, idx) }
        )
        TvNavTab.RADIOS -> RadiosTab(uiState = uiState, audioState = audioState, viewModel = viewModel)
        TvNavTab.PODCASTS -> PodcastsTab(uiState = uiState, audioState = audioState, viewModel = viewModel)
        TvNavTab.SEARCH -> SearchTab(uiState = uiState, audioState = audioState, viewModel = viewModel)
        TvNavTab.SETTINGS -> SettingsTab(uiState = uiState, viewModel = viewModel)
    }
}

@Composable
private fun HomeTab(
    uiState: TvAppUiState,
    audioState: AudioPlaybackState,
    viewModel: MainViewModel
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(28.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Hero Banner
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = TvColors.Surface,
                border = BorderStroke(1.dp, TvColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0E2547), Color(0xFF1A1438), TvColors.Surface)
                            )
                        )
                        .padding(24.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "PHPLAYER ANDROID TV",
                            color = TvColors.Cyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "Sua central de Músicas, Shows & Clipes na TV",
                            color = TvColors.TextPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "${uiState.tracks.size} músicas • ${uiState.artists.size} artistas • ${uiState.albums.size} álbuns • ${uiState.shows.size} shows • ${uiState.clips.size} clipes",
                            color = TvColors.TextSecondary,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (uiState.tracks.isNotEmpty()) {
                                TvActionButton(
                                    label = "Tocar Aleatório",
                                    icon = Icons.Default.Shuffle,
                                    accent = TvColors.Cyan,
                                    onClick = { viewModel.playTracks(uiState.tracks.shuffled(), 0) }
                                )
                            }
                            if (uiState.shows.isNotEmpty()) {
                                TvActionButton(
                                    label = "Assistir Shows (${uiState.shows.size})",
                                    icon = Icons.Default.Movie,
                                    accent = TvColors.Violet,
                                    onClick = { viewModel.selectTab(TvNavTab.SHOWS) }
                                )
                            }
                            TvActionButton(
                                label = "Atualizar",
                                icon = Icons.Default.Refresh,
                                accent = TvColors.Emerald,
                                onClick = { viewModel.refreshAllData() }
                            )
                        }
                    }
                }
            }
        }

        // Shows com Capítulos em Destaque
        if (uiState.shows.isNotEmpty()) {
            item {
                SectionHeader(title = "Shows com Capítulos", accent = TvColors.Violet)
                Spacer(Modifier.height(10.dp))
                val featuredShows = remember(uiState.shows) { uiState.shows.take(12) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    itemsIndexed(featuredShows) { idx, show ->
                        VideoPosterCard(
                            video = show,
                            accent = TvColors.Violet,
                            modifier = Modifier.width(270.dp),
                            onClick = { viewModel.openVideo(featuredShows, idx) }
                        )
                    }
                }
            }
        }

        // Clipes Recentes
        if (uiState.clips.isNotEmpty()) {
            item {
                SectionHeader(title = "Videoclipes", accent = TvColors.Rose)
                Spacer(Modifier.height(10.dp))
                val featuredClips = remember(uiState.clips) { uiState.clips.take(12) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    itemsIndexed(featuredClips) { idx, clip ->
                        VideoPosterCard(
                            video = clip,
                            accent = TvColors.Rose,
                            modifier = Modifier.width(250.dp),
                            onClick = { viewModel.openVideo(featuredClips, idx) }
                        )
                    }
                }
            }
        }

        // Artistas
        if (uiState.artists.isNotEmpty()) {
            item {
                SectionHeader(title = "Artistas", accent = TvColors.Cyan)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(uiState.artists.take(16)) { artist ->
                        ArtistSquareCard(
                            artist = artist,
                            modifier = Modifier.width(164.dp),
                            onClick = { viewModel.openArtist(artist.name) }
                        )
                    }
                }
            }
        }

        // Álbuns
        if (uiState.albums.isNotEmpty()) {
            item {
                SectionHeader(title = "Álbuns", accent = TvColors.Emerald)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(uiState.albums.take(16)) { album ->
                        AlbumSquareCard(
                            album = album,
                            modifier = Modifier.width(168.dp),
                            onClick = { viewModel.openAlbum(album.artist, album.name) }
                        )
                    }
                }
            }
        }

        // Últimas Músicas
        if (uiState.tracks.isNotEmpty()) {
            item {
                SectionHeader(title = "Músicas Recentes", accent = TvColors.Cyan)
            }
            val recentTracks = uiState.tracks.take(15)
            itemsIndexed(recentTracks) { idx, track ->
                TrackListRow(
                    index = idx,
                    track = track,
                    isPlaying = audioState.currentTrack?.id == track.id,
                    isFavorite = uiState.favoriteIds.contains(track.id),
                    onClick = { viewModel.playTracks(recentTracks, idx) },
                    onToggleFavorite = { viewModel.toggleFavorite(track.id) }
                )
            }
        }
    }
}

@Composable
private fun ArtistsTab(
    uiState: TvAppUiState,
    viewModel: MainViewModel
) {
    val filteredArtists = remember(uiState.artists, uiState.artistLetterFilter) {
        val letter = uiState.artistLetterFilter
        if (letter == null) uiState.artists
        else uiState.artists.filter { artist ->
            val first = normalizedFirstChar(artist.name)
            if (letter == "#") !first.isLetter() else first.uppercaseChar().toString() == letter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageHeader(
            title = "Artistas",
            subtitle = "${filteredArtists.size} de ${uiState.artists.size} artistas"
        )

        TvAlphabetBar(
            selectedLetter = uiState.artistLetterFilter,
            onSelectLetter = { viewModel.setArtistLetterFilter(it) },
            modifier = Modifier.fillMaxWidth()
        )

        if (filteredArtists.isEmpty()) {
            EmptyStateBox("Nenhum artista encontrado para o filtro selecionado.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 172.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredArtists) { artist ->
                    ArtistSquareCard(
                        artist = artist,
                        onClick = { viewModel.openArtist(artist.name) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistDetailView(
    artist: ArtistGroup,
    uiState: TvAppUiState,
    audioState: AudioPlaybackState,
    viewModel: MainViewModel
) {
    var showTop10Only by remember(artist.name) { mutableStateOf(false) }
    val displayedTracks = if (showTop10Only) artist.top10Tracks else artist.tracks

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TvCoverImage(
                    url = artist.photoUrl,
                    contentDescription = artist.name,
                    fallbackIcon = Icons.Default.Person,
                    accent = TvColors.Cyan,
                    modifier = Modifier.size(136.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ARTISTA",
                        color = TvColors.Cyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = artist.name,
                        color = TvColors.TextPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${artist.albums.size} álbuns • ${artist.tracks.size} músicas",
                        color = TvColors.TextSecondary,
                        fontSize = 14.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvActionButton(
                            label = "Voltar",
                            icon = Icons.Default.ArrowBack,
                            accent = TvColors.TextSecondary,
                            compact = true,
                            onClick = { viewModel.closeDetailView() }
                        )
                        TvActionButton(
                            label = "Tocar Tudo",
                            icon = Icons.Default.PlayArrow,
                            accent = TvColors.Cyan,
                            compact = true,
                            onClick = { viewModel.playTracks(artist.tracks, 0) }
                        )
                        TvActionButton(
                            label = "Top 10 Músicas",
                            icon = Icons.Default.Star,
                            accent = TvColors.Amber,
                            active = showTop10Only,
                            compact = true,
                            onClick = {
                                showTop10Only = !showTop10Only
                                if (showTop10Only && artist.top10Tracks.isNotEmpty()) {
                                    viewModel.playTracks(artist.top10Tracks, 0)
                                }
                            }
                        )
                        TvActionButton(
                            label = "Aleatório",
                            icon = Icons.Default.Shuffle,
                            accent = TvColors.Violet,
                            compact = true,
                            onClick = { viewModel.playTracks(artist.tracks.shuffled(), 0) }
                        )
                    }
                }
            }
        }

        if (artist.albums.isNotEmpty()) {
            item {
                SectionHeader(title = "Álbuns de ${artist.name}", accent = TvColors.Emerald)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(artist.albums) { album ->
                        AlbumSquareCard(
                            album = album,
                            modifier = Modifier.width(166.dp),
                            onClick = { viewModel.openAlbum(album.artist, album.name) }
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = if (showTop10Only) "Top 10 Músicas de ${artist.name}" else "Todas as Músicas (${artist.tracks.size})",
                accent = if (showTop10Only) TvColors.Amber else TvColors.Cyan
            )
        }

        itemsIndexed(displayedTracks) { idx, track ->
            TrackListRow(
                index = idx,
                track = track,
                isPlaying = audioState.currentTrack?.id == track.id,
                isFavorite = uiState.favoriteIds.contains(track.id),
                onClick = { viewModel.playTracks(displayedTracks, idx) },
                onToggleFavorite = { viewModel.toggleFavorite(track.id) }
            )
        }
    }
}

@Composable
private fun AlbumsTab(
    uiState: TvAppUiState,
    viewModel: MainViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageHeader(title = "Álbuns", subtitle = "${uiState.albums.size} álbuns na biblioteca")
        if (uiState.albums.isEmpty()) {
            EmptyStateBox("Nenhum álbum encontrado.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 176.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(uiState.albums) { album ->
                    AlbumSquareCard(
                        album = album,
                        onClick = { viewModel.openAlbum(album.artist, album.name) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumDetailView(
    album: AlbumGroup,
    uiState: TvAppUiState,
    audioState: AudioPlaybackState,
    viewModel: MainViewModel
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                TvCoverImage(
                    url = album.coverUrl,
                    contentDescription = album.name,
                    fallbackIcon = Icons.Default.Album,
                    accent = TvColors.Emerald,
                    modifier = Modifier.size(144.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ÁLBUM", color = TvColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    Text(
                        text = album.name,
                        color = TvColors.TextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(album.artist)
                            if (album.year.isNotBlank()) append(" • ${album.year}")
                            append(" • ${album.tracks.size} faixas")
                        },
                        color = TvColors.TextSecondary,
                        fontSize = 14.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvActionButton(
                            label = "Voltar",
                            icon = Icons.Default.ArrowBack,
                            accent = TvColors.TextSecondary,
                            compact = true,
                            onClick = { viewModel.closeDetailView() }
                        )
                        TvActionButton(
                            label = "Tocar Álbum",
                            icon = Icons.Default.PlayArrow,
                            accent = TvColors.Emerald,
                            compact = true,
                            onClick = { viewModel.playTracks(album.tracks, 0) }
                        )
                        TvActionButton(
                            label = "Aleatório",
                            icon = Icons.Default.Shuffle,
                            accent = TvColors.Cyan,
                            compact = true,
                            onClick = { viewModel.playTracks(album.tracks.shuffled(), 0) }
                        )
                    }
                }
            }
        }

        itemsIndexed(album.tracks) { idx, track ->
            TrackListRow(
                index = idx,
                track = track,
                isPlaying = audioState.currentTrack?.id == track.id,
                isFavorite = uiState.favoriteIds.contains(track.id),
                onClick = { viewModel.playTracks(album.tracks, idx) },
                onToggleFavorite = { viewModel.toggleFavorite(track.id) }
            )
        }
    }
}

@Composable
private fun TracksTab(
    title: String,
    subtitle: String,
    tracks: List<Track>,
    uiState: TvAppUiState,
    audioState: AudioPlaybackState,
    viewModel: MainViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PageHeader(title = title, subtitle = subtitle)
            if (tracks.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionButton(
                        label = "Tocar Tudo",
                        icon = Icons.Default.PlayArrow,
                        accent = TvColors.Cyan,
                        compact = true,
                        onClick = { viewModel.playTracks(tracks, 0) }
                    )
                    TvActionButton(
                        label = "Aleatório",
                        icon = Icons.Default.Shuffle,
                        accent = TvColors.Violet,
                        compact = true,
                        onClick = { viewModel.playTracks(tracks.shuffled(), 0) }
                    )
                }
            }
        }

        if (tracks.isEmpty()) {
            EmptyStateBox("Nenhuma música disponível nesta lista.")
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(tracks) { idx, track ->
                    TrackListRow(
                        index = idx,
                        track = track,
                        isPlaying = audioState.currentTrack?.id == track.id,
                        isFavorite = uiState.favoriteIds.contains(track.id),
                        onClick = { viewModel.playTracks(tracks, idx) },
                        onToggleFavorite = { viewModel.toggleFavorite(track.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistsTab(
    uiState: TvAppUiState,
    audioState: AudioPlaybackState,
    viewModel: MainViewModel
) {
    val selected = uiState.playlists.firstOrNull { it.id == uiState.selectedPlaylistId }
    if (selected != null) {
        val tracksById = remember(uiState.tracks) { uiState.tracks.associateBy { it.id } }
        val playlistTracks = remember(selected, tracksById) {
            selected.trackIds.mapNotNull { tracksById[it] }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TvActionButton(
                    label = "Voltar",
                    icon = Icons.Default.ArrowBack,
                    accent = TvColors.TextSecondary,
                    compact = true,
                    onClick = { viewModel.selectPlaylist(null) }
                )
                PageHeader(
                    title = selected.name,
                    subtitle = "${playlistTracks.size} faixas • Playlist de ${selected.username.ifBlank { "usuário" }}"
                )
                Spacer(Modifier.weight(1f))
                if (playlistTracks.isNotEmpty()) {
                    TvActionButton(
                        label = "Tocar Playlist",
                        icon = Icons.Default.PlayArrow,
                        accent = TvColors.Cyan,
                        compact = true,
                        onClick = { viewModel.playTracks(playlistTracks, 0) }
                    )
                }
            }
            if (playlistTracks.isEmpty()) {
                EmptyStateBox("Esta playlist está vazia.")
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(playlistTracks) { idx, track ->
                        TrackListRow(
                            index = idx,
                            track = track,
                            isPlaying = audioState.currentTrack?.id == track.id,
                            isFavorite = uiState.favoriteIds.contains(track.id),
                            onClick = { viewModel.playTracks(playlistTracks, idx) },
                            onToggleFavorite = { viewModel.toggleFavorite(track.id) }
                        )
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageHeader(title = "Playlists", subtitle = "${uiState.playlists.size} playlists disponíveis")
        if (uiState.playlists.isEmpty()) {
            EmptyStateBox("Nenhuma playlist cadastrada para esta conta.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 220.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(uiState.playlists) { playlist: Playlist ->
                    TvFocusableCard(
                        onClick = { viewModel.selectPlaylist(playlist.id) },
                        focusColor = TvColors.Cyan,
                        modifier = Modifier.height(110.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(TvColors.Cyan.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.QueueMusic, contentDescription = null, tint = TvColors.Cyan, modifier = Modifier.size(28.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    color = TvColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${playlist.trackIds.size} músicas",
                                    color = TvColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideosTab(
    title: String,
    subtitle: String,
    videos: List<VideoItem>,
    accent: Color,
    selectedArtist: String?,
    onSelectArtist: (String?) -> Unit,
    onPlayVideo: (List<VideoItem>, Int) -> Unit
) {
    val artists = remember(videos) {
        videos.map { it.artist }.filter { it.isNotBlank() }.distinct().sortedBy { it.lowercase() }
    }
    val filteredVideos = remember(videos, selectedArtist) {
        if (selectedArtist == null) videos
        else videos.filter { it.artist.equals(selectedArtist, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageHeader(
            title = title,
            subtitle = "${filteredVideos.size} vídeos • $subtitle"
        )

        if (artists.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    TvActionButton(
                        label = "Todos (${videos.size})",
                        accent = accent,
                        active = selectedArtist == null,
                        compact = true,
                        onClick = { onSelectArtist(null) }
                    )
                }
                items(artists) { artistName ->
                    TvActionButton(
                        label = artistName,
                        accent = accent,
                        active = selectedArtist.equals(artistName, ignoreCase = true),
                        compact = true,
                        onClick = { onSelectArtist(artistName) }
                    )
                }
            }
        }

        if (filteredVideos.isEmpty()) {
            EmptyStateBox("Nenhum vídeo encontrado. Verifique se o módulo Vídeos está ativado no servidor PHP.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 270.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(filteredVideos) { idx, item ->
                    VideoPosterCard(
                        video = item,
                        accent = accent,
                        onClick = { onPlayVideo(filteredVideos, idx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RadiosTab(
    uiState: TvAppUiState,
    audioState: AudioPlaybackState,
    viewModel: MainViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageHeader(title = "Rádios Online", subtitle = "${uiState.radios.size} estações ao vivo")
        if (uiState.radios.isEmpty()) {
            EmptyStateBox("Nenhuma rádio cadastrada no servidor.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 240.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(uiState.radios) { radio: RadioStation ->
                    val isCurrent = audioState.activeRadio?.id == radio.id
                    TvFocusableCard(
                        onClick = { viewModel.playRadio(radio) },
                        focusColor = TvColors.Emerald,
                        containerColor = if (isCurrent) TvColors.Emerald.copy(alpha = 0.16f) else TvColors.Surface,
                        modifier = Modifier.height(104.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(TvColors.Emerald.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isCurrent) Icons.Default.GraphicEq else Icons.Default.Radio,
                                    contentDescription = null,
                                    tint = TvColors.Emerald,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = radio.name,
                                    color = TvColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isCurrent) "AO VIVO • TOCANDO AGORA" else "Streaming ao vivo",
                                    color = if (isCurrent) TvColors.Emerald else TvColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PodcastsTab(
    uiState: TvAppUiState,
    audioState: AudioPlaybackState,
    viewModel: MainViewModel
) {
    val selected = uiState.podcasts.firstOrNull { it.name == uiState.selectedPodcastName }
    if (selected != null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TvActionButton(
                    label = "Voltar",
                    icon = Icons.Default.ArrowBack,
                    accent = TvColors.TextSecondary,
                    compact = true,
                    onClick = { viewModel.selectPodcast(null) }
                )
                PageHeader(
                    title = selected.name,
                    subtitle = "${selected.artist} • ${selected.episodes.size} episódios"
                )
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(selected.episodes) { idx, ep ->
                    TrackListRow(
                        index = idx,
                        track = ep,
                        isPlaying = audioState.currentTrack?.id == ep.id,
                        isFavorite = uiState.favoriteIds.contains(ep.id),
                        onClick = { viewModel.playTracks(selected.episodes, idx) },
                        onToggleFavorite = { viewModel.toggleFavorite(ep.id) }
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageHeader(title = "Podcasts", subtitle = "${uiState.podcasts.size} programas disponíveis")
        if (uiState.podcasts.isEmpty()) {
            EmptyStateBox("Nenhum podcast encontrado no servidor.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 190.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(uiState.podcasts) { pod: PodcastShow ->
                    TvFocusableCard(
                        onClick = { viewModel.selectPodcast(pod.name) },
                        focusColor = TvColors.Amber
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TvCoverImage(
                                url = pod.coverUrl,
                                contentDescription = pod.name,
                                fallbackIcon = Icons.Default.Podcasts,
                                accent = TvColors.Amber,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                            )
                            Text(
                                text = pod.name,
                                color = TvColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${pod.episodes.size} episódios",
                                color = TvColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTab(
    uiState: TvAppUiState,
    audioState: AudioPlaybackState,
    viewModel: MainViewModel
) {
    val q = uiState.searchQuery.trim().lowercase()
    val matchedTracks = remember(uiState.tracks, q) {
        if (q.isBlank()) emptyList()
        else uiState.tracks.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
        }.take(30)
    }
    val matchedArtists = remember(uiState.artists, q) {
        if (q.isBlank()) emptyList()
        else uiState.artists.filter { it.name.lowercase().contains(q) }.take(12)
    }
    val matchedVideos = remember(uiState.shows, uiState.clips, q) {
        if (q.isBlank()) emptyList()
        else (uiState.shows + uiState.clips).filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
        }.take(16)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PageHeader(title = "Busca Global", subtitle = "Pesquise músicas, artistas, álbuns, shows e clipes")

        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = { viewModel.setSearchQuery(it) },
            singleLine = true,
            label = { Text("Digite o nome da música, artista ou show...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TvColors.Cyan) },
            colors = tvTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        if (q.isBlank()) {
            EmptyStateBox("Digite acima para buscar em todo o catálogo de músicas e vídeos.")
        } else if (matchedTracks.isEmpty() && matchedArtists.isEmpty() && matchedVideos.isEmpty()) {
            EmptyStateBox("Nenhum resultado encontrado para \"${uiState.searchQuery}\".")
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (matchedVideos.isNotEmpty()) {
                    item {
                        SectionHeader("Shows & Clipes (${matchedVideos.size})", TvColors.Violet)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            itemsIndexed(matchedVideos) { idx, vid ->
                                VideoPosterCard(
                                    video = vid,
                                    accent = if (vid.type == "shows") TvColors.Violet else TvColors.Rose,
                                    modifier = Modifier.width(250.dp),
                                    onClick = { viewModel.openVideo(matchedVideos, idx) }
                                )
                            }
                        }
                    }
                }

                if (matchedArtists.isNotEmpty()) {
                    item {
                        SectionHeader("Artistas (${matchedArtists.size})", TvColors.Cyan)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(matchedArtists) { artist ->
                                ArtistSquareCard(
                                    artist = artist,
                                    modifier = Modifier.width(156.dp),
                                    onClick = { viewModel.openArtist(artist.name) }
                                )
                            }
                        }
                    }
                }

                if (matchedTracks.isNotEmpty()) {
                    item {
                        SectionHeader("Músicas (${matchedTracks.size})", TvColors.Emerald)
                    }
                    itemsIndexed(matchedTracks) { idx, track ->
                        TrackListRow(
                            index = idx,
                            track = track,
                            isPlaying = audioState.currentTrack?.id == track.id,
                            isFavorite = uiState.favoriteIds.contains(track.id),
                            onClick = { viewModel.playTracks(matchedTracks, idx) },
                            onToggleFavorite = { viewModel.toggleFavorite(track.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    uiState: TvAppUiState,
    viewModel: MainViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PageHeader(title = "Configurações", subtitle = "Conexão API, conta ativa e informações do aplicativo Android TV")

        Surface(
            color = TvColors.Surface,
            border = BorderStroke(1.dp, TvColors.CardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("SERVIDOR CONECTADO", color = TvColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text(uiState.serverUrl, color = TvColors.TextPrimary, fontSize = 16.sp, fontFamily = FontFamily.Monospace)
                Text(
                    text = "Usuário: ${uiState.user?.username ?: "visitante"} (${uiState.user?.role ?: "ouvinte"}) • API v${uiState.pingResult?.version ?: "1.8.0"}",
                    color = TvColors.TextSecondary,
                    fontSize = 13.sp
                )
                Text(
                    text = "Biblioteca: ${uiState.tracks.size} músicas • ${uiState.artists.size} artistas • ${uiState.albums.size} álbuns • ${uiState.shows.size} shows • ${uiState.clips.size} clipes",
                    color = TvColors.TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvActionButton(
                        label = "Recarregar Biblioteca da API",
                        icon = Icons.Default.Refresh,
                        accent = TvColors.Cyan,
                        onClick = { viewModel.refreshAllData() }
                    )
                    TvActionButton(
                        label = "Trocar Servidor / Sair",
                        icon = Icons.Default.Logout,
                        accent = TvColors.Rose,
                        onClick = { viewModel.logout() }
                    )
                }
            }
        }

        Surface(
            color = TvColors.Surface,
            border = BorderStroke(1.dp, TvColors.CardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ATALHOS DO CONTROLE REMOTO NO PLAYER DE VÍDEO", color = TvColors.Violet, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text("• OK / Enter / Play-Pause: Pausar ou retomar vídeo", color = TvColors.TextSecondary, fontSize = 13.sp)
                Text("• Seta Esquerda / Direita (com controles ocultos): Retroceder / Avançar 15 segundos", color = TvColors.TextSecondary, fontSize = 13.sp)
                Text("• Botão Capítulos / CH+ / CH-: Abrir lista de capítulos e saltar entre músicas do show", color = TvColors.TextSecondary, fontSize = 13.sp)
                Text("• Botão CC: Ativar ou desativar legendas sincronizadas (show inteiro e por capítulo)", color = TvColors.TextSecondary, fontSize = 13.sp)
                Text("• Versão do Aplicativo Android TV: v1.8.8", color = TvColors.TextMuted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun TvMiniPlayerBar(
    audioState: AudioPlaybackState,
    onOpenFull: () -> Unit,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val track = audioState.currentTrack
    val radio = audioState.activeRadio
    val title = radio?.name ?: track?.title.orEmpty()
    val subtitle = if (radio != null) "Rádio ao vivo" else "${track?.artist.orEmpty()} • ${track?.album.orEmpty()}"
    val progress = if (audioState.durationSec > 0.0 && radio == null) {
        (audioState.positionSec / audioState.durationSec).toFloat().coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = Color(0xFF0A1224),
        border = BorderStroke(1.dp, TvColors.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            if (radio == null) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = TvColors.Cyan,
                    trackColor = TvColors.CardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TvCoverImage(
                    url = track?.coverUrl.orEmpty(),
                    contentDescription = title,
                    fallbackIcon = if (radio != null) Icons.Default.Radio else Icons.Default.MusicNote,
                    accent = if (radio != null) TvColors.Emerald else TvColors.Cyan,
                    modifier = Modifier.size(46.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = TvColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = audioState.error ?: if (audioState.isBuffering) "Carregando áudio..." else subtitle,
                        color = if (audioState.error != null) Color(0xFFFDA4AF) else TvColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (radio == null) {
                    Text(
                        text = "${formatTimeSeconds(audioState.positionSec)} / ${formatTimeSeconds(audioState.durationSec)}",
                        color = TvColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    TvActionButton(label = "", icon = Icons.Default.SkipPrevious, compact = true, onClick = onPrev)
                }
                TvActionButton(
                    label = if (audioState.isPlaying) "Pausar" else "Tocar",
                    icon = if (audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    accent = TvColors.Cyan,
                    compact = true,
                    onClick = onPlayPause
                )
                if (radio == null) {
                    TvActionButton(label = "", icon = Icons.Default.SkipNext, compact = true, onClick = onNext)
                }
                TvActionButton(
                    label = "Expandir",
                    icon = Icons.Default.LibraryMusic,
                    accent = TvColors.Violet,
                    compact = true,
                    onClick = onOpenFull
                )
            }
        }
    }
}

@Composable
private fun TvNowPlayingOverlay(
    uiState: TvAppUiState,
    audioState: AudioPlaybackState,
    viewModel: MainViewModel,
    onClose: () -> Unit
) {
    val track = audioState.currentTrack
    val radio = audioState.activeRadio
    val isFav = track != null && uiState.favoriteIds.contains(track.id)
    val progress = if (audioState.durationSec > 0.0 && radio == null) {
        (audioState.positionSec / audioState.durationSec).toFloat().coerceIn(0f, 1f)
    } else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0A1730), Color(0xFF050811)))
            )
            .padding(28.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (radio != null) "TOCANDO RÁDIO AO VIVO" else "TOCANDO AGORA",
                    color = TvColors.Cyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black
                )
                TvActionButton(
                    label = "Fechar",
                    icon = Icons.Default.Close,
                    accent = TvColors.Rose,
                    compact = true,
                    onClick = onClose
                )
            }

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Esquerda: Capa + Controles
                Column(
                    modifier = Modifier.weight(1.1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TvCoverImage(
                        url = track?.coverUrl.orEmpty(),
                        contentDescription = track?.title ?: radio?.name.orEmpty(),
                        fallbackIcon = if (radio != null) Icons.Default.Radio else Icons.Default.MusicNote,
                        accent = TvColors.Cyan,
                        modifier = Modifier.size(230.dp)
                    )
                    Text(
                        text = radio?.name ?: track?.title.orEmpty(),
                        color = TvColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = audioState.error ?: if (audioState.isBuffering) "Carregando transmissão..." else if (radio != null) "Transmissão online" else "${track?.artist.orEmpty()} • ${track?.album.orEmpty()}",
                        color = if (audioState.error != null) Color(0xFFFDA4AF) else TvColors.TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (radio == null) {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                progress = { progress },
                                color = TvColors.Cyan,
                                trackColor = TvColors.CardBorder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(formatTimeSeconds(audioState.positionSec), color = TvColors.TextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                Text(formatTimeSeconds(audioState.durationSec), color = TvColors.TextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (radio == null) {
                            TvActionButton(label = "-10s", icon = Icons.Default.FastRewind, compact = true, onClick = { viewModel.mediaManager.seekAudioBy(-10.0) })
                            TvActionButton(label = "", icon = Icons.Default.SkipPrevious, compact = true, onClick = { viewModel.mediaManager.previousTrack(uiState.user?.username.orEmpty()) })
                        }
                        TvActionButton(
                            label = if (audioState.isPlaying) "Pausar" else "Tocar",
                            icon = if (audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            accent = TvColors.Cyan,
                            onClick = { viewModel.mediaManager.toggleAudioPlayPause() }
                        )
                        if (radio == null) {
                            TvActionButton(label = "", icon = Icons.Default.SkipNext, compact = true, onClick = { viewModel.mediaManager.nextTrack(uiState.user?.username.orEmpty()) })
                            TvActionButton(label = "+10s", icon = Icons.Default.FastForward, compact = true, onClick = { viewModel.mediaManager.seekAudioBy(10.0) })
                        }
                    }

                    if (radio == null && track != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvActionButton(
                                label = "Aleatório",
                                icon = Icons.Default.Shuffle,
                                accent = TvColors.Cyan,
                                active = audioState.shuffle,
                                compact = true,
                                onClick = { viewModel.mediaManager.toggleShuffle() }
                            )
                            TvActionButton(
                                label = when (audioState.repeatMode) {
                                    RepeatModeTv.OFF -> "Repetir: OFF"
                                    RepeatModeTv.ALL -> "Repetir: Tudo"
                                    RepeatModeTv.ONE -> "Repetir: 1"
                                },
                                icon = if (audioState.repeatMode == RepeatModeTv.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                accent = TvColors.Emerald,
                                active = audioState.repeatMode != RepeatModeTv.OFF,
                                compact = true,
                                onClick = { viewModel.mediaManager.cycleRepeatMode() }
                            )
                            TvActionButton(
                                label = if (isFav) "Favoritada" else "Favoritar",
                                icon = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                accent = TvColors.Rose,
                                active = isFav,
                                compact = true,
                                onClick = { viewModel.toggleFavorite(track.id) }
                            )
                            TvActionButton(
                                label = "Letra",
                                icon = Icons.Default.Lyrics,
                                accent = TvColors.Violet,
                                active = uiState.showLyricsPanel,
                                compact = true,
                                onClick = { viewModel.toggleLyricsForCurrentTrack() }
                            )
                        }
                    }
                }

                // Direita: Letra ou Fila de Reprodução
                Surface(
                    color = TvColors.Surface,
                    border = BorderStroke(1.dp, TvColors.CardBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (uiState.showLyricsPanel) "LETRA DA MÚSICA" else "FILA DE REPRODUÇÃO (${audioState.queue.size})",
                            color = if (uiState.showLyricsPanel) TvColors.Violet else TvColors.Cyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black
                        )
                        HorizontalDivider(color = TvColors.CardBorder)

                        if (uiState.showLyricsPanel) {
                            if (uiState.lyricsLoading) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = TvColors.Violet)
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(
                                        text = uiState.currentLyrics.ifBlank { "Letra não disponível." },
                                        color = TvColors.TextPrimary,
                                        fontSize = 15.sp,
                                        lineHeight = 24.sp
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsIndexed(audioState.queue) { idx, qTrack ->
                                    val isCurrent = idx == audioState.currentIndex
                                    TvFocusableCard(
                                        onClick = { viewModel.playTracks(audioState.queue, idx) },
                                        focusColor = TvColors.Cyan,
                                        containerColor = if (isCurrent) TvColors.Cyan.copy(alpha = 0.16f) else TvColors.SurfaceElevated,
                                        cornerRadius = 10.dp,
                                        scaleOnFocus = 1.02f,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = (idx + 1).toString().padStart(2, '0'),
                                                color = if (isCurrent) TvColors.Cyan else TvColors.TextMuted,
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = qTrack.title,
                                                    color = if (isCurrent) TvColors.Cyan else TvColors.TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = qTrack.artist,
                                                    color = TvColors.TextSecondary,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = formatTimeSeconds(qTrack.duration),
                                                color = TvColors.TextMuted,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== COMPONENTES REUTILIZÁVEIS DE CARDS & LISTAS ====================

@Composable
private fun VideoPosterCard(
    video: VideoItem,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TvFocusableCard(
        onClick = onClick,
        focusColor = accent,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                TvCoverImage(
                    url = video.bestPoster,
                    contentDescription = video.title,
                    fallbackIcon = if (video.type == "shows") Icons.Default.Movie else Icons.Default.MusicVideo,
                    accent = accent,
                    modifier = Modifier.fillMaxSize()
                )
                // Badges no canto superior direito
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (video.subtitle.isNotBlank()) {
                        Surface(
                            color = Color(0xCC060A13),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, TvColors.Emerald.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Default.ClosedCaption, contentDescription = null, tint = TvColors.Emerald, modifier = Modifier.size(12.dp))
                                Text("CC", color = TvColors.Emerald, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                    if (video.chaptersCount > 0) {
                        Surface(
                            color = Color(0xDD060A13),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.8f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Default.Bookmark, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                                Text("${video.chaptersCount} cap.", color = TvColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                // Formato + tamanho no canto inferior esquerdo
                Surface(
                    color = Color(0xCC060A13),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    val info = buildString {
                        append(video.ext.uppercase().ifBlank { "VIDEO" })
                        val sz = formatFileSizeBytes(video.size)
                        if (sz.isNotBlank()) append(" • $sz")
                    }
                    Text(
                        text = info,
                        color = TvColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = video.title,
                    color = TvColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = video.artist.ifBlank { if (video.type == "shows") "Show" else "Clipe" },
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ArtistSquareCard(
    artist: ArtistGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TvFocusableCard(onClick = onClick, focusColor = TvColors.Cyan, modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TvCoverImage(
                url = artist.photoUrl,
                contentDescription = artist.name,
                fallbackIcon = Icons.Default.Person,
                accent = TvColors.Cyan,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )
            Text(
                text = artist.name,
                color = TvColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${artist.albums.size} álbuns • ${artist.tracks.size} músicas",
                color = TvColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AlbumSquareCard(
    album: AlbumGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TvFocusableCard(onClick = onClick, focusColor = TvColors.Emerald, modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TvCoverImage(
                url = album.coverUrl,
                contentDescription = album.name,
                fallbackIcon = Icons.Default.Album,
                accent = TvColors.Emerald,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )
            Text(
                text = album.name,
                color = TvColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = album.artist,
                color = TvColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TrackListRow(
    index: Int,
    track: Track,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TvFocusableCard(
            onClick = onClick,
            focusColor = TvColors.Cyan,
            containerColor = if (isPlaying) TvColors.Cyan.copy(alpha = 0.14f) else TvColors.Surface,
            cornerRadius = 12.dp,
            scaleOnFocus = 1.015f,
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = (index + 1).toString().padStart(2, '0'),
                    color = if (isPlaying) TvColors.Cyan else TvColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.width(26.dp)
                )
                TvCoverImage(
                    url = track.coverUrl,
                    contentDescription = track.title,
                    fallbackIcon = Icons.Default.MusicNote,
                    accent = TvColors.Cyan,
                    modifier = Modifier.size(42.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = if (isPlaying) TvColors.Cyan else TvColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artist} • ${track.album}",
                        color = TvColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (track.playCount > 0) {
                    Text(
                        text = "${track.playCount}x",
                        color = TvColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
                Text(
                    text = formatTimeSeconds(track.duration),
                    color = TvColors.TextSecondary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        TvActionButton(
            label = "",
            icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            accent = TvColors.Rose,
            active = isFavorite,
            compact = true,
            onClick = onToggleFavorite
        )
    }
}

@Composable
private fun PageHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title,
            color = TvColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Black
        )
        Text(
            text = subtitle,
            color = TvColors.TextSecondary,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun SectionHeader(title: String, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(accent)
        )
        Text(
            text = title,
            color = TvColors.TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
private fun EmptyStateBox(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            color = TvColors.TextSecondary,
            fontSize = 15.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun tvTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = TvColors.Cyan,
    unfocusedBorderColor = TvColors.CardBorder,
    focusedLabelColor = TvColors.Cyan,
    unfocusedLabelColor = TvColors.TextSecondary,
    focusedTextColor = TvColors.TextPrimary,
    unfocusedTextColor = TvColors.TextPrimary,
    cursorColor = TvColors.Cyan
)

private fun normalizedFirstChar(name: String): Char {
    val clean = Normalizer.normalize(name.trim(), Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    return clean.firstOrNull() ?: '#'
}
