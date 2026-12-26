package com.pfragman.fliplauncher.ui

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.notifications.NotificationAccess
import com.pfragman.fliplauncher.notifications.NotificationBridge
import com.pfragman.fliplauncher.notifications.NotificationState
import com.pfragman.fliplauncher.timer.LauncherTimer
import com.pfragman.fliplauncher.timer.TimerState

/**
 * The page left of home, like a phone's pulled-down shade, drawn as small grey windows: a
 * controls window of six buttons on top, one window per notification below. Center on a button
 * switches it, or opens the phone's page for it where Android lets no app switch it (Wi-Fi).
 * Holding center opens its settings (see [QuickTileView]). Keys 1-6 press the buttons in the order
 * they are shown, from anywhere on the page. Left modifier key clears the focused notification.
 */
class QuickTogglesFragment : Fragment(R.layout.fragment_quick_toggles), ModifierKeyPage, PageNavigationHandler {
    private lateinit var watcher: QuickSettingsWatcher
    private lateinit var notificationList: NotificationListSection

    private lateinit var wifiTile: QuickTileView
    private lateinit var bluetoothTile: QuickTileView
    private lateinit var hotspotTile: QuickTileView
    private lateinit var soundTile: QuickTileView
    private lateinit var dndTile: QuickTileView
    private lateinit var timerTile: QuickTileView
    private lateinit var timerWindow: TimerWindow
    private val notifyPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    /** All buttons as shown, left to right and top to bottom; key 1 presses the first. */
    private var tilesInOrder: List<QuickTileView> = emptyList()

    private val notificationListener: (NotificationState) -> Unit = { renderNotifications(it) }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        watcher = QuickSettingsWatcher(requireContext(), ::renderTiles)
        bindTiles(view)
        val controls = view.findViewById<View>(R.id.quick_tiles)
        controls.findViewById<TextView>(R.id.window_title).setText(R.string.quick_tiles_title)
        notificationList = NotificationListSection(
            view.findViewById(R.id.notification_list),
            AppLabels(requireContext()),
            onEmptied = { soundTile.requestFocus() },
            onFocusMoved = { (activity as? MainActivity)?.refreshModifierKeys() }
        )
        timerWindow = TimerWindow(
            view.findViewById(R.id.timer_card),
            onChanged = ::showTimerState,
            onGone = { timerTile.requestFocus() }
        )
        // The page opens on the newest notification; the controls are one or two presses up.
        wifiTile.post {
            if (this.view != null && !notificationList.focusFirst()) {
                wifiTile.requestFocus()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        watcher.start()
        timerWindow.start()
        NotificationBridge.addListener(notificationListener)
        renderTiles()
        renderNotifications(NotificationBridge.getLastState())
    }

    override fun onStop() {
        NotificationBridge.removeListener(notificationListener)
        watcher.stop()
        timerWindow.stop()
        super.onStop()
    }

    override fun modifierKeys(): ModifierKeys {
        if (!isAdded || view == null) {
            return ModifierKeys()
        }
        val clear = getString(R.string.modifier_key_clear).takeIf { notificationList.canClearFocused() }
        return ModifierKeys(left = clear)
    }

    override fun onModifierKey(key: ModifierKey): Boolean =
        key == ModifierKey.LEFT && view != null && notificationList.clearFocused()

    override fun handleBack(): Boolean = false

    /** Focus stays where it is, so a number pressed on a notification does not lose the place in the list. */
    override fun handleKey(keyCode: Int): Boolean {
        val tile = FavoriteKeys.slotForKey(keyCode)?.let(tilesInOrder::getOrNull) ?: return false
        return tile.performClick()
    }

    private fun bindTiles(view: View) {
        wifiTile = bindTile(view, R.id.tile_wifi, { open(SystemScreens::openWifi) }) { open(SystemScreens::openWirelessSettings) }
        bluetoothTile = bindTile(view, R.id.tile_bluetooth, ::toggleBluetooth) { open(SystemScreens::openBluetooth) }
        hotspotTile = bindTile(view, R.id.tile_hotspot, ::toggleHotspot) { open(SystemScreens::openHotspot) }
        soundTile = bindTile(view, R.id.tile_sound, ::cycleRingerMode) { open(SystemScreens::openSound) }
        dndTile = bindTile(view, R.id.tile_dnd, ::toggleDoNotDisturb) { open(SystemScreens::openDoNotDisturb) }
        timerTile = bindTile(view, R.id.tile_timer, ::pickTimer) { open(SystemScreens::showTimers) }
        tilesInOrder = listOf(wifiTile, bluetoothTile, hotspotTile, soundTile, dndTile, timerTile)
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
        show(hotspotTile, R.string.quick_tile_hotspot, QuickTileLooks.hotspot(Hotspot.isOn(requireContext())))
        // The sound button names its mode (Normal, Vibrate, Silent), since off alone would not say which.
        val sound = QuickTileLooks.sound(watcher.audio.ringerMode)
        show(soundTile, R.string.quick_tile_sound, sound, label = sound.state)
        val dnd = QuickTileLooks.doNotDisturb(watcher.notifications.currentInterruptionFilter)
        show(dndTile, R.string.quick_tile_dnd, dnd, label = R.string.quick_tile_dnd_short)
    }

    private fun show(tile: QuickTileView, @StringRes name: Int, look: TileLook, @StringRes label: Int = name) {
        tile.show(look.icon, getString(label), look.isOn)
        tile.contentDescription = getString(R.string.quick_tile_description, getString(name), getString(look.state))
    }

    private fun showTimerState(state: TimerState?) {
        timerTile.show(R.drawable.ic_qs_timer, getString(R.string.quick_tile_timer), isOn = state != null)
        // Its buttons stand to the right, so from the left DOWN would jump past them to a notification.
        val below = when (state?.phase) {
            null -> View.NO_ID
            TimerState.Phase.RINGING -> R.id.timer_card_cancel
            else -> R.id.timer_card_pause
        }
        listOf(soundTile, dndTile, timerTile).forEach { it.nextFocusDownId = below }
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

    /** Needs "Modify system settings"; a phone that still refuses gets its hotspot page instead. */
    private fun toggleHotspot() {
        val context = requireContext()
        if (!Hotspot.isAllowed(context)) {
            toast(R.string.quick_tile_hotspot_access)
            open(SystemScreens::openWriteSettingsAccess)
            return
        }
        if (Hotspot.isOn(context)) {
            if (!Hotspot.stop(context)) open(SystemScreens::openHotspot)
        } else {
            // The answer can take seconds; by then the user may have left the page.
            Hotspot.start(context) { if (isResumed) open(SystemScreens::openHotspot) }
        }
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
        TimerListDialog(context, settings.getTimerMinutes()) { minutes ->
            settings.setTimerMinutes(minutes)
            LauncherTimer.start(context, minutes)
            askToNotify()
        }.show()
    }

    /** Android 13 and later show the ringing timer only if the user allows notifications. */
    private fun askToNotify() {
        if (isAdded && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun toast(@StringRes message: Int) {
        ShortMessage.show(requireContext(), message)
    }
}
