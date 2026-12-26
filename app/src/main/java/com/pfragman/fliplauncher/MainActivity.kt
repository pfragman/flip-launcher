package com.pfragman.fliplauncher

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.provider.ContactsContract
import android.provider.MediaStore
import com.pfragman.fliplauncher.navigation.HomeKeys
import android.graphics.drawable.ColorDrawable
import android.view.KeyEvent
import android.view.WindowManager
import android.os.Bundle
import android.os.PowerManager
import android.view.FocusFinder
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.activity.addCallback
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.RecyclerView
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.navigation.NavigationPolicy
import com.pfragman.fliplauncher.ui.AlphabetRailAdapter
import com.pfragman.fliplauncher.ui.AppDrawerAdapter
import com.pfragman.fliplauncher.ui.AppDrawerFragment
import com.pfragman.fliplauncher.ui.AppListWarmUp
import com.pfragman.fliplauncher.ui.FavoritesFragment
import com.pfragman.fliplauncher.ui.MainPageFragment
import com.pfragman.fliplauncher.ui.PageNavigationHandler
import com.pfragman.fliplauncher.ui.QuickTogglesFragment
import com.pfragman.fliplauncher.ui.SettingsFragment
import com.pfragman.fliplauncher.ui.SpeedDialFragment
import com.pfragman.fliplauncher.ui.SoftKeyBar
import com.pfragman.fliplauncher.ui.SoftKeyCodes
import com.pfragman.fliplauncher.ui.SoftKeyPage
import com.pfragman.fliplauncher.ui.SoftKeys
import com.pfragman.fliplauncher.ui.SystemBars
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.wallpaper.WallpaperBackdrop
import com.pfragman.fliplauncher.wallpaper.WallpaperController

