package com.example.model

import android.net.Uri
import androidx.annotation.StringRes
import com.example.R

data class AudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val albumArtUri: Uri?,
    val folderName: String,
    val folderPath: String,
    val durationMs: Long,
    val contentUri: Uri,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val trackNumber: Int,
    val mimeType: String,
)

data class AlbumInfo(
    val id: Long,
    val name: String,
    val artist: String,
    val artUri: Uri?,
    val trackCount: Int,
    val tracks: List<AudioTrack>,
)

data class ArtistInfo(
    val name: String,
    val albumCount: Int,
    val trackCount: Int,
    val artUri: Uri?,
    val tracks: List<AudioTrack>,
)

data class FolderInfo(
    val name: String,
    val path: String,
    val trackCount: Int,
    val tracks: List<AudioTrack>,
)

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val trackIds: List<Long>,
    val coverUri: Uri?,
)

enum class LibraryTab(@param:StringRes val labelRes: Int) {
    FAVORITES(R.string.tab_favorites),
    PLAYLISTS(R.string.tab_playlists),
    TRACKS(R.string.tab_tracks),
    ALBUMS(R.string.tab_albums),
    ARTISTS(R.string.tab_artists),
    FOLDERS(R.string.tab_folders),
}

enum class SortOption(val labelAr: String) {
    TITLE("الاسم (أ-ي)"),
    ARTIST("الفنان"),
    DATE_ADDED("الأحدث إضافةً"),
    DURATION("المدة"),
}

enum class RepeatModeUi {
    OFF,
    ALL,
    ONE,
}

enum class EqPreset(
    val id: String,
    val labelAr: String,
    val bandLevelsNormalized: List<Float>, // 5 bands in [-1f..1f]
    val bassBoost: Float,
) {
    NORMAL("normal", "عادي", listOf(0f, 0f, 0f, 0f, 0f), 0f),
    BASS("bass", "باس عميق", listOf(0.75f, 0.45f, 0f, 0.1f, 0.15f), 0.7f),
    POP("pop", "بوب", listOf(-0.15f, 0.25f, 0.55f, 0.3f, -0.1f), 0.25f),
    ROCK("rock", "روك", listOf(0.55f, 0.2f, -0.2f, 0.35f, 0.6f), 0.4f),
    JAZZ("jazz", "جاز", listOf(0.35f, 0.2f, -0.15f, 0.25f, 0.4f), 0.2f),
    CLASSIC("classic", "كلاسيك", listOf(0.45f, 0.3f, -0.1f, 0.35f, 0.5f), 0.15f),
    VOCAL("vocal", "صوت واضح", listOf(-0.25f, -0.1f, 0.6f, 0.5f, 0.1f), 0f),
    CUSTOM("custom", "مخصص", listOf(0f, 0f, 0f, 0f, 0f), 0f),
}

enum class SleepTimerOption(val labelAr: String, val minutes: Int) {
    OFF("إيقاف", 0),
    MIN_15("15 دقيقة", 15),
    MIN_30("30 دقيقة", 30),
    MIN_45("45 دقيقة", 45),
    MIN_60("60 دقيقة", 60),
    END_OF_TRACK("نهاية الأغنية", -1),
}

sealed class DetailDestination {
    data class Album(val info: AlbumInfo) : DetailDestination()
    data class Artist(val info: ArtistInfo) : DetailDestination()
    data class Folder(val info: FolderInfo) : DetailDestination()
    data class Playlist(val id: Long) : DetailDestination()
}

data class PlaybackUiState(
    val currentTrack: AudioTrack? = null,
    val queue: List<AudioTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeUi = RepeatModeUi.OFF,
    val sleepTimerRemainingSec: Int = 0,
    val stopAtEndOfTrack: Boolean = false,
    val eqPresetId: String = EqPreset.NORMAL.id,
    val eqBands: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val bassBoost: Float = 0f,
    val audioEffectAvailable: Boolean = true,
    val isConnected: Boolean = false,
    val errorMessage: String? = null,
)

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "—"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) "%.1f MB".format(mb) else "${bytes / 1024L} KB"
}
