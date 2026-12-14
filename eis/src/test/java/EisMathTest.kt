package org.micam.lisa.eis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EisMathTest {

    @Test
    fun lowPass_convergesToSample() {
        var state = 0.0
        repeat(200) { state = EisMath.lowPass(state, 1.0, 0.05) }
        assertEquals(1.0, state, 1e-3)
    }

    @Test
    fun deadband_zeroesNoise() {
        assertEquals(0.0, EisMath.deadband(0.0001, 0.001), 0.0)
        assertEquals(0.2, EisMath.deadband(0.2, 0.001), 0.0)
    }

    @Test
    fun clamp_boundsCompensation() {
        assertEquals(0.06, EisMath.clamp(5.0, 0.06), 0.0)
        assertEquals(-0.06, EisMath.clamp(-5.0, 0.06), 0.0)
    }

    @Test
    fun smoother_compensatesSuddenJitter() {
        val axis = AxisSmoother(alpha = 0.02, maxCompensationRad = 0.06)
        // Sudden 1 rad/s shake for 100 ms: integrated motion must produce
        // a non-zero compensation, bounded by the clamp.
        var out = 0.0
        repeat(10) { out = axis.step(1.0, 0.01) }
        assertTrue("expected non-zero compensation, got $out", out != 0.0)
        assertTrue("compensation must respect clamp", kotlin.math.abs(out) <= 0.06)
    }

    @Test
    fun smoother_ignoresInvalidDt() {
        val axis = AxisSmoother()
        val before = axis.integratedRad
        axis.step(10.0, 0.0)
        axis.step(10.0, 5.0)
        assertEquals(before, axis.integratedRad, 0.0)
    }
}
