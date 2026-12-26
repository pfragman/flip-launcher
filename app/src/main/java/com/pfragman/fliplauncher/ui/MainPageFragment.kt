package com.pfragman.fliplauncher.ui

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.session.MediaSessionManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.FocusFinder
import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.notifications.NotificationBridge
import com.pfragman.fliplauncher.notifications.NotificationState
import com.pfragman.fliplauncher.service.FlipNotificationListenerService

class MainPageFragment : Fragment(R.layout.fragment_main_page) {
    private lateinit var pageRoot: ViewGroup
    private lateinit var callWindow: CallWindow
    private lateinit var mediaWindow: MediaWindow
    private lateinit var homeClock: ClockView

    /**
     * A tap or mouse click puts Android in touch mode, and the first D-pad key after that is
     * normally swallowed to leave it again. Keeping focus on the page root (which may hold focus
     * in touch mode) means that first key works, so RIGHT opens the app drawer straight away.
     */
    private val touchModeListener = ViewTreeObserver.OnTouchModeChangeListener { inTouchMode ->
        // Home stays alive while hidden behind other pages; only act while it is the page in use.
        if (inTouchMode && isResumed && view != null) {
            pageRoot.requestFocus()
        }
    }
    private lateinit var settingsRepository: SettingsRepository

    private val clockTickReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (::homeClock.isInitialized) {
                homeClock.refresh()
            }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var appLabels: AppLabels
    private val mediaRefreshRunnable = object : Runnable {
        override fun run() {
            refreshMediaSummary()
            mainHandler.postDelayed(this, MEDIA_REFRESH_INTERVAL_MS)
        }
    }

    private val notificationListener: (NotificationState) -> Unit = { state ->
        if (view != null) {
            applyNotificationState(state)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bindViews(view)
        settingsRepository = SettingsRepository(requireContext())
        appLabels = AppLabels(requireContext())
        mediaWindow = MediaWindow(view.findViewById(R.id.media_card), appLabels)
        callWindow = CallWindow(view.findViewById(R.id.call_card), appLabels)
        setupHomeKeyHandling()
        windowTreeObserver().addOnTouchModeChangeListener(touchModeListener)
        renderDefaultStates()
    }

    override fun onDestroyView() {
        windowTreeObserver().takeIf { it.isAlive }?.removeOnTouchModeChangeListener(touchModeListener)
        super.onDestroyView()
    }

    /**
     * The window's observer rather than the page view's: by onDestroyView the page view is already
     * detached and hands out a different observer, so removing from it left every old home page leaked.
     */
    private fun windowTreeObserver(): ViewTreeObserver = requireActivity().window.decorView.viewTreeObserver

    override fun onResume() {
        super.onResume()
        // Coming back to the home screen always lands in the empty state, so center means favorites.
        returnToEmptyState()
        homeClock.apply(settingsRepository.getClockSettings())
        registerClockTicks()
        registerNotificationReceiver()
        applyNotificationState(NotificationBridge.getLastState())
        refreshMediaSummary()
        startMediaPolling()
    }

    override fun onPause() {
        stopMediaPolling()
        unregisterNotificationReceiver()
        unregisterClockTicks()
        super.onPause()
    }

    /** Clears any focused item so the next center press opens favorites. */
    fun returnToEmptyState(): Boolean {
        if (view == null || pageRoot.isFocused) {
            return false
        }
        return pageRoot.requestFocus()
    }

    private fun registerClockTicks() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(requireContext(), clockTickReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        homeClock.refresh()
    }

    private fun unregisterClockTicks() {
        runCatching { requireContext().unregisterReceiver(clockTickReceiver) }
    }

    /**
     * Directional keys on the home page before the activity's page switching:
     * DOWN from the empty state focuses the first item on screen, UP from the topmost item
     * returns to the empty state. Anything else is left to normal focus movement.
     */
    fun handleDirectionKey(keyCode: Int): Boolean {
        if (view == null) {
            return false
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> if (pageRoot.isFocused) focusFirstItem() else false
            KeyEvent.KEYCODE_DPAD_UP -> returnToEmptyStateIfTopmost()
            else -> false
        }
    }

    /** True while [keyCode] has a job on what home is showing, such as answering a call, whatever the user set it to. */
    fun needsKey(keyCode: Int): Boolean {
        if (view == null || keyCode !in MOVING_KEYS) {
            return false
        }
        val onItem = pageRoot.findFocus().let { it != null && it != pageRoot }
        return onItem || (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && firstItem() != null)
    }

    private fun firstItem(): View? = callWindow.firstButton()

    private fun focusFirstItem(): Boolean = firstItem()?.requestFocus() == true

    private fun returnToEmptyStateIfTopmost(): Boolean {
        val focused = view?.findFocus() ?: return false
        if (focused == pageRoot) {
            return false
        }
        // The activity treats UP on the home page as "open Settings", so move focus here instead.
        val above = FocusFinder.getInstance().findNextFocus(pageRoot, focused, View.FOCUS_UP)
        return (above ?: pageRoot).requestFocus()
    }

    private fun setupHomeKeyHandling() {
        pageRoot.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN && isCenterKey(keyCode)) {
                (activity as? MainActivity)?.showFavoritesGrid()
                true
            } else {
                false
            }
        }
    }

    private fun isCenterKey(keyCode: Int): Boolean {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
    }

    private fun ensureSomethingFocused() {
        if (view?.findFocus() == null) {
            pageRoot.requestFocus()
        }
    }

    private fun bindViews(view: View) {
        pageRoot = view.findViewById(R.id.main_page_root)
        homeClock = view.findViewById(R.id.home_clock)
    }

    private fun renderDefaultStates() {
        callWindow.show(null)
        mediaWindow.hide()
    }

    private fun registerNotificationReceiver() {
        NotificationBridge.addListener(notificationListener)
    }

    private fun unregisterNotificationReceiver() {
        NotificationBridge.removeListener(notificationListener)
    }

    private fun applyNotificationState(state: NotificationState) {
        callWindow.show(state.activeCall)
        ensureSomethingFocused()
    }

    private fun startMediaPolling() {
        mainHandler.removeCallbacks(mediaRefreshRunnable)
        mainHandler.post(mediaRefreshRunnable)
    }

    private fun stopMediaPolling() {
        mainHandler.removeCallbacks(mediaRefreshRunnable)
    }

    private fun refreshMediaSummary() {
        val sessionManager = requireContext().getSystemService(MediaSessionManager::class.java)
        val activeSessions = runCatching {
            sessionManager.getActiveSessions(
                ComponentName(requireContext(), FlipNotificationListenerService::class.java)
            )
        }.getOrNull()

        mediaWindow.show(activeSessions.orEmpty())
    }

    companion object {
        private const val MEDIA_REFRESH_INTERVAL_MS = 1000L
        private val MOVING_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER
        )
    }
}
