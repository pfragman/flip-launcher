package com.pfragman.fliplauncher

import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.ui.Hotspot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Checks that Android takes the hotspot call from the launcher; the call is not part of the SDK. */
@RunWith(AndroidJUnit4::class)
class HotspotInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    @After
    fun tearDown() {
        Hotspot.stop(context)
        setAllowed("default")
    }

    @Test
    fun allowed_androidStartsAndStopsTheHotspot() {
        setAllowed("allow")
        assertTrue(Hotspot.isAllowed(context))

        // Only Android's answer is checked: the emulator drops the hotspot again at once, as its network cannot be shared.
        assertEquals("started", start())
        assertTrue(Hotspot.stop(context))
    }

    @Test
    fun notAllowed_theCallFailsInsteadOfCrashing() {
        setAllowed("deny")
        assertEquals("failed", start())
    }

    private fun start(): String? {
        val answers = LinkedBlockingQueue<String>()
        Hotspot.start(context, onStarted = { answers += "started" }) { answers += "failed" }
        return answers.poll(15, TimeUnit.SECONDS)
    }

    private fun setAllowed(mode: String) {
        val output = instrumentation.uiAutomation.executeShellCommand("appops set ${context.packageName} WRITE_SETTINGS $mode")
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }
}
