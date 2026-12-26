package com.example.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.os.bundleOf
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.model.EqPreset
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Background playback service using Jetpack Media3 MediaSessionService + ExoPlayer.
 * Provides persistent background audio playback, lock screen controls, and system
 * media notification (Play, Pause, Next, Previous, Seek, Metadata & Album Art).
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null

    // Hardware audio effects tied to ExoPlayer audioSessionId
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var effectsAvailable: Boolean = true
    private var currentPresetId: String = EqPreset.NORMAL.id
    private var currentBands: FloatArray = FloatArray(5) { 0f }
    private var currentBassBoost: Float = 0f

    // Sleep timer state
    private var sleepTimerJob: Job? = null
    private var sleepRemainingSec: Int = 0
    private var stopAtEndOfTrack: Boolean = false

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus= */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachAudioEffects(audioSessionId)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (stopAtEndOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    stopAtEndOfTrack = false
                    exoPlayer.pause()
                    exoPlayer.volume = 1f
                    broadcastServiceState()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && stopAtEndOfTrack) {
                    stopAtEndOfTrack = false
                    exoPlayer.volume = 1f
                    broadcastServiceState()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && exoPlayer.volume < 1f && sleepRemainingSec == 0) {
                    exoPlayer.volume = 1f
                }
            }
        })

        player = exoPlayer

        // PendingIntent opening MainActivity straight into Now Playing when tapping notification/lock screen
        val sessionIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(PlaybackCommands.EXTRA_OPEN_NOW_PLAYING, true)
        }
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            0,
            sessionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionPendingIntent)
            .setCallback(SessionCallback())
            .build()

        // Configure Media3's MediaStyle notification provider for system shade & lock screen controls
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setNotificationId(PlaybackCommands.NOTIFICATION_ID)
            .setChannelId(PlaybackCommands.NOTIFICATION_CHANNEL_ID)
            .setChannelName(R.string.notification_channel_name)
            .build()
        notificationProvider.setSmallIcon(R.drawable.ic_music_notification)
        setMediaNotificationProvider(notificationProvider)

        if (exoPlayer.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            attachAudioEffects(exoPlayer.audioSessionId)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
        // If music is actively playing, keep the foreground service running in the background
    }

    override fun onDestroy() {
        sleepTimerJob?.cancel()
        releaseAudioEffects()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                PlaybackCommands.NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_description)
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun attachAudioEffects(audioSessionId: Int) {
        releaseAudioEffects()
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        try {
            equalizer = Equalizer(0, audioSessionId).apply { enabled = true }
            bassBoost = BassBoost(0, audioSessionId).apply { enabled = true }
            effectsAvailable = true
            applyAudioEffects()
        } catch (_: Throwable) {
            effectsAvailable = false
            releaseAudioEffects()
        }
        broadcastServiceState()
    }

    private fun applyAudioEffects() {
        val eq = equalizer
        if (eq != null) {
            runCatching {
                val range = eq.bandLevelRange
                val minLevel = range[0].toInt()
                val maxLevel = range[1].toInt()
                val numBands = eq.numberOfBands.toInt()
                for (i in 0 until minOf(numBands, currentBands.size)) {
                    val norm = currentBands[i].coerceIn(-1f, 1f)
                    val level = if (norm >= 0f) {
                        (norm * maxLevel).toInt()
                    } else {
                        (-norm * minLevel).toInt()
                    }.toShort()
                    eq.setBandLevel(i.toShort(), level)
                }
            }
        }
        val bb = bassBoost
        if (bb != null) {
            runCatching {
                if (bb.strengthSupported) {
                    val strength = (currentBassBoost.coerceIn(0f, 1f) * 1000f).toInt().toShort()
                    bb.setStrength(strength)
                }
            }
        }
    }

    private fun releaseAudioEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
    }

    private fun updateSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        player?.volume = 1f

        when {
            minutes == 0 -> {
                sleepRemainingSec = 0
                stopAtEndOfTrack = false
                broadcastServiceState()
            }
            minutes == -1 -> {
                sleepRemainingSec = 0
                stopAtEndOfTrack = true
                broadcastServiceState()
            }
            minutes > 0 -> {
                stopAtEndOfTrack = false
                sleepRemainingSec = minutes * 60
                broadcastServiceState()
                sleepTimerJob = serviceScope.launch {
                    while (isActive && sleepRemainingSec > 0) {
                        delay(1000L)
                        sleepRemainingSec--
                        // Smooth fade-out during the last 5 seconds
                        if (sleepRemainingSec in 1..5) {
                            player?.volume = (sleepRemainingSec / 5f).coerceIn(0.05f, 1f)
                        }
                        broadcastServiceState()
                    }
                    if (isActive && sleepRemainingSec == 0) {
                        player?.pause()
                        player?.volume = 1f
                        broadcastServiceState()
                    }
                }
            }
        }
    }

    private fun currentServiceStateBundle(): Bundle = bundleOf(
        PlaybackCommands.KEY_EQ_PRESET_ID to currentPresetId,
        PlaybackCommands.KEY_EQ_BANDS to currentBands.copyOf(),
        PlaybackCommands.KEY_BASS_BOOST to currentBassBoost,
        PlaybackCommands.KEY_EFFECT_AVAILABLE to effectsAvailable,
        PlaybackCommands.KEY_SLEEP_REMAINING_SEC to sleepRemainingSec,
        PlaybackCommands.KEY_STOP_AT_END to stopAtEndOfTrack,
    )

    private fun broadcastServiceState() {
        val session = mediaSession ?: return
        val cmd = SessionCommand(PlaybackCommands.EVENT_SERVICE_STATE, Bundle.EMPTY)
        session.broadcastCustomCommand(cmd, currentServiceStateBundle())
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val sessionCommands = SessionCommands.Builder()
                .add(PlaybackCommands.CMD_SET_EQ)
                .add(PlaybackCommands.CMD_SET_SLEEP_TIMER)
                .add(PlaybackCommands.CMD_REQUEST_STATE)
                .build()

            // Ensure Play/Pause, Next, Previous, Seek, Shuffle, Repeat are always available
            // for UI controllers, system notifications, lock screen, and Bluetooth headsets.
            val playerCommands = Player.Commands.Builder()
                .addAllCommands()
                .build()

            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setAvailablePlayerCommands(playerCommands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                PlaybackCommands.CMD_SET_EQ.customAction -> {
                    currentPresetId = args.getString(PlaybackCommands.KEY_EQ_PRESET_ID) ?: currentPresetId
                    args.getFloatArray(PlaybackCommands.KEY_EQ_BANDS)?.takeIf { it.size == 5 }?.let {
                        currentBands = it.copyOf()
                    }
                    currentBassBoost = args.getFloat(PlaybackCommands.KEY_BASS_BOOST, currentBassBoost)
                        .coerceIn(0f, 1f)
                    applyAudioEffects()
                    broadcastServiceState()
                    return Futures.immediateFuture(
                        SessionResult(SessionResult.RESULT_SUCCESS, currentServiceStateBundle())
                    )
                }

                PlaybackCommands.CMD_SET_SLEEP_TIMER.customAction -> {
                    val minutes = args.getInt(PlaybackCommands.KEY_SLEEP_MINUTES, 0)
                    updateSleepTimer(minutes)
                    return Futures.immediateFuture(
                        SessionResult(SessionResult.RESULT_SUCCESS, currentServiceStateBundle())
                    )
                }

                PlaybackCommands.CMD_REQUEST_STATE.customAction -> {
                    return Futures.immediateFuture(
                        SessionResult(SessionResult.RESULT_SUCCESS, currentServiceStateBundle())
                    )
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
        }
    }
}