class MainActivity : AppCompatActivity() {
    private var currentPage: LauncherPageId = LauncherPageId.MAIN
    private lateinit var wallpaperView: ImageView
    private lateinit var wallpaperController: WallpaperController
    private lateinit var softKeyBar: SoftKeyBar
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
    private var softKeyOverride: SoftKeys? = null
    private var keyCapture: ((Int?) -> Unit)? = null
    private var swallowUpKeyCode: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        SystemBars.drawBehind(window)
        padPagesForSystemBars()
        setupWallpaper()
        setupSoftKeyBar()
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
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Other apps and system dialogs can reset the bars; restore them whenever we are back.
        if (hasFocus) {
            SystemBars.drawBehind(window)
            setSoftKeyOverride(null)
        }
    }

    /** Wallpaper and scrim stay full screen; only the pages and the soft-key bar move clear of the system bars. */
    private fun padPagesForSystemBars() {
        val pages = findViewById<View>(R.id.content_column)
        ViewCompat.setOnApplyWindowInsetsListener(pages) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private fun setupSoftKeyBar() {
        softKeyBar = findViewById(R.id.soft_key_bar)
        // Labels can depend on the focused item (Add or Remove), so follow focus moves.
        window.decorView.viewTreeObserver.addOnGlobalFocusChangeListener { _, _ -> refreshSoftKeys() }
    }

    /**
     * Keys are routed before any view sees them: a key being learned in Settings is captured,
     * a remapped center key is delivered as DPAD_CENTER, and soft keys act on the current page
     * everywhere except home.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (captureKey(event)) {
            return true
        }
        val map = settingsRepository.getSoftKeyMap()
        if (SoftKeyCodes.isRemappedCenter(event.keyCode, map)) {
            return super.dispatchKeyEvent(
                KeyEvent(event.downTime, event.eventTime, event.action, KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount)
            )
        }
        val softKey = SoftKeyCodes.softKeyFor(event.keyCode, map)
        if (softKey == null || currentPage == LauncherPageId.MAIN) {
            return super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            (currentPageFragment() as? SoftKeyPage)?.onSoftKey(softKey)
            refreshSoftKeys()
        }
        return true
    }

    /** Settings asks for the next key the user presses; Back cancels. The key's release is swallowed too. */
    fun captureNextKey(onCaptured: (Int?) -> Unit) {
        keyCapture = onCaptured
    }

    fun cancelKeyCapture() {
        keyCapture?.invoke(null)
        keyCapture = null
    }

    private fun captureKey(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP && event.keyCode == swallowUpKeyCode) {
            swallowUpKeyCode = null
            return true
        }
        val capture = keyCapture ?: return false
        if (event.action != KeyEvent.ACTION_DOWN) {
            return true
        }
        keyCapture = null
        swallowUpKeyCode = event.keyCode
        capture(if (event.keyCode == KeyEvent.KEYCODE_BACK) null else event.keyCode)
        return true
    }

    /** A popup shows its own labels (e.g. Close) while it is open. */
    fun setSoftKeyOverride(keys: SoftKeys?) {
        softKeyOverride = keys
        refreshSoftKeys()
    }

    fun refreshSoftKeys() {
        if (!::softKeyBar.isInitialized) {
            return
        }
        if (currentPage == LauncherPageId.MAIN) {
            softKeyBar.visibility = View.GONE
            return
        }
        softKeyBar.visibility = View.VISIBLE
        softKeyBar.show(softKeyOverride ?: (currentPageFragment() as? SoftKeyPage)?.softKeys() ?: SoftKeys())
    }

    fun navigateTo(page: LauncherPageId) {
        showPage(page, addToBackStack = false)
    }

    /** Opens the app list so the app chosen next goes into favorites slot [slot]. */
    fun pickAppForFavoriteSlot(slot: Int, fromEditMode: Boolean = false) {
        favoriteReturnToEdit = fromEditMode
        showPage(LauncherPageId.APP_DRAWER, addToBackStack = false)
        favoritePickSlot = slot
        refreshSoftKeys()
    }

    /** Leaves picking, chosen or cancelled, and returns to favorites with that slot focused. */
    fun endFavoritePick() {
        favoriteFocusSlot = favoritePickSlot
        favoritePickSlot = null
        showPage(LauncherPageId.FAVORITES, addToBackStack = false)
    }

    fun takeFavoriteFocusSlot(): Int? = favoriteFocusSlot.also { favoriteFocusSlot = null }

    /** True once after a pick that was started from the favorites edit mode. */
    fun takeFavoriteReturnToEdit(): Boolean = favoriteReturnToEdit.also { favoriteReturnToEdit = false }

    private fun currentPageFragment(): Fragment? = supportFragmentManager.findFragmentByTag(currentPage.tag)

    override fun onPause() {
        wallpaperController.stop()
        super.onPause()
    }

    /** Out of sight: an "On open" folder changes its picture now, so home already shows the new one. */
    override fun onStop() {
        wallpaperController.onHidden(screenOff = !getSystemService(PowerManager::class.java).isInteractive)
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
        wallpaperController.refresh()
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
     * The camera key opens the camera from every page. On home, the pick-up key opens the call
     * favorites and a keypad key opens the dialer with that digit already typed; the dialer then
     * has the keys, so the rest of the number goes to it. Other pages get the key themselves.
     */
    private fun handleDedicatedKey(keyCode: Int, event: KeyEvent): Boolean {
        if (event.repeatCount > 0) {
            return false
        }
        if (keyCode == KeyEvent.KEYCODE_CAMERA) {
            return startOutside(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        }
        if (currentPage != LauncherPageId.MAIN) {
            return currentPageHandler()?.handleKey(keyCode) == true
        }
        if (keyCode == KeyEvent.KEYCODE_CALL) {
            showPage(LauncherPageId.SPEED_DIAL, addToBackStack = false)
            return true
        }
        val digits = HomeKeys.dialText(keyCode) ?: return false
        return startOutside(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", digits, null)))
    }

    /** DOWN on home with nothing below to move to opens the phone book, as the key's print says. */
    private fun openContacts(): Boolean {
        return startOutside(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI))
    }

    private fun startOutside(intent: Intent): Boolean {
        return runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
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
            if (mainFragment.handleCallDeclineKey()) {
                return true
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
                return !hasFocusableTargetInDirection(keyCode) && openContacts()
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
    private fun showPage(page: LauncherPageId, addToBackStack: Boolean) {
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

        // Any page change other than the pick itself ends picking a favorite.
        favoritePickSlot = null
        transaction.commitNow()
        currentPage = page
        updateWallpaperVisibility(page)
        refreshSoftKeys()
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
        }

    private fun fromName(name: String?): LauncherPageId {
        return LauncherPageId.entries.firstOrNull { it.name == name } ?: LauncherPageId.MAIN
    }

    companion object {
        private const val KEY_CURRENT_PAGE = "key_current_page"

        /** A little more than one screen of app rows, and every letter the rail can show. */
        private const val MAX_KEPT_ROWS = 18
        private const val MAX_KEPT_LETTERS = 28
    }
}