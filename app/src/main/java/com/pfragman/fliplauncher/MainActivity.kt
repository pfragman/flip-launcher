package com.pfragman.fliplauncher

import android.app.Dialog
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.view.FocusFinder
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.RecyclerView
import com.pfragman.fliplauncher.data.FavoritesRepository
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.keys.KeyAction
import com.pfragman.fliplauncher.keys.KeyActionRunner
import com.pfragman.fliplauncher.keys.KeyLearner
import com.pfragman.fliplauncher.keys.KeyMappingStore
import com.pfragman.fliplauncher.keys.KeyMappings
import com.pfragman.fliplauncher.keys.KeyPress
import com.pfragman.fliplauncher.keys.KeyPressTracker
import com.pfragman.fliplauncher.keys.KeySlot
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.navigation.NavigationPolicy
import com.pfragman.fliplauncher.notifications.CallCommands
import com.pfragman.fliplauncher.notifications.NotificationActionType
import com.pfragman.fliplauncher.setup.SetupStage
import com.pfragman.fliplauncher.setup.SetupStore
import com.pfragman.fliplauncher.setup.TourTips
import com.pfragman.fliplauncher.theme.LauncherTheme
import com.pfragman.fliplauncher.timer.LauncherTimer
import com.pfragman.fliplauncher.timer.TimerAlertActivity
import com.pfragman.fliplauncher.timer.TimerState
import com.pfragman.fliplauncher.ui.AlphabetRailAdapter
import com.pfragman.fliplauncher.ui.AppDrawerAdapter
import com.pfragman.fliplauncher.ui.AppDrawerFragment
import com.pfragman.fliplauncher.ui.AppListWarmUp
import com.pfragman.fliplauncher.ui.FavoritesFragment
import com.pfragman.fliplauncher.ui.LauncherPopup
import com.pfragman.fliplauncher.ui.MainPageFragment
import com.pfragman.fliplauncher.ui.ModifierKeyBar
import com.pfragman.fliplauncher.ui.ModifierKeyCodes
import com.pfragman.fliplauncher.ui.ModifierKeyMap
import com.pfragman.fliplauncher.ui.ModifierKeyPage
import com.pfragman.fliplauncher.ui.ModifierKeys
import com.pfragman.fliplauncher.ui.PageNavigationHandler
import com.pfragman.fliplauncher.ui.QuickTogglesFragment
import com.pfragman.fliplauncher.ui.SettingsFragment
import com.pfragman.fliplauncher.ui.SetupFragment
import com.pfragman.fliplauncher.ui.SpeedDialFragment
import com.pfragman.fliplauncher.ui.SystemBars
import com.pfragman.fliplauncher.wallpaper.WallpaperBackdrop
import com.pfragman.fliplauncher.wallpaper.WallpaperController

class MainActivity : AppCompatActivity() {
    private var currentPage: LauncherPageId = LauncherPageId.MAIN
    private lateinit var wallpaperView: ImageView
    private lateinit var wallpaperController: WallpaperController
    private lateinit var modifierKeyBar: ModifierKeyBar
    private val settingsRepository by lazy { SettingsRepository(this) }

    /** The app list's row and letter views, kept between visits so opening it does not inflate them again. */
    val appListRows by lazy {
        RecyclerView.RecycledViewPool().apply {
            setMaxRecycledViews(AppDrawerAdapter.VIEW_TYPE, MAX_KEPT_ROWS)
            setMaxRecycledViews(AlphabetRailAdapter.VIEW_TYPE, MAX_KEPT_LETTERS)
        }
    }

    /** Set while the app list is open to choose an app for this favorites slot. */
    var favoritePickSlot: Int? = null
        private set
    private var favoriteFocusSlot: Int? = null
    private var favoriteReturnToEdit = false

    /** What each open popup puts on the bar; the one opened last counts. */
    private val modifierKeyOverrides = linkedMapOf<Dialog, ModifierKeys>()

    /** Set while the app list is open to choose the app this key opens. */
    var keyPickSlot: KeySlot? = null
        private set
    private var endedKeyPick: EndedKeyPick? = null
    private val keyLearner = KeyLearner()
    private val keyPresses = KeyPressTracker()
    private val keyActions = KeyActionRunner(this)
    private val keyStore by lazy { KeyMappingStore(this).also { it.addListener(keyStoreListener) } }
    private var keyMappings: KeyMappings? = null

