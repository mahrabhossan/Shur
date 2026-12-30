package com.example.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.core.state.SleepTimerEngine
import com.example.core.state.SleepTimerMode
import com.example.core.state.SleepTimerState
import com.example.playback.PlaybackServiceContract.toBundle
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
 * Background audio playback service backed by Media3 ExoPlayer and MediaSession.
 * Automatically manages foreground notification controls, lock-screen controls,
 * Bluetooth/headset media buttons, audio focus, playback speed, and an in-service
 * sleep timer with smooth volume fade-out that continues running when the app UI closes.
 */
class ShurMediaService : MediaSessionService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    private var sleepTimerState = SleepTimerState()
    private var sleepEndElapsedMs: Long = 0L
    private var sleepTotalDurationMs: Long = 0L
    private var sleepJob: Job? = null
    private var volumeRestoreJob: Job? = null

    private val servicePlayerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (sleepTimerState.mode == SleepTimerMode.END_OF_SONG) {
                val isAutoOrRepeatTransition =
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                        reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
                if (isAutoOrRepeatTransition) {
                    completeSleepPause()
                } else {
                    // User manually jumped tracks: restore full volume and follow the new track.
                    volumeRestoreJob?.cancel()
                    exoPlayer?.volume = 1f
                    publishSleepState(
                        sleepTimerState.copy(
                            isFading = false,
                            targetMediaId = mediaItem?.mediaId
                        )
                    )
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED &&
                sleepTimerState.mode == SleepTimerMode.END_OF_SONG
            ) {
                completeSleepPause()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val player = exoPlayer ?: return
            if (isPlaying && !sleepTimerState.isFading && player.volume < 0.99f) {
                volumeRestoreJob?.cancel()
                player.volume = 1f
            }
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        @OptIn(UnstableApi::class)
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                .buildUpon()
                .add(PlaybackServiceContract.CMD_START_MINUTES)
                .add(PlaybackServiceContract.CMD_START_END_OF_SONG)
                .add(PlaybackServiceContract.CMD_CANCEL)
                .add(PlaybackServiceContract.CMD_GET_STATE)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setSessionExtras(sleepTimerState.toBundle())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                PlaybackServiceContract.ACTION_START_SLEEP_TIMER_MINUTES -> {
                    val minutes = args.getInt(PlaybackServiceContract.EXTRA_MINUTES, 15)
                    startDurationSleepTimer(minutes)
                }

                PlaybackServiceContract.ACTION_START_SLEEP_TIMER_END_OF_SONG -> {
                    startEndOfSongSleepTimer()
                }

                PlaybackServiceContract.ACTION_CANCEL_SLEEP_TIMER -> {
                    cancelSleepTimer()
                }

                PlaybackServiceContract.ACTION_GET_SLEEP_TIMER -> {
                    session.setSessionExtras(sleepTimerState.toBundle())
                }

                else -> {
                    return Futures.immediateFuture(
                        SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED)
                    )
                }
            }
            return Futures.immediateFuture(
                SessionResult(SessionResult.RESULT_SUCCESS, sleepTimerState.toBundle())
            )
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(servicePlayerListener)
        exoPlayer = player

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setCallback(sessionCallback)
            .setSessionActivity(sessionActivityIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null ||
            !player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    private fun startDurationSleepTimer(minutes: Int) {
        val clampedMinutes = SleepTimerEngine.clampSleepMinutes(minutes)
        cancelSleepInternal(restoreVolume = true, broadcast = false)

        val totalSec = clampedMinutes * 60
        val totalMs = totalSec * 1000L
        sleepTotalDurationMs = totalMs
        sleepEndElapsedMs = SystemClock.elapsedRealtime() + totalMs

        publishSleepState(
            SleepTimerState(
                mode = SleepTimerMode.DURATION,
                totalSeconds = totalSec,
                remainingSeconds = totalSec,
                isFading = false
            )
        )

        sleepJob = serviceScope.launch {
            while (isActive) {
                delay(200L)
                val remainingMs = (sleepEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                if (remainingMs <= 0L) {
                    completeSleepPause()
                    break
                }

                val targetVolume = SleepTimerEngine.computeFadeVolume(
                    remainingMs = remainingMs,
                    totalDurationMs = sleepTotalDurationMs,
                    maxFadeMs = SleepTimerEngine.DURATION_FADE_MS
                )
                val isFading = targetVolume < 0.999f
                if (isFading) {
                    exoPlayer?.volume = targetVolume
                }

                val remSec = SleepTimerEngine.remainingSecondsFromMs(remainingMs)
                if (remSec != sleepTimerState.remainingSeconds || isFading != sleepTimerState.isFading) {
                    publishSleepState(
                        sleepTimerState.copy(
                            remainingSeconds = remSec,
                            isFading = isFading
                        )
                    )
                }
            }
        }
    }

    private fun startEndOfSongSleepTimer() {
        val player = exoPlayer ?: return
        if (player.mediaItemCount == 0) {
            cancelSleepTimer()
            return
        }
        cancelSleepInternal(restoreVolume = true, broadcast = false)

        val initialMediaId = player.currentMediaItem?.mediaId
        val speed = player.playbackParameters.speed
        val initialRemMs = SleepTimerEngine.computeEndOfSongRemainingMs(
            positionMs = player.currentPosition,
            durationMs = player.duration,
            speed = speed
        )
        val initialSec = if (initialRemMs >= 0L) {
            SleepTimerEngine.remainingSecondsFromMs(initialRemMs)
        } else {
            0
        }

        publishSleepState(
            SleepTimerState(
                mode = SleepTimerMode.END_OF_SONG,
                totalSeconds = initialSec,
                remainingSeconds = initialSec,
                isFading = false,
                targetMediaId = initialMediaId
            )
        )

        sleepJob = serviceScope.launch {
            while (isActive) {
                delay(200L)
                val activePlayer = exoPlayer ?: break
                if (activePlayer.mediaItemCount == 0) {
                    cancelSleepTimer()
                    break
                }

                val durMs = activePlayer.duration
                val posMs = activePlayer.currentPosition.coerceAtLeast(0L)
                val currentSpeed = activePlayer.playbackParameters.speed
                val remMs = SleepTimerEngine.computeEndOfSongRemainingMs(
                    positionMs = posMs,
                    durationMs = durMs,
                    speed = currentSpeed
                )

                if (durMs > 0L && (remMs in 0L..240L || posMs >= durMs - 240L)) {
                    completeSleepPause()
                    break
                }

                if (remMs >= 0L) {
                    val totalRealMs = (durMs.toDouble() / SleepTimerEngine.clampSpeed(currentSpeed).toDouble()).toLong()
                    val targetVolume = SleepTimerEngine.computeFadeVolume(
                        remainingMs = remMs,
                        totalDurationMs = totalRealMs,
                        maxFadeMs = SleepTimerEngine.END_OF_SONG_FADE_MS
                    )
                    val isFading = targetVolume < 0.999f && activePlayer.isPlaying
                    if (activePlayer.isPlaying || isFading) {
                        activePlayer.volume = targetVolume
                    }

                    val remSec = SleepTimerEngine.remainingSecondsFromMs(remMs)
                    if (remSec != sleepTimerState.remainingSeconds || isFading != sleepTimerState.isFading) {
                        publishSleepState(
                            sleepTimerState.copy(
                                remainingSeconds = remSec,
                                isFading = isFading
                            )
                        )
                    }
                }
            }
        }
    }

    private fun cancelSleepTimer() {
        cancelSleepInternal(restoreVolume = true, broadcast = true)
    }

    private fun cancelSleepInternal(restoreVolume: Boolean, broadcast: Boolean) {
        sleepJob?.cancel()
        sleepJob = null
        sleepEndElapsedMs = 0L
        sleepTotalDurationMs = 0L
        if (restoreVolume) {
            volumeRestoreJob?.cancel()
            volumeRestoreJob = null
            exoPlayer?.volume = 1f
        }
        if (broadcast) {
            publishSleepState(SleepTimerState())
        } else {
            sleepTimerState = SleepTimerState()
        }
    }

    private fun completeSleepPause() {
        sleepJob?.cancel()
        sleepJob = null
        sleepEndElapsedMs = 0L
        sleepTotalDurationMs = 0L

        val player = exoPlayer
        if (player != null) {
            player.volume = 0f
            player.pause()
            volumeRestoreJob?.cancel()
            volumeRestoreJob = serviceScope.launch {
                delay(180L)
                if (exoPlayer?.isPlaying != true) {
                    exoPlayer?.volume = 1f
                }
            }
        }
        publishSleepState(SleepTimerState())
    }

    private fun publishSleepState(state: SleepTimerState) {
        sleepTimerState = state
        mediaSession?.setSessionExtras(state.toBundle())
    }

    override fun onDestroy() {
        sleepJob?.cancel()
        volumeRestoreJob?.cancel()
        serviceScope.cancel()
        exoPlayer?.removeListener(servicePlayerListener)
        mediaSession?.run {
            player.release()
            release()
        }
        exoPlayer = null
        mediaSession = null
        super.onDestroy()
    }
}
