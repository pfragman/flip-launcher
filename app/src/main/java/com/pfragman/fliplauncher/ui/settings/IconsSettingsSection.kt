package com.pfragman.fliplauncher.ui.settings

import android.content.Context
import android.view.View
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.IconSettings
import com.pfragman.fliplauncher.icons.CustomIconPacks
import com.pfragman.fliplauncher.icons.IconPackInfo
import com.pfragman.fliplauncher.icons.IconPacks
import com.pfragman.fliplauncher.ui.AppIconCache
import com.pfragman.fliplauncher.ui.IconPackFilePicker
import com.pfragman.fliplauncher.ui.ListWindow
import com.pfragman.fliplauncher.ui.SettingsItemView

/** Picks the icon pack, and what happens to icons the pack does not cover. */
class IconsSettingsSection(
    override val root: View,
    private val filePicker: IconPackFilePicker,
    private val onChanged: () -> Unit
) : SettingsSection {
    private val context = root.context
    private val settings = IconSettings(context)
    private val packRow: SettingsItemView = root.findViewById(R.id.setting_icon_pack)
    private val packFileRow: SettingsItemView = root.findViewById(R.id.setting_icon_pack_file)
    private val shapeRow: SettingsItemView = root.findViewById(R.id.setting_icon_shape)
    private val resetRow: SettingsItemView = root.findViewById(R.id.setting_icon_reset)

    init {
        packRow.setOnClickListener { pickPack() }
        packFileRow.setOnClickListener { showOwnPacks() }
        shapeRow.setOnClickListener {
            settings.shapeOtherIcons = !settings.shapeOtherIcons
            iconsChanged()
        }
        resetRow.setOnClickListener {
            settings.clearOverrides()
            iconsChanged()
            packRow.requestFocus()
        }
    }

    override fun firstRow(): View = packRow

    override fun render() {
        packRow.setValue(summary(context))
        shapeRow.setChecked(settings.shapeOtherIcons)
        packFileRow.setValue(ownPacks().size.takeIf { it > 0 }?.toString())
        // Plain Retro and a pack file have no background to give, so there is nothing to switch.
        val canRestyle = settings.packPackage != null && settings.packPackage != IconPacks.RETRO &&
            !CustomIconPacks.isCustom(settings.packPackage.orEmpty())
        shapeRow.visibility = if (canRestyle) View.VISIBLE else View.GONE
        val picked = settings.overrideCount()
        resetRow.setValue(context.resources.getQuantityString(R.plurals.settings_icon_reset_count, picked, picked))
        resetRow.visibility = if (picked == 0) View.GONE else View.VISIBLE
    }

    private fun pickPack() {
        val packs = IconPacks.installed(context)
        val current = settings.packPackage
        val inUse = context.getString(R.string.settings_icon_pack_in_use)
        val window = ListWindow(context)
        window.setTitle(context.getString(R.string.settings_section_icons))
        fun row(label: String, packPackage: String?) = window.addRow(label, inUse.takeIf { packPackage == current }) {
            window.dialog.dismiss()
            use(packPackage)
        }
        val rows = listOf(row(context.getString(R.string.settings_icon_pack_system), null)) + packs.map { row(it.label, it.packageName) }
        window.show()
        rows[packs.indexOfFirst { it.packageName == current } + 1].requestFocus()
    }

    private fun ownPacks() = IconPacks.installed(context).filter { CustomIconPacks.isCustom(it.packageName) }

    /** The packs made from the user's own files, and the way to add one more. */
    private fun showOwnPacks() {
        val packs = ownPacks()
        if (packs.isEmpty()) {
            filePicker.pick()
            return
        }
        val window = ListWindow(context)
        window.setTitle(context.getString(R.string.settings_icon_pack_file_title))
        window.addRow(context.getString(R.string.settings_icon_pack_add)) {
            window.dialog.dismiss()
            filePicker.pick()
        }
        packs.forEach { pack ->
            val inUse = context.getString(R.string.settings_icon_pack_in_use).takeIf { pack.packageName == settings.packPackage }
            window.addRow(pack.label, inUse) {
                window.dialog.dismiss()
                showOwnPack(pack)
            }.setIcon(R.attr.themeIconPack)
        }
        window.show()
    }

    private fun showOwnPack(pack: IconPackInfo) {
        val window = ListWindow(context)
        window.setTitle(pack.label)
        window.addRow(context.getString(R.string.settings_icon_pack_use)) {
            window.dialog.dismiss()
            use(pack.packageName)
        }
        window.addRow(context.getString(R.string.settings_icon_pack_remove)) {
            window.dialog.dismiss()
            remove(pack.packageName)
        }.setIcon(R.attr.themeIconRemove)
        window.show()
    }

    private fun remove(packId: String) {
        CustomIconPacks.remove(context, packId)
        IconPacks.customPackChanged(packId)
        if (settings.packPackage == packId) {
            settings.packPackage = null
        }
        iconsChanged()
        packFileRow.requestFocus()
    }

    private fun use(packPackage: String?) {
        if (packPackage == settings.packPackage) {
            return
        }
        settings.packPackage = packPackage
        iconsChanged()
        // Read the pack now, in the background, so the next page does not wait for it.
        if (packPackage != null) {
            val appContext = context.applicationContext
            Thread { IconPacks.filter(appContext, packPackage) }.start()
        }
    }

    private fun iconsChanged() {
        AppIconCache.clear()
        onChanged()
    }

    companion object {
        /** The icon pack in use. */
        fun summary(context: Context): String {
            val chosen = IconSettings(context).packPackage ?: return context.getString(R.string.settings_icon_pack_system)
            return IconPacks.installed(context).firstOrNull { it.packageName == chosen }?.label
                ?: context.getString(R.string.settings_icon_pack_missing, chosen)
        }
    }
}
