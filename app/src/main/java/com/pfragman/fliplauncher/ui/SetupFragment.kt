package com.pfragman.fliplauncher.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.AttrRes
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.keys.KeyAction
import com.pfragman.fliplauncher.keys.KeyMappingStore
import com.pfragman.fliplauncher.keys.KeyMappings
import com.pfragman.fliplauncher.keys.KeyPress
import com.pfragman.fliplauncher.keys.KeySlot
import com.pfragman.fliplauncher.keys.PhoneKeys
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.notifications.NotificationAccess
import com.pfragman.fliplauncher.setup.KeyChoice
import com.pfragman.fliplauncher.setup.SetupKeys
import com.pfragman.fliplauncher.setup.SetupStage
import com.pfragman.fliplauncher.setup.SetupStore
import com.pfragman.fliplauncher.ui.settings.KeyLabels

/**
 * The first-start setup: each key pressed teaches one thing and sets it up at the same time. The
 * first three screens take the next key as their answer, the map opens the launcher's real pages
 * ([MainActivity] shows a tip on them and comes back here), and the rest is two things to allow and
 * something to read. Back goes one screen back and keeps what was done.
 */
class SetupFragment : Fragment(R.layout.fragment_setup), ModifierKeyPage, PageNavigationHandler {
    private lateinit var setup: SetupStore
    private lateinit var settings: SettingsRepository
    private lateinit var keyStore: KeyMappingStore
    private lateinit var labels: KeyLabels
    private lateinit var root: View
    private lateinit var noteView: TextView
    private lateinit var homeRow: SettingsItemView
    private lateinit var notificationsRow: SettingsItemView
    private lateinit var tiles: List<SetupMapTile>
    private val present by lazy { PhoneKeys.present() }

    private var stage = SetupStage.WELCOME
    private var askedForKey: Int? = null
    private var listening = false
    private var note: String? = null
    private var homeAskedAtMs = 0L