    private var answeredWithKey = false

    private val setupStore by lazy { SetupStore(this) }

    /** Null once setup is finished. Until then its page stands in for home. */
    private var setupStage: SetupStage? = null

    /** True once the user did what the tip on this page says. */
    private var tourTried = false

    /** True after a key that setup does not let through. */
    private var tourBlocked = false

    /** When the screen last lost the front; far in the past once something else covered it. */
    private var pausedAtMs = NOT_PAUSED

    /** True when the key being learned in Settings may be what brought the last new intent. */
    private var pausedWhileLearning = false

    /** A field, because the preferences hold their listeners only weakly. */
    private val keyStoreListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> keyMappings = null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LauncherTheme.applyTo(this)
        setContentView(R.layout.activity_main)
        SystemBars.drawBehind(window)
        padPagesForSystemBars()
        setupStage = setupStore.stage()
        setupWallpaper()
        setupModifierKeyBar()
        registerBackHandler()
        AppListWarmUp.start(this)

        if (savedInstanceState == null) {
            showPage(LauncherPageId.MAIN, addToBackStack = false)
        } else {
            currentPage = fromName(
                savedInstanceState.getString(KEY_CURRENT_PAGE)
            )
            ensureCurrentPageVisible()
            updateWallpaperVisibility(currentPage)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_CURRENT_PAGE, currentPage.name)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        // Waking the phone resumes us without a focus change, so the bars are restored here too.
        SystemBars.drawBehind(window)
        ensureCurrentPageVisible()
        wallpaperController.start()
        showRingingTimer()
    }

    /** Android shows a ringing timer over another app only as a small notice; coming home brings its window. */
    private fun showRingingTimer() {
        LauncherTimer.restore(this)
        if (LauncherTimer.state(this)?.phase == TimerState.Phase.RINGING) {
            startActivity(TimerAlertActivity.intent(this))
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Other apps and system dialogs can reset the bars; restore them whenever we are back.
        if (hasFocus) {
            SystemBars.drawBehind(window)
            // Going from one popup to the next can give us focus in between; the new one stays.
            modifierKeyOverrides.keys.removeAll { !it.isShowing }
            refreshModifierKeys()
            dimBehindPopups()
        } else {
            keyPresses.reset()
            if (isPhoneAwake()) keyLearner.onFocusLost()
        }
    }

    /** Wallpaper and scrim stay full screen; only the pages and the modifier key bar move clear of the system bars. */
    private fun padPagesForSystemBars() {
        val pages = findViewById<View>(R.id.content_column)
        ViewCompat.setOnApplyWindowInsetsListener(pages) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private fun setupModifierKeyBar() {
        modifierKeyBar = findViewById(R.id.modifier_key_bar)
        // Labels can depend on the focused item (Add or Remove), so follow focus moves.
        window.decorView.viewTreeObserver.addOnGlobalFocusChangeListener { _, _ -> refreshModifierKeys() }
    }

    /**
     * Keys are routed before any view sees them: a key being learned in Settings is captured,
     * a remapped center key is delivered as DPAD_CENTER, keys the user gave another meaning act on
     * home, and modifier keys act on the current page everywhere except home.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (keyLearner.onKeyEvent(event)) {
            return true
        }
        if (event.keyCode == KeyEvent.KEYCODE_CALL && answerWithPickUpKey(event)) {
            return true
        }
        val map = settingsRepository.getModifierKeyMap()
        if (isKeptBySetup(event, map)) {
            return true
        }
        if (ModifierKeyCodes.isRemappedCenter(event.keyCode, map)) {
            val center = KeyEvent(event.downTime, event.eventTime, event.action, KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount)
            return handleMappedKey(center) || super.dispatchKeyEvent(center)
        }
        if (handleMappedKey(event)) {
            return true
        }
        val modifierKey = ModifierKeyCodes.modifierKeyFor(event.keyCode, map)
        if (modifierKey == null || currentPage == LauncherPageId.MAIN) {
            return super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            (currentPageFragment() as? ModifierKeyPage)?.onModifierKey(modifierKey)
            refreshModifierKeys()
        }
        return true
    }

    /** True on a real page while setup only shows it. */
    private fun isLookingAround(): Boolean =
        setupStage == SetupStage.LOOK_AROUND && currentPage != LauncherPageId.SETUP && currentPage != LauncherPageId.MAIN

    /** True when setup keeps this key from the page; the tip then says so, until a key that works. */
    private fun isKeptBySetup(event: KeyEvent, map: ModifierKeyMap): Boolean {
        if (!isLookingAround()) {
            return false
        }
        val keyCode = if (ModifierKeyCodes.isRemappedCenter(event.keyCode, map)) KeyEvent.KEYCODE_DPAD_CENTER else event.keyCode
        val isAction = ModifierKeyCodes.modifierKeyFor(event.keyCode, map) != null
        val allowed = TourTips.allows(currentPage, keyCode, isAction, picksFavorite = favoritePickSlot != null)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            tourBlocked = !allowed
            tourTried = tourTried || allowed && TourTips.isTry(currentPage, keyCode)
            refreshTourTip()
        }
        return !allowed
    }

    /** Every way a page opens another app ends here, so while looking around nothing opens. */
    @Suppress("DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        if (isLookingAround() && intent.component?.packageName != packageName) {
            tourBlocked = true
            refreshTourTip()
            return
        }
        super.startActivityForResult(intent, requestCode, options)
    }

    /** One line above the modifier keys on the pages opened from setup. */
    private fun refreshTourTip() {
        val tipView = findViewById<TextView>(R.id.tour_tip)
        val tip = if (isLookingAround()) {
            val tried = if (currentPage == LauncherPageId.FAVORITES) hasFavorite() else tourTried
            if (tourBlocked) R.string.tour_not_now else TourTips.tip(currentPage, tried, picksFavorite = favoritePickSlot != null)
        } else {
            null
        }
        tipView.isVisible = tip != null
        if (tip != null) tipView.setText(tip)
    }

    private fun hasFavorite(): Boolean = FavoritesRepository(this).getSlots().any { it != null }

    /** Setup went on to this screen; it opens there again after a restart. */
    fun setSetupStage(stage: SetupStage) {
        setupStage = stage
        setupStore.goTo(stage)
    }

    /** Shows the whole setup again, from Settings. */
    fun startSetup() {
        setupStore.start()
        setupStage = setupStore.stage()
        showPage(LauncherPageId.MAIN, addToBackStack = false)
    }

    fun finishSetup() {
        setupStore.finish()
        setupStage = null
        showPage(LauncherPageId.MAIN, addToBackStack = false)
    }

    /** On any page, the pick-up key answers an app's call that is ringing. The rest of that press does nothing else. */
    private fun answerWithPickUpKey(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            answeredWithKey = CallCommands.canAnswer() && CallCommands.run(NotificationActionType.ANSWER)
        }
        return answeredWithKey
    }

    /**
     * Android never hands the end key to apps. On phones where it goes to the home screen, we get
     * that as a new intent; when home is already in front it can only mean the call on it.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val wasInFront = SystemClock.uptimeMillis() - pausedAtMs < NEW_INTENT_PAUSE_MS
        if (!intent.hasCategory(Intent.CATEGORY_HOME)) {
            return
        }
        if (wasInFront && CallCommands.canDecline()) {
            CallCommands.run(NotificationActionType.DECLINE)
        } else if (!pausedWhileLearning) {
            goHome()
        }
    }

    /** The Home key always leads to the home page, also from a page or popup that was left open. */
    private fun goHome() {
        modifierKeyOverrides.keys.toList().forEach { it.dismiss() }
        if (currentPage != LauncherPageId.MAIN && currentPage != LauncherPageId.SETUP) {
            showPage(LauncherPageId.MAIN, addToBackStack = false)
        }
    }

    /**
     * Keys with a meaning the user chose and the keypad, on home only. A key stays ours until its release, so the
     * page it opened does not get the rest of the press. Keys the phone answers itself do nothing here.
     */
    private fun handleMappedKey(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val owned = keyPresses.owns(keyCode)
        if (event.action == KeyEvent.ACTION_UP) {
            val press = keyPresses.onUp(keyCode)
            if (press != null && !event.isCanceled) runMapped(KeySlot(keyCode, press))
            return owned
        }
        if (event.action != KeyEvent.ACTION_DOWN) {
            return false
        }
        if (event.repeatCount > 0) {
            keyPresses.onDown(keyCode, event.repeatCount, waitsForHold = false)?.let { runMapped(KeySlot(keyCode, it)) }
            return owned
        }
        if (currentPage != LauncherPageId.MAIN) {
            return false
        }
        val mappings = mappings()
        val types = KeyMappings.types(keyCode)
        if (!(mappings.isChanged(keyCode) || types) || homePage()?.needsKey(keyCode) != false) {
            return false
        }
        if (keyStore.isPhoneKey(keyCode)) {
            return true
        }
        keyPresses.onDown(keyCode, 0, mappings.waitsForHold(keyCode), tapsOnRelease = types)?.let { runMapped(KeySlot(keyCode, it)) }
        return true
    }

    private fun runMapped(slot: KeySlot) {
        if (currentPage == LauncherPageId.MAIN) {
            mappings().actionFor(slot)?.let(keyActions::run)
        }
    }

    private fun mappings(): KeyMappings = keyMappings ?: keyStore.load().also { keyMappings = it }

    private fun homePage(): MainPageFragment? = supportFragmentManager.findFragmentByTag(LauncherPageId.MAIN.tag) as? MainPageFragment

    /**
     * Settings asks for the next key the user presses; Back cancels and gives null. [onPhoneReacted]
     * is told when the phone opened something for that key itself, with null when the key never got here.
     */
    fun captureNextKey(onPhoneReacted: ((Int?) -> Unit)? = null, onCaptured: (Int?) -> Unit) {
        keyLearner.start(onPhoneReacted, onCaptured)
    }

    /** Also called before Settings opens another app itself, so that is not taken for the phone's doing. */
    fun cancelKeyCapture() = keyLearner.cancel()

    /** The key asked for last is still watched, see [KeyLearner.stopWaiting]. */
    fun stopWaitingForKey() = keyLearner.stopWaiting()

    /** A popup shows its own labels (e.g. Close) while it is open, and all but it and the bar goes dark. */
    fun setModifierKeyOverride(popup: Dialog, keys: ModifierKeys?) {
        if (keys == null) modifierKeyOverrides.remove(popup) else modifierKeyOverrides[popup] = keys
        refreshModifierKeys()
        dimBehindPopups()
    }

    /** Darkens the page down to the modifier key bar, and any popup that has another one on top of it. */
    private fun dimBehindPopups() {
        val popups = modifierKeyOverrides.keys.toList()
        popups.forEachIndexed { index, popup -> LauncherPopup.setCovered(popup, index < popups.lastIndex) }
        val dim = findViewById<View>(R.id.popup_dim)
        val pages = findViewById<View>(R.id.content_column)
        dim.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            bottomMargin = if (modifierKeyBar.isVisible) pages.height - modifierKeyBar.top else 0
        }
        dim.isVisible = popups.isNotEmpty()
    }

    fun refreshModifierKeys() {
        if (!::modifierKeyBar.isInitialized) {
            return
        }
        refreshTourTip()
        if (currentPage == LauncherPageId.MAIN) {
            modifierKeyBar.visibility = View.GONE
            return
        }
        modifierKeyBar.visibility = View.VISIBLE
        modifierKeyBar.show(modifierKeyOverrides.values.lastOrNull() ?: (currentPageFragment() as? ModifierKeyPage)?.modifierKeys() ?: ModifierKeys())
    }

    fun navigateTo(page: LauncherPageId) {
        showPage(page, addToBackStack = false)
    }

    /** Opens the app list so the app chosen next goes into favorites slot [slot]. */
    fun pickAppForFavoriteSlot(slot: Int, fromEditMode: Boolean = false) {
        favoriteReturnToEdit = fromEditMode
        showPage(LauncherPageId.APP_DRAWER, addToBackStack = false)
        favoritePickSlot = slot
        refreshModifierKeys()
    }

    /** Leaves picking, chosen or cancelled, and returns to favorites with that slot focused. */
    fun endFavoritePick() {
        favoriteFocusSlot = favoritePickSlot
        favoritePickSlot = null
        showPage(LauncherPageId.FAVORITES, addToBackStack = false)
    }

    /** Opens the app list so the app chosen next is what [slot] opens. */
    fun pickAppForKey(slot: KeySlot) {
        showPage(LauncherPageId.APP_DRAWER, addToBackStack = false)
        keyPickSlot = slot
        refreshModifierKeys()
    }

    /** Leaves picking, with the chosen app or null when cancelled, and returns to that key's window in Settings. */
    fun endKeyPick(componentKey: String?) {
        val slot = keyPickSlot ?: return
        if (componentKey != null) {
            keyStore.set(slot, KeyAction.App(componentKey))
        }
        endedKeyPick = EndedKeyPick(slot, picked = componentKey != null)
        showPage(LauncherPageId.SETTINGS, addToBackStack = false)
    }

    class EndedKeyPick(val slot: KeySlot, val picked: Boolean)

    /** Where Settings should go on after the app list, once. */
    fun takeEndedKeyPick(): EndedKeyPick? = endedKeyPick.also { endedKeyPick = null }

    fun takeFavoriteFocusSlot(): Int? = favoriteFocusSlot.also { favoriteFocusSlot = null }

    /** True once after a pick that was started from the favorites edit mode. */
    fun takeFavoriteReturnToEdit(): Boolean = favoriteReturnToEdit.also { favoriteReturnToEdit = false }

    private fun currentPageFragment(): Fragment? = supportFragmentManager.findFragmentByTag(currentPage.tag)

    override fun onPause() {
        pausedAtMs = SystemClock.uptimeMillis()
        pausedWhileLearning = keyLearner.isBusy()
        // Closing the phone also covers us; only another screen coming up says something about a key.
        if (isPhoneAwake()) {
            keyLearner.onCovered()
        }
        wallpaperController.stop()
        super.onPause()
    }

    private fun isPhoneAwake(): Boolean = getSystemService(PowerManager::class.java).isInteractive

    /** Out of sight: an "On open" folder changes its picture now, so home already shows the new one. */
    override fun onStop() {
        pausedAtMs = NOT_PAUSED
        wallpaperController.onHidden(screenOff = !isPhoneAwake())
        super.onStop()
    }

    override fun onDestroy() {
        wallpaperController.release()
        super.onDestroy()
    }

    private fun setupWallpaper() {
        wallpaperView = findViewById(R.id.wallpaper_view)
        val windowBackground = window.decorView.background
        val seeThrough = ColorDrawable(Color.TRANSPARENT)
        wallpaperController = WallpaperController(this, wallpaperView, settingsRepository) { backdrop ->
            val wanted = when (backdrop) {
                WallpaperBackdrop.PLAIN -> windowBackground
                // A picture filling the screen hides the window background, so skip drawing it under every frame.
                WallpaperBackdrop.COVERED -> null
                WallpaperBackdrop.SYSTEM_WALLPAPER -> seeThrough
            }
            if (window.decorView.background !== wanted) {
                window.setBackgroundDrawable(wanted)
            }
            // Only ask the phone to draw its wallpaper behind us while it can actually be seen.
            val showWallpaper = if (backdrop == WallpaperBackdrop.SYSTEM_WALLPAPER) WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER else 0
            if (window.attributes.flags and WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER != showWallpaper) {
                window.setFlags(showWallpaper, WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            }
        }
    }

    /** Settings changed the picture or how it is shown; the page is see-through, so show it at once. */
    fun refreshWallpaper() {
        wallpaperController.refresh(relist = true)
    }

    /** The wallpaper stays visible on every page; pages other than home get a dark scrim over it. */
    private fun updateWallpaperVisibility(page: LauncherPageId) {
        wallpaperController.setPageScrim(
            if (page == LauncherPageId.MAIN) null else ContextCompat.getColor(this, R.color.page_scrim)
        )
        if (page == LauncherPageId.MAIN) {
            wallpaperController.refresh()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event?.action != KeyEvent.ACTION_DOWN) {
            return super.onKeyDown(keyCode, event)
        }

        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (handleDirectionalNavigationFallback(keyCode)) true else super.onKeyDown(keyCode, event)
            }
            else -> {
                if (handleFavoriteNumberKey(keyCode) || handleDedicatedKey(keyCode, event)) true else super.onKeyDown(keyCode, event)
            }
        }
    }

    /**
     * The camera key does the same on every page. On home, the pick-up key opens the call favorites
     * and the other keys do what they are built to do; the keypad is handled in [handleMappedKey].
     * Other pages get the key themselves.
     */
    private fun handleDedicatedKey(keyCode: Int, event: KeyEvent): Boolean {
        if (event.repeatCount > 0 || keyStore.isPhoneKey(keyCode)) {
            return false
        }
        if (keyCode != KeyEvent.KEYCODE_CAMERA && currentPage != LauncherPageId.MAIN) {
            return currentPageHandler()?.handleKey(keyCode) == true
        }
        // Center acts only on the empty home screen, which takes that key itself.
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            return false
        }
        return mappings().actionFor(KeySlot(keyCode, KeyPress.TAP))?.let(keyActions::run) == true
    }

    fun showFavoritesGrid() {
        showPage(NavigationPolicy.mainTargetForCenterKey(), addToBackStack = false)
    }

    private fun handleFavoriteNumberKey(keyCode: Int): Boolean {
        if (currentPage != LauncherPageId.FAVORITES) {
            return false
        }
        val favorites = supportFragmentManager.findFragmentByTag(LauncherPageId.FAVORITES.tag) as? FavoritesFragment
        return favorites?.handleNumberKey(keyCode) == true
    }

    private fun registerBackHandler() {
        // Owning back here means the launcher never finishes itself on BACK.
        onBackPressedDispatcher.addCallback(this) { handleBackToMain() }
    }

    private fun handleBackToMain(): Boolean {
        if (currentPage == LauncherPageId.MAIN) {
            val mainFragment = supportFragmentManager.findFragmentByTag("page_main") as? MainPageFragment
            if (mainFragment?.view == null) {
                return false
            }
            // Only while it rings: Back is pressed too easily to hang up a call that runs.
            if (CallCommands.isRinging()) {
                return CallCommands.run(NotificationActionType.DECLINE)
            }
            return mainFragment.returnToEmptyState()
        }

        if (currentPageHandler()?.handleBack() == true) {
            return true
        }
        showPage(LauncherPageId.MAIN, addToBackStack = false)
        return true
    }

    private fun currentPageHandler(): PageNavigationHandler? = currentPageFragment() as? PageNavigationHandler

    private fun handleDirectionalNavigationFallback(keyCode: Int): Boolean {
        if (currentPage == LauncherPageId.MAIN) {
            val mainFragment = supportFragmentManager.findFragmentByTag(LauncherPageId.MAIN.tag) as? MainPageFragment
            if (mainFragment?.handleDirectionKey(keyCode) == true) {
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                // With nothing below to move to, DOWN opens the phone book, as the key's print says.
                return !hasFocusableTargetInDirection(keyCode) && keyActions.run(KeyAction.Contacts)
            }
            if (hasFocusableTargetInDirection(keyCode)) {
                return false // From Answer to Decline and back.
            }
            val targetPage = NavigationPolicy.edgeFallbackForDirection(currentPage, keyCode) ?: return false
            showPage(targetPage, addToBackStack = false)
            return true
        }

        if (hasFocusableTargetInDirection(keyCode)) {
            return false
        }
        if (currentPageHandler()?.allowsEdgeExit() == false) {
            return true
        }

        val targetPage = NavigationPolicy.edgeFallbackForDirection(currentPage, keyCode) ?: return false
        showPage(targetPage, addToBackStack = false)
        return true
    }

    private fun hasFocusableTargetInDirection(keyCode: Int): Boolean {
        val direction = keyToFocusDirection(keyCode) ?: return false
        val root = findViewById<ViewGroup>(R.id.page_container) ?: return false
        // Nothing focused means there is nothing to move within the page.
        val focused = currentFocus ?: return false
        val nextFocusable = FocusFinder.getInstance().findNextFocus(root, focused, direction)
        return nextFocusable != null && nextFocusable != focused
    }

    private fun keyToFocusDirection(keyCode: Int): Int? {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> View.FOCUS_UP
            KeyEvent.KEYCODE_DPAD_DOWN -> View.FOCUS_DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> View.FOCUS_LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> View.FOCUS_RIGHT
            else -> null
        }
    }

    /**
     * Home stays added, hidden and paused, while another page is open, so going back to it does not
     * rebuild its views. Every other page is created for its visit and removed when the user leaves it.
     */
    private fun showPage(wanted: LauncherPageId, addToBackStack: Boolean) {
        // Until setup is finished, everything that leads home leads back to it.
        val page = if (wanted == LauncherPageId.MAIN && setupStage != null) LauncherPageId.SETUP else wanted
        val manager = supportFragmentManager
        val transaction = manager.beginTransaction().setReorderingAllowed(true)
        manager.fragments
            .filter { it.id == R.id.page_container && it.tag != page.tag && it.tag != LauncherPageId.MAIN.tag }
            .forEach { transaction.remove(it) }
        val home = manager.findFragmentByTag(LauncherPageId.MAIN.tag)
        if (page != LauncherPageId.MAIN && home != null) {
            transaction.hide(home).setMaxLifecycle(home, Lifecycle.State.STARTED)
        }
        val existing = manager.findFragmentByTag(page.tag)
        if (existing == null) {
            transaction.add(R.id.page_container, fragmentForPage(page), page.tag)
        } else if (page == LauncherPageId.MAIN) {
            transaction.show(existing).setMaxLifecycle(existing, Lifecycle.State.RESUMED)
        }

        if (addToBackStack) {
            transaction.addToBackStack(page.tag)
        }

        // Any page change other than the pick itself ends picking an app.
        favoritePickSlot = null
        keyPickSlot = null
        tourTried = false
        tourBlocked = false
        transaction.commitNow()
        currentPage = page
        updateWallpaperVisibility(page)
        refreshModifierKeys()
    }

    private fun ensureCurrentPageVisible() {
        if (currentPageFragment() == null) {
            showPage(currentPage, addToBackStack = false)
        }
    }

    private fun fragmentForPage(page: LauncherPageId): Fragment {
        return supportFragmentManager.findFragmentByTag(page.tag)
            ?: when (page) {
                LauncherPageId.MAIN -> MainPageFragment()
                LauncherPageId.SETTINGS -> SettingsFragment()
                LauncherPageId.FAVORITES -> FavoritesFragment()
                LauncherPageId.QUICK_TOGGLES -> QuickTogglesFragment()
                LauncherPageId.APP_DRAWER -> AppDrawerFragment()
                LauncherPageId.SPEED_DIAL -> SpeedDialFragment()
                LauncherPageId.SETUP -> SetupFragment()
            }
    }

    private val LauncherPageId.tag: String
        get() = when (this) {
            LauncherPageId.MAIN -> "page_main"
            LauncherPageId.SETTINGS -> "page_settings"
            LauncherPageId.FAVORITES -> "page_favorites"
            LauncherPageId.QUICK_TOGGLES -> "page_quick_toggles"
            LauncherPageId.APP_DRAWER -> "page_app_drawer"
            LauncherPageId.SPEED_DIAL -> "page_speed_dial"
            LauncherPageId.SETUP -> "page_setup"
        }

    private fun fromName(name: String?): LauncherPageId {
        return LauncherPageId.entries.firstOrNull { it.name == name } ?: LauncherPageId.MAIN
    }

    companion object {
        private const val KEY_CURRENT_PAGE = "key_current_page"

        /** A little more than one screen of app rows, and every letter the rail can show. */
        private const val MAX_KEPT_ROWS = 18
        private const val MAX_KEPT_LETTERS = 28

        /** A new intent for the screen in front pauses it for only a moment. */
        private const val NEW_INTENT_PAUSE_MS = 500L
        private const val NOT_PAUSED = -NEW_INTENT_PAUSE_MS
    }
}