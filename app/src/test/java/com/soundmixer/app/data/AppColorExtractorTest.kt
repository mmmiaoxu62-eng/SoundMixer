package com.soundmixer.app.data

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppColorExtractorTest {

    @Test
    fun selectsDominantRedIgnoringWhiteBackground() {
        val pixels = IntArray(64) { idx ->
            if (idx < 40) 0xFFFFFFFF.toInt() else 0xFFE60026.toInt()
        }
        val accent = AppColorExtractor.selectVibrantColor(pixels)
        assertNotNull(accent)
        val r = (accent!! ushr 16) and 0xFF
        val g = (accent ushr 8) and 0xFF
        val b = accent and 0xFF
        assertTrue("Expected red channel dominant (r=$r, g=$g, b=$b)", r > g && r > b)
    }

    @Test
    fun returnsNullForPureMonochromeOrTransparentIcons() {
        val grayscale = IntArray(64) { idx ->
            if (idx % 2 == 0) 0xFFFFFFFF.toInt() else 0xFF222222.toInt()
        }
        assertNull(AppColorExtractor.selectVibrantColor(grayscale))

        val transparent = IntArray(64) { 0x00FF0000 }
        assertNull(AppColorExtractor.selectVibrantColor(transparent))
    }
}
