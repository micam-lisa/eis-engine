package org.micam.lisa.eis

import org.junit.Assert.assertEquals
import org.junit.Test

class EisNegotiatorTest {

    @Test
    fun userDisabled_isUnavailable() {
        val d = EisNegotiator.decide(false, intArrayOf(1, 2), intArrayOf(1))
        assertEquals(EisNegotiator.Path.UNAVAILABLE, d.path)
    }

    @Test
    fun previewAdvertised_prefersHardwarePreview() {
        val d = EisNegotiator.decide(true, intArrayOf(0, 1, 2), intArrayOf(0))
        assertEquals(EisNegotiator.Path.HARDWARE_PREVIEW, d.path)
        assertEquals(EisNegotiator.STAB_PREVIEW, d.controlVideoStabilizationMode)
    }

    @Test
    fun onOnly_usesHardwareOn() {
        val d = EisNegotiator.decide(true, intArrayOf(0, 1), intArrayOf(1))
        assertEquals(EisNegotiator.Path.HARDWARE_ON, d.path)
        assertEquals(1, d.oisMode)
    }

    @Test
    fun nothingAdvertised_fallsBackToSoftware() {
        val d = EisNegotiator.decide(true, intArrayOf(0), intArrayOf(0))
        assertEquals(EisNegotiator.Path.SOFTWARE_FALLBACK, d.path)
        assertEquals(EisNegotiator.STAB_OFF, d.controlVideoStabilizationMode)
    }
}
