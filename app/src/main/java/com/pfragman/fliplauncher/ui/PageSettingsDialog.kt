package com.pfragman.fliplauncher.ui

import android.content.Context

/** Settings of one page, opened with the left modifier key. Center changes a row, Back or the left modifier key closes. */
class PageSettingsDialog(
    private val context: Context,
    private val title: String,
    private val entries: List<Entry>,
    private val onClosed: () -> Unit = {},
    private val onChanged: () -> Unit
) {
    sealed class Entry(val title: String)

    /** A value that LEFT and RIGHT step through; [onStep] gets -1 or 1, and Center counts as RIGHT. */
    class Stepped(title: String, val value: () -> String, val onStep: (Int) -> Unit) : Entry(title)

    class Switch(title: String, val isOn: () -> Boolean, val onToggle: () -> Unit) : Entry(title)

    /** Opens a window of its own on Center; that window calls the function it is given when it has closed. */
    class Link(title: String, val value: () -> String, val onOpen: (onClosed: () -> Unit) -> Unit) : Entry(title)

    private val rows = ArrayList<SettingsItemView>()

    fun show() {
        val window = ListWindow(context)
        window.setTitle(title)
        entries.forEach { rows.add(addRow(window, it)) }
        window.dialog.setOnDismissListener { onClosed() }
        render()
        window.show()
        rows.firstOrNull()?.requestFocus()
    }

    private fun addRow(window: ListWindow, entry: Entry): SettingsItemView = when (entry) {
        is Stepped -> window.addRow(entry.title) {}.also { row ->
            row.setOnStep { direction -> change { entry.onStep(direction) } }
        }
        is Switch -> window.addRow(entry.title) { change(entry.onToggle) }
        is Link -> window.addRow(entry.title) { entry.onOpen(::render) }
    }

    private fun change(action: () -> Unit) {
        action()
        onChanged()
        render()
    }

    private fun render() = rows.forEachIndexed { index, row ->
        when (val entry = entries[index]) {
            is Stepped -> row.setValue(entry.value())
            is Switch -> row.setChecked(entry.isOn())
            is Link -> row.setValue(entry.value())
        }
    }
}
