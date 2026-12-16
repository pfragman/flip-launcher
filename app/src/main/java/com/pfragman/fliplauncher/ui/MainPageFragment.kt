package com.pfragman.fliplauncher.ui

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.FocusFinder
import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.notifications.NotificationActionExecutor
import com.pfragman.fliplauncher.notifications.NotificationActionType
import com.pfragman.fliplauncher.notifications.NotificationAccess
import com.pfragman.fliplauncher.notifications.NotificationBridge
import com.pfragman.fliplauncher.notifications.NotificationState
import com.pfragman.fliplauncher.service.FlipNotificationListenerService

class MainPageFragment : Fragment(R.layout.fragment_main_page) {
    private lateinit var pageRoot: ViewGroup
    private lateinit var callCard: View
    private lateinit var mediaCard: View
    private lateinit var callSummary: TextView
    private lateinit var mediaSummary: TextView
    private lateinit var notificationAccessButton: TextView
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

    private var callHasAnswer = false
    private var callHasDecline = false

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
        setupNotificationAccessButton()
        setupCallCardKeyHandling()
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
        updateNotificationPermissionUi()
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

    private fun focusFirstItem(): Boolean {
        val first = listOf(notificationAccessButton, callCard)
            .firstOrNull { it.visibility == View.VISIBLE && it.isFocusable }
            ?: return false
        return first.requestFocus()
    }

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
        callCard = view.findViewById(R.id.call_card)
        mediaCard = view.findViewById(R.id.media_card)
        callSummary = view.findViewById(R.id.call_summary)
        mediaSummary = view.findViewById(R.id.media_summary)
        notificationAccessButton = view.findViewById(R.id.notification_access_button)
        homeClock = view.findViewById(R.id.home_clock)
    }

    private fun setupNotificationAccessButton() {
        notificationAccessButton.setOnClickListener { openNotificationAccessSettings() }
        notificationAccessButton.setOnKeyListener { v, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) {
                return@setOnKeyListener false
            }
            val isCenter = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
            if (!isCenter) {
                return@setOnKeyListener false
            }
            v.performClick()
            true
        }
    }

    private fun setupCallCardKeyHandling() {
        callCard.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) {
                return@setOnKeyListener false
            }
            val isCenter = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
            if (isCenter && callHasAnswer) {
                NotificationActionExecutor.execute(NotificationActionType.ANSWER)
                return@setOnKeyListener true
            }
            false
        }
    }

    fun handleCallDeclineKey(): Boolean {
        if (callCard.visibility != View.VISIBLE || !callHasDecline) {
            return false
        }
        return NotificationActionExecutor.execute(NotificationActionType.DECLINE)
    }

    private fun openNotificationAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(intent) }.onFailure {
            Toast.makeText(requireContext(), R.string.settings_open_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun renderDefaultStates() {
        callSummary.text = ""
        mediaSummary.text = ""
        callCard.visibility = View.GONE
        mediaCard.visibility = View.GONE
        callHasAnswer = false
        callHasDecline = false
    }

    private fun updateNotificationPermissionUi() {
        val enabled = isNotificationListenerEnabled()
        // Not auto-focused: the center key on the empty home screen always means favorites.
        notificationAccessButton.visibility = if (enabled) View.GONE else View.VISIBLE
        ensureSomethingFocused()
    }

    private fun isNotificationListenerEnabled(): Boolean = NotificationAccess.isEnabled(requireContext())

    private fun registerNotificationReceiver() {
        NotificationBridge.addListener(notificationListener)
    }

    private fun unregisterNotificationReceiver() {
        NotificationBridge.removeListener(notificationListener)
    }

    private fun applyNotificationState(state: NotificationState) {
        val call = state.activeCall
        if (call == null) {
            renderCallCard(
                packageName = "",
                title = "",
                body = "",
                hasAnswer = false,
                hasDecline = false
            )
        } else {
            renderCallCard(
                packageName = call.packageName,
                title = call.title,
                body = call.body,
                hasAnswer = call.actions.any { it.type == NotificationActionType.ANSWER },
                hasDecline = call.actions.any { it.type == NotificationActionType.DECLINE }
            )
        }
    }

    private fun renderCallCard(
        packageName: String,
        title: String,
        body: String,
        hasAnswer: Boolean,
        hasDecline: Boolean
    ) {
        callHasAnswer = hasAnswer
        callHasDecline = hasDecline

        if (packageName.isBlank() || (title.isBlank() && body.isBlank())) {
            callSummary.text = ""
            callCard.visibility = View.GONE
            return
        }

        val appLabel = appLabels.labelFor(packageName)
        callSummary.text = buildCardSummary(appLabel = appLabel, title = title, body = body)
        val hasContent = !callSummary.text.isNullOrBlank()
        callCard.visibility = if (hasContent) View.VISIBLE else View.GONE
        callCard.isFocusable = hasContent && (hasAnswer || hasDecline)
        if (callCard.isFocusable) {
            callCard.requestFocus()
        }
    }

    private fun buildCardSummary(appLabel: String, title: String, body: String): String {
        return buildString {
            if (appLabel.isNotBlank()) {
                append(appLabel)
            }
            if (title.isNotBlank()) {
                if (isNotEmpty()) append(" - ")
                append(title)
            }
            if (body.isNotBlank()) {
                if (isNotEmpty()) append(": ")
                append(body)
            }
        }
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

        val mediaController = activeSessions?.firstOrNull { it.playbackState != null || it.metadata != null }
        if (mediaController == null) {
            mediaSummary.text = ""
            mediaCard.visibility = View.GONE
            return
        }

        mediaSummary.text = buildMediaSummary(mediaController)
        mediaCard.visibility = if (mediaSummary.text.isNullOrBlank()) View.GONE else View.VISIBLE
    }

    private fun buildMediaSummary(controller: MediaController): String {
        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        val playbackState = controller.playbackState?.state

        val stateLabel = when (playbackState) {
            android.media.session.PlaybackState.STATE_PLAYING -> getString(R.string.main_media_state_playing)
            android.media.session.PlaybackState.STATE_PAUSED -> getString(R.string.main_media_state_paused)
            else -> getString(R.string.main_media_state_idle)
        }

        val body = listOf(title, artist)
            .filter { it.isNotBlank() }
            .joinToString(" - ")

        return if (body.isBlank()) {
            getString(R.string.main_media_with_state, stateLabel)
        } else {
            getString(R.string.main_media_format, stateLabel, body)
        }
    }

    companion object {
        private const val MEDIA_REFRESH_INTERVAL_MS = 1500L
    }
}
