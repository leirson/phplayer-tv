package com.musicplayer.phptv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class PhPlayerApi(
    initialServerUrl: String = DEFAULT_SERVER_URL
) {
    companion object {
        const val DEFAULT_SERVER_URL = "http://localhost"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    @Volatile
    var serverUrl: String = normalizeServerUrl(initialServerUrl)
        private set

    @Volatile
    var currentUsername: String = ""

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    // Cliente sem auto-redirect para POST: preserva método POST e corpo JSON em redirecionamentos 301/302 (ex: HTTP -> HTTPS)
    private val noRedirectClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    fun updateServerUrl(raw: String) {
        serverUrl = normalizeServerUrl(raw)
    }

    fun normalizeServerUrl(raw: String): String {
        var clean = raw.trim()
        if (clean.isEmpty()) return DEFAULT_SERVER_URL
        if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
            clean = "http://$clean"
        }
        clean = clean.replace(Regex("/(api|index|mobile)\\.php$", RegexOption.IGNORE_CASE), "")
        return clean.trimEnd('/')
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun extractJsonPayload(raw: String): String {
        val trimmed = raw.trim().removePrefix("\uFEFF")
        val firstBracket = trimmed.indexOf('[')
        val firstBrace = trimmed.indexOf('{')
        val start = when {
            firstBracket != -1 && (firstBrace == -1 || firstBracket < firstBrace) -> firstBracket
            firstBrace != -1 -> firstBrace
            else -> return trimmed
        }
        return trimmed.substring(start)
    }

    private fun adoptCanonicalServerUrl(finalRequestUrl: String) {
        val idx = finalRequestUrl.indexOf("/api.php", ignoreCase = true)
        if (idx > 0) {
            val base = normalizeServerUrl(finalRequestUrl.substring(0, idx))
            if (base.isNotBlank() && base != serverUrl) {
                serverUrl = base
            }
        }
    }

    private fun apiEndpoint(
        route: String,
        params: Map<String, String> = emptyMap(),
        includeAuthUser: Boolean = true
    ): String {
        val sb = StringBuilder("$serverUrl/api.php?route=${enc(route)}")
        for ((k, v) in params) {
            sb.append("&${enc(k)}=${enc(v)}")
        }
        if (includeAuthUser && currentUsername.isNotBlank() && !params.containsKey("admin_username")) {
            sb.append("&admin_username=${enc(currentUsername)}")
        }
        return sb.toString()
    }

    fun buildMediaUrl(relativeOrAbsolute: String): String {
        val clean = relativeOrAbsolute.trim()
        if (clean.isEmpty() || clean.equals("no_cover", ignoreCase = true) ||
            clean.equals("no_photo", ignoreCase = true) || clean.equals("null", ignoreCase = true)
        ) {
            return ""
        }
        if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
            return clean.replace(" ", "%20")
        }
        val normalizedPath = clean.trimStart('/')
        val qIdx = normalizedPath.indexOf('?')
        val pathPart = if (qIdx >= 0) normalizedPath.substring(0, qIdx) else normalizedPath
        val queryPart = if (qIdx >= 0) normalizedPath.substring(qIdx) else ""
        val encodedPath = pathPart.split('/').joinToString("/") { seg ->
            if (seg.contains('%')) seg.replace(" ", "%20")
            else URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
        }
        return "$serverUrl/$encodedPath$queryPart"
    }

    fun buildTrackStreamUrl(trackId: String): String =
        apiEndpoint("stream", mapOf("id" to trackId))

    fun buildProxyAudioUrl(targetUrl: String, name: String = ""): String =
        apiEndpoint("proxy_radio", mapOf("url" to targetUrl, "name" to name))

    fun buildRadioStreamUrl(station: RadioStation, useProxy: Boolean = false): String {
        val target = station.resolvedUrl.ifBlank { station.url }
        return if (useProxy) {
            apiEndpoint("proxy_radio", mapOf("url" to target))
        } else {
            target
        }
    }

    fun buildVideoStreamUrl(
        item: VideoItem,
        transcodeMode: String = "direct",
        audioTrack: Int = 0,
        seekSec: Double = 0.0
    ): String {
        val base = buildMediaUrl(item.streamUrl.ifBlank {
            "api.php?route=video_stream&type=${enc(item.type)}&file=${enc(item.file)}"
        })
        val sep = if (base.contains("?")) "&" else "?"
        val extra = mutableListOf<String>()
        if (currentUsername.isNotBlank()) {
            extra.add("admin_username=${enc(currentUsername)}")
        }
        if (transcodeMode == "audio" || transcodeMode == "full") {
            extra.add("transcode=${enc(transcodeMode)}")
            if (audioTrack > 0) extra.add("audio_track=$audioTrack")
            if (seekSec > 0.5) extra.add("t=${seekSec.toInt()}")
        }
        return if (extra.isEmpty()) base else "$base$sep${extra.joinToString("&")}"
    }

    private fun executeGet(url: String): String {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "PHPlayerAndroidTV/1.9.0")
            .get()
        if (currentUsername.isNotBlank()) {
            reqBuilder.header("X-Username", currentUsername)
        }
        client.newCall(reqBuilder.build()).execute().use { resp ->
            adoptCanonicalServerUrl(resp.request.url.toString())
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}: ${body.take(200)}")
            }
            return extractJsonPayload(body)
        }
    }

    private fun executePostJson(url: String, jsonBody: JSONObject, sendAuthHeader: Boolean = true): String {
        val jsonText = jsonBody.toString()
        var targetUrl = url
        var redirects = 0
        while (redirects <= 5) {
            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .header("Accept", "application/json")
                .header("User-Agent", "PHPlayerAndroidTV/1.9.0")
                .post(jsonText.toRequestBody(JSON_MEDIA_TYPE))
            if (sendAuthHeader && currentUsername.isNotBlank()) {
                reqBuilder.header("X-Username", currentUsername)
            }
            noRedirectClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code in listOf(301, 302, 303, 307, 308)) {
                    val loc = resp.header("Location")?.trim().orEmpty()
                    val resolved = if (loc.isNotEmpty()) resp.request.url.resolve(loc) else null
                    if (resolved != null && (resolved.scheme == "http" || resolved.scheme == "https")) {
                        targetUrl = resolved.toString()
                        adoptCanonicalServerUrl(targetUrl)
                        redirects++
                        return@use
                    }
                }
                adoptCanonicalServerUrl(resp.request.url.toString())
                val body = resp.body?.string().orEmpty()
                val cleanBody = extractJsonPayload(body)
                if (!resp.isSuccessful) {
                    val errMsg = runCatching { JSONObject(cleanBody).optString("error") }.getOrNull().orEmpty()
                    throw IllegalStateException(errMsg.ifBlank { "HTTP ${resp.code}" })
                }
                return cleanBody
            }
        }
        throw IllegalStateException("Redirecionamentos excessivos ao conectar na API")
    }

    suspend fun ping(): PingResult = withContext(Dispatchers.IO) {
        try {
            val raw = executeGet(apiEndpoint("android_ping", includeAuthUser = false))
            val obj = JSONObject(raw)
            val stats = obj.optJSONObject("stats")
            PingResult(
                online = obj.optBoolean("success", false) || obj.optString("status") == "online",
                version = obj.optString("version", ""),
                serverUrl = serverUrl,
                tracksCount = stats?.optInt("tracks", 0) ?: 0,
                artistsCount = stats?.optInt("artists", 0) ?: 0,
                albumsCount = stats?.optInt("albums", 0) ?: 0
            )
        } catch (e: Exception) {
            PingResult(
                online = false,
                version = "",
                serverUrl = serverUrl,
                tracksCount = 0,
                artistsCount = 0,
                albumsCount = 0,
                error = e.message ?: "Não foi possível conectar ao servidor"
            )
        }
    }

    suspend fun login(username: String, password: String): Result<UserSession> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUser = username.trim()
            val cleanPass = password
            if (cleanUser.isEmpty() || cleanPass.trim().isEmpty()) {
                throw IllegalStateException("Informe o usuário e a senha.")
            }
            val payload = JSONObject().apply {
                put("username", cleanUser)
                put("password", cleanPass)
            }
            val raw = executePostJson(
                url = apiEndpoint("login", includeAuthUser = false),
                jsonBody = payload,
                sendAuthHeader = false
            )
            val obj = runCatching { JSONObject(raw) }.getOrElse {
                throw IllegalStateException("Resposta inválida do servidor. Verifique o endereço da API.")
            }
            if (!obj.optBoolean("success", false)) {
                throw IllegalStateException(obj.optString("error", "Usuário ou senha incorretos"))
            }
            val user = UserSession(
                username = obj.optString("username", cleanUser),
                role = obj.optString("role", "ouvinte")
            )
            currentUsername = user.username
            user
        }
    }

    suspend fun getTracks(): List<Track> = withContext(Dispatchers.IO) {
        val raw = executeGet(apiEndpoint("tracks"))
        val arr = JSONArray(raw)
        val out = ArrayList<Track>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "").ifBlank { o.optInt("id", 0).toString() }
            if (id == "0" || id.isBlank()) continue
            out.add(
                Track(
                    id = id,
                    title = o.optString("title", "Sem Título").ifBlank { "Sem Título" },
                    artist = o.optString("artist", "Artista Desconhecido").ifBlank { "Artista Desconhecido" },
                    album = o.optString("album", "Single").ifBlank { "Single" },
                    genre = o.optString("genre", ""),
                    fileName = o.optString("file_name", "").ifBlank { o.optString("fileName", "") },
                    duration = o.optDouble("duration", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    coverUrl = buildMediaUrl(o.optString("cover_url", "").ifBlank { o.optString("coverUrl", "") }),
                    playCount = o.optInt("play_count", 0),
                    albumYear = o.optString("album_year", ""),
                    trackNumber = o.optInt("track_number", 0),
                    createdAt = o.optString("created_at", "").ifBlank { o.optString("createdAt", "") }
                )
            )
        }
        out
    }

    suspend fun getArtistPhotos(): Map<String, String> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = executeGet(apiEndpoint("artist_photos"))
            val obj = JSONObject(raw)
            val photosObj = obj.optJSONObject("photos") ?: return@runCatching emptyMap()
            val map = HashMap<String, String>()
            val keys = photosObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = photosObj.optString(key, "").trim()
                if (value.isNotEmpty() && value != "no_photo" && value != "no_cover") {
                    map[key.lowercase()] = buildMediaUrl(value)
                }
            }
            map
        }.getOrDefault(emptyMap())
    }

    suspend fun getFavorites(username: String): Set<String> = withContext(Dispatchers.IO) {
        if (username.isBlank()) return@withContext emptySet()
        runCatching {
            val raw = executeGet(apiEndpoint("favorites", mapOf("username" to username)))
            val arr = JSONArray(raw)
            val set = HashSet<String>(arr.length())
            for (i in 0 until arr.length()) {
                val id = arr.optString(i, "").trim()
                if (id.isNotEmpty()) set.add(id)
            }
            set
        }.getOrDefault(emptySet())
    }

    suspend fun toggleFavorite(username: String, trackId: String): Set<String> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("username", username)
            put("trackId", trackId.toIntOrNull() ?: 0)
        }
        val raw = executePostJson(apiEndpoint("favorites_toggle"), payload)
        val arr = JSONArray(raw)
        val set = HashSet<String>(arr.length())
        for (i in 0 until arr.length()) {
            val id = arr.optString(i, "").trim()
            if (id.isNotEmpty()) set.add(id)
        }
        set
    }

    suspend fun getPlaylists(username: String): List<Playlist> = withContext(Dispatchers.IO) {
        runCatching {
            val params = if (username.isNotBlank()) mapOf("username" to username) else emptyMap()
            val raw = executeGet(apiEndpoint("playlists", params))
            val arr = JSONArray(raw)
            val out = ArrayList<Playlist>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val idsArr = o.optJSONArray("trackIds") ?: JSONArray()
                val ids = ArrayList<String>(idsArr.length())
                for (j in 0 until idsArr.length()) {
                    val tid = idsArr.optString(j, "").trim()
                    if (tid.isNotEmpty()) ids.add(tid)
                }
                out.add(
                    Playlist(
                        id = o.optString("id", i.toString()),
                        name = o.optString("name", "Playlist"),
                        username = o.optString("username", ""),
                        trackIds = ids
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    suspend fun getRadios(): List<RadioStation> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = executeGet(apiEndpoint("radios"))
            val arr = JSONArray(raw)
            val out = ArrayList<RadioStation>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(
                    RadioStation(
                        id = o.optString("id", "radio-$i"),
                        name = o.optString("name", "Rádio"),
                        url = o.optString("url", ""),
                        resolvedUrl = o.optString("resolved_url", "")
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    suspend fun getPodcasts(): List<PodcastShow> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = executeGet(apiEndpoint("podcasts"))
            val arr = JSONArray(raw)
            val out = ArrayList<PodcastShow>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val podName = o.optString("name", "Podcast").ifBlank { "Podcast" }
                val podArtist = o.optString("artist", podName).ifBlank { podName }
                val rawShowCover = o.optString("coverUrl", "").ifBlank { o.optString("cover_url", "") }
                val showCover = buildMediaUrl(rawShowCover)

                val epsArr = o.optJSONArray("episodes") ?: JSONArray()
                val episodes = ArrayList<Track>(epsArr.length())
                for (j in 0 until epsArr.length()) {
                    val eo = epsArr.optJSONObject(j) ?: continue
                    val eid = eo.optString("id", "").ifBlank { eo.optInt("id", 0).toString() }
                    if (eid == "0" || eid.isBlank()) continue
                    val epFileName = eo.optString("fileName", "").ifBlank { eo.optString("file_name", "") }
                    val rawEpCover = eo.optString("coverUrl", "")
                        .ifBlank { eo.optString("cover_url", "") }
                        .ifBlank { rawShowCover }
                    val epRemoteUrl = eo.optString("remoteUrl", "")
                        .ifBlank { eo.optString("remote_url", "") }
                        .ifBlank {
                            if (epFileName.startsWith("http://", ignoreCase = true) ||
                                epFileName.startsWith("https://", ignoreCase = true)
                            ) epFileName else ""
                        }
                    episodes.add(
                        Track(
                            id = eid,
                            title = eo.optString("title", "Episódio ${j + 1}").ifBlank { "Episódio ${j + 1}" },
                            artist = eo.optString("artist", podArtist).ifBlank { podArtist },
                            album = eo.optString("album", podName).ifBlank { podName },
                            genre = "Podcast",
                            fileName = epFileName,
                            duration = eo.optDouble("duration", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                            coverUrl = buildMediaUrl(rawEpCover).ifBlank { showCover },
                            playCount = eo.optInt("play_count", 0),
                            albumYear = "",
                            trackNumber = j + 1,
                            createdAt = eo.optString("createdAt", "").ifBlank { eo.optString("created_at", "") },
                            remoteUrl = epRemoteUrl
                        )
                    )
                }
                val finalShowCover = showCover.ifBlank {
                    episodes.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
                }
                out.add(
                    PodcastShow(
                        name = podName,
                        artist = podArtist,
                        coverUrl = finalShowCover,
                        episodes = episodes
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    suspend fun getLyrics(artist: String, title: String): String = withContext(Dispatchers.IO) {
        runCatching {
            val raw = executeGet(apiEndpoint("lyrics", mapOf("artist" to artist, "title" to title)))
            val obj = JSONObject(raw)
            obj.optString("lyrics", "Letra não encontrada.")
        }.getOrElse { "Não foi possível carregar a letra no momento." }
    }

    suspend fun logPlay(username: String, songId: String) = withContext(Dispatchers.IO) {
        if (username.isBlank()) return@withContext
        val sid = songId.toIntOrNull() ?: return@withContext
        runCatching {
            val payload = JSONObject().apply {
                put("username", username)
                put("song_id", sid)
            }
            executePostJson(apiEndpoint("log_play"), payload)
        }
    }

    suspend fun getVideosList(type: String): List<VideoItem> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = executeGet(apiEndpoint("videos_list", mapOf("type" to type)))
            val obj = JSONObject(raw)
            if (!obj.optBoolean("success", false)) return@runCatching emptyList()
            val arr = obj.optJSONArray("videos") ?: return@runCatching emptyList()
            val out = ArrayList<VideoItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(
                    VideoItem(
                        type = type,
                        artist = o.optString("artist", "Diversos"),
                        title = o.optString("title", o.optString("file_name", "Vídeo")),
                        fileName = o.optString("file_name", ""),
                        file = o.optString("file", ""),
                        subfolder = o.optString("subfolder", ""),
                        ext = o.optString("ext", ""),
                        size = o.optLong("size", 0L),
                        poster = buildMediaUrl(o.optString("poster", "")),
                        fallbackPoster = buildMediaUrl(o.optString("fallback_poster", "")),
                        chaptersCount = o.optInt("chapters_count", 0),
                        subtitle = buildMediaUrl(o.optString("subtitle", "")),
                        streamUrl = o.optString("stream_url", "")
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    suspend fun getVideoInfo(type: String, relFile: String): VideoInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val raw = executeGet(apiEndpoint("video_info", mapOf("type" to type, "file" to relFile)))
            val obj = JSONObject(raw)
            if (!obj.optBoolean("success", false)) return@runCatching null
            val tracksArr = obj.optJSONArray("audio_tracks") ?: JSONArray()
            val audioTracks = ArrayList<VideoAudioTrack>(tracksArr.length())
            for (i in 0 until tracksArr.length()) {
                val t = tracksArr.optJSONObject(i) ?: continue
                audioTracks.add(
                    VideoAudioTrack(
                        index = t.optInt("index", i),
                        codec = t.optString("codec", ""),
                        language = t.optString("language", ""),
                        title = t.optString("title", ""),
                        channels = t.optInt("channels", 0),
                        isStrictAc3 = t.optBoolean("is_strict_ac3", false)
                    )
                )
            }
            VideoInfo(
                duration = obj.optDouble("duration", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                defaultAudioIsAc3 = obj.optBoolean("default_audio_is_ac3", false),
                hasAc3 = obj.optBoolean("has_ac3", false),
                ffmpegAvailable = obj.optBoolean("ffmpeg_available", false),
                needsVideoTranscode = obj.optBoolean("needs_video_transcode", false),
                audioTracks = audioTracks
            )
        }.getOrNull()
    }

    suspend fun getVideoChapters(relFile: String): VideoChaptersResponse = withContext(Dispatchers.IO) {
        runCatching {
            val raw = executeGet(apiEndpoint("video_chapters", mapOf("type" to "shows", "file" to relFile)))
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("chapters") ?: JSONArray()
            val chapters = ArrayList<VideoChapter>(arr.length())
            for (i in 0 until arr.length()) {
                val c = arr.optJSONObject(i) ?: continue
                chapters.add(
                    VideoChapter(
                        id = c.optInt("id", i + 1),
                        title = c.optString("title", "Capítulo ${i + 1}"),
                        timeSeconds = c.optDouble("time_seconds", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                        subtitle = c.optString("subtitle", "")
                    )
                )
            }
            VideoChaptersResponse(
                chapters = chapters,
                hasShowSubtitle = obj.optBoolean("has_show_subtitle", false),
                showSubtitle = obj.optString("show_subtitle", ""),
                showSubtitleFile = obj.optString("show_subtitle_file", ""),
                source = obj.optString("source", "db")
            )
        }.getOrElse {
            VideoChaptersResponse(emptyList(), false, "", "", "error")
        }
    }

    suspend fun saveVideoChapters(relFile: String, chapters: List<VideoChapter>): Result<List<VideoChapter>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val arr = JSONArray()
                chapters.sortedBy { it.timeSeconds }.forEach { ch ->
                    arr.put(JSONObject().apply {
                        put("title", ch.title)
                        put("time_seconds", ch.timeSeconds)
                        put("subtitle", ch.subtitle)
                    })
                }
                val payload = JSONObject().apply {
                    put("type", "shows")
                    put("file", relFile)
                    put("chapters", arr)
                }
                val raw = executePostJson(apiEndpoint("video_chapters_save"), payload)
                val obj = JSONObject(raw)
                if (!obj.optBoolean("success", false)) {
                    throw IllegalStateException(obj.optString("error", "Erro ao salvar capítulos"))
                }
                val savedArr = obj.optJSONArray("chapters") ?: JSONArray()
                val out = ArrayList<VideoChapter>(savedArr.length())
                for (i in 0 until savedArr.length()) {
                    val c = savedArr.optJSONObject(i) ?: continue
                    out.add(
                        VideoChapter(
                            id = c.optInt("id", i + 1),
                            title = c.optString("title", ""),
                            timeSeconds = c.optDouble("time_seconds", 0.0),
                            subtitle = c.optString("subtitle", "")
                        )
                    )
                }
                out
            }
        }
}
