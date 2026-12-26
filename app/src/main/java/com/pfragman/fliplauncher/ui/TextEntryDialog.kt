package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.content.Context
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.TextView
import com.pfragman.fliplauncher.R

/** A small grey window to type one short text. Center, the right soft key or the Save line keeps it. */
object TextEntryDialog {
    private const val WIDTH_FRACTION = 0.9f

    fun show(context: Context, title: CharSequence, text: String, onSave: (String) -> Unit) {
        val dialog = Dialog(context, R.style.Theme_Fliplauncher_RetroPopup)
        dialog.setContentView(R.layout.dialog_text_entry)
        val field: EditText = dialog.findViewById(R.id.text_entry_field)
        val save = {
            val typed = field.text.toString().trim()
            if (typed.isNotEmpty()) {
                dialog.dismiss()
                onSave(typed)
            }
        }
        LauncherPopup.attach(dialog, right = LauncherPopup.RightKey(context.getString(R.string.soft_key_save), save))
        dialog.findViewById<TextView>(R.id.retro_title).text = title
        dialog.findViewById<View>(R.id.retro_title_stripes).background = StripesDrawable(context.resources.displayMetrics.density)
        field.setText(text)
        field.selectAll()
        // Center saves on its release, and only when it was pressed here: the release of the press that
        // opened this window also lands here, and one that closes it must not press the line behind it.
        var pressed = false
        field.setOnKeyListener { _, keyCode, event ->
            val isCenter = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
            if (isCenter && event.action == KeyEvent.ACTION_DOWN) {
                pressed = true
            } else if (isCenter && event.action == KeyEvent.ACTION_UP && pressed) {
                pressed = false
                save()
            }
            isCenter
        }
        field.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) save()
            true
        }
        dialog.findViewById<SettingsItemView>(R.id.text_entry_save).apply {
            onWindow = true
            setTitle(context.getString(R.string.soft_key_save))
            setOnClickListener { save() }
        }
        dialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
        dialog.show()
        val width = (context.resources.displayMetrics.widthPixels * WIDTH_FRACTION).toInt()
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        field.requestFocus()
    }
}
