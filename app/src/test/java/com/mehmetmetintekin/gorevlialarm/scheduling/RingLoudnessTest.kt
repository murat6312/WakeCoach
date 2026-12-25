package com.mehmetmetintekin.gorevlialarm.scheduling

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RingLoudnessTest {

    @Test
    fun fullVolumeUnlessThereIsAReason() {
        assertEquals(1f, ringLoudness(inCall = false, solving = false, headphones = false))
        assertTrue(ringLoudness(inCall = false, solving = true, headphones = false) < 0.5f)
    }

    @Test
    fun aPhoneAtTheEarIsOnlyWhisperedTo() {
        for (solving in listOf(true, false)) for (headphones in listOf(true, false)) {
            assertTrue(ringLoudness(inCall = true, solving, headphones) <= 0.1f)
        }
    }

    @Test
    fun headphonesNeverGetTheFullVolume() {
        assertEquals(0.3f, ringLoudness(inCall = false, solving = false, headphones = true))
        assertEquals("solving is quieter still", 0.2f, ringLoudness(inCall = false, solving = true, headphones = true))
    }
}
