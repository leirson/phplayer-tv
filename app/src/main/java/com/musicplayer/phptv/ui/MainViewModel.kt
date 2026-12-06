package com.musicplayer.phptv.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musicplayer.phptv.data.AlbumGroup
import com.musicplayer.phptv.data.AppUpdateInfo
import com.musicplayer.phptv.data.ArtistGroup
import com.musicplayer.phptv.data.PhPlayerApi
import com.musicplayer.phptv.data.PingResult
import com.musicplayer.phptv.data.Playlist
import com.musicplayer.phptv.data.PodcastShow
import com.musicplayer.phptv.data.RadioStation
import com.musicplayer.phptv.data.SavedProfile
import com.musicplayer.phptv.data.Track
import com.musicplayer.phptv.data.TvAppUpdater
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
import org.json.JSONArray
import org.json.JSONObject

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

enum class TvScreensaverStyle(
    val id: String,
    val label: String,
    val description: String
) {
    SPECTRUM("spectrum", "Espectro Neon", "Barras de áudio ao vivo + capa + artista e música"),
    CLOCK_AMBIENT("clock_ambient", "Relógio & Capa OLED", "Relógio digital + capa flutuante + artista e música"),
    VINYL_DISC("vinyl_disc", "Disco de Vinil", "Vinil girando + capa central + artista e música"),
    MINIMAL_DRIFT("minimal_drift", "OLED Minimalista", "Preto puro com artista, música e relógio flutuando");

    companion object {
        fun fromId(id: String?): TvScreensaverStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SPECTRUM
    }
}

data class TvAppUiState(
    val serverUrl: String = PhPlayerApi.DEFAULT_SERVER_URL,
    val user: UserSession? = null,
    val savedProfiles: List<SavedProfile> = emptyList(),
    val showProfilePicker: Boolean = false,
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

    val appTheme: TvAppTheme = TvAppTheme.OCEAN_CYAN,
    val sidebarAlwaysCollapsed: Boolean = false,
    val screensaverTimeoutMinutes: Int = 5, // 0 = desativada
    val screensaverStyle: TvScreensaverStyle = TvScreensaverStyle.SPECTRUM,
    val screensaverActive: Boolean = false,
    val lastUserInteractionMs: Long = System.currentTimeMillis(),

    val tracks: List<Track> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val playlists: List<Playlist> = emptyList(),
    val radios: List<RadioStation> = emptyList(),
    val podcasts: List<PodcastShow> = emptyList(),
    val shows: List<VideoItem> = emptyList(),
    val clips: List<VideoItem> = emptyList(),
    val watchedVideoKeys: Set<String> = emptySet(),

    val appVersion: String = "2.0.3",
    val updateInfo: AppUpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val updateProgress: Int = 0,
    val updateStatusMsg: String? = null,
    val updateBannerDismissed: Boolean = false
) {
    val favoriteTracks: List<Track>
        get() = tracks.filter { favoriteIds.contains(it.id) }
}

