package com.example.domain.model

import android.net.Uri
import androidx.compose.ui.graphics.Color

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val folderPath: String,
    val folderName: String,
    val filePath: String,
    val contentUri: Uri,
    val albumArtUri: Uri,
    val mimeType: String = "audio/*",
    val trackNumber: Int = 0,
    val year: Int = 0,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedMs: Long = 0L
)

data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val songCount: Int,
    val albumArtUri: Uri,
    val year: Int = 0
)

data class Artist(
    val name: String,
    val albumCount: Int,
    val songCount: Int,
    val sampleArtUri: Uri?
)

data class FolderItem(
    val path: String,
    val name: String,
    val songCount: Int,
    val isBlacklisted: Boolean = false
)

data class Playlist(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val songIds: List<Long>,
    val artUris: List<Uri>
)

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

enum class SortOrder(val label: String) {
    TITLE_ASC("Title A–Z"),
    DATE_ADDED_DESC("Date Added"),
    DURATION_DESC("Duration"),
    SIZE_DESC("File Size"),
    ARTIST_ASC("Artist A–Z")
}

enum class RepeatModeState {
    OFF, ALL, ONE
}

enum class ThemeMode(val label: String) {
    AMOLED("AMOLED Dark"),
    DARK("Dark"),
    LIGHT("Light"),
    DYNAMIC("Dynamic Colors")
}

enum class ShakeSensitivity(val label: String, val thresholdG: Float) {
    LOW("Low", 2.9f),
    MEDIUM("Medium", 2.2f),
    HIGH("High", 1.7f)
}

enum class LibraryTab(val label: String) {
    SONGS("Songs"),
    PLAYLISTS("Playlists"),
    FOLDERS("Folders"),
    ALBUMS("Albums"),
    ARTISTS("Artists")
}

enum class EqPreset(val label: String, val bandLevelsMb: List<Int>) {
    NORMAL("Normal", listOf(300, 0, 0, 0, 300)),
    CLASSICAL("Classical", listOf(500, 300, -200, 400, 400)),
    DANCE("Dance", listOf(600, 0, 200, 400, 100)),
    FLAT("Flat", listOf(0, 0, 0, 0, 0)),
    FOLK("Folk", listOf(300, 0, 0, 200, -100)),
    HEAVY_METAL("Heavy Metal", listOf(400, 100, 900, 300, 0)),
    HIP_HOP("Hip Hop", listOf(500, 300, 0, 100, 300)),
    JAZZ("Jazz", listOf(400, 200, -200, 200, 500)),
    POP("Pop", listOf(-100, 200, 500, 100, -200)),
    ROCK("Rock", listOf(500, 300, -100, 300, 500)),
    CUSTOM("Custom", listOf(0, 0, 0, 0, 0))
}

data class EqState(
    val isEnabled: Boolean = false,
    val activePreset: String = EqPreset.NORMAL.label,
    val bandCount: Int = 5,
    val bandFrequenciesHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val bandLevelsMb: List<Int> = EqPreset.NORMAL.bandLevelsMb,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bassBoostStrength: Int = 0,     // 0..1000
    val virtualizerStrength: Int = 0,   // 0..1000
    val isHardwareSupported: Boolean = true
)

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val dynamicAlbumColors: Boolean = true,
    val minDurationSec: Int = 30,
    val crossfadeSec: Int = 0,
    val shakeToSkip: Boolean = false,
    val shakeSensitivity: ShakeSensitivity = ShakeSensitivity.MEDIUM,
    val sortOrder: SortOrder = SortOrder.TITLE_ASC,
    val eqEnabled: Boolean = false,
    val eqPreset: String = EqPreset.NORMAL.label,
    val eqBandLevelsMb: List<Int> = EqPreset.NORMAL.bandLevelsMb,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0
)

data class DynamicColors(
    val primary: Color? = null,
    val secondary: Color? = null,
    val backdropTop: Color = Color(0xFF1A1E30),
    val backdropBottom: Color = Color(0xFF0A0B10)
)

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long = 0L,
    val endOfTrack: Boolean = false
)

enum class CollectionType {
    FAVORITES,
    MOST_PLAYED,
    RECENTLY_PLAYED,
    RECENTLY_ADDED,
    ALBUM,
    ARTIST,
    PLAYLIST,
    FOLDER
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) "%.1f MB".format(mb) else "%.0f KB".format(kb)
}
