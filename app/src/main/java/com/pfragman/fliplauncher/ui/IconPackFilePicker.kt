package com.pfragman.fliplauncher.ui

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.IconSettings
import com.pfragman.fliplauncher.icons.CustomIconPack
import com.pfragman.fliplauncher.icons.IconPacks

/**
 * Lets the user pick a .zip of pictures as their own icon pack. It is unpacked into app storage
 * once and then used as the pack. Must be created before the fragment starts.
 */
class IconPackFilePicker(private val fragment: Fragment, private val onChanged: () -> Unit) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private val picker = fragment.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(::importInBackground)
    }

    fun pick() {
        // Pickers disagree on the mime type of a .zip, so accept anything and check after unpacking.
        runCatching { picker.launch(arrayOf("*/*")) }
            .onFailure { showToast(R.string.settings_wallpaper_picker_failed) }
    }

    private fun importInBackground(uri: Uri) {
        val context = fragment.requireContext().applicationContext
        Thread {
            val imported = runCatching {
                context.contentResolver.openInputStream(uri)?.use { CustomIconPack.import(context, it) }
            }.getOrNull() == true
            val name = if (imported) displayName(uri) else null
            mainHandler.post {
                if (imported) {
                    val settings = IconSettings(context)
                    settings.customPackName = name?.substringBeforeLast('.')
                    settings.packPackage = IconPacks.CUSTOM
                    IconPacks.customPackChanged()
                    onChanged()
                } else {
                    showToast(R.string.settings_icon_pack_file_invalid)
                }
            }
        }.start()
    }

    private fun displayName(uri: Uri): String? {
        val resolver = fragment.requireContext().applicationContext.contentResolver
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
    }

    private fun showToast(messageRes: Int) {
        if (fragment.isAdded) {
            Toast.makeText(fragment.requireContext(), messageRes, Toast.LENGTH_SHORT).show()
        }
    }
}
