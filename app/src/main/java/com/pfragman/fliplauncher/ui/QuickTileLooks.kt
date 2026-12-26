package com.pfragman.fliplauncher.ui

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.media.AudioManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.pfragman.fliplauncher.R

/** What a quick settings button shows: its icon, whether it is pressed in (on), and its state in words. */
data class TileLook(@DrawableRes val icon: Int, val isOn: Boolean, @StringRes val state: Int)

/** The icon changes with the state, like a phone's notification shade. */
object QuickTileLooks {

    fun wifi(enabled: Boolean): TileLook =
        if (enabled) TileLook(R.drawable.ic_qs_wifi, true, R.string.quick_tile_state_on)
        else TileLook(R.drawable.ic_qs_wifi_off, false, R.string.quick_tile_state_off)

    fun hotspot(on: Boolean): TileLook =
        TileLook(R.drawable.ic_qs_wifi_tethering, on, if (on) R.string.quick_tile_state_on else R.string.quick_tile_state_off)

    /** [adapterState] is a BluetoothAdapter.STATE_* value, null without Bluetooth hardware. */
    fun bluetooth(adapterState: Int?, audioConnected: Boolean): TileLook = when {
        adapterState == BluetoothAdapter.STATE_ON && audioConnected ->
            TileLook(R.drawable.ic_qs_bluetooth_connected, true, R.string.quick_tile_state_connected)
        adapterState == BluetoothAdapter.STATE_ON || adapterState == BluetoothAdapter.STATE_TURNING_ON ->
            TileLook(R.drawable.ic_qs_bluetooth, true, R.string.quick_tile_state_on)
        else -> TileLook(R.drawable.ic_qs_bluetooth_disabled, false, R.string.quick_tile_state_off)
    }

    /** Lit only while the phone rings normally; vibrate and silent get their own icons. */
    fun sound(ringerMode: Int): TileLook = when (ringerMode) {
        AudioManager.RINGER_MODE_NORMAL -> TileLook(R.drawable.ic_qs_volume_up, true, R.string.ringer_mode_normal)
        AudioManager.RINGER_MODE_VIBRATE -> TileLook(R.drawable.ic_qs_vibration, false, R.string.ringer_mode_vibrate)
        else -> TileLook(R.drawable.ic_qs_volume_off, false, R.string.ringer_mode_silent)
    }

    fun nextRingerMode(ringerMode: Int): Int = when (ringerMode) {
        AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
        AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
        else -> AudioManager.RINGER_MODE_NORMAL
    }

    /** Do not disturb is on for any filter stricter than "all"; UNKNOWN means it could not be read. */
    fun doNotDisturb(interruptionFilter: Int): TileLook {
        val on = interruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            interruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        return TileLook(R.drawable.ic_qs_do_not_disturb_on, on, if (on) R.string.quick_tile_state_on else R.string.quick_tile_state_off)
    }

    /** Turning Do not disturb on uses the "priority only" filter, as the system tile does. */
    fun nextInterruptionFilter(interruptionFilter: Int): Int =
        if (doNotDisturb(interruptionFilter).isOn) NotificationManager.INTERRUPTION_FILTER_ALL
        else NotificationManager.INTERRUPTION_FILTER_PRIORITY
}
