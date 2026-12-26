package com.pfragman.fliplauncher.ui.settings

import android.content.Context
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.keys.KeyMappingStore
import com.pfragman.fliplauncher.ui.RetroListDialog
import com.pfragman.fliplauncher.ui.TextEntryDialog

/** Names one key: typed, or picked from the usual names so nothing needs typing on the keypad. */
object KeyNameDialog {

    /** [onClosed] runs once the window is gone, whether or not a name was chosen. */
    fun show(context: Context, store: KeyMappingStore, labels: KeyLabels, keyCode: Int, onClosed: () -> Unit) {
        val name = labels.name(keyCode)
        val standard = labels.standardName(keyCode)
        val title = context.getString(R.string.key_rename_title, name)
        val chooser = RetroListDialog(context)
        chooser.setTitle(title)
        fun keep(name: String?) {
            store.setName(keyCode, name.takeIf { it != standard })
            chooser.dialog.dismiss()
        }
        val first = chooser.addRow(context.getString(R.string.key_rename_type)) {
            TextEntryDialog.show(context, title, name, ::keep)
        }
        chooser.addRow(standard, context.getString(R.string.key_choose_default)) { keep(null) }
        context.resources.getStringArray(R.array.key_names).filter { it != standard }.forEach { usual ->
            chooser.addRow(usual) { keep(usual) }
        }
        chooser.dialog.setOnDismissListener { onClosed() }
        chooser.show()
        first.requestFocus()
    }
}
