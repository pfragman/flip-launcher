package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.content.Context
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.pfragman.fliplauncher.R

/** A popup list to pick one thing from. Center picks a row and closes; Back or the left soft key closes. */
class ChoiceDialog(
    private val context: Context,
    private val title: String,
    private val choices: List<Choice>
) {
    class Choice(val title: String, val value: String? = null, val onChosen: () -> Unit)

    fun show(focusIndex: Int = 0) {
        val dialog = Dialog(context, R.style.Theme_Fliplauncher_Popup)
        dialog.setContentView(R.layout.dialog_choices)
        LauncherPopup.attach(dialog)
        dialog.findViewById<TextView>(R.id.choices_title).text = title
        val container: LinearLayout = dialog.findViewById(R.id.choices_rows)
        val rows = choices.map { choice ->
            SettingRowView(context).also { row ->
                row.setTitle(choice.title)
                row.setValue(choice.value)
                row.setOnClickListener {
                    dialog.dismiss()
                    choice.onChosen()
                }
                container.addView(row, rowParams())
            }
        }
        dialog.show()
        val width = (context.resources.displayMetrics.widthPixels * WIDTH_FRACTION).toInt()
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        (rows.getOrNull(focusIndex) ?: rows.firstOrNull())?.requestFocus()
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
