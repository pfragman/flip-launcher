package com.pfragman.fliplauncher.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationParserTest {

    @Test
    fun extractTitle_prefersExtraTitle() {
        val extras = mapOf(
            EXTRA_TITLE to "Caller",
            EXTRA_TEXT to "Incoming call"
        )

        assertEquals("Caller", NotificationParser.extractTitle(extras))
    }

    @Test
    fun extractBody_readsTextAndBigText() {
        val extras = mapOf(
            EXTRA_TITLE to "Alice",
            EXTRA_TEXT to "Voice call"
        )

        assertEquals("Voice call", NotificationParser.extractBody(extras, "Alice"))
    }

    @Test
    fun extractBody_fallsBackToSubTextWhenTextMissing() {
        val extras = mapOf(
            EXTRA_TITLE to "Bob",
            EXTRA_SUB_TEXT to "Ringing..."
        )

        assertEquals("Ringing...", NotificationParser.extractBody(extras, "Bob"))
    }

    @Test
    fun extractBody_fallsBackToFirstNonTitleExtra() {
        val extras = mapOf(
            EXTRA_TITLE to "Charlie",
            "android.customLine" to "WhatsApp voice call"
        )

        assertEquals("WhatsApp voice call", NotificationParser.extractBody(extras, "Charlie"))
    }

    @Test
    fun extractBody_ignoresTemplateAndAppNameExtras() {
        val extras = mapOf<String, CharSequence?>(
            EXTRA_TEMPLATE to "android.app.Notification\$BigTextStyle",
            "android.substName" to "Some App",
            EXTRA_TITLE to "Dana"
        )

        assertEquals("", NotificationParser.extractBody(extras, "Dana"))
    }

    @Test
    fun extractBody_returnsEmptyWhenNothingUseful() {
        val extras = mapOf<String, CharSequence?>(
            EXTRA_TITLE to "Only title"
        )

        assertEquals("", NotificationParser.extractBody(extras, "Only title"))
    }

    private companion object {
        const val EXTRA_TITLE = "android.title"
        const val EXTRA_TEXT = "android.text"
        const val EXTRA_SUB_TEXT = "android.subText"
        const val EXTRA_TEMPLATE = "android.template"
    }
}
