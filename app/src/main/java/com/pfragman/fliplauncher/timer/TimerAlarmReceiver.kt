package com.pfragman.fliplauncher.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Android's alarm at the end of the timer, and the Stop button of its notification. */
class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_STOP) LauncherTimer.cancel(context) else LauncherTimer.ring(context)
    }

    companion object {
        const val ACTION_STOP = "com.pfragman.fliplauncher.TIMER_STOP"
    }
}
