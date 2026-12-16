package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.content.Context
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.pfragman.fliplauncher.R

/** Settings of one page, opened with the left soft key. Center cycles a row, Back or the left soft key closes. */
class PageSettingsDialog(
    private val context: Context,
    private val title: String,
    private val entries: List<Entry>,
    private val onClosed: () -> Unit = {},
    private val onChanged: () -> Unit
) {
    class Entry(val title: String, val value: () -> String, val onSelect: () -> Unit)

    private val rows = ArrayList<SettingRowView>()

    fun show() {
        val dialog = Dialog(context, R.style.Theme_Fliplauncher_Popup)
        dialog.setContentView(R.layout.dialog_page_settings)
        LauncherPopup.attach(dialog)
        dialog.setOnDismissListener { onClosed() }
        dialog.findViewById<TextView>(R.id.page_settings_title).text = title
        val container: LinearLayout = dialog.findViewById(R.id.page_settings_rows)
        entries.forEach { entry -> container.addView(rowFor(entry), rowParams()) }
        dialog.show()
        val width = (context.resources.displayMetrics.widthPixels * WIDTH_FRACTION).toInt()
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        render()
        rows.firstOrNull()?.requestFocus()
    }

    private fun rowFor(entry: Entry): SettingRowView {
        val row = SettingRowView(context)
        row.setTitle(entry.title)
        row.setOnClickListener {
            entry.onSelect()
            onChanged()
            render()
        }
        rows.add(row)
        return row
    }

    private fun render() {
        rows.forEachIndexed { index, row -> row.setValue(entries[index].value()) }
    }

    private fun rowParams(): LinearLayout.LayoutParams {
        val params = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        params.topMargin = context.resources.getDimensionPixelSize(R.dimen.favorite_slot_margin)
        return params
    }

    companion object {
        private const val WIDTH_FRACTION = 0.92f
    }
}
