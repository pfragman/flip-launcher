package com.pfragman.fliplauncher.timer

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.theme.LauncherTheme

/** "Time's up", over whatever was on screen and on a locked phone. Any key stops the ringing. */
class TimerAlertActivity : AppCompatActivity() {
    private var shownAtMs = 0L
    private val timerListener: () -> Unit = ::closeWhenOver

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LauncherTheme.applyTo(this)
        showOverLock()
        setContentView(R.layout.activity_timer_alert)
        findViewById<TextView>(R.id.window_title).setText(R.string.quick_tile_timer)
        val minutes = LauncherTimer.state(this)?.minutes ?: 0
        findViewById<TextView>(R.id.timer_alert_length).text = getString(R.string.timer_minutes, minutes)
        findViewById<TextView>(R.id.timer_alert_stop).setOnClickListener { LauncherTimer.cancel(this) }
        shownAtMs = SystemClock.uptimeMillis()
        LauncherTimer.addListener(timerListener)
        closeWhenOver()
    }

    override fun onDestroy() {
        LauncherTimer.removeListener(timerListener)
        super.onDestroy()
    }

    /** The end key goes home without telling us; it means stop as well. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!isFinishing) LauncherTimer.cancel(this)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // A key pressed for what was on screen a moment ago must not stop a timer nobody has seen yet.
        val isMeant = SystemClock.uptimeMillis() - shownAtMs > MIN_SHOWN_MS
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && isMeant) {
            LauncherTimer.cancel(this)
        }
        return true
    }

    private fun closeWhenOver() {
        if (LauncherTimer.state(this)?.phase != TimerState.Phase.RINGING) {
            finish()
        }
    }

    private fun showOverLock() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        private const val MIN_SHOWN_MS = 700L

        fun intent(context: Context): Intent =
            Intent(context, TimerAlertActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}
