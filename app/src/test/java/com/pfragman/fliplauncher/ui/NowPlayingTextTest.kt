package com.pfragman.fliplauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class NowPlayingTextTest {

    @Test
    fun titleAndArtist_areKeptAsGiven() {
        assertEquals(NowPlaying("Blue in Green", "Miles Davis"), NowPlayingText.from("Blue in Green", "Miles Davis"))
    }

    @Test
    fun fileNameWithStreamAddress_becomesArtistAndTitle() {
        val playing = NowPlayingText.from(
            "Muhammed Felfel - Wall of Memories [www.slider.kz].mp3",
            "http://192.168.10.101:5082/rest/stream?u=x&id=tr-627"
        )
        assertEquals(NowPlaying("Wall of Memories", "Muhammed Felfel"), playing)
    }

    @Test
    fun titleWithDash_isNotSplitWhenArtistIsKnown() {
        assertEquals(NowPlaying("Intro - Live", "Band"), NowPlayingText.from("Intro - Live", "Band"))
    }

    @Test
    fun fileName_losesEndingAndUnderscores() {
        assertEquals(NowPlaying("my_song", ""), NowPlayingText.from("my_song", null))
        assertEquals(NowPlaying("my song", ""), NowPlayingText.from("my_song.FLAC", null))
    }

    @Test
    fun onlyArtist_isShownAsTitle() {
        assertEquals(NowPlaying("Radio One", ""), NowPlayingText.from(null, "Radio One"))
    }

    @Test
    fun nothingUseful_isEmpty() {
        assertEquals(NowPlaying("", ""), NowPlayingText.from("https://example.com/a.mp3", null))
    }

    @Test
    fun clock_formatsMinutesAndHours() {
        assertEquals("0:00", NowPlayingText.clock(-5))
        assertEquals("1:21", NowPlayingText.clock(81_525))
        assertEquals("1:02:03", NowPlayingText.clock(3_723_000))
    }

    @Test
    fun timeLabel_countsDownWhenTheLengthIsKnown() {
        assertEquals("-2:16", NowPlayingText.timeLabel(81_000, 217_000))
        assertEquals("-0:00", NowPlayingText.timeLabel(300_000, 217_000))
        assertEquals("1:21", NowPlayingText.timeLabel(81_000, 0))
        assertEquals("", NowPlayingText.timeLabel(-1, 217_000))
    }
}
