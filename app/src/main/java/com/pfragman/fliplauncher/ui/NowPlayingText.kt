package com.pfragman.fliplauncher.ui

/** The two lines of the home page's media window. */
data class NowPlaying(val title: String, val artist: String)

/**
 * Turns what a player reports into a title and an artist. Players that stream plain files often
 * report the file name as the title and the stream address as the artist, so addresses, site tags
 * and file endings are dropped, and "Artist - Title" is split when no artist is given.
 */
object NowPlayingText {
    private val addressToken = Regex("""\S*://\S*""")
    private val siteTag = Regex("""[\[(][^\[\]()]*(?:www\.|https?:)[^\[\]()]*[\])]""", RegexOption.IGNORE_CASE)
    private val fileEnding = Regex("""\.(mp3|flac|ogg|oga|opus|m4a|m4b|aac|wav|wma|alac|aiff?)$""", RegexOption.IGNORE_CASE)
    private val spaces = Regex("""\s+""")
    private const val SEPARATOR = " - "

    fun from(rawTitle: String?, rawArtist: String?): NowPlaying {
        var title = clean(rawTitle)
        var artist = clean(rawArtist)
        if (title.isEmpty()) {
            title = artist
            artist = ""
        }
        if (artist.isEmpty() && title.contains(SEPARATOR)) {
            artist = title.substringBefore(SEPARATOR).trim()
            title = title.substringAfter(SEPARATOR).trim()
        }
        return NowPlaying(title, artist)
    }

    /** Time left as "-2:16" when the length is known, else time played, else nothing. */
    fun timeLabel(positionMillis: Long, durationMillis: Long): String = when {
        positionMillis < 0 -> ""
        durationMillis > 0 -> "-" + clock(durationMillis - positionMillis.coerceAtMost(durationMillis))
        else -> clock(positionMillis)
    }

    /** 81 500 ms reads "1:21"; an hour or more reads "1:02:03". */
    fun clock(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0) / 1000)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%d:%02d".format(minutes, seconds)
        }
    }

    private fun clean(raw: String?): String {
        var text = raw.orEmpty().replace(addressToken, " ").replace(siteTag, " ")
        text = text.replace(spaces, " ").trim()
        val withoutEnding = text.replace(fileEnding, "")
        if (withoutEnding.length != text.length) {
            // A file name: underscores stand in for spaces.
            text = withoutEnding.replace('_', ' ')
        }
        return text.replace(spaces, " ").trim().trim('-').trim()
    }
}
