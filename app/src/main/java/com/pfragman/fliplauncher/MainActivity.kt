package com.pfragman.fliplauncher

import android.app.Dialog
import android.content.Intent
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
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.RecyclerView
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.keys.HomeKeys
import com.pfragman.fliplauncher.keys.KeyAction
import com.pfragman.fliplauncher.keys.KeyActionRunner
import com.pfragman.fliplauncher.keys.KeyLearner
import com.pfragman.fliplauncher.keys.KeySlot
import com.pfragman.fliplauncher.keys.ModifierKeyCodes
import com.pfragman.fliplauncher.keys.ModifierKeyMap
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.navigation.NavigationPolicy
import com.pfragman.fliplauncher.notifications.CallCommands
import com.pfragman.fliplauncher.notifications.NotificationActionType
import com.pfragman.fliplauncher.setup.SetupStage
import com.pfragman.fliplauncher.setup.SetupTour
import com.pfragman.fliplauncher.theme.LauncherTheme
import com.pfragman.fliplauncher.timer.LauncherTimer
import com.pfragman.fliplauncher.timer.TimerAlertActivity
import com.pfragman.fliplauncher.timer.TimerState
import com.pfragman.fliplauncher.ui.AlphabetRailAdapter
import com.pfragman.fliplauncher.ui.AppDrawerAdapter
import com.pfragman.fliplauncher.ui.AppDrawerFragment
import com.pfragman.fliplauncher.ui.AppListWarmUp
import com.pfragman.fliplauncher.ui.FavoritesFragment
import com.pfragman.fliplauncher.ui.LauncherHost
import com.pfragman.fliplauncher.ui.MainPageFragment
import com.pfragman.fliplauncher.ui.ModifierKeyBar
import com.pfragman.fliplauncher.ui.ModifierKeyPage
import com.pfragman.fliplauncher.ui.ModifierKeys
import com.pfragman.fliplauncher.ui.OpenPopups
import com.pfragman.fliplauncher.ui.PageNavigationHandler
import com.pfragman.fliplauncher.ui.QuickTogglesFragment
import com.pfragman.fliplauncher.ui.SettingsFragment
import com.pfragman.fliplauncher.ui.SetupFragment
import com.pfragman.fliplauncher.ui.SpeedDialFragment
import com.pfragman.fliplauncher.ui.SystemBars
import com.pfragman.fliplauncher.wallpaper.WallpaperBackdrop
import com.pfragman.fliplauncher.wallpaper.WallpaperController

class MainActivity : AppCompatActivity(), LauncherHost {
    private var currentPage: LauncherPageId = LauncherPageId.MAIN
    private lateinit var wallpaperView: ImageView
    private lateinit var wallpaperController: WallpaperController
    private lateinit var modifierKeyBar: ModifierKeyBar
    private val settingsRepository by lazy { SettingsRepository(this) }

    override val appListRows by lazy {
        RecyclerView.RecycledViewPool().apply {
            setMaxRecycledViews(AppDrawerAdapter.VIEW_TYPE, MAX_KEPT_ROWS)
            setMaxRecycledViews(AlphabetRailAdapter.VIEW_TYPE, MAX_KEPT_LETTERS)
        }
    }

    override var favoritePickSlot: Int? = null
        private set
    private var favoriteFocusSlot: Int? = null
    private var favoriteReturnToEdit = false
    override var keyPickSlot: KeySlot? = null
        private set
    private var endedKeyPick: LauncherHost.EndedKeyPick? = null

    private lateinit var popups: OpenPopups
    private lateinit var tour: SetupTour
    private val keyLearner = KeyLearner()
    private val keyActions = KeyActionRunner(this, ::navigateTo)
    private val homeKeys = HomeKeys(this, keyActions) { if (currentPage == LauncherPageId.MAIN) homePage() else null }

    private var answeredWithKey = false

    /** When the screen last lost the front; far in the past once something else covered it. */
    private var pausedAtMs = NOT_PAUSED

    /** True when the key being learned in Settings may be what brought the last new intent. */
    private var pausedWhileLearning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LauncherTheme.applyTo(this)
        setContentView(R.layout.activity_main)
        SystemBars.drawBehind(window)
        padPagesForSystemBars()
        tour = SetupTour(this, findViewById(R.id.tour_tip))
        setupWallpaper()
        setupModifierKeyBar()
        popups = OpenPopups(findViewById(R.id.content_column), findViewById(R.id.popup_dim), modifierKeyBar)
        registerBackHandler()
        AppListWarmUp.start(this)

        if (savedInstanceState == null) {
            showPage(LauncherPageId.MAIN)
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
            popups.forgetClosed()
            refreshModifierKeys()
            popups.dimBehind()
        } else {
            homeKeys.reset()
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
            return homeKeys.onKeyEvent(center) || super.dispatchKeyEvent(center)
        }
        if (homeKeys.onKeyEvent(event)) {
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

    private fun isKeptBySetup(event: KeyEvent, map: ModifierKeyMap): Boolean {
        val keyCode = if (ModifierKeyCodes.isRemappedCenter(event.keyCode, map)) KeyEvent.KEYCODE_DPAD_CENTER else event.keyCode
        val isAction = ModifierKeyCodes.modifierKeyFor(event.keyCode, map) != null
        return tour.keeps(event, keyCode, isAction, currentPage, picksFavorite = favoritePickSlot != null)
    }

    /** Every way a page opens another app ends here, so while looking around nothing opens. */
    @Suppress("DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        if (tour.isLookingAt(currentPage) && intent.component?.packageName != packageName) {
            tour.onAppBlocked(currentPage, picksFavorite = favoritePickSlot != null)
            return
        }
        super.startActivityForResult(intent, requestCode, options)
    }

