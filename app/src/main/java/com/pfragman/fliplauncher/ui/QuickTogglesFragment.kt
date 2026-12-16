package com.pfragman.fliplauncher.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.notifications.NotificationAccess
import com.pfragman.fliplauncher.notifications.NotificationBridge
import com.pfragman.fliplauncher.notifications.NotificationState

/**
 * The page left of home, like a phone's pulled-down shade: round icon tiles on top, notifications
 * below. Center on a tile switches it, or opens the phone's page for it where Android lets no app
 * switch it (Wi-Fi, hotspot). Holding center opens the tile's settings (see [QuickTileView]). Right soft key opens System settings.
 */
class QuickTogglesFragment : Fragment(R.layout.fragment_quick_toggles), SoftKeyPage {
    private lateinit var watcher: QuickSettingsWatcher
    private lateinit var notificationList: NotificationListSection

    private lateinit var wifiTile: ImageView
    private lateinit var bluetoothTile: ImageView
    private lateinit var soundTile: ImageView
    private lateinit var dndTile: ImageView

    private val notificationListener: (NotificationState) -> Unit = { renderNotifications(it) }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        watcher = QuickSettingsWatcher(requireContext(), ::renderTiles)
        bindTiles(view)
        notificationList = NotificationListSection(view.findViewById(R.id.notification_list), AppLabels(requireContext())) {
            soundTile.requestFocus()
        }
        wifiTile.post { wifiTile.requestFocus() }
    }

    override fun onStart() {
        super.onStart()
        watcher.start()
        NotificationBridge.addListener(notificationListener)
        renderTiles()
        renderNotifications(NotificationBridge.getLastState())
    }

    override fun onStop() {
        NotificationBridge.removeListener(notificationListener)
        watcher.stop()
        super.onStop()
    }

    override fun softKeys(): SoftKeys {
        return if (isAdded) SoftKeys(right = getString(R.string.soft_key_system)) else SoftKeys()
    }

    override fun onSoftKey(key: SoftKey): Boolean {
        if (key != SoftKey.RIGHT) {
            return false
        }
        open { SystemScreens.open(it, Intent(Settings.ACTION_SETTINGS)) }
        return true
    }

    private fun bindTiles(view: View) {
        wifiTile = bindTile(view, R.id.tile_wifi, { open(SystemScreens::openWifi) }) { open(SystemScreens::openWirelessSettings) }
        bluetoothTile = bindTile(view, R.id.tile_bluetooth, ::toggleBluetooth) { open(SystemScreens::openBluetooth) }
        bindTile(view, R.id.tile_hotspot, { open(SystemScreens::openHotspot) }) { open(SystemScreens::openTethering) }
        soundTile = bindTile(view, R.id.tile_sound, ::cycleRingerMode) { open(SystemScreens::openSound) }
        dndTile = bindTile(view, R.id.tile_dnd, ::toggleDoNotDisturb) { open(SystemScreens::openDoNotDisturb) }
        bindTile(view, R.id.tile_timer, ::pickTimer) { open(SystemScreens::showTimers) }
    }

    private fun bindTile(view: View, @IdRes id: Int, onPress: () -> Unit, onHold: () -> Unit): QuickTileView {
        val tile = view.findViewById<QuickTileView>(id)
        tile.bind(onPress, onHold)
        return tile
    }

    private fun open(screen: (Context) -> Boolean) {
        if (!screen(requireContext())) {
            toast(R.string.settings_open_failed)
        }
    }

    private fun renderTiles() {
        if (view == null) {
            return
        }
        show(wifiTile, R.string.quick_tile_wifi, QuickTileLooks.wifi(watcher.wifiEnabled()))
        show(bluetoothTile, R.string.quick_tile_bluetooth, QuickTileLooks.bluetooth(watcher.bluetoothState(), watcher.bluetoothAudioConnected()))
        show(soundTile, R.string.quick_tile_sound, QuickTileLooks.sound(watcher.audio.ringerMode))
        show(dndTile, R.string.quick_tile_dnd, QuickTileLooks.doNotDisturb(watcher.notifications.currentInterruptionFilter))
    }

    private fun show(tile: ImageView, @StringRes name: Int, look: TileLook) {
        tile.setImageResource(look.icon)
        tile.isActivated = look.isOn
        tile.contentDescription = getString(R.string.quick_tile_description, getString(name), getString(look.state))
    }

    private fun renderNotifications(state: NotificationState) {
        if (view != null) {
            notificationList.render(state.notifications, NotificationAccess.isEnabled(requireContext()))
        }
    }

    /** Android 13 and later refuse enable()/disable() from apps; Bluetooth settings is the only way there. */
    private fun toggleBluetooth() {
        val adapter = watcher.bluetooth ?: return toast(R.string.quick_toggle_bluetooth_unavailable)
        val switched = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && try {
            @Suppress("DEPRECATION")
            if (adapter.isEnabled) adapter.disable() else adapter.enable()
        } catch (_: SecurityException) {
            false
        }
        if (!switched) {
            open(SystemScreens::openBluetooth)
        }
        renderTiles()
    }

    private fun cycleRingerMode() {
        val audio = watcher.audio
        runCatching { audio.ringerMode = QuickTileLooks.nextRingerMode(audio.ringerMode) }
            .onFailure { toast(R.string.quick_toggle_sound_failed) }
        renderTiles()
    }

    /** Notification access normally includes Do not disturb access; without it, the access screen opens. */
    private fun toggleDoNotDisturb() {
        val notifications = watcher.notifications
        if (!notifications.isNotificationPolicyAccessGranted) {
            toast(R.string.quick_tile_dnd_access)
            open(SystemScreens::openDoNotDisturbAccess)
            return
        }
        runCatching { notifications.setInterruptionFilter(QuickTileLooks.nextInterruptionFilter(notifications.currentInterruptionFilter)) }
            .onFailure { toast(R.string.quick_tile_dnd_access) }
        renderTiles()
    }

    /** The picker can outlive this page (e.g. Home pressed while it is open), so its callback uses the activity. */
    private fun pickTimer() {
        val context = requireContext()
        val settings = SettingsRepository(context)
        TimerPickerDialog(context, settings.getTimerMinutes()) { minutes ->
            settings.setTimerMinutes(minutes)
            val started = SystemScreens.startTimer(context, minutes)
            val message = if (started) context.getString(R.string.timer_started, minutes) else context.getString(R.string.timer_failed)
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }.show()
    }

    private fun toast(@StringRes message: Int) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }
}
