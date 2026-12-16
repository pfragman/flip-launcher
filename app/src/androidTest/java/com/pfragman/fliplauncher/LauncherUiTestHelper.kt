package com.pfragman.fliplauncher

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.pressKey
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.notifications.ActiveCallHolder
import com.pfragman.fliplauncher.notifications.NotificationBridge
import com.pfragman.fliplauncher.notifications.NotificationState
import com.pfragman.fliplauncher.wallpaper.WallpaperSource

object LauncherUiTestHelper {

    fun resetNotificationState(context: Context) {
        ActiveCallHolder.clear()
        NotificationBridge.sendStateUpdate(NotificationState(activeCall = null, latestNotification = null))
    }

    /**
     * Bridge updates arrive through a main-thread post, which Espresso does not wait for.
     * Retries the check briefly so tests assert on the delivered state, not the previous one.
     */
    fun waitForCheck(timeoutMs: Long = 3000L, check: () -> Unit) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            try {
                check()
                return
            } catch (error: Throwable) {
                if (System.currentTimeMillis() >= deadline) {
                    throw error
                }
                Thread.sleep(50L)
            }
        }
    }

    /** Presses [keyCode] until [isDone] holds, at most [maxPresses] times; the caller asserts afterwards. */
    fun pressDpadUntil(
        scenario: ActivityScenario<MainActivity>,
        keyCode: Int,
        maxPresses: Int,
        isDone: (MainActivity) -> Boolean
    ) {
        repeat(maxPresses) {
            var done = false
            scenario.onActivity { done = isDone(it) }
            if (done) {
                return
            }
            pressDpad(keyCode)
        }
    }

    /** Settings row count depends on the wallpaper source, so tests start without one. */
    fun resetWallpaper(context: Context) {
        SettingsRepository(context).setWallpaperSource(WallpaperSource.None)
    }

    /**
     * Injects a real key event so it travels the same path as hardware input:
     * focused view listeners first, then the activity, then system focus navigation.
     */
    fun pressDpad(keyCode: Int) {
        onView(isRoot()).perform(pressKey(keyCode))
    }
}
