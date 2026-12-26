package com.pfragman.fliplauncher.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.KeyEvent
import android.view.View
import android.widget.ScrollView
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
import com.pfragman.fliplauncher.keys.ModifierKey
import com.pfragman.fliplauncher.keys.ModifierKeyRoles
import com.pfragman.fliplauncher.keys.PhoneKeys
import com.pfragman.fliplauncher.keys.isCenterKey
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.notifications.NotificationAccess
import com.pfragman.fliplauncher.setup.KeyChoice
import com.pfragman.fliplauncher.setup.OwnAddress
import com.pfragman.fliplauncher.setup.SetupJokes
import com.pfragman.fliplauncher.setup.SetupKeys
import com.pfragman.fliplauncher.setup.SetupStage
import com.pfragman.fliplauncher.setup.SetupStore
import com.pfragman.fliplauncher.ui.settings.KeyLabels
import java.time.LocalTime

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
    private lateinit var scrollView: ScrollView
    private lateinit var homeRow: SettingsItemView
    private lateinit var notificationsRow: SettingsItemView
    private lateinit var tiles: List<SetupMapTile>
    private val present by lazy { PhoneKeys.present() }

    private var stage = SetupStage.WELCOME
    private var skippedLeft = false

    /** Until then the right key's screen takes no key; null while nobody has to wait. */
    private var waitUntilMs: Long? = null
    private val waitTick = Runnable { showWait() }

    /** True while the answer to the last wrong press stays for a moment before setup goes on. */
    private var goingOn = false
    private val goOnTick = Runnable { goTo(SetupStage.LEFT_KEY) }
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
        scrollView = view.findViewById(R.id.setup_scroll)
        scrollView.setOnScrollChangeListener { _, _, _, _, _ -> showCounter() }
        // Whether the text fits is known only once it is laid out.
        scrollView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> scrollView.post { if (this.view != null) showCounter() } }
        homeRow = view.findViewById<SettingsItemView>(R.id.setup_home).also { it.onWindow = true }
        notificationsRow = view.findViewById<SettingsItemView>(R.id.setup_notifications).also { it.onWindow = true }
        tiles = TILES.map { (id, keyCode) -> SetupMapTile(view.findViewById(id), keyCode) }
        root.setOnKeyListener { _, keyCode, event -> onRootKey(keyCode, event) }
        homeRow.setOnClickListener { askForHome() }
        notificationsRow.setOnClickListener {
            launcher?.cancelKeyCapture()
            SystemScreens.open(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        stage = setup.stage() ?: SetupStage.WELCOME
        waitUntilMs = setup.waitUntilMs()?.coerceAtMost(System.currentTimeMillis() + SetupJokes.WAIT_MS)
        if (waitUntilMs != null) note = waitText()
    }

    override fun onResume() {
        super.onResume()
        render(note)
        focusStage()
        // The first focus request can land before the page is attached; repeat it once laid out.
        root.post { if (view != null) focusStage() }
        listen()
        showWait()
        if (goingOn) root.postDelayed(goOnTick, SetupJokes.NICE_MS)
    }

    override fun onPause() {
        root.removeCallbacks(waitTick)
        root.removeCallbacks(goOnTick)
        stopListening()
        super.onPause()
    }

    // ---- Going from screen to screen

    private fun goTo(next: SetupStage, note: String? = null) {
        stopListening()
        stage = next
        skippedLeft = false
        goingOn = false
        launcher?.setSetupStage(next)
        render(note)
        focusStage()
        launcher?.refreshModifierKeys()
        listen()
    }

    private fun goOn() {
        val next = stage.next()
        if (next != null) goTo(next) else launcher?.finishSetup()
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
        launcher?.captureNextKey(onPhoneReacted = { onPhoneReacted(asking, it) }) { keyCode ->
            if (listening) onAnswer(keyCode)
        }
    }

    private fun stopListening() {
        // Cancelling answers with null, which would otherwise count as Back.
        listening = false
        if (stage.asksForKey) launcher?.stopWaitingForKey()
    }

    private fun onAnswer(keyCode: Int?) {
        if (waitUntilMs != null || goingOn) {
            listen() // Every key ends here until the time is up.
            return
        }
        if (keyCode == null) {
            if (stage == SetupStage.WELCOME) onWrongPress() else handleBack()
            return
        }
        // Arrows can't be modifier keys, so they are free to scroll a text that does not fit.
        if (stage != SetupStage.WELCOME && isTextCut() && scroll(keyCode)) {
            listen()
            return
        }
        val map = settings.getModifierKeyMap()
        val choice = when (stage) {
            SetupStage.LEFT_KEY -> SetupKeys.modifier(map, ModifierKey.LEFT, keyCode)
            SetupStage.RIGHT_KEY -> SetupKeys.modifier(map, ModifierKey.RIGHT, keyCode)
            else -> SetupKeys.select(map, keyCode, present)
        }
        when (choice) {
            is KeyChoice.Take -> {
                // It arrived, so it is ours, unless the phone opens something in the next moment.
                if (labels.canRename(keyCode)) keyStore.setPhoneKey(keyCode, false)
                settings.setModifierKeyMap(choice.map)
                goOn()
            }
            KeyChoice.Skip -> onCenterInstead()
            KeyChoice.Taken -> if (stage == SetupStage.WELCOME) onWrongPress() else askAgain(R.string.key_taken)
            KeyChoice.OtherSide -> askAgain(R.string.setup_key_other_side)
        }
    }

    private fun onWrongPress() {
        val count = setup.addWrongPress()
        val answer = SetupJokes.answer(count)
        goingOn = count >= SetupJokes.NICE
        askAgain(answer)
        if (goingOn) root.postDelayed(goOnTick, SetupJokes.NICE_MS)
    }

    /**
     * The middle key where a modifier key was asked for. On a phone without a free key it is the way
     * on: for the left one at the second press, for the right one after a wait.
     */
    private fun onCenterInstead() {
        if (stage == SetupStage.RIGHT_KEY) {
            waitUntilMs = (System.currentTimeMillis() + SetupJokes.WAIT_MS).also(setup::setWaitUntil)
            render(waitText())
            launcher?.refreshModifierKeys()
            listen()
            showWait()
        } else if (skippedLeft) {
            goOn()
        } else {
            skippedLeft = true
            askAgain(if (SetupJokes.hasSeenDots(setup.wrongPresses())) R.string.setup_center_again else R.string.key_taken)
        }
    }

    /** Counts down, and goes on when the time is up. */
    private fun showWait() {
        val left = (waitUntilMs ?: return) - System.currentTimeMillis()
        if (left <= 0) {
            waitUntilMs = null
            setup.setWaitUntil(null)
            goOn()
            return
        }
        showCounter()
        root.postDelayed(waitTick, (left - 1) % MS_PER_SECOND + 1)
    }

    private fun waitText(): String =
        OwnAddress.find(requireContext())?.let { getString(R.string.setup_wait, it) } ?: getString(R.string.setup_wait_no_address)

    private fun askAgain(@StringRes note: Int) {
        showNote(getString(note))
        listen()
    }

    /** The phone did something of its own for the key pressed on [asked], maybe a moment after it was taken. */
    private fun onPhoneReacted(asked: SetupStage, keyCode: Int?) {
        if (view == null) {
            return
        }
        if (waitUntilMs != null || goingOn) {
            listen()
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
        val isCenter = isCenterKey(keyCode)
        val known = isCenter || KeyMappings.types(keyCode) || keyCode in OTHER_KEYS
        val scrolls = stage == SetupStage.ABOUT && !isCenter
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0 && !scrolls) {
            return known
        }
        // From here on, nothing that happens is the phone's answer to a key pressed before.
        launcher?.cancelKeyCapture()
        when {
            stage == SetupStage.LOOK_AROUND -> lookAt(if (isCenter) KeyEvent.KEYCODE_DPAD_CENTER else keyCode)
            isCenter -> goOn()
            else -> scroll(keyCode)
        }
        return known
    }

    /** Up and Down move through a long text; false for every other key. */
    private fun scroll(keyCode: Int): Boolean {
        val direction = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> -1
            KeyEvent.KEYCODE_DPAD_DOWN -> 1
            else -> return false
        }
        scrollView.smoothScrollBy(0, direction * scrollView.height / 2)
        return true
    }

    private fun isTextCut(): Boolean = scrollView.isShown && (scrollView.canScrollVertically(1) || scrollView.canScrollVertically(-1))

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
        launcher?.refreshModifierKeys()
        val action = actionOf(keyCode)
        if (action is KeyAction.Page) {
            launcher?.navigateTo(action.page)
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
        launcher?.cancelKeyCapture()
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
        window.findViewById<View>(R.id.setup_dpad).isVisible = stage == SetupStage.WELCOME
        window.findViewById<View>(R.id.setup_allow_list).isVisible = stage == SetupStage.ALLOW
        val message = when (stage) {
            SetupStage.WELCOME -> R.string.setup_welcome
            SetupStage.LEFT_KEY -> R.string.setup_left
            SetupStage.RIGHT_KEY -> R.string.setup_right
            SetupStage.ALLOW -> R.string.setup_allow
            else -> R.string.setup_about
        }
        window.findViewById<TextView>(R.id.setup_message).text = if (stage == SetupStage.ABOUT) {
            TextUtils.concat(resources.getText(message), " ", getString(SetupJokes.goodbye(LocalTime.now().hour)))
        } else {
            resources.getText(message)
        }
        scrollView.isVisible = waitUntilMs == null // Its question can wait, too.
        scrollView.scrollTo(0, 0)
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
        showCounter()
    }

    /** The line below: how long there is still to wait, the wrong presses, or that the text goes on. */
    private fun showCounter() {
        val wrong = setup.wrongPresses()
        val wait = waitUntilMs
        val text = when {
            wait != null -> getString(R.string.setup_wait_left, (wait - System.currentTimeMillis() + MS_PER_SECOND - 1) / MS_PER_SECOND)
            stage == SetupStage.WELCOME && wrong > 0 -> getString(R.string.setup_wrong_count, wrong)
            isTextCut() -> getString(if (scrollView.canScrollVertically(1)) R.string.setup_more_down else R.string.setup_more_up)
            else -> null
        }
        root.findViewById<TextView>(R.id.setup_counter).apply {
            if (this.text.toString() != text.orEmpty()) this.text = text
            isVisible = text != null
        }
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
            SetupStage.RIGHT_KEY -> if (waitUntilMs != null) ModifierKeys() else ModifierKeys(right = getString(R.string.setup_this_one))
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
        launcher?.cancelKeyCapture()
        goOn()
        return true
    }

    private companion object {
        const val STEPS = 5
        const val UNSEEN_MS = 700L
        const val MS_PER_SECOND = 1000L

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
