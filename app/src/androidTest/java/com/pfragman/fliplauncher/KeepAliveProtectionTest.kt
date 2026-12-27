package com.pfragman.fliplauncher

import android.app.ActivityManager
import android.app.NotificationManager
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.keepalive.KeepAlive
import com.pfragman.fliplauncher.keepalive.KeepAliveNotices
import com.pfragman.fliplauncher.keepalive.KeepAlivePolicy
import com.pfragman.fliplauncher.keepalive.KeepAliveStore
import com.pfragman.fliplauncher.notifications.NotificationAccess
import com.pfragman.fliplauncher.service.FlipNotificationListenerService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Some phones bar an app that died with a low priority, and then never sleep again if it is started unseen. */
@RunWith(AndroidJUnit4::class)
class KeepAliveProtectionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val keptApp = instrumentation.context.packageName
    private val listener = "${context.packageName}/${FlipNotificationListenerService::class.java.name}"
    private val store = KeepAliveStore(context)
    private var hadAccess = false

    @Before
    fun setUp() {
        store.clear()
        hadAccess = NotificationAccess.isEnabled(context)
        shell("cmd notification allow_listener $listener")
        LauncherUiTestHelper.waitForCheck(WAIT_MS) { assertNotNull(listenerService()) }
    }

    @After
    fun tearDown() {
        store.clear()
        refresh()
        KeepAliveNotices.hideStopped(context, keptApp)
        if (!hadAccess) {
            shell("cmd notification disallow_listener $listener")
        }
    }

    @Test
    fun keptApp_runsWithAPriorityThePhoneNeverBars() {
        store.add(keptApp)
        refresh()
        LauncherUiTestHelper.waitForCheck(WAIT_MS) { assertHeld() }
    }

    /** The kept app gets no more priority than the launcher has itself. */
    @Test
    fun launcher_holdsItsOwnPriorityOnlyWhileAnAppIsKept() {
        store.add(keptApp)
        refresh()
        LauncherUiTestHelper.waitForCheck(WAIT_MS) { assertEquals(true, listenerService()?.foreground) }
        store.remove(keptApp)
        refresh()
        LauncherUiTestHelper.waitForCheck(WAIT_MS) { assertEquals(false, listenerService()?.foreground) }
    }

    @Test
    fun appThatCouldNotBeStarted_isNamedInANoticeUntilItRuns() {
        KeepAliveNotices.showStopped(context, context.packageName)
        LauncherUiTestHelper.waitForCheck { assertNotNull(stoppedNotice()?.contentIntent) }
        KeepAliveNotices.hideStopped(context, context.packageName)
        LauncherUiTestHelper.waitForCheck { assertEquals(null, stoppedNotice()) }
    }

    /** Android does not say that the user opened an app, but they come back home afterwards. */
    @Test
    fun barredApp_isHeldAgainWhenTheUserComesHome() {
        stopTwiceSoItWaits()
        store.setBlocked(keptApp, true)
        ActivityScenario.launch(MainActivity::class.java).use {
            LauncherUiTestHelper.waitForCheck(WAIT_MS) { assertHeld() }
        }
        assertFalse(store.isBlocked(keptApp))
    }

    @Test
    fun appThatPostsANotification_isHeldAgainWithoutWaiting() {
        stopTwiceSoItWaits()
        instrumentation.runOnMainSync { KeepAlive.onAppSeen(keptApp) }
        LauncherUiTestHelper.waitForCheck(WAIT_MS) { assertHeld() }
    }

    @Test
    fun appTheUserClosed_isHeldAgainWithoutWaiting() {
        store.add(keptApp)
        refresh()
        repeat(3) {
            LauncherUiTestHelper.waitForCheck(WAIT_MS) { assertHeld() }
            shell("am force-stop $keptApp")
            // Not through ActivityScenario: that opens a window of the test APK, which is the kept app here.
            instrumentation.runOnMainSync(KeepAlive::onHomeShown)
            LauncherUiTestHelper.waitForCheck { assertEquals("", shell("pidof $keptApp")) }
        }
        LauncherUiTestHelper.waitForCheck(WAIT_MS) { assertHeld() }
    }

    /** The second death comes soon after a restart, so the launcher waits a minute before the next one. */
    private fun stopTwiceSoItWaits() {
        store.add(keptApp)
        refresh()
        repeat(2) {
            LauncherUiTestHelper.waitForCheck(WAIT_MS) { assertHeld() }
            shell("am force-stop $keptApp")
            LauncherUiTestHelper.waitForCheck { assertEquals("", shell("pidof $keptApp")) }
        }
        // Past the few seconds after which a first death would have been answered.
        Thread.sleep(KeepAlivePolicy.SETTLE_MS + 2_000L)
        assertEquals("", shell("pidof $keptApp"))
    }

    private fun assertHeld() {
        val priority = shell("cat /proc/${shell("pidof $keptApp")}/oom_score_adj").toIntOrNull()
        assertTrue("priority $priority", priority != null && priority <= HIGHEST_SAFE)
    }

    private fun stoppedNotice() = context.getSystemService(NotificationManager::class.java).activeNotifications
        .firstOrNull { it.tag == context.packageName }?.notification

    private fun refresh() = instrumentation.runOnMainSync(KeepAlive::refresh)

    @Suppress("DEPRECATION") // Still answers for the app's own services.
    private fun listenerService(): ActivityManager.RunningServiceInfo? {
        return context.getSystemService(ActivityManager::class.java).getRunningServices(Int.MAX_VALUE)
            .firstOrNull { it.service.className == FlipNotificationListenerService::class.java.name }
    }

    private fun shell(command: String): String {
        val output = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().use { it.readText() }.trim()
    }

    private companion object {
        const val WAIT_MS = 15_000L
        const val HIGHEST_SAFE = 200
    }
}
