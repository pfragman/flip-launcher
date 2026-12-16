package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.LaunchableApp
import com.pfragman.fliplauncher.icons.IconNames
import com.pfragman.fliplauncher.icons.IconPackInfo
import com.pfragman.fliplauncher.icons.IconPacks
import com.pfragman.fliplauncher.icons.ThemedIcons
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Every icon of one pack as a grid, to pick one for [app]. Likely matches come first, the rest
 * A-Z; keys 2-9 jump by letter. The list and the pictures load in the background, because a
 * pack can hold thousands of icons.
 */
class IconGridDialog(
    private val context: Context,
    private val app: LaunchableApp,
    private val pack: IconPackInfo,
    private val onPicked: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val iconSize = context.resources.getDimensionPixelSize(R.dimen.icon_picker_icon_size)
    private val thumbnails = LruCache<String, Bitmap>(THUMBNAILS_KEPT)
    private val adapter = IconAdapter()
    private var names: List<String> = emptyList()
    private var suggested = 0
    private lateinit var loader: ExecutorService
    private lateinit var dialog: Dialog
    private lateinit var statusView: TextView
    private lateinit var grid: RecyclerView

    fun show() {
        loader = Executors.newSingleThreadExecutor()
        dialog = Dialog(context, R.style.Theme_Fliplauncher_Popup)
        dialog.setContentView(R.layout.dialog_icon_grid)
        LauncherPopup.attach(dialog)
        dialog.findViewById<TextView>(R.id.icon_grid_title).text = context.getString(R.string.icon_picker_title, app.label, pack.label)
        statusView = dialog.findViewById(R.id.icon_grid_status)
        grid = dialog.findViewById(R.id.icon_grid)
        grid.layoutManager = GridLayoutManager(context, COLUMNS)
        grid.itemAnimator = null
        grid.adapter = adapter
        dialog.setOnDismissListener { loader.shutdownNow() }
        dialog.show()
        val width = (context.resources.displayMetrics.widthPixels * WIDTH_FRACTION).toInt()
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        loadNames()
    }

    private fun loadNames() {
        val appContext = context.applicationContext
        val mapped = IconPacks.mappedDrawableIfLoaded(pack.packageName, app.componentKey)
        loader.execute {
            val ordered = IconNames.ordered(IconPacks.drawableNames(appContext, pack.packageName), mapped, app.label, app.packageName)
            mainHandler.post { if (dialog.isShowing) showNames(ordered) }
        }
    }

    private fun showNames(ordered: IconNames.Ordered) {
        names = ordered.names
        suggested = ordered.suggested
        adapter.notifyDataSetChanged()
        if (names.isEmpty()) {
            statusView.setText(R.string.icon_picker_empty)
            return
        }
        focus(0)
    }

    private fun focus(position: Int) {
        grid.findViewHolderForAdapterPosition(position)?.itemView?.let {
            it.requestFocus()
            return
        }
        grid.scrollToPosition(position)
        grid.post { grid.findViewHolderForAdapterPosition(position)?.itemView?.requestFocus() }
    }

    private fun pick(name: String) {
        dialog.dismiss()
        onPicked(name)
    }

    private fun handleKey(position: Int, keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN || position !in names.indices) {
            return false
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            if (event.repeatCount == 0) pick(names[position])
            return true
        }
        val letters = KeypadJump.lettersForKey(keyCode) ?: return false
        IconNames.nextLetterStart(names, position, letters, suggested)?.let(::focus)
        return true
    }

    private inner class IconAdapter : RecyclerView.Adapter<IconHolder>() {
        override fun getItemCount(): Int = names.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): IconHolder {
            return IconHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_icon_choice, parent, false))
        }

        override fun onBindViewHolder(holder: IconHolder, position: Int) = holder.bind(names[position])
    }

    private inner class IconHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val image: ImageView = itemView.findViewById(R.id.icon_choice_image)

        @Volatile
        private var name: String? = null

        init {
            itemView.setOnClickListener { name?.let(::pick) }
            itemView.setOnKeyListener { _, keyCode, event -> handleKey(bindingAdapterPosition, keyCode, event) }
            itemView.setOnFocusChangeListener { _, focused ->
                if (focused) statusView.text = name?.let(IconNames::readable)
            }
        }

        fun bind(iconName: String) {
            name = iconName
            itemView.contentDescription = IconNames.readable(iconName)
            val ready = thumbnails.get(iconName)
            image.setImageBitmap(ready)
            if (ready == null) {
                loadThumbnail(iconName)
            }
        }

        private fun loadThumbnail(iconName: String) {
            val appContext = context.applicationContext
            loader.execute {
                // Scrolled past before its turn came: skip the work.
                if (name != iconName) {
                    return@execute
                }
                val bitmap = IconPacks.loadDrawable(appContext, pack.packageName, iconName, iconSize)
                    ?.let { runCatching { ThemedIcons.draw(it, iconSize) }.getOrNull() } ?: return@execute
                mainHandler.post {
                    thumbnails.put(iconName, bitmap)
                    if (name == iconName) image.setImageBitmap(bitmap)
                }
            }
        }
    }

    companion object {
        private const val COLUMNS = 4
        private const val THUMBNAILS_KEPT = 160
        private const val WIDTH_FRACTION = 0.92f
    }
}
