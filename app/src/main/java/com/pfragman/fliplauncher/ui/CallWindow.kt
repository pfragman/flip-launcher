package com.pfragman.fliplauncher.ui

import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.notifications.CallCommands
import com.pfragman.fliplauncher.notifications.NotificationActionType
import com.pfragman.fliplauncher.notifications.NotificationSnapshot

/**
 * The home page's window for a call of an app such as WhatsApp, with a button for each thing its
 * notification offers. (The phone's own calls take the whole screen.) It opens on Answer.
 */
class CallWindow(private val card: View, private val appLabels: AppLabels) {
    private val titleView: TextView = card.findViewById(R.id.call_title)
    private val appView: TextView = card.findViewById(R.id.call_app)
    private val nameView: TextView = card.findViewById(R.id.call_name)
    private val detailView: TextView = card.findViewById(R.id.call_detail)
    private val answerButton: View = card.findViewById(R.id.call_answer)
    private val declineButton: TextView = card.findViewById(R.id.call_decline)

    init {
        onCenter(answerButton, NotificationActionType.ANSWER)
        onCenter(declineButton, NotificationActionType.DECLINE)
    }

    /** The button the D-pad reaches first, or null when there is no call to act on. */
    fun firstButton(): View? = listOf(answerButton, declineButton).firstOrNull { card.visibility == View.VISIBLE && it.visibility == View.VISIBLE }

    fun show(call: NotificationSnapshot?) {
        if (call == null || !call.hasDisplayText()) {
            card.visibility = View.GONE
            return
        }
        val hadFocus = card.hasFocus()
        val ringing = call.offers(NotificationActionType.ANSWER)
        titleView.setText(if (ringing) R.string.main_call_title else R.string.call_running_title)
        appView.text = appLabels.labelFor(call.packageName)
        nameView.text = call.title.ifBlank { call.body }
        detailView.text = call.body
        detailView.visibility = if (call.title.isBlank() || call.body.isBlank()) View.GONE else View.VISIBLE
        val wasRinging = card.visibility == View.VISIBLE && answerButton.visibility == View.VISIBLE
        answerButton.visibility = if (ringing) View.VISIBLE else View.GONE
        declineButton.visibility = if (call.offers(NotificationActionType.DECLINE)) View.VISIBLE else View.GONE
        declineButton.setText(if (ringing) R.string.call_decline else R.string.call_end)
        card.visibility = View.VISIBLE
        // A call that only runs on leaves the focus alone, so Center on home cannot hang up by accident.
        if (ringing && !(wasRinging && hadFocus)) {
            firstButton()?.requestFocus()
        }
    }

    /** Acts on key down, so a held or late key cannot press the button that comes up next. */
    private fun onCenter(button: View, action: NotificationActionType) {
        button.setOnClickListener { CallCommands.run(action) }
        button.setOnKeyListener { _, keyCode, event ->
            val isCenter = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
            if (isCenter && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                CallCommands.run(action)
            }
            isCenter
        }
    }
}
