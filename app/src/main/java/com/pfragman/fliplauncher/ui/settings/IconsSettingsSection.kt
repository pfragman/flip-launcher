package com.pfragman.fliplauncher.ui.settings

import android.view.View
import android.widget.Toast
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.IconSettings
import com.pfragman.fliplauncher.icons.IconPacks
import com.pfragman.fliplauncher.ui.AppIconCache
import com.pfragman.fliplauncher.ui.ChoiceDialog
import com.pfragman.fliplauncher.ui.SettingRowView

/** Picks the icon pack, and what happens to icons the pack does not cover. */
class IconsSettingsSection(
    override val root: View,
    private val onChanged: () -> Unit
) : SettingsSection {
    private val context = root.context
    private val settings = IconSettings(context)
    private val packRow: SettingRowView = root.findViewById(R.id.setting_icon_pack)
    private val shapeRow: SettingRowView = root.findViewById(R.id.setting_icon_shape)
    private val resetRow: SettingRowView = root.findViewById(R.id.setting_icon_reset)

    init {
        packRow.setOnClickListener { pickPack() }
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

    override fun summary(): String = packLabel()

    override fun render() {
        packRow.setValue(packLabel())
        shapeRow.setValue(context.onOff(settings.shapeOtherIcons))
        shapeRow.visibility = if (settings.packPackage == null) View.GONE else View.VISIBLE
        val picked = settings.overrideCount()
        resetRow.setValue(context.resources.getQuantityString(R.plurals.settings_icon_reset_count, picked, picked))
        resetRow.visibility = if (picked == 0) View.GONE else View.VISIBLE
    }

    private fun packLabel(): String {
        val chosen = settings.packPackage ?: return context.getString(R.string.settings_icon_pack_system)
        return IconPacks.installed(context).firstOrNull { it.packageName == chosen }?.label
            ?: context.getString(R.string.settings_icon_pack_missing, chosen)
    }

    private fun pickPack() {
        val packs = IconPacks.installed(context)
        val current = settings.packPackage
        if (packs.isEmpty() && current == null) {
            Toast.makeText(context, R.string.settings_icon_pack_none_installed, Toast.LENGTH_SHORT).show()
            return
        }
        val inUse = context.getString(R.string.settings_icon_pack_in_use)
        val system = ChoiceDialog.Choice(context.getString(R.string.settings_icon_pack_system), inUse.takeIf { current == null }) { use(null) }
        val choices = listOf(system) + packs.map { pack ->
            ChoiceDialog.Choice(pack.label, inUse.takeIf { pack.packageName == current }) { use(pack.packageName) }
        }
        val focus = packs.indexOfFirst { it.packageName == current } + 1
        ChoiceDialog(context, context.getString(R.string.settings_icon_pack_title), choices).show(focus)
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
}
