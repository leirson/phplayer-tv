package com.musicplayer.phptv.data

data class UserSession(
    val username: String,
    val role: String = "ouvinte"
) {
    val isAdmin: Boolean
        get() = role.equals("admin", ignoreCase = true)
}

data class SavedProfile(
    val username: String,
    val role: String = "ouvinte",
    val serverUrl: String = "",
    val colorIndex: Int = 0,
    val lastUsedAt: Long = 0L
) {
    val isAdmin: Boolean
        get() = role.equals("admin", ignoreCase = true)
}

data class PingResult(
    val online: Boolean,
    val version: String,
    val serverUrl: String,
    val tracksCount: Int,
    val artistsCount: Int,
    val albumsCount: Int,
    val error: String? = null
)

data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val hasUpdate: Boolean,
    val downloadUrl: String,
    val fallbackUrls: List<String> = emptyList(),
    val changelog: String = "",
    val repoUrl: String = ""
)

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val fileName: String,
    val duration: Double,
    val coverUrl: String,
    val playCount: Int,
    val albumYear: String,
    val trackNumber: Int,
    val createdAt: String,
    val remoteUrl: String = ""
) {
    val isPodcast: Boolean
        get() = genre.contains("podcast", ignoreCase = true) ||
            fileName.startsWith("podcast/", ignoreCase = true) ||
            fileName.contains("/podcast/", ignoreCase = true) ||
            artist.equals("podcast", ignoreCase = true) ||
            album.equals("podcast", ignoreCase = true)
}

data class AlbumGroup(
    val name: String,
    val artist: String,
    val year: String,
    val coverUrl: String,
    val tracks: List<Track>
)

data class ArtistGroup(
    val name: String,
    val photoUrl: String,
    val albums: List<AlbumGroup>,
    val tracks: List<Track>
) {
    val top10Tracks: List<Track>
        get() = tracks.sortedWith(
            compareByDescending<Track> { it.playCount }
                .thenBy { it.title.lowercase() }
        ).take(10)
}

data class Playlist(
    val id: String,
    val name: String,
    val username: String,
    val trackIds: List<String>
)

data class RadioStation(
    val id: String,
    val name: String,
    val url: String,
    val resolvedUrl: String
)

data class PodcastShow(
    val name: String,
    val artist: String,
    val coverUrl: String,
    val episodes: List<Track>
)

data class VideoItem(
    val type: String, // "shows" ou "clips"
    val artist: String,
    val title: String,
    val fileName: String,
    val file: String,
    val subfolder: String,
    val ext: String,
    val size: Long,
    val poster: String,
    val fallbackPoster: String,
    val chaptersCount: Int,
    val subtitle: String,
    val streamUrl: String
) {
    val bestPoster: String
        get() = poster.ifBlank { fallbackPoster }
    val watchedKey: String
        get() = "${type.lowercase()}|${file.ifBlank { fileName }}"
}

data class VideoChapter(
    val id: Int,
    val title: String,
    val timeSeconds: Double,
    val subtitle: String = ""
)

data class VideoChaptersResponse(
    val chapters: List<VideoChapter>,
    val hasShowSubtitle: Boolean,
    val showSubtitle: String,
    val showSubtitleFile: String,
    val source: String
)

data class VideoAudioTrack(
    val index: Int,
    val codec: String,
    val language: String,
    val title: String,
    val channels: Int,
    val isStrictAc3: Boolean
) {
    val displayLabel: String
        get() {
            val parts = mutableListOf<String>()
            parts.add("Faixa ${index + 1}")
            if (language.isNotBlank()) parts.add(language.uppercase())
            if (codec.isNotBlank()) parts.add(codec.uppercase())
            if (channels > 0) parts.add("${channels}ch")
            if (title.isNotBlank()) parts.add(title)
            return parts.joinToString(" • ")
        }
}

data class VideoInfo(
    val duration: Double,
    val defaultAudioIsAc3: Boolean,
    val hasAc3: Boolean,
    val ffmpegAvailable: Boolean,
    val needsVideoTranscode: Boolean,
    val audioTracks: List<VideoAudioTrack>
)

data class SubtitleCue(
    val startSec: Double,
    val endSec: Double,
    val text: String
)

enum class RepeatModeTv {
    OFF, ALL, ONE
}

enum class VideoAspectMode(val label: String) {
    ORIGINAL("Original"),
    STRETCH("Stretch"),
    ZOOM("Zoom")
}

fun formatTimeSeconds(seconds: Double): String {
    val total = seconds.toLong().coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format("%d:%02d:%02d", h, m, s)
    } else {
        String.format("%02d:%02d", m, s)
    }
}

fun formatFileSizeBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format("%.2f GB", gb)
        mb >= 1.0 -> String.format("%.1f MB", mb)
        else -> String.format("%.0f KB", kb)
    }
}
