package com.pfragman.fliplauncher.ui

import android.content.Context
import com.pfragman.fliplauncher.R

/**
 * Says what happens before Android's storage picker opens. Its "full access" warning looks like
 * the end of the road, but pressing Allow there is what leads to the launcher's folder list.
 */
object StorageAccessIntro {

    fun show(context: Context, onContinue: () -> Unit) {
        val window = RetroListDialog(context)
        window.setTitle(context.getString(R.string.storage_intro_title))
        window.setMessage(context.getString(R.string.storage_intro_message))
        val continueRow = window.addRow(context.getString(R.string.storage_intro_continue)) {
            window.dialog.dismiss()
            onContinue()
        }
        continueRow.id = R.id.storage_intro_continue
        window.show()
        continueRow.requestFocus()
    }
}
