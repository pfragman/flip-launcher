package com.pfragman.fliplauncher.ui

import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.pfragman.fliplauncher.R

/** The letter rail beside the app list. Landing on a letter (D-pad or pointer) filters after a short pause. */
class AlphabetRailAdapter(
    private val onEntrySelected: (AppSection) -> Unit,
    private val onMoveLeftRequested: () -> Boolean,
    /** UP or DOWN pressed (not held) on the entry at this position; true when the caller moved focus itself. */
    private val onVerticalKey: (Int, Int) -> Boolean
) : ListAdapter<AppSection, AlphabetRailAdapter.SectionViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SectionViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_alphabet_rail, parent, false)
        return SectionViewHolder(view)
    }

    /** Rows and letters share one pool, so each needs its own type. */
    override fun getItemViewType(position: Int): Int = VIEW_TYPE

    override fun onBindViewHolder(holder: SectionViewHolder, position: Int) {
        holder.bind(getItem(position), this)
    }

    override fun onViewRecycled(holder: SectionViewHolder) = holder.unbind()

    /** Outlives the page in the shared pool, so it holds the page's adapter only while bound. */
    class SectionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val label: TextView = itemView.findViewById(R.id.alphabet_entry)
        private var section: AppSection? = null
        private var rail: AlphabetRailAdapter? = null
        private val delayedSelect = Runnable { select() }

        init {
            itemView.setOnClickListener { select() }
            itemView.setOnKeyListener(::handleKey)
            itemView.setOnFocusChangeListener { _, hasFocus -> if (hasFocus) scheduleSelect() else cancelSelect() }
            itemView.setOnHoverListener(::handleHover)
        }

        fun bind(item: AppSection, rail: AlphabetRailAdapter) {
            cancelSelect()
            this.rail = rail
            section = item
            label.text = labelFor(item)
            if (itemView.isFocused) {
                scheduleSelect()
            }
        }

        fun unbind() {
            cancelSelect()
            rail = null
            section = null
        }

        private fun select() {
            section?.let { rail?.onEntrySelected?.invoke(it) }
        }

        private fun labelFor(item: AppSection): String = when (item) {
            AppSection.All -> itemView.context.getString(R.string.alphabet_all)
            is AppSection.Letter -> item.value.toString()
            AppSection.Rest -> itemView.context.getString(R.string.alphabet_rest)
        }

        private fun handleKey(view: View, keyCode: Int, event: KeyEvent): Boolean {
            if (event.action != KeyEvent.ACTION_DOWN) {
                return false
            }
            val rail = rail ?: return false
            return when (keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> rail.onMoveLeftRequested()
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> view.performClick()
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN ->
                    event.repeatCount == 0 && rail.onVerticalKey(bindingAdapterPosition, keyCode)
                else -> false
            }
        }

        /** A pointer (the phone's cursor mode, or a mouse) on a letter acts like the D-pad landing there. */
        private fun handleHover(view: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_HOVER_ENTER -> if (!view.requestFocus()) scheduleSelect()
                MotionEvent.ACTION_HOVER_EXIT -> if (!view.isFocused) cancelSelect()
            }
            return false
        }

        private fun scheduleSelect() {
            cancelSelect()
            itemView.postDelayed(delayedSelect, SELECT_DELAY_MS)
        }

        private fun cancelSelect() {
            itemView.removeCallbacks(delayedSelect)
        }

        companion object {
            private const val SELECT_DELAY_MS = 100L
        }
    }

    companion object {
        /** Not const: resource ids are not compile-time constants. */
        val VIEW_TYPE: Int get() = R.layout.item_alphabet_rail
    }

    private object DiffCallback : DiffUtil.ItemCallback<AppSection>() {
        override fun areItemsTheSame(oldItem: AppSection, newItem: AppSection) = oldItem == newItem
        override fun areContentsTheSame(oldItem: AppSection, newItem: AppSection) = oldItem == newItem
    }
}
