package com.pfragman.fliplauncher.ui

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat

/**
 * Reads what the quick settings tiles show and calls [onChanged] when
 * any of it changes. Listens only between [start] and [stop], while the page is on screen.
 */
class QuickSettingsWatcher(context: Context, private val onChanged: () -> Unit) {
    private val appContext = context.applicationContext
    val audio: AudioManager = appContext.getSystemService(AudioManager::class.java)
    val notifications: NotificationManager = appContext.getSystemService(NotificationManager::class.java)
    val bluetooth: BluetoothAdapter? = appContext.getSystemService(BluetoothManager::class.java)?.adapter
    private val wifi: WifiManager? = appContext.getSystemService(WifiManager::class.java)
    private var listening = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onChanged()
    }

    fun start() {
        if (listening) {
            return
        }
        listening = true
        ContextCompat.registerReceiver(appContext, receiver, changeFilter(), ContextCompat.RECEIVER_EXPORTED)
    }

    fun stop() {
        if (!listening) {
            return
        }
        listening = false
        runCatching { appContext.unregisterReceiver(receiver) }
    }

    fun wifiEnabled(): Boolean = wifi?.isWifiEnabled == true

    /** BluetoothAdapter.STATE_* or null without Bluetooth hardware. */
    fun bluetoothState(): Int? = bluetooth?.state

    /** True while headphones or a speaker are connected for audio or calls. */
    fun bluetoothAudioConnected(): Boolean {
        val adapter = bluetooth ?: return false
        return try {
            AUDIO_PROFILES.any { adapter.getProfileConnectionState(it) == BluetoothAdapter.STATE_CONNECTED }
        } catch (_: SecurityException) {
            false
        }
    }

    private fun changeFilter() = IntentFilter().apply {
        addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
        addAction(Hotspot.ACTION_STATE_CHANGED)
        addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
        addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
    }

    private companion object {
        val AUDIO_PROFILES = listOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)
    }
}
