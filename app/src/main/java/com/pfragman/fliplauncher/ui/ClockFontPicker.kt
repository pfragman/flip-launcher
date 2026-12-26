package com.pfragman.fliplauncher.ui

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.clock.ClockTypefaces
import com.pfragman.fliplauncher.data.PickedFile
import com.pfragman.fliplauncher.data.SettingsRepository
import java.io.File

/**
 * Lets the user pick a .ttf/.otf anywhere on the phone. The file is copied into app storage
 * once, so no lasting access to the source is kept. Must be created before the fragment starts.
 */
class ClockFontPicker(
    private val fragment: Fragment,
    private val settings: SettingsRepository,
    private val onChanged: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private val picker = fragment.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { importInBackground(it) }
    }

    fun pick() {
        // Pickers rarely know font mime types, so accept anything and validate after copying.
        runCatching { picker.launch(arrayOf("*/*")) }
            .onFailure { showToast(R.string.settings_wallpaper_picker_failed) }
    }

    fun currentFileName(): String? {
        return settings.getClockSettings().customFontPath?.let { File(it).takeIf(File::isFile) }?.let { file ->
            settings.getClockFontDisplayName() ?: file.name
        }
    }

    private fun importInBackground(uri: Uri) {
        val context = fragment.requireContext().applicationContext
        Thread {
            val font = importFont(context, uri)
            val displayName = font?.let { PickedFile.displayName(context, uri) }
            mainHandler.post { onImported(font, displayName) }
        }.start()
    }

    /** Copied next to the font in use and checked there, so a broken file does not cost the user the old one. */
    private fun importFont(context: Context, uri: Uri): File? = runCatching {
        val directory = File(context.filesDir, FONT_DIR).apply { mkdirs() }
        val incoming = File(directory, INCOMING_FILE)
        val copied = context.contentResolver.openInputStream(uri)?.use { input ->
            incoming.outputStream().use { output -> PickedFile.copyLimited(input, output, MAX_FONT_BYTES) }
        }
        val isFont = copied != null && copied > 0 && ClockTypefaces.loadFile(incoming.absolutePath) != null
        val target = File(directory, FONT_FILE)
        if (isFont && incoming.renameTo(target)) {
            target
        } else {
            incoming.delete()
            null
        }
    }.getOrNull()

    private fun onImported(file: File?, displayName: String?) {
        if (!fragment.isAdded) {
            return
        }
        if (file == null) {
            showToast(R.string.settings_clock_font_invalid)
            return
        }
        val current = settings.getClockSettings()
        settings.setClockSettings(current.copy(fontFamily = ClockTypefaces.CUSTOM, customFontPath = file.absolutePath))
        settings.setClockFontDisplayName(displayName)
        onChanged()
    }

    private fun showToast(messageRes: Int) {
        if (fragment.isAdded) {
            ShortMessage.show(fragment.requireContext(), messageRes)
        }
    }

    companion object {
        private const val FONT_DIR = "fonts"
        private const val FONT_FILE = "clock_font.ttf"
        private const val INCOMING_FILE = "clock_font_incoming.ttf"
        private const val MAX_FONT_BYTES = 16L * 1024 * 1024
    }
}
