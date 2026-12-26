package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.content.Context
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.pfragman.fliplauncher.R

/**
 * A small grey 90s window with a striped title bar, an optional line of explanation and a white
 * list of rows to pick from. Used by the popups that Settings opens.
 */
class RetroListDialog(private val context: Context, onBack: ((KeyEvent) -> Boolean)? = null) {
    val dialog = Dialog(context, R.style.Theme_Fliplauncher_RetroPopup)
    private val titleView: TextView
    private val messageView: TextView
    private val rows: LinearLayout

    init {
        dialog.setContentView(R.layout.dialog_retro_list)
        LauncherPopup.attach(dialog, onBack = onBack)
        titleView = dialog.findViewById(R.id.retro_title)
        messageView = dialog.findViewById(R.id.retro_list_message)
        rows = dialog.findViewById(R.id.retro_list_rows)
        dialog.findViewById<View>(R.id.retro_title_stripes).background = StripesDrawable(context.resources.displayMetrics.density)
    }

    fun setTitle(text: CharSequence) {
        titleView.text = text
    }

    fun setMessage(text: CharSequence?) {
        messageView.text = text
        messageView.visibility = if (text == null) View.GONE else View.VISIBLE
    }

    fun clearRows() = rows.removeAllViews()

    /** The row the user is on, or -1. */
    fun focusedIndex(): Int = rows.focusedChild?.let(rows::indexOfChild) ?: -1

    fun addRow(title: CharSequence, value: CharSequence? = null, onClick: () -> Unit): SettingsItemView {
        val row = SettingsItemView(context)
        row.onWindow = true
        row.setTitle(title)
        row.setValue(value)
        row.setOnClickListener { onClick() }
        rows.addView(row, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        return row
    }

    /** Fixed width, so the window does not change size when its rows do. */
    fun show() {
        dialog.show()
        val width = (context.resources.displayMetrics.widthPixels * WIDTH_FRACTION).toInt()
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    companion object {
        private const val WIDTH_FRACTION = 0.9f
    }
}