class MainViewModel(
    context: Context,
    val api: PhPlayerApi,
    val mediaManager: TvMediaManager
) : ViewModel() {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("phplayer_tv_prefs", Context.MODE_PRIVATE)

    private val initialTheme = TvAppTheme.fromId(prefs.getString("tv_app_theme", TvAppTheme.OCEAN_CYAN.id))
    private val initialSidebarAlwaysCollapsed = prefs.getBoolean("tv_sidebar_always_collapsed", false)
    private val initialScreensaverMinutes = prefs.getInt("tv_screensaver_minutes", 5)
    private val initialScreensaverStyle = TvScreensaverStyle.fromId(
        prefs.getString("tv_screensaver_style", TvScreensaverStyle.SPECTRUM.id)
    )

    private val _uiState = MutableStateFlow(
        TvAppUiState(
            serverUrl = prefs.getString("server_url", PhPlayerApi.DEFAULT_SERVER_URL) ?: PhPlayerApi.DEFAULT_SERVER_URL,
            appVersion = TvAppUpdater.getCurrentVersion(appContext),
            appTheme = initialTheme,
            sidebarAlwaysCollapsed = initialSidebarAlwaysCollapsed,
            screensaverTimeoutMinutes = initialScreensaverMinutes,
            screensaverStyle = initialScreensaverStyle,
            lastUserInteractionMs = System.currentTimeMillis()
        )
    )
    val uiState: StateFlow<TvAppUiState> = _uiState.asStateFlow()

    init {
        TvColors.applyTheme(initialTheme)
        val savedUrl = prefs.getString("server_url", PhPlayerApi.DEFAULT_SERVER_URL) ?: PhPlayerApi.DEFAULT_SERVER_URL
        api.updateServerUrl(savedUrl)
        val profiles = loadSavedProfiles(savedUrl)
        if (profiles.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    serverUrl = profiles.first().serverUrl.ifBlank { api.serverUrl },
                    savedProfiles = profiles,
                    showProfilePicker = true,
                    isConnected = false
                )
            }
        } else {
            testServerConnection(savedUrl)
        }
        mediaManager.onVideoWatched = { video ->
            markVideoWatched(video)
        }
        checkForAppUpdate(manual = false)
    }

    fun setAppTheme(theme: TvAppTheme) {
        TvColors.applyTheme(theme)
        prefs.edit().putString("tv_app_theme", theme.id).apply()
        _uiState.update { it.copy(appTheme = theme) }
    }

    fun setSidebarAlwaysCollapsed(alwaysCollapsed: Boolean) {
        prefs.edit().putBoolean("tv_sidebar_always_collapsed", alwaysCollapsed).apply()
        _uiState.update { it.copy(sidebarAlwaysCollapsed = alwaysCollapsed) }
    }

    fun setScreensaverTimeout(minutes: Int) {
        val safe = minutes.coerceIn(0, 60)
        prefs.edit().putInt("tv_screensaver_minutes", safe).apply()
        _uiState.update {
            it.copy(
                screensaverTimeoutMinutes = safe,
                screensaverActive = if (safe <= 0) false else it.screensaverActive,
                lastUserInteractionMs = System.currentTimeMillis()
            )
        }
    }

    fun setScreensaverStyle(style: TvScreensaverStyle) {
        prefs.edit().putString("tv_screensaver_style", style.id).apply()
        _uiState.update { it.copy(screensaverStyle = style) }
    }

    fun notifyUserInteraction() {
        _uiState.update {
            if (it.screensaverActive) {
                it.copy(screensaverActive = false, lastUserInteractionMs = System.currentTimeMillis())
            } else {
                it.copy(lastUserInteractionMs = System.currentTimeMillis())
            }
        }
    }

    fun activateScreensaver(force: Boolean = false) {
        if (!force && mediaManager.videoState.value.isOpen) return
        _uiState.update { it.copy(screensaverActive = true) }
    }

    fun dismissScreensaver() {
        _uiState.update {
            it.copy(
                screensaverActive = false,
                lastUserInteractionMs = System.currentTimeMillis()
            )
        }
    }

    private fun watchedPrefsKey(serverUrl: String, username: String): String {
        val cleanUrl = serverUrl.trim().trimEnd('/').lowercase()
        val cleanUser = username.trim().lowercase().ifBlank { "visitante" }
        return "watched_videos_${cleanUrl}_$cleanUser"
    }

    private fun loadWatchedVideoKeys(serverUrl: String, username: String): Set<String> {
        val key = watchedPrefsKey(serverUrl, username)
        return prefs.getStringSet(key, emptySet())?.toSet() ?: emptySet()
    }

    private fun persistWatchedVideoKeys(serverUrl: String, username: String, keys: Set<String>) {
        val key = watchedPrefsKey(serverUrl, username)
        prefs.edit().putStringSet(key, HashSet(keys)).apply()
    }

    fun markVideoWatched(video: VideoItem) {
        val vKey = video.watchedKey
        if (vKey.isBlank()) return
        val st = _uiState.value
        if (st.watchedVideoKeys.contains(vKey)) return
        val updated = st.watchedVideoKeys + vKey
        val uName = st.user?.username.orEmpty().ifBlank { "visitante" }
        persistWatchedVideoKeys(st.serverUrl, uName, updated)
        _uiState.update { it.copy(watchedVideoKeys = updated) }
    }

    fun toggleVideoWatched(video: VideoItem): Boolean {
        val vKey = video.watchedKey
        if (vKey.isBlank()) return false
        val st = _uiState.value
        val nowWatched = !st.watchedVideoKeys.contains(vKey)
        val updated = if (nowWatched) st.watchedVideoKeys + vKey else st.watchedVideoKeys - vKey
        val uName = st.user?.username.orEmpty().ifBlank { "visitante" }
        persistWatchedVideoKeys(st.serverUrl, uName, updated)
        _uiState.update { it.copy(watchedVideoKeys = updated) }
        return nowWatched
    }

    private fun loadSavedProfiles(fallbackServer: String): List<SavedProfile> {
        val result = mutableListOf<SavedProfile>()
        val rawJson = prefs.getString("saved_profiles_json", "").orEmpty()
        if (rawJson.isNotBlank()) {
            runCatching {
                val arr = JSONArray(rawJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uName = obj.optString("username", "").trim()
                    if (uName.isBlank()) continue
                    result.add(
                        SavedProfile(
                            username = uName,
                            role = obj.optString("role", "ouvinte").ifBlank { "ouvinte" },
                            serverUrl = obj.optString("serverUrl", fallbackServer).ifBlank { fallbackServer },
                            colorIndex = obj.optInt("colorIndex", i % 6).coerceIn(0, 5),
                            lastUsedAt = obj.optLong("lastUsedAt", 0L)
                        )
                    )
                }
            }
        }
        // Migração automática de sessão anterior salva em SharedPreferences
        if (result.isEmpty()) {
            val legacyUser = prefs.getString("username", "").orEmpty().trim()
            val legacyRole = prefs.getString("role", "ouvinte").orEmpty().ifBlank { "ouvinte" }
            if (legacyUser.isNotBlank() && !legacyUser.equals("visitante", ignoreCase = true)) {
                val migrated = SavedProfile(
                    username = legacyUser,
                    role = legacyRole,
                    serverUrl = fallbackServer,
                    colorIndex = 0,
                    lastUsedAt = System.currentTimeMillis()
                )
                result.add(migrated)
                persistSavedProfiles(result)
            }
        }
        return result.sortedByDescending { it.lastUsedAt }
    }

    private fun persistSavedProfiles(list: List<SavedProfile>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("username", p.username)
                    .put("role", p.role)
                    .put("serverUrl", p.serverUrl)
                    .put("colorIndex", p.colorIndex)
                    .put("lastUsedAt", p.lastUsedAt)
            )
        }
        prefs.edit().putString("saved_profiles_json", arr.toString()).apply()
    }

    private fun upsertSavedProfile(session: UserSession, serverUrl: String): List<SavedProfile> {
        val cleanUrl = serverUrl.trim().trimEnd('/')
        val current = _uiState.value.savedProfiles.toMutableList()
        val existingIdx = current.indexOfFirst {
            it.username.equals(session.username, ignoreCase = true) &&
                it.serverUrl.equals(cleanUrl, ignoreCase = true)
        }
        val now = System.currentTimeMillis()
        if (existingIdx >= 0) {
            val prev = current[existingIdx]
            current[existingIdx] = prev.copy(
                username = session.username,
                role = session.role,
                serverUrl = cleanUrl,
                lastUsedAt = now
            )
        } else {
            current.add(
                SavedProfile(
                    username = session.username,
                    role = session.role,
                    serverUrl = cleanUrl,
                    colorIndex = current.size % 6,
                    lastUsedAt = now
                )
            )
        }
        val sorted = current.sortedByDescending { it.lastUsedAt }
        persistSavedProfiles(sorted)
        return sorted
    }

    fun selectSavedProfile(profile: SavedProfile) {
        val targetUrl = profile.serverUrl.ifBlank { _uiState.value.serverUrl }
        api.updateServerUrl(targetUrl)
        api.currentUsername = profile.username
        val session = UserSession(profile.username, profile.role)
        val updatedProfiles = upsertSavedProfile(session, api.serverUrl)
        prefs.edit()
            .putString("server_url", api.serverUrl)
            .putString("username", session.username)
            .putString("role", session.role)
            .apply()
        val watched = loadWatchedVideoKeys(api.serverUrl, session.username)
        _uiState.update {
            it.copy(
                serverUrl = api.serverUrl,
                user = session,
                savedProfiles = updatedProfiles,
                watchedVideoKeys = watched,
                showProfilePicker = false,
                isConnected = true,
                authError = null
            )
        }
        refreshAllData()
    }

    fun removeSavedProfile(profile: SavedProfile) {
        val updated = _uiState.value.savedProfiles.filterNot {
            it.username.equals(profile.username, ignoreCase = true) &&
                it.serverUrl.equals(profile.serverUrl, ignoreCase = true)
        }
        persistSavedProfiles(updated)
        _uiState.update {
            it.copy(
                savedProfiles = updated,
                showProfilePicker = updated.isNotEmpty()
            )
        }
        if (updated.isEmpty()) {
            testServerConnection(_uiState.value.serverUrl)
        }
    }

    fun openAddProfileLogin() {
        _uiState.update {
            it.copy(
                showProfilePicker = false,
                isConnected = false,
                authError = null
            )
        }
        testServerConnection(_uiState.value.serverUrl)
    }

    fun switchProfile() {
        mediaManager.closeVideoPlayer()
        if (mediaManager.audioPlayer.isPlaying) mediaManager.audioPlayer.pause()
        api.currentUsername = ""
        val profiles = _uiState.value.savedProfiles
        _uiState.update {
            TvAppUiState(
                serverUrl = it.serverUrl,
                savedProfiles = profiles,
                showProfilePicker = profiles.isNotEmpty(),
                pingResult = it.pingResult,
                appVersion = it.appVersion,
                updateInfo = it.updateInfo,
                updateBannerDismissed = it.updateBannerDismissed
            )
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
                val updatedProfiles = upsertSavedProfile(session, canonicalUrl)
                prefs.edit()
                    .putString("server_url", canonicalUrl)
                    .putString("username", session.username)
                    .putString("role", session.role)
                    .apply()
                val watched = loadWatchedVideoKeys(canonicalUrl, session.username)
                _uiState.update {
                    it.copy(
                        serverUrl = canonicalUrl,
                        isConnecting = false,
                        user = session,
                        savedProfiles = updatedProfiles,
                        watchedVideoKeys = watched,
                        showProfilePicker = false,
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
            .apply()
        val watched = loadWatchedVideoKeys(norm, "visitante")
        _uiState.update {
            it.copy(
                serverUrl = norm,
                user = UserSession("visitante", "ouvinte"),
                watchedVideoKeys = watched,
                showProfilePicker = false,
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
        val profiles = _uiState.value.savedProfiles
        _uiState.update {
            TvAppUiState(
                serverUrl = it.serverUrl,
                savedProfiles = profiles,
                showProfilePicker = false,
                pingResult = it.pingResult,
                appVersion = it.appVersion,
                updateInfo = it.updateInfo,
                updateBannerDismissed = it.updateBannerDismissed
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

    fun checkForAppUpdate(manual: Boolean = true) {
        if (_uiState.value.isCheckingUpdate || _uiState.value.isDownloadingUpdate) return
        _uiState.update {
            it.copy(
                isCheckingUpdate = true,
                updateStatusMsg = if (manual) "Verificando nova versão no GitHub..." else it.updateStatusMsg
            )
        }
        viewModelScope.launch {
            val res = TvAppUpdater.checkForUpdate(appContext, _uiState.value.serverUrl)
            res.onSuccess { info ->
                _uiState.update {
                    it.copy(
                        isCheckingUpdate = false,
                        appVersion = info.currentVersion,
                        updateInfo = info,
                        updateBannerDismissed = if (manual && info.hasUpdate) false else it.updateBannerDismissed,
                        updateStatusMsg = when {
                            info.hasUpdate -> "Nova versão v${info.latestVersion} disponível no GitHub!"
                            manual -> "Você já está na versão mais recente (v${info.currentVersion})."
                            else -> null
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCheckingUpdate = false,
                        updateStatusMsg = if (manual) (err.message ?: "Falha ao verificar atualização.") else null
                    )
                }
            }
        }
    }

    fun downloadAndInstallUpdate() {
        if (_uiState.value.isDownloadingUpdate) return
        val info = _uiState.value.updateInfo
        val urls = info?.fallbackUrls?.takeIf { it.isNotEmpty() } ?: listOf(
            "https://raw.githubusercontent.com/leirson/phplayer/main/phplayertv.apk",
            "https://github.com/leirson/phplayer/raw/main/phplayertv.apk",
            "https://github.com/leirson/phplayer/releases/latest/download/phplayertv.apk"
        )
        _uiState.update {
            it.copy(
                isDownloadingUpdate = true,
                updateProgress = 2,
                updateStatusMsg = "Preparando download de phplayertv.apk..."
            )
        }
        viewModelScope.launch {
            val downloadRes = TvAppUpdater.downloadApk(appContext, urls) { pct, status ->
                _uiState.update {
                    it.copy(
                        updateProgress = pct,
                        updateStatusMsg = status
                    )
                }
            }
            downloadRes.onSuccess { apkFile ->
                val installRes = TvAppUpdater.launchApkInstall(appContext, apkFile)
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateProgress = 100,
                        updateStatusMsg = installRes.getOrElse { e -> e.message ?: "Erro ao abrir instalador." }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateProgress = 0,
                        updateStatusMsg = err.message ?: "Falha ao baixar phplayertv.apk."
                    )
                }
            }
        }
    }

    fun dismissUpdateBanner() {
        _uiState.update { it.copy(updateBannerDismissed = true) }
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
