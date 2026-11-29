package com.musicplayer.phptv.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musicplayer.phptv.data.AlbumGroup
import com.musicplayer.phptv.data.ArtistGroup
import com.musicplayer.phptv.data.PhPlayerApi
import com.musicplayer.phptv.data.PingResult
import com.musicplayer.phptv.data.Playlist
import com.musicplayer.phptv.data.PodcastShow
import com.musicplayer.phptv.data.RadioStation
import com.musicplayer.phptv.data.Track
import com.musicplayer.phptv.data.UserSession
import com.musicplayer.phptv.data.VideoItem
import com.musicplayer.phptv.player.TvMediaManager
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TvNavTab(val title: String) {
    HOME("Início"),
    ARTISTS("Artistas"),
    ALBUMS("Álbuns"),
    FAVORITES("Favoritas"),
    PLAYLISTS("Playlists"),
    SHOWS("Shows"),
    CLIPS("Clipes"),
    RADIOS("Rádios"),
    PODCASTS("Podcasts"),
    SEARCH("Buscar"),
    SETTINGS("Config.")
}

data class TvAppUiState(
    val serverUrl: String = PhPlayerApi.DEFAULT_SERVER_URL,
    val user: UserSession? = null,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val isLoadingLibrary: Boolean = false,
    val pingResult: PingResult? = null,
    val authError: String? = null,
    val statusBanner: String? = null,

    val activeTab: TvNavTab = TvNavTab.HOME,
    val selectedArtistName: String? = null,
    val selectedAlbumKey: Pair<String, String>? = null, // artist to album
    val selectedPlaylistId: String? = null,
    val selectedPodcastName: String? = null,
    val artistLetterFilter: String? = null,
    val videoArtistFilter: String? = null,
    val searchQuery: String = "",

    val showNowPlayingOverlay: Boolean = false,
    val showLyricsPanel: Boolean = false,
    val currentLyrics: String = "",
    val lyricsLoading: Boolean = false,

    val tracks: List<Track> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val playlists: List<Playlist> = emptyList(),
    val radios: List<RadioStation> = emptyList(),
    val podcasts: List<PodcastShow> = emptyList(),
    val shows: List<VideoItem> = emptyList(),
    val clips: List<VideoItem> = emptyList()
) {
    val favoriteTracks: List<Track>
        get() = tracks.filter { favoriteIds.contains(it.id) }
}

