package com.pfragman.fliplauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class HiddenAppsTest {
    private val alarm = LaunchableApp("Alarm", "com.android.deskclock", "com.android.deskclock.Alarm")
    private val timer = LaunchableApp("Timer", "com.android.deskclock", "com.android.deskclock.Timer")
    private val radio = LaunchableApp("Radio", "com.example.radio", "com.example.radio.Main")
    private val apps = listOf(alarm, radio, timer)

    @Test
    fun visible_leavesOutOnlyTheHiddenEntry_notItsWholePackage() {
        assertEquals(listOf(alarm, radio), HiddenApps.visible(apps, setOf(timer.componentKey)))
    }

    @Test
    fun visible_withNothingHidden_isTheSameList() {
        assertSame(apps, HiddenApps.visible(apps, emptySet()))
    }

    @Test
    fun hidden_listsTheHiddenAppsInListOrder() {
        assertEquals(listOf(alarm, timer), HiddenApps.hidden(apps, setOf(timer.componentKey, alarm.componentKey)))
    }

    @Test
    fun hidden_skipsAnAppThatIsNoLongerInstalled() {
        assertEquals(listOf(radio), HiddenApps.hidden(apps, setOf("com.gone/com.gone.Main", radio.componentKey)))
    }

    @Test
    fun everyAppIsEitherVisibleOrHidden() {
        val keys = setOf(radio.componentKey)
        assertEquals(apps.toSet(), (HiddenApps.visible(apps, keys) + HiddenApps.hidden(apps, keys)).toSet())
    }
}
