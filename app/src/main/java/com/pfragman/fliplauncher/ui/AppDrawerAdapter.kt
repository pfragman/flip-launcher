package com.pfragman.fliplauncher.ui

import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.LaunchableApp

/** Rows of the app list; key handling beyond launch is delegated to [Callbacks]. */
class AppDrawerAdapter(
    private val callbacks: Callbacks
) : ListAdapter<LaunchableApp, AppDrawerAdapter.AppViewHolder>(DiffCallback) {

    interface Callbacks {
        fun onAppSelected(app: LaunchableApp)

        /** Keys a row does not handle itself (RIGHT to the rail, letter jumps); true when consumed. */
        /** [repeated] is true while the key is held down. */
        fun onCellKey(position: Int, keyCode: Int, repeated: Boolean): Boolean
    }

    private var showIcons: Boolean = true

    fun updateShowIcons(enabled: Boolean) {
        if (enabled == showIcons) {
            return
        }
        showIcons = enabled
        notifyDataSetChanged()
    }

    /** Redraws one row's icon in place, so the row keeps focus. */
    fun refreshIcon(app: LaunchableApp) {
        val position = currentList.indexOf(app)
        if (position >= 0) {
            notifyItemChanged(position, ICON_CHANGED)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app_row, parent, false)
        return AppViewHolder(view)
    }

    /** Rows and letters share one pool, so each needs its own type. */
    override fun getItemViewType(position: Int): Int = VIEW_TYPE

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val app = getItem(position)
        holder.bind(app, showIcons = showIcons, callbacks = callbacks)
    }

    override fun onViewRecycled(holder: AppViewHolder) = holder.unbind()

    /** Outlives the page in the shared pool, so it holds the page's [Callbacks] only while bound. */
    class AppViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val iconSize = itemView.resources.getDimensionPixelSize(R.dimen.list_icon_size)
        private val iconView: ImageView = itemView.findViewById(R.id.app_icon)
        private val nameView: TextView = itemView.findViewById(R.id.app_name)
        private var currentApp: LaunchableApp? = null
        private var callbacks: Callbacks? = null

        init {
            itemView.setOnClickListener { currentApp?.let { callbacks?.onAppSelected(it) } }
            itemView.setOnKeyListener(::handleKey)
        }

        fun bind(item: LaunchableApp, showIcons: Boolean, callbacks: Callbacks) {
            this.callbacks = callbacks
            currentApp = item
            nameView.text = item.label
            iconView.visibility = if (showIcons) View.VISIBLE else View.GONE
            if (showIcons) {
                iconView.setImageBitmap(AppIconCache.get(itemView.context, item, iconSize))
            }
        }

        fun unbind() {
            callbacks = null
            currentApp = null
            iconView.setImageDrawable(null)
        }

        private fun handleKey(view: View, keyCode: Int, event: KeyEvent): Boolean {
            if (event.action != KeyEvent.ACTION_DOWN) {
                return false
            }
            val callbacks = callbacks ?: return false
            return when (keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> view.performClick()
                else -> callbacks.onCellKey(bindingAdapterPosition, keyCode, event.repeatCount > 0)
            }
        }
    }

    companion object {
        /** Not const: resource ids are not compile-time constants. */
        val VIEW_TYPE: Int get() = R.layout.item_app_row

        /** Any payload makes RecyclerView rebind the same row view instead of swapping in another. */
        private val ICON_CHANGED = Any()
    }

    private object DiffCallback : DiffUtil.ItemCallback<LaunchableApp>() {
        override fun areItemsTheSame(oldItem: LaunchableApp, newItem: LaunchableApp): Boolean {
            return oldItem.packageName == newItem.packageName && oldItem.className == newItem.className
        }

        override fun areContentsTheSame(oldItem: LaunchableApp, newItem: LaunchableApp): Boolean {
            return oldItem == newItem
        }
    }
}