    private val homeQuestion = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        // Refused without anything on screen: some phones never ask, so their own settings have to do.
        val unseen = SystemClock.uptimeMillis() - homeAskedAtMs < UNSEEN_MS
        if (result.resultCode != Activity.RESULT_OK && unseen && !HomeApp.isDefault(requireContext())) {
            HomeApp.openSettings(requireContext())
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val context = requireContext()
        setup = SetupStore(context)
        settings = SettingsRepository(context)
        keyStore = KeyMappingStore(context)
        labels = KeyLabels(context, keyStore, settings::getModifierKeyMap)
        root = view
        noteView = view.findViewById(R.id.setup_note)
        homeRow = view.findViewById<SettingsItemView>(R.id.setup_home).also { it.onWindow = true }
        notificationsRow = view.findViewById<SettingsItemView>(R.id.setup_notifications).also { it.onWindow = true }
        tiles = TILES.map { (id, keyCode) -> SetupMapTile(view.findViewById(id), keyCode) }
        root.setOnKeyListener { _, keyCode, event -> onRootKey(keyCode, event) }
        homeRow.setOnClickListener { askForHome() }
        notificationsRow.setOnClickListener {
            launcher()?.cancelKeyCapture()
            SystemScreens.open(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        stage = setup.stage() ?: SetupStage.WELCOME
    }

    override fun onResume() {
        super.onResume()
        render(note)
        focusStage()
        // The first focus request can land before the page is attached; repeat it once laid out.
        root.post { if (view != null) focusStage() }
        listen()
    }

    override fun onPause() {
        stopListening()
        super.onPause()
    }

    // ---- Going from screen to screen

    private fun goTo(next: SetupStage, note: String? = null) {
        stopListening()
        stage = next
        askedForKey = null
        launcher()?.setSetupStage(next)
        render(note)
        focusStage()
        launcher()?.refreshModifierKeys()
        listen()
    }

    private fun goOn() {
        val next = stage.next()
        if (next != null) goTo(next) else launcher()?.finishSetup()
    }

    override fun handleBack(): Boolean {
        stage.previous()?.let { goTo(it) }
        return true
    }

    override fun allowsEdgeExit(): Boolean = false

    // ---- The three keys

    private fun listen() {
        val asking = stage
        if (!isResumed || !asking.asksForKey) {
            return
        }
        listening = true
        launcher()?.captureNextKey(onPhoneReacted = { onPhoneReacted(asking, it) }) { keyCode ->
            if (listening) onAnswer(keyCode)
        }
    }

    private fun stopListening() {
        // Cancelling answers with null, which would otherwise count as Back.
        listening = false
        if (stage.asksForKey) launcher()?.stopWaitingForKey()
    }

    private fun onAnswer(keyCode: Int?) {
        if (keyCode == null) {
            if (stage.previous() != null) handleBack() else listen()
            return
        }
        val map = settings.getModifierKeyMap()
        val choice = when (stage) {
            SetupStage.LEFT_KEY -> SetupKeys.modifier(map, ModifierKey.LEFT, keyCode)
            SetupStage.RIGHT_KEY -> SetupKeys.modifier(map, ModifierKey.RIGHT, keyCode)
            else -> SetupKeys.select(map, keyCode, present, askedForKey)
        }
        askedForKey = keyCode
        when (choice) {
            is KeyChoice.Take -> {
                // It arrived, so it is ours, unless the phone opens something in the next moment.
                if (labels.canRename(keyCode)) keyStore.setPhoneKey(keyCode, false)
                settings.setModifierKeyMap(choice.map)
                goOn()
            }
            KeyChoice.Skip -> goOn()
            KeyChoice.Taken -> askAgain(if (stage == SetupStage.WELCOME) R.string.setup_not_middle else R.string.key_taken)
            KeyChoice.OtherSide -> askAgain(R.string.setup_key_other_side)
            KeyChoice.AskAgain -> askAgain(R.string.setup_not_middle_again)
        }
    }

    private fun askAgain(@StringRes note: Int) {
        showNote(getString(note))
        listen()
    }

    /** The phone did something of its own for the key pressed on [asked], maybe a moment after it was taken. */
    private fun onPhoneReacted(asked: SetupStage, keyCode: Int?) {
        if (view == null) {
            return
        }
        if (keyCode != null && labels.canRename(keyCode)) {
            keyStore.setPhoneKey(keyCode, true)
            settings.setModifierKeyMap(ModifierKeyRoles.without(settings.getModifierKeyMap(), keyCode))
            goTo(asked, getString(R.string.setup_phone_key))
        } else if (stage.asksForKey) {
            askAgain(R.string.setup_phone_opened)
        }
    }

    // ---- The map, and the screens to read

    private fun onRootKey(keyCode: Int, event: KeyEvent): Boolean {
        if (stage.asksForKey || keyCode == KeyEvent.KEYCODE_BACK || stage == SetupStage.ALLOW) {
            return false
        }
        val isCenter = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
        val known = isCenter || KeyMappings.types(keyCode) || keyCode in OTHER_KEYS
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) {
            return known
        }
        // From here on, nothing that happens is the phone's answer to a key pressed before.
        launcher()?.cancelKeyCapture()
        when {
            stage == SetupStage.LOOK_AROUND -> lookAt(if (isCenter) KeyEvent.KEYCODE_DPAD_CENTER else keyCode)
            isCenter -> goOn()
        }
        return known
    }

    /** Opens the place this key leads to on home. What lies outside the launcher is only told, so nobody gets lost. */
    private fun lookAt(keyCode: Int) {
        if (KeyMappings.types(keyCode)) {
            showNote(getString(R.string.setup_digits))
            return
        }
        if (tiles.none { it.keyCode == keyCode }) {
            if (keyCode == KeyEvent.KEYCODE_CALL) showNote(getString(R.string.setup_call_key))
            return
        }
        setup.setSeen(keyCode)
        launcher()?.refreshModifierKeys()
        val action = actionOf(keyCode)
        if (action is KeyAction.Page) {
            launcher()?.navigateTo(action.page)
            return
        }
        renderMap()
        val opensNothing = action == null || action == KeyAction.Nothing
        showNote(
            if (opensNothing) getString(R.string.setup_opens_nothing, labels.name(keyCode))
            else getString(R.string.setup_opens, labels.name(keyCode), labels.action(action))
        )
    }

    private fun actionOf(keyCode: Int): KeyAction? = keyStore.load().actionFor(KeySlot(keyCode, KeyPress.TAP))

    // ---- Two things to allow

    private fun askForHome() {
        launcher()?.cancelKeyCapture()
        val question = HomeApp.question(requireContext())
        if (question == null || HomeApp.isDefault(requireContext())) {
            HomeApp.openSettings(requireContext())
            return
        }
        homeAskedAtMs = SystemClock.uptimeMillis()
        runCatching { homeQuestion.launch(question) }.onFailure { HomeApp.openSettings(requireContext()) }
    }

    private fun isAllAllowed(): Boolean = HomeApp.isDefault(requireContext()) && NotificationAccess.isEnabled(requireContext())

    // ---- What is on screen

    private fun render(note: String? = null) {
        val onMap = stage == SetupStage.LOOK_AROUND || stage == SetupStage.CHEAT_SHEET
        root.findViewById<View>(R.id.setup_window).isVisible = !onMap
        root.findViewById<View>(R.id.setup_map).isVisible = onMap
        if (onMap) {
            renderMap()
        } else {
            renderWindow()
        }
        showNote(note)
    }

    private fun renderWindow() {
        val window = root.findViewById<View>(R.id.setup_window)
        val title = when (stage) {
            SetupStage.WELCOME -> R.string.setup_welcome_title
            SetupStage.ALLOW -> R.string.setup_allow_title
            SetupStage.ABOUT -> R.string.setup_about_title
            else -> R.string.setup_modifier_title
        }
        showTitle(window, getString(title), getString(R.string.setup_step, stepOf(stage), STEPS))
        window.findViewById<View>(R.id.setup_arrows).isVisible = stage == SetupStage.WELCOME
        window.findViewById<View>(R.id.setup_allow_list).isVisible = stage == SetupStage.ALLOW
        val message = when (stage) {
            SetupStage.WELCOME -> R.string.setup_welcome
            SetupStage.LEFT_KEY -> R.string.setup_left
            SetupStage.RIGHT_KEY -> R.string.setup_right
            SetupStage.ALLOW -> R.string.setup_allow
            else -> R.string.setup_about
        }
        window.findViewById<TextView>(R.id.setup_message).text = resources.getText(message)
        if (stage == SetupStage.ALLOW) {
            homeRow.setValue(doneOrToDo(HomeApp.isDefault(requireContext())))
            notificationsRow.setValue(doneOrToDo(NotificationAccess.isEnabled(requireContext())))
        }
    }

    private fun doneOrToDo(done: Boolean): String = getString(if (done) R.string.settings_setup_done else R.string.setup_to_do)

    private fun renderMap() {
        val isCheatSheet = stage == SetupStage.CHEAT_SHEET
        val seen = seenTiles()
        val map = root.findViewById<View>(R.id.setup_map)
        val note = if (isCheatSheet) null else getString(R.string.setup_step, seen.size, tiles.size)
        showTitle(map, getString(if (isCheatSheet) R.string.setup_ready_title else R.string.setup_look_title), note)
        tiles.forEach { tile ->
            val action = actionOf(tile.keyCode)
            tile.show(nameOf(action), iconOf(action), isSeen = !isCheatSheet && tile in seen, isSmall = isCheatSheet)
        }
        val hint = when {
            isCheatSheet -> R.string.setup_ready
            seen.size == tiles.size -> R.string.setup_look_all
            seen.isNotEmpty() -> R.string.setup_look_more
            else -> R.string.setup_look
        }
        map.findViewById<TextView>(R.id.setup_map_hint).text = resources.getText(hint)
    }

    private fun seenTiles(): List<SetupMapTile> = setup.seenKeys().let { seen -> tiles.filter { it.keyCode in seen } }

    /** The map names pages in full; elsewhere they have shorter names. */
    private fun nameOf(action: KeyAction?): String = when (action) {
        KeyAction.Page(LauncherPageId.SETTINGS) -> getString(R.string.setup_place_settings)
        KeyAction.Page(LauncherPageId.QUICK_TOGGLES) -> getString(R.string.setup_place_quick)
        KeyAction.Page(LauncherPageId.APP_DRAWER) -> getString(R.string.setup_place_apps)
        else -> labels.action(action)
    }

    @AttrRes
    private fun iconOf(action: KeyAction?): Int? = when (action) {
        KeyAction.Page(LauncherPageId.SETTINGS) -> R.attr.themeIconSettings
        KeyAction.Page(LauncherPageId.QUICK_TOGGLES) -> R.attr.themeIconQuickSettings
        KeyAction.Page(LauncherPageId.APP_DRAWER) -> R.attr.themeIconApps
        KeyAction.Page(LauncherPageId.FAVORITES) -> R.attr.themeIconFavorites
        KeyAction.Page(LauncherPageId.SPEED_DIAL) -> R.attr.themeIconCalls
        KeyAction.Contacts -> R.attr.themeIconContacts
        else -> null
    }

    private fun showTitle(window: View, title: String, note: String?) {
        window.findViewById<TextView>(R.id.window_title).text = title
        window.findViewById<TextView>(R.id.window_title_note).apply {
            text = note
            isVisible = note != null
        }
    }

    /** On the map a note takes the place of the hint; in a window it stands below the text. */
    private fun showNote(note: String?) {
        this.note = note
        if (root.findViewById<View>(R.id.setup_map).isVisible) {
            if (note != null) root.findViewById<TextView>(R.id.setup_map_hint).text = note
            return
        }
        noteView.text = note
        noteView.isVisible = note != null
    }

    /** The page itself holds the focus, except where there are lines to choose from. */
    private fun focusStage() {
        root.isFocusable = stage != SetupStage.ALLOW
        if (stage != SetupStage.ALLOW) {
            root.requestFocus()
        } else if (!homeRow.isFocused && !notificationsRow.isFocused) {
            (if (HomeApp.isDefault(requireContext())) notificationsRow else homeRow).requestFocus()
        }
    }

    override fun modifierKeys(): ModifierKeys {
        if (!isAdded || view == null) {
            return ModifierKeys()
        }
        return when (stage) {
            SetupStage.WELCOME -> ModifierKeys()
            SetupStage.LEFT_KEY -> ModifierKeys(left = getString(R.string.setup_this_one))
            SetupStage.RIGHT_KEY -> ModifierKeys(right = getString(R.string.setup_this_one))
            SetupStage.LOOK_AROUND -> ModifierKeys(right = getString(if (seenTiles().size == tiles.size) R.string.modifier_key_next else R.string.modifier_key_skip))
            SetupStage.ALLOW -> ModifierKeys(right = getString(if (isAllAllowed()) R.string.modifier_key_next else R.string.modifier_key_later))
            SetupStage.ABOUT -> ModifierKeys(right = getString(R.string.modifier_key_next))
            SetupStage.CHEAT_SHEET -> ModifierKeys(right = getString(R.string.modifier_key_done))
        }
    }

    override fun onModifierKey(key: ModifierKey): Boolean {
        if (key != ModifierKey.RIGHT || stage.asksForKey) {
            return false
        }
        launcher()?.cancelKeyCapture()
        goOn()
        return true
    }

    private fun launcher(): MainActivity? = activity as? MainActivity

    private companion object {
        const val STEPS = 5
        const val UNSEEN_MS = 700L

        val TILES = listOf(
            R.id.setup_tile_up to KeyEvent.KEYCODE_DPAD_UP,
            R.id.setup_tile_left to KeyEvent.KEYCODE_DPAD_LEFT,
            R.id.setup_tile_center to KeyEvent.KEYCODE_DPAD_CENTER,
            R.id.setup_tile_right to KeyEvent.KEYCODE_DPAD_RIGHT,
            R.id.setup_tile_down to KeyEvent.KEYCODE_DPAD_DOWN
        )

        /** Keys that would do something of their own if the page let them through. */
        val OTHER_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_CALL, KeyEvent.KEYCODE_CAMERA
        )

        /** The two modifier keys are one step, and the cheat sheet comes after the last. */
        fun stepOf(stage: SetupStage): Int = if (stage <= SetupStage.LEFT_KEY) stage.ordinal + 1 else stage.ordinal
    }
}
