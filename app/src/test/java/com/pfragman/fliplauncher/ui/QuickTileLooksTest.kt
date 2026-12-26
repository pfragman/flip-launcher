package com.pfragman.fliplauncher.ui

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.media.AudioManager
import com.pfragman.fliplauncher.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickTileLooksTest {

    @Test
    fun wifi_showsItsOwnIconWhenOff() {
        assertEquals(TileLook(R.drawable.ic_qs_wifi, true, R.string.quick_tile_state_on), QuickTileLooks.wifi(true))
        assertEquals(TileLook(R.drawable.ic_qs_wifi_off, false, R.string.quick_tile_state_off), QuickTileLooks.wifi(false))
    }

    @Test
    fun hotspot_isLitFromTheMomentItStarts() {
        assertEquals(listOf(12, 13), (10..14).filter(Hotspot::isOn))
        assertEquals(TileLook(R.drawable.ic_qs_wifi_tethering, true, R.string.quick_tile_state_on), QuickTileLooks.hotspot(true))
        assertEquals(TileLook(R.drawable.ic_qs_wifi_tethering, false, R.string.quick_tile_state_off), QuickTileLooks.hotspot(false))
    }

    @Test
    fun bluetooth_tellsOffOnAndConnectedApart() {
        val off = QuickTileLooks.bluetooth(BluetoothAdapter.STATE_OFF, audioConnected = false)
        val on = QuickTileLooks.bluetooth(BluetoothAdapter.STATE_ON, audioConnected = false)
        val connected = QuickTileLooks.bluetooth(BluetoothAdapter.STATE_ON, audioConnected = true)
        assertEquals(R.drawable.ic_qs_bluetooth_disabled, off.icon)
        assertFalse(off.isOn)
        assertEquals(R.drawable.ic_qs_bluetooth, on.icon)
        assertTrue(on.isOn)
        assertEquals(R.drawable.ic_qs_bluetooth_connected, connected.icon)
        assertEquals(R.string.quick_tile_state_connected, connected.state)
    }

    @Test
    fun bluetooth_turningOnIsLitAndMissingHardwareIsOff() {
        assertTrue(QuickTileLooks.bluetooth(BluetoothAdapter.STATE_TURNING_ON, audioConnected = false).isOn)
        assertFalse(QuickTileLooks.bluetooth(BluetoothAdapter.STATE_TURNING_OFF, audioConnected = false).isOn)
        assertFalse(QuickTileLooks.bluetooth(null, audioConnected = false).isOn)
    }

    @Test
    fun sound_isLitOnlyWhileRinging_andEachModeHasAnIcon() {
        assertEquals(TileLook(R.drawable.ic_qs_volume_up, true, R.string.ringer_mode_normal), QuickTileLooks.sound(AudioManager.RINGER_MODE_NORMAL))
        assertEquals(TileLook(R.drawable.ic_qs_vibration, false, R.string.ringer_mode_vibrate), QuickTileLooks.sound(AudioManager.RINGER_MODE_VIBRATE))
        assertEquals(TileLook(R.drawable.ic_qs_volume_off, false, R.string.ringer_mode_silent), QuickTileLooks.sound(AudioManager.RINGER_MODE_SILENT))
    }

    @Test
    fun ringerMode_cyclesNormalVibrateSilent() {
        assertEquals(AudioManager.RINGER_MODE_VIBRATE, QuickTileLooks.nextRingerMode(AudioManager.RINGER_MODE_NORMAL))
        assertEquals(AudioManager.RINGER_MODE_SILENT, QuickTileLooks.nextRingerMode(AudioManager.RINGER_MODE_VIBRATE))
        assertEquals(AudioManager.RINGER_MODE_NORMAL, QuickTileLooks.nextRingerMode(AudioManager.RINGER_MODE_SILENT))
    }

    @Test
    fun doNotDisturb_isOnForAnyStricterFilter() {
        assertFalse(QuickTileLooks.doNotDisturb(NotificationManager.INTERRUPTION_FILTER_ALL).isOn)
        assertFalse(QuickTileLooks.doNotDisturb(NotificationManager.INTERRUPTION_FILTER_UNKNOWN).isOn)
        assertTrue(QuickTileLooks.doNotDisturb(NotificationManager.INTERRUPTION_FILTER_PRIORITY).isOn)
        assertTrue(QuickTileLooks.doNotDisturb(NotificationManager.INTERRUPTION_FILTER_ALARMS).isOn)
        assertTrue(QuickTileLooks.doNotDisturb(NotificationManager.INTERRUPTION_FILTER_NONE).isOn)
    }

    @Test
    fun doNotDisturb_switchesBetweenAllAndPriority() {
        assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, QuickTileLooks.nextInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL))
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, QuickTileLooks.nextInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE))
    }
}