    override fun setSetupStage(stage: SetupStage) = tour.goTo(stage)

    override fun startSetup() {
        tour.start()
        showPage(LauncherPageId.MAIN)
    }

    override fun finishSetup() {
        tour.finish()
        showPage(LauncherPageId.MAIN)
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
        popups.dismissAll()
        if (currentPage != LauncherPageId.MAIN && currentPage != LauncherPageId.SETUP) {
            showPage(LauncherPageId.MAIN)
        }
    }

    private fun homePage(): MainPageFragment? = supportFragmentManager.findFragmentByTag(LauncherPageId.MAIN.tag) as? MainPageFragment

    override fun captureNextKey(onPhoneReacted: ((Int?) -> Unit)?, onCaptured: (Int?) -> Unit) {
        keyLearner.start(onPhoneReacted, onCaptured)
    }

    override fun cancelKeyCapture() = keyLearner.cancel()

    override fun stopWaitingForKey() = keyLearner.stopWaiting()

    override fun setModifierKeyOverride(popup: Dialog, keys: ModifierKeys?) {
        popups.set(popup, keys)
        refreshModifierKeys()
        popups.dimBehind()
    }

    override fun refreshModifierKeys() {
        if (!::popups.isInitialized) {
            return
        }
        tour.showTip(currentPage, picksFavorite = favoritePickSlot != null)
        if (currentPage == LauncherPageId.MAIN) {
            modifierKeyBar.visibility = View.GONE
            return
        }
        modifierKeyBar.visibility = View.VISIBLE
        modifierKeyBar.show(popups.modifierKeys() ?: (currentPageFragment() as? ModifierKeyPage)?.modifierKeys() ?: ModifierKeys())
    }

    override fun navigateTo(page: LauncherPageId) {
        showPage(page)
    }

    override fun pickAppForFavoriteSlot(slot: Int, fromEditMode: Boolean) {
        favoriteReturnToEdit = fromEditMode
        showPage(LauncherPageId.APP_DRAWER)
        favoritePickSlot = slot
        refreshModifierKeys()
    }

    override fun endFavoritePick() {
        favoriteFocusSlot = favoritePickSlot
        favoritePickSlot = null
        showPage(LauncherPageId.FAVORITES)
    }

    override fun pickAppForKey(slot: KeySlot) {
        showPage(LauncherPageId.APP_DRAWER)
        keyPickSlot = slot
        refreshModifierKeys()
    }

    override fun endKeyPick(componentKey: String?) {
        val slot = keyPickSlot ?: return
        if (componentKey != null) {
            homeKeys.setAction(slot, KeyAction.App(componentKey))
        }
        endedKeyPick = LauncherHost.EndedKeyPick(slot, picked = componentKey != null)
        showPage(LauncherPageId.SETTINGS)
    }

    override fun takeEndedKeyPick(): LauncherHost.EndedKeyPick? = endedKeyPick.also { endedKeyPick = null }

    override fun takeFavoriteFocusSlot(): Int? = favoriteFocusSlot.also { favoriteFocusSlot = null }

    override fun takeFavoriteReturnToEdit(): Boolean = favoriteReturnToEdit.also { favoriteReturnToEdit = false }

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

    override fun refreshWallpaper() {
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
     * and the other keys do what they are built to do; the keypad is handled in [HomeKeys].
     * Other pages get the key themselves.
     */
    private fun handleDedicatedKey(keyCode: Int, event: KeyEvent): Boolean {
        if (event.repeatCount > 0 || homeKeys.isPhoneKey(keyCode)) {
            return false
        }
        if (keyCode != KeyEvent.KEYCODE_CAMERA && currentPage != LauncherPageId.MAIN) {
            return currentPageHandler()?.handleKey(keyCode) == true
        }
        // Center acts only on the empty home screen, which takes that key itself.
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            return false
        }
        return homeKeys.tap(keyCode)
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
            val mainFragment = homePage()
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
        showPage(LauncherPageId.MAIN)
        return true
    }

    private fun currentPageHandler(): PageNavigationHandler? = currentPageFragment() as? PageNavigationHandler

    private fun handleDirectionalNavigationFallback(keyCode: Int): Boolean {
        if (currentPage == LauncherPageId.MAIN) {
            if (homePage()?.handleDirectionKey(keyCode) == true) {
                return true
            }
            // From Answer to Decline and back; past the last thing on screen, the key does its own job.
            return !hasFocusableTargetInDirection(keyCode) && homeKeys.tap(keyCode)
        }

        if (hasFocusableTargetInDirection(keyCode)) {
            return false
        }
        if (currentPageHandler()?.allowsEdgeExit() == false) {
            return true
        }

        if (!NavigationPolicy.leadsHome(currentPage, keyCode)) {
            return false
        }
        showPage(LauncherPageId.MAIN)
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
    private fun showPage(wanted: LauncherPageId) {
        // Until setup is finished, everything that leads home leads back to it.
        val page = if (wanted == LauncherPageId.MAIN && tour.stage != null) LauncherPageId.SETUP else wanted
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

        // Any page change other than the pick itself ends picking an app.
        favoritePickSlot = null
        keyPickSlot = null
        tour.onPageChanged()
        transaction.commitNow()
        currentPage = page
        updateWallpaperVisibility(page)
        refreshModifierKeys()
    }

    private fun ensureCurrentPageVisible() {
        if (currentPageFragment() == null) {
            showPage(currentPage)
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