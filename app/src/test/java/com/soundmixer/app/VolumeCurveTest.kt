package com.soundmixer.app

import com.soundmixer.app.audio.VolumeCurve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeCurveTest {

    @Test
    fun endpoints_mapAccurately() {
        assertEquals(0f, VolumeCurve.percentToLinearGain(0), 1e-6f)
        assertEquals(1f, VolumeCurve.percentToLinearGain(100), 1e-6f)
        assertEquals(0, VolumeCurve.linearGainToPercent(0f))
        assertEquals(100, VolumeCurve.linearGainToPercent(1f))
    }

    @Test
    fun midpoint_followsPerceptualQuadraticTaper() {
        val midGain = VolumeCurve.percentToLinearGain(50)
        assertEquals(0.25f, midGain, 1e-5f)
        assertEquals(50, VolumeCurve.linearGainToPercent(midGain))
    }

    @Test
    fun linearGainToDb_handlesMuteAndFullScale() {
        assertEquals(-96f, VolumeCurve.linearGainToDb(0f), 1e-4f)
        assertEquals(0f, VolumeCurve.linearGainToDb(1f), 1e-4f)
        // 0.5 linear gain is approximately -6.02 dB
        assertEquals(-6.0206f, VolumeCurve.linearGainToDb(0.5f), 0.05f)
    }

    @Test
    fun clamping_preventsOutOfRangeValues() {
        assertEquals(0f, VolumeCurve.percentToLinearGain(-20), 1e-6f)
        assertEquals(1f, VolumeCurve.percentToLinearGain(150), 1e-6f)
        assertTrue(VolumeCurve.linearGainToDb(-5f) == -96f)
        assertTrue(VolumeCurve.linearGainToDb(5f) == 0f)
    }
}
