package com.pfragman.fliplauncher.ui

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.R

abstract class BasePageFragment : Fragment(R.layout.fragment_page_placeholder) {

    @get:StringRes
    protected abstract val titleResId: Int

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bindTitle(view)
    }

    private fun bindTitle(view: View) {
        val titleView: TextView = view.findViewById(R.id.page_title)
        titleView.text = getString(titleResId)
    }
}
