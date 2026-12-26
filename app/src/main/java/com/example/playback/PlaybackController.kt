package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.model.AudioTrack
import com.example.model.PlaybackUiState
import com.example.model.RepeatModeUi
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * UI-facing client connecting to [PlaybackService] via Media3 [MediaController].
 */
class PlaybackController(
    context: Context,
    private val onTrackStarted: (AudioTrack) -> Unit = {},
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val pendingCommands = mutableListOf<() -> Unit>()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncStateFromPlayer()
            if (isPlaying) startProgressLoop() else stopProgressLoop()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncStateFromPlayer()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncStateFromPlayer()
            mediaItem?.toAudioTrack()?.let { track ->
                onTrackStarted(track)
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncStateFromPlayer()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncStateFromPlayer()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncStateFromPlayer()
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "تعذّر تشغيل هذا الملف الصوتي (${error.errorCodeName})",
                )
            }
        }
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onCustomCommand(
            controller: MediaController,
            command: SessionCommand,
            args: Bundle,
        ): com.google.common.util.concurrent.ListenableFuture<androidx.media3.session.SessionResult> {
            if (command.customAction == PlaybackCommands.EVENT_SERVICE_STATE) {
                applyServiceStateBundle(args)
            }
            return com.google.common.util.concurrent.Futures.immediateFuture(
                androidx.media3.session.SessionResult(androidx.media3.session.SessionResult.RESULT_SUCCESS)
            )
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, PlaybackService::class.java),
        )
        val future = MediaController.Builder(appContext, sessionToken)
            .setListener(controllerListener)
            .buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mc ->
                    controller = mc
                    mc.addListener(playerListener)
                    _state.update { it.copy(isConnected = true) }
                    syncStateFromPlayer()
                    if (mc.isPlaying) startProgressLoop()
                    requestServiceState()
                    val actions = pendingCommands.toList()
                    pendingCommands.clear()
                    actions.forEach { it.invoke() }
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    fun playTracks(tracks: List<AudioTrack>, startIndex: Int, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(tracks.indices)
        runWithController { mc ->
            val mediaItems = tracks.map { it.toMediaItem() }
            mc.shuffleModeEnabled = shuffle
            mc.setMediaItems(mediaItems, safeIndex, 0L)
            mc.prepare()
            mc.play()
            _state.update { it.copy(errorMessage = null) }
            syncStateFromPlayer()
            onTrackStarted(tracks[safeIndex])
        }
    }

    fun togglePlayPause() {
        runWithController { mc ->
            if (mc.isPlaying) {
                mc.pause()
            } else {
                if (mc.playbackState == Player.STATE_ENDED && mc.mediaItemCount > 0) {
                    mc.seekToDefaultPosition(0)
                }
                mc.play()
            }
        }
    }

    fun next() {
        runWithController { mc ->
            if (mc.hasNextMediaItem()) {
                mc.seekToNextMediaItem()
            } else if (mc.mediaItemCount > 0) {
                mc.seekToDefaultPosition(0)
            }
            mc.play()
        }
    }

    fun previous() {
        runWithController { mc ->
            if (mc.currentPosition > 4000L) {
                mc.seekTo(0L)
            } else if (mc.hasPreviousMediaItem()) {
                mc.seekToPreviousMediaItem()
            } else {
                mc.seekTo(0L)
            }
            mc.play()
        }
    }

    fun skipToQueueIndex(index: Int) {
        runWithController { mc ->
            if (index in 0 until mc.mediaItemCount) {
                mc.seekToDefaultPosition(index)
                mc.play()
            }
        }
    }

    fun removeFromQueue(index: Int) {
        runWithController { mc ->
            if (index in 0 until mc.mediaItemCount) {
                mc.removeMediaItem(index)
                syncStateFromPlayer()
            }
        }
    }

    fun addToQueue(track: AudioTrack) {
        runWithController { mc ->
            mc.addMediaItem(track.toMediaItem())
            if (mc.mediaItemCount == 1) {
                mc.prepare()
            }
            syncStateFromPlayer()
        }
    }

    fun seekTo(positionMs: Long) {
        runWithController { mc ->
            mc.seekTo(positionMs.coerceAtLeast(0L))
            _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
        }
    }

    fun toggleShuffle() {
        runWithController { mc ->
            mc.shuffleModeEnabled = !mc.shuffleModeEnabled
            syncStateFromPlayer()
        }
    }

    fun cycleRepeatMode() {
        runWithController { mc ->
            mc.repeatMode = when (mc.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            syncStateFromPlayer()
        }
    }

    fun applyEqualizer(presetId: String, bands: List<Float>, bassBoost: Float) {
        _state.update {
            it.copy(
                eqPresetId = presetId,
                eqBands = bands,
                bassBoost = bassBoost,
            )
        }
        runWithController { mc ->
            val args = bundleOf(
                PlaybackCommands.KEY_EQ_PRESET_ID to presetId,
                PlaybackCommands.KEY_EQ_BANDS to bands.toFloatArray(),
                PlaybackCommands.KEY_BASS_BOOST to bassBoost,
            )
            mc.sendCustomCommand(PlaybackCommands.CMD_SET_EQ, args)
        }
    }

    fun setSleepTimer(minutes: Int) {
        runWithController { mc ->
            val args = bundleOf(PlaybackCommands.KEY_SLEEP_MINUTES to minutes)
            val future = mc.sendCustomCommand(PlaybackCommands.CMD_SET_SLEEP_TIMER, args)
            future.addListener(
                {
                    runCatching { future.get() }.onSuccess { res ->
                        applyServiceStateBundle(res.extras)
                    }
                },
                ContextCompat.getMainExecutor(appContext),
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun release() {
        stopProgressLoop()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
        scope.cancel()
    }

    private fun runWithController(action: (MediaController) -> Unit) {
        val mc = controller
        if (mc != null) {
            action(mc)
        } else {
            pendingCommands.add { controller?.let(action) }
            connect()
        }
    }

    private fun requestServiceState() {
        val mc = controller ?: return
        val future = mc.sendCustomCommand(PlaybackCommands.CMD_REQUEST_STATE, Bundle.EMPTY)
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { res ->
                    applyServiceStateBundle(res.extras)
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    private fun applyServiceStateBundle(extras: Bundle) {
        val presetId = extras.getString(PlaybackCommands.KEY_EQ_PRESET_ID)
        val bands = extras.getFloatArray(PlaybackCommands.KEY_EQ_BANDS)?.toList()?.takeIf { it.size == 5 }
        val bass = if (extras.containsKey(PlaybackCommands.KEY_BASS_BOOST)) {
            extras.getFloat(PlaybackCommands.KEY_BASS_BOOST)
        } else {
            null
        }
        val available = if (extras.containsKey(PlaybackCommands.KEY_EFFECT_AVAILABLE)) {
            extras.getBoolean(PlaybackCommands.KEY_EFFECT_AVAILABLE, true)
        } else {
            null
        }
        val remaining = if (extras.containsKey(PlaybackCommands.KEY_SLEEP_REMAINING_SEC)) {
            extras.getInt(PlaybackCommands.KEY_SLEEP_REMAINING_SEC, 0)
        } else {
            null
        }
        val stopAtEnd = if (extras.containsKey(PlaybackCommands.KEY_STOP_AT_END)) {
            extras.getBoolean(PlaybackCommands.KEY_STOP_AT_END, false)
        } else {
            null
        }

        _state.update { curr ->
            curr.copy(
                eqPresetId = presetId ?: curr.eqPresetId,
                eqBands = bands ?: curr.eqBands,
                bassBoost = bass ?: curr.bassBoost,
                audioEffectAvailable = available ?: curr.audioEffectAvailable,
                sleepTimerRemainingSec = remaining ?: curr.sleepTimerRemainingSec,
                stopAtEndOfTrack = stopAtEnd ?: curr.stopAtEndOfTrack,
            )
        }
    }

    private fun syncStateFromPlayer() {
        val mc = controller ?: return
        val count = mc.mediaItemCount
        val queue = (0 until count).mapNotNull { mc.getMediaItemAt(it).toAudioTrack() }
        val currentIdx = if (count > 0) mc.currentMediaItemIndex.coerceIn(0, count - 1) else -1
        val currentTrack = mc.currentMediaItem?.toAudioTrack()
        val duration = mc.duration.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L
        val repeatUi = when (mc.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatModeUi.ALL
            Player.REPEAT_MODE_ONE -> RepeatModeUi.ONE
            else -> RepeatModeUi.OFF
        }

        _state.update { curr ->
            curr.copy(
                currentTrack = currentTrack,
                queue = queue,
                currentIndex = currentIdx,
                isPlaying = mc.isPlaying,
                isBuffering = mc.playbackState == Player.STATE_BUFFERING,
                positionMs = mc.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffleEnabled = mc.shuffleModeEnabled,
                repeatMode = repeatUi,
            )
        }
    }

    private fun startProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                val mc = controller ?: break
                val duration = mc.duration.takeIf { it > 0L }
                    ?: _state.value.currentTrack?.durationMs
                    ?: 0L
                _state.update {
                    it.copy(
                        positionMs = mc.currentPosition.coerceAtLeast(0L),
                        durationMs = duration,
                        isPlaying = mc.isPlaying,
                    )
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun AudioTrack.toMediaItem(): MediaItem {
        val extras = bundleOf(
            PlaybackCommands.EXTRA_TRACK_ID to id,
            PlaybackCommands.EXTRA_ALBUM_ID to albumId,
            PlaybackCommands.EXTRA_FOLDER_NAME to folderName,
            PlaybackCommands.EXTRA_FOLDER_PATH to folderPath,
            PlaybackCommands.EXTRA_DURATION_MS to durationMs,
            PlaybackCommands.EXTRA_DATE_ADDED to dateAddedSec,
            PlaybackCommands.EXTRA_SIZE_BYTES to sizeBytes,
            PlaybackCommands.EXTRA_TRACK_NUMBER to trackNumber,
            PlaybackCommands.EXTRA_MIME_TYPE to mimeType,
            PlaybackCommands.EXTRA_ART_URI to (albumArtUri?.toString().orEmpty()),
        )
        val notificationArtUri = albumArtUri ?: Uri.parse(
            "android.resource://${appContext.packageName}/${com.example.R.drawable.img_default_album}"
        )
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(notificationArtUri)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.toAudioTrack(): AudioTrack? {
        val meta = mediaMetadata
        val extras = meta.extras
        val uri = localConfiguration?.uri ?: return null
        val id = extras?.getLong(PlaybackCommands.EXTRA_TRACK_ID)
            ?: mediaId.toLongOrNull()
            ?: return null
        val artUriStr = extras?.getString(PlaybackCommands.EXTRA_ART_URI).orEmpty()
        val artUri = if (artUriStr.isNotBlank()) Uri.parse(artUriStr) else meta.artworkUri

        return AudioTrack(
            id = id,
            title = meta.title?.toString().orEmpty().ifBlank { "مقطع صوتي" },
            artist = meta.artist?.toString().orEmpty().ifBlank { "فنان غير معروف" },
            album = meta.albumTitle?.toString().orEmpty().ifBlank { "ألبوم غير معروف" },
            albumId = extras?.getLong(PlaybackCommands.EXTRA_ALBUM_ID) ?: 0L,
            albumArtUri = artUri,
            folderName = extras?.getString(PlaybackCommands.EXTRA_FOLDER_NAME).orEmpty().ifBlank { "الموسيقى" },
            folderPath = extras?.getString(PlaybackCommands.EXTRA_FOLDER_PATH).orEmpty(),
            durationMs = extras?.getLong(PlaybackCommands.EXTRA_DURATION_MS) ?: 0L,
            contentUri = uri,
            dateAddedSec = extras?.getLong(PlaybackCommands.EXTRA_DATE_ADDED) ?: 0L,
            sizeBytes = extras?.getLong(PlaybackCommands.EXTRA_SIZE_BYTES) ?: 0L,
            trackNumber = extras?.getInt(PlaybackCommands.EXTRA_TRACK_NUMBER) ?: 0,
            mimeType = extras?.getString(PlaybackCommands.EXTRA_MIME_TYPE).orEmpty().ifBlank { "audio/*" },
        )
    }
}
