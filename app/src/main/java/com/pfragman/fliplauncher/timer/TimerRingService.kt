package com.pfragman.fliplauncher.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import com.pfragman.fliplauncher.R

/**
 * Rings the phone's alarm sound and vibrates until the user stops it, for [RING_MS] at most; then
 * a notification says that the timer finished. Shows [TimerAlertActivity] through its notification.
 */
class TimerRingService : Service() {
    private var player: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(RINGING_ID, ringingNotification())
        if (isRunning) {
            return START_NOT_STICKY
        }
        isRunning = true
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "fliplauncher:timer").apply { acquire(RING_MS + 5000) }
        startSound()
        getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(VIBRATION, 0))
        handler.postDelayed(::giveUp, RING_MS)
        // With the launcher in front the notification would only be a small notice; Android lets us open
        // the window then, and ignores this over another app.
        runCatching { startActivity(TimerAlertActivity.intent(this)) }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        runCatching { player?.stop() }
        player?.release()
        getSystemService(Vibrator::class.java)?.cancel()
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    /** The alarm sound set on the phone; the first of these that plays. */
    private fun startSound() {
        val sounds = listOf(RingtoneManager.TYPE_ALARM, RingtoneManager.TYPE_RINGTONE, RingtoneManager.TYPE_NOTIFICATION)
            .mapNotNull { RingtoneManager.getActualDefaultRingtoneUri(this, it) } + listOfNotNull(RingtoneManager.getValidRingtoneUri(this))
        player = sounds.firstNotNullOfOrNull(::play)
    }

    private fun play(sound: Uri): MediaPlayer? {
        val player = MediaPlayer()
        return runCatching {
            player.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            player.setDataSource(this, sound)
            player.isLooping = true
            player.prepare()
            player.start()
            player
        }.onFailure { player.release() }.getOrNull()
    }

    private fun giveUp() {
        val minutes = LauncherTimer.state(this)?.minutes ?: 0
        LauncherTimer.cancel(this)
        notifyMissed(this, minutes)
    }

    private fun ringingNotification(): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val alert = PendingIntent.getActivity(this, 0, TimerAlertActivity.intent(this), flags)
        val stop = PendingIntent.getBroadcast(this, 1, Intent(this, TimerAlarmReceiver::class.java).setAction(TimerAlarmReceiver.ACTION_STOP), flags)
        return Notification.Builder(this, channel(this, CHANNEL_RINGING, NotificationManager.IMPORTANCE_HIGH))
            .setSmallIcon(R.drawable.ic_qs_timer)
            .setContentTitle(getString(R.string.timer_over))
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(alert)
            .setFullScreenIntent(alert, true)
            .addAction(Notification.Action.Builder(null, getString(R.string.timer_stop), stop).build())
            .build()
    }

    companion object {
        var isRunning = false
            private set

        fun notifyMissed(context: Context, minutes: Int) {
            val notification = Notification.Builder(context, channel(context, CHANNEL_MISSED, NotificationManager.IMPORTANCE_DEFAULT))
                .setSmallIcon(R.drawable.ic_qs_timer)
                .setContentTitle(context.getString(R.string.timer_finished))
                .setContentText(context.getString(R.string.timer_minutes, minutes))
                .setAutoCancel(true)
                .build()
            context.getSystemService(NotificationManager::class.java).notify(MISSED_ID, notification)
        }

        /** Silent, because the service itself makes the sound. */
        private fun channel(context: Context, id: String, importance: Int): String {
            val name = context.getString(if (id == CHANNEL_RINGING) R.string.quick_tile_timer else R.string.timer_finished)
            val channel = NotificationChannel(id, name, importance).apply { setSound(null, null) }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
            return id
        }

        private const val RING_MS = 2 * 60_000L
        private const val CHANNEL_RINGING = "timer_ringing"
        private const val CHANNEL_MISSED = "timer_missed"
        private const val RINGING_ID = 41
        private const val MISSED_ID = 42
        private val VIBRATION = longArrayOf(0, 600, 600)
    }
}