class MainViewModel(
    context: Context,
    val api: PhPlayerApi,
    val mediaManager: TvMediaManager
) : ViewModel() {

    private val prefs = context.applicationContext.getSharedPreferences("phplayer_tv_prefs", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        TvAppUiState(
            serverUrl = prefs.getString("server_url", PhPlayerApi.DEFAULT_SERVER_URL) ?: PhPlayerApi.DEFAULT_SERVER_URL
        )
    )
    val uiState: StateFlow<TvAppUiState> = _uiState.asStateFlow()

    init {
        val savedUrl = prefs.getString("server_url", PhPlayerApi.DEFAULT_SERVER_URL) ?: PhPlayerApi.DEFAULT_SERVER_URL
        val savedUser = prefs.getString("username", "") ?: ""
        val savedRole = prefs.getString("role", "ouvinte") ?: "ouvinte"
        api.updateServerUrl(savedUrl)
        if (savedUser.isNotBlank()) {
            api.currentUsername = savedUser
            _uiState.update {
                it.copy(
                    serverUrl = api.serverUrl,
                    user = UserSession(savedUser, savedRole),
                    isConnected = true
                )
            }
            refreshAllData()
        } else {
            testServerConnection(savedUrl)
        }
    }

    fun testServerConnection(rawUrl: String) {
        api.updateServerUrl(rawUrl)
        val norm = api.serverUrl
        prefs.edit().putString("server_url", norm).apply()
        _uiState.update { it.copy(serverUrl = norm, isConnecting = true, authError = null) }
        viewModelScope.launch {
            val res = api.ping()
            val canonicalUrl = api.serverUrl
            if (res.online && canonicalUrl.isNotBlank()) {
                prefs.edit().putString("server_url", canonicalUrl).apply()
            }
            _uiState.update {
                it.copy(
                    serverUrl = if (res.online) canonicalUrl else norm,
                    isConnecting = false,
                    pingResult = res,
                    authError = if (res.online) null else (res.error ?: "Servidor inacessível")
                )
            }
        }
    }

    fun login(rawUrl: String, username: String, password: String) {
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.trim().isEmpty()) {
            _uiState.update { it.copy(authError = "Preencha usuário e senha para entrar.") }
            return
        }
        api.updateServerUrl(rawUrl)
        val norm = api.serverUrl
        prefs.edit().putString("server_url", norm).apply()
        _uiState.update { it.copy(serverUrl = norm, isConnecting = true, authError = null) }
        viewModelScope.launch {
            val res = api.login(cleanUser, password)
            res.onSuccess { session ->
                val canonicalUrl = api.serverUrl
                prefs.edit()
                    .putString("server_url", canonicalUrl)
                    .putString("username", session.username)
                    .putString("role", session.role)
                    .apply()
                _uiState.update {
                    it.copy(
                        serverUrl = canonicalUrl,
                        isConnecting = false,
                        user = session,
                        isConnected = true,
                        authError = null
                    )
                }
                refreshAllData()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        serverUrl = api.serverUrl,
                        isConnecting = false,
                        authError = err.message ?: "Falha no login"
                    )
                }
            }
        }
    }

    fun enterAsGuest(rawUrl: String) {
        api.updateServerUrl(rawUrl)
        val norm = api.serverUrl
        api.currentUsername = ""
        prefs.edit()
            .putString("server_url", norm)
            .remove("username")
            .remove("role")
            .apply()
        _uiState.update {
            it.copy(
                serverUrl = norm,
                user = UserSession("visitante", "ouvinte"),
                isConnected = true,
                authError = null
            )
        }
        refreshAllData()
    }

    fun logout() {
        mediaManager.closeVideoPlayer()
        if (mediaManager.audioPlayer.isPlaying) mediaManager.audioPlayer.pause()
        api.currentUsername = ""
        prefs.edit().remove("username").remove("role").apply()
        _uiState.update {
            TvAppUiState(
                serverUrl = it.serverUrl,
                pingResult = it.pingResult
            )
        }
    }

    fun refreshAllData() {
        val uName = _uiState.value.user?.username.orEmpty()
        _uiState.update { it.copy(isLoadingLibrary = true, statusBanner = null) }
        viewModelScope.launch {
            try {
                coroutineScope {
                    val tracksDef = async { runCatching { api.getTracks() }.getOrDefault(emptyList()) }
                    val photosDef = async { api.getArtistPhotos() }
                    val favDef = async { api.getFavorites(uName) }
                    val playlistsDef = async { api.getPlaylists(uName) }
                    val radiosDef = async { api.getRadios() }
                    val podcastsDef = async { api.getPodcasts() }
                    val showsDef = async { api.getVideosList("shows") }
                    val clipsDef = async { api.getVideosList("clips") }
                    val pingDef = async { api.ping() }

                    val allTracks = tracksDef.await()
                    val musicTracks = allTracks.filter { !it.isPodcast }
                    val photosMap = photosDef.await()
                    val grouped = groupMusicLibrary(musicTracks, photosMap)

                    _uiState.update { st ->
                        st.copy(
                            isLoadingLibrary = false,
                            pingResult = pingDef.await(),
                            tracks = musicTracks,
                            artists = grouped.first,
                            albums = grouped.second,
                            favoriteIds = favDef.await(),
                            playlists = playlistsDef.await(),
                            radios = radiosDef.await(),
                            podcasts = podcastsDef.await(),
                            shows = showsDef.await(),
                            clips = clipsDef.await(),
                            statusBanner = null
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingLibrary = false,
                        statusBanner = "Erro ao sincronizar biblioteca: ${e.message ?: "Verifique a conexão"}"
                    )
                }
            }
        }
    }

    private fun groupMusicLibrary(
        tracks: List<Track>,
        photosMap: Map<String, String>
    ): Pair<List<ArtistGroup>, List<AlbumGroup>> {
        val byArtist = tracks.groupBy { it.artist.trim().ifBlank { "Artista Desconhecido" } }
        val allAlbums = mutableListOf<AlbumGroup>()
        val artists = byArtist.entries
            .sortedBy { it.key.lowercase() }
            .map { (artistName, artistTracks) ->
                val artistAlbums = artistTracks
                    .groupBy { it.album.trim().ifBlank { "Single" } }
                    .entries
                    .sortedBy { it.key.lowercase() }
                    .map { (albumName, albumTracks) ->
                        val sortedTracks = albumTracks.sortedWith(
                            compareBy<Track> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                                .thenBy { it.title.lowercase() }
                        )
                        val cover = sortedTracks.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
                        val year = sortedTracks.firstOrNull { it.albumYear.isNotBlank() }?.albumYear.orEmpty()
                        AlbumGroup(
                            name = albumName,
                            artist = artistName,
                            year = year,
                            coverUrl = cover,
                            tracks = sortedTracks
                        )
                    }
                allAlbums.addAll(artistAlbums)
                val photo = photosMap[artistName.lowercase()]
                    ?: artistAlbums.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl
                    ?: ""
                ArtistGroup(
                    name = artistName,
                    photoUrl = photo,
                    albums = artistAlbums,
                    tracks = artistTracks
                )
            }
        return artists to allAlbums.sortedBy { it.name.lowercase() }
    }

    fun selectTab(tab: TvNavTab) {
        _uiState.update {
            it.copy(
                activeTab = tab,
                selectedArtistName = null,
                selectedAlbumKey = null,
                selectedPlaylistId = null,
                selectedPodcastName = null,
                videoArtistFilter = null
            )
        }
    }

    fun openArtist(artistName: String) {
        _uiState.update { it.copy(activeTab = TvNavTab.ARTISTS, selectedArtistName = artistName, selectedAlbumKey = null) }
    }

    fun openAlbum(artist: String, album: String) {
        _uiState.update { it.copy(selectedAlbumKey = artist to album) }
    }

    fun closeDetailView() {
        _uiState.update { st ->
            when {
                st.selectedAlbumKey != null -> st.copy(selectedAlbumKey = null)
                st.selectedArtistName != null -> st.copy(selectedArtistName = null)
                st.selectedPlaylistId != null -> st.copy(selectedPlaylistId = null)
                st.selectedPodcastName != null -> st.copy(selectedPodcastName = null)
                else -> st
            }
        }
    }

    fun selectPlaylist(playlistId: String?) {
        _uiState.update { it.copy(selectedPlaylistId = playlistId) }
    }

    fun selectPodcast(podcastName: String?) {
        _uiState.update { it.copy(selectedPodcastName = podcastName) }
    }

    fun setArtistLetterFilter(letter: String?) {
        _uiState.update { it.copy(artistLetterFilter = letter) }
    }

    fun setVideoArtistFilter(artist: String?) {
        _uiState.update { it.copy(videoArtistFilter = artist) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        val uName = _uiState.value.user?.username.orEmpty()
        mediaManager.playTrackQueue(tracks, startIndex, uName)
    }

    fun playRadio(station: RadioStation) {
        mediaManager.playRadio(station)
    }

    fun openVideo(playlist: List<VideoItem>, index: Int) {
        _uiState.update { it.copy(showNowPlayingOverlay = false) }
        mediaManager.openVideoPlaylist(playlist, index)
    }

    fun toggleFavorite(trackId: String) {
        val uName = _uiState.value.user?.username.orEmpty()
        if (uName.isBlank() || uName == "visitante") return
        viewModelScope.launch {
            runCatching { api.toggleFavorite(uName, trackId) }
                .onSuccess { updated ->
                    _uiState.update { it.copy(favoriteIds = updated) }
                }
        }
    }

    fun setNowPlayingOverlay(open: Boolean) {
        _uiState.update { it.copy(showNowPlayingOverlay = open, showLyricsPanel = if (!open) false else it.showLyricsPanel) }
    }

    fun toggleLyricsForCurrentTrack() {
        val track = mediaManager.audioState.value.currentTrack ?: return
        val willOpen = !_uiState.value.showLyricsPanel
        _uiState.update { it.copy(showLyricsPanel = willOpen) }
        if (willOpen) {
            _uiState.update { it.copy(lyricsLoading = true, currentLyrics = "Carregando letra...") }
            viewModelScope.launch {
                val lyrics = api.getLyrics(track.artist, track.title)
                _uiState.update { it.copy(lyricsLoading = false, currentLyrics = lyrics) }
            }
        }
    }

    class Factory(
        private val context: Context,
        private val api: PhPlayerApi,
        private val mediaManager: TvMediaManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(context, api, mediaManager) as T
        }
    }
}
