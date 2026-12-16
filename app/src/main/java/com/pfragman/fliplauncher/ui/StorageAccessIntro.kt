package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.content.Context
import android.view.KeyEvent
import android.widget.TextView
import com.pfragman.fliplauncher.R

/**
 * Explains the two steps before Android's storage picker opens. Its "full access" warning looks
 * like the end of the road, but pressing Allow there is what leads to the launcher's folder list.
 */
object StorageAccessIntro {

    fun show(context: Context, onContinue: () -> Unit) {
        val dialog = Dialog(context, R.style.Theme_Fliplauncher_Popup)
        LauncherPopup.attach(dialog)
        dialog.setContentView(R.layout.dialog_storage_intro)
        val continueButton: TextView = dialog.findViewById(R.id.storage_intro_continue)
        continueButton.setText(R.string.storage_intro_continue)
        continueButton.setOnClickListener {
            dialog.dismiss()
            onContinue()
        }
        continueButton.setOnKeyListener { view, keyCode, event ->
            val isCenter = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
            if (isCenter && event.action == KeyEvent.ACTION_DOWN) view.performClick() else false
        }
        dialog.show()
        continueButton.requestFocus()
    }
}
