package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.pfragman.fliplauncher.R

/** A small grey window that explains one settings line. Center, Back or the left soft key closes it. */
object SettingInfoDialog {
    private const val WIDTH_FRACTION = 0.88f

    fun show(context: Context, title: CharSequence, text: CharSequence, onClosed: (() -> Unit)? = null) {
        val dialog = Dialog(context, R.style.Theme_Fliplauncher_RetroPopup)
        dialog.setContentView(R.layout.dialog_setting_info)
        LauncherPopup.attach(dialog)
        dialog.setOnDismissListener { onClosed?.invoke() }
        dialog.findViewById<TextView>(R.id.retro_title).text = title
        dialog.findViewById<View>(R.id.retro_title_stripes).background = StripesDrawable(context.resources.displayMetrics.density)
        val textView: TextView = dialog.findViewById(R.id.setting_info_text)
        textView.text = text
        textView.setOnClickListener { dialog.dismiss() }
        dialog.show()
        val width = (context.resources.displayMetrics.widthPixels * WIDTH_FRACTION).toInt()
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        textView.requestFocus()
    }
}
