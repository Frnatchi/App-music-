package com.example.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand

object PlaybackCommands {
    const val NOTIFICATION_CHANNEL_ID = "sawt_music_playback"
    const val NOTIFICATION_ID = 1001
    const val EXTRA_OPEN_NOW_PLAYING = "com.example.OPEN_NOW_PLAYING"

    // Custom track metadata extras carried inside MediaItem.mediaMetadata.extras
    const val EXTRA_TRACK_ID = "track_id"
    const val EXTRA_ALBUM_ID = "album_id"
    const val EXTRA_FOLDER_NAME = "folder_name"
    const val EXTRA_FOLDER_PATH = "folder_path"
    const val EXTRA_DURATION_MS = "duration_ms"
    const val EXTRA_DATE_ADDED = "date_added"
    const val EXTRA_SIZE_BYTES = "size_bytes"
    const val EXTRA_TRACK_NUMBER = "track_number"
    const val EXTRA_MIME_TYPE = "mime_type"
    const val EXTRA_ART_URI = "art_uri"

    // Custom session commands between UI (MediaController) and PlaybackService
    val CMD_SET_EQ = SessionCommand("com.example.action.SET_EQ", Bundle.EMPTY)
    val CMD_SET_SLEEP_TIMER = SessionCommand("com.example.action.SET_SLEEP_TIMER", Bundle.EMPTY)
    val CMD_REQUEST_STATE = SessionCommand("com.example.action.REQUEST_STATE", Bundle.EMPTY)

    // Arguments / Result bundle keys
    const val KEY_EQ_PRESET_ID = "eq_preset_id"
    const val KEY_EQ_BANDS = "eq_bands"
    const val KEY_BASS_BOOST = "bass_boost"
    const val KEY_EFFECT_AVAILABLE = "effect_available"
    const val KEY_SLEEP_MINUTES = "sleep_minutes"
    const val KEY_SLEEP_REMAINING_SEC = "sleep_remaining_sec"
    const val KEY_STOP_AT_END = "stop_at_end"

    // Custom event sent from Service to Controller on state updates
    const val EVENT_SERVICE_STATE = "com.example.event.SERVICE_STATE"
}
