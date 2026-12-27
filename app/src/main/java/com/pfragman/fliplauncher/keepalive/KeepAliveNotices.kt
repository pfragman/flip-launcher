package com.pfragman.fliplauncher.keepalive

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import com.pfragman.fliplauncher.R

/** What Keep alive shows outside its page: the standing notice Android asks for, and apps the user has to open. */
object KeepAliveNotices {
    private const val CHANNEL_RUNNING = "keep_alive_running"
    private const val CHANNEL_STOPPED = "keep_alive_stopped"
    private const val RUNNING_ID = 43
    private const val STOPPED_ID = 44

    /**
     * Raises the launcher, and with it the apps connected to it, above the priority at which some phones
     * bar an app that died. Newer Android versions may refuse; the apps are then only watched.
     */
    fun holdPriority(service: Service) {
        val notification = Notification.Builder(service, channel(service, CHANNEL_RUNNING, NotificationManager.IMPORTANCE_MIN))
            .setSmallIcon(R.drawable.ic_keep_alive)
            .setContentTitle(service.getString(R.string.keep_alive_running))
            .setOngoing(true)
            .build()
        runCatching { service.startForeground(RUNNING_ID, notification) }
    }

    fun releasePriority(service: Service) = service.stopForeground(Service.STOP_FOREGROUND_REMOVE)

    fun showStopped(context: Context, packageName: String) {
        val open = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val notification = Notification.Builder(context, channel(context, CHANNEL_STOPPED, NotificationManager.IMPORTANCE_DEFAULT))
            .setSmallIcon(R.drawable.ic_keep_alive)
            .setContentTitle(context.getString(R.string.keep_alive_stopped_title, labelOf(context, packageName)))
            .setContentText(context.getString(R.string.keep_alive_stopped_text))
            .setContentIntent(PendingIntent.getActivity(context, 0, open, flags))
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .build()
        manager(context).notify(packageName, STOPPED_ID, notification)
    }

    fun hideStopped(context: Context, packageName: String) = manager(context).cancel(packageName, STOPPED_ID)

    private fun labelOf(context: Context, packageName: String): CharSequence {
        val packages = context.packageManager
        return runCatching { packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0)) }.getOrDefault(packageName)
    }

    private fun channel(context: Context, id: String, importance: Int): String {
        val name = if (id == CHANNEL_RUNNING) R.string.settings_section_keep_alive else R.string.keep_alive_channel_stopped
        manager(context).createNotificationChannel(NotificationChannel(id, context.getString(name), importance))
        return id
    }

    private fun manager(context: Context): NotificationManager = context.getSystemService(NotificationManager::class.java)
}
