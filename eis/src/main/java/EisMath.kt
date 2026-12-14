package org.micam.lisa.eis

import kotlin.math.abs

/**
 * Pure-math core of the software EIS fallback. No Android types here so the
 * logic is JVM-unit-testable (see `EisMathTest`).
 *
 * Model: integrate gyroscope rates into small rotation offsets, remove the
 * slow intentional component with a one-pole low-pass (the "smoothed"
 * camera path the user intended), and output the residual jitter as the
 * compensation angles. This mirrors classic gyro-stabilisation practice:
 * compensate `offset - smoothedOffset`, clamped to a maximum crop angle.
 */
object EisMath {

    /** One-pole low-pass step. [alpha] in (0,1); higher = follows motion faster. */
    fun lowPass(previous: Double, sample: Double, alpha: Double): Double {
        require(alpha in 0.0..1.0) { "alpha must be in [0,1]" }
        return previous + alpha * (sample - previous)
    }

    /** Deadband: values below [deadbandRad] are treated as zero (sensor noise). */
    fun deadband(valueRad: Double, deadbandRad: Double): Double =
        if (abs(valueRad) < deadbandRad) 0.0 else valueRad

    fun clamp(valueRad: Double, maxAbsRad: Double): Double =
        valueRad.coerceIn(-maxAbsRad, maxAbsRad)

    /**
     * Integrate [rateRadPerSec] over [dtSec], then return the compensation
     * offset = integrated - smoothed(integrated), clamped to [maxCompensationRad].
     */
    fun compensate(
        integratedRad: Double,
        smoothedRad: Double,
        maxCompensationRad: Double,
    ): Double = clamp(integratedRad - smoothedRad, maxCompensationRad)
}

/** Mutable smoothing state for one axis. Not thread-safe; confine to the sensor thread. */
class AxisSmoother(
    private val alpha: Double = 0.02,
    private val maxCompensationRad: Double = 0.06, // ~3.4 degrees of crop headroom
    private val deadbandRad: Double = 0.0005,
) {
    var integratedRad: Double = 0.0
        private set
    var smoothedRad: Double = 0.0
        private set

    /** Feed one gyro sample; returns the compensation angle for this axis. */
    fun step(rateRadPerSec: Double, dtSec: Double): Double {
        if (dtSec <= 0.0 || dtSec > 0.5) return compensation()
        integratedRad += EisMath.deadband(rateRadPerSec, deadbandRad) * dtSec
        smoothedRad = EisMath.lowPass(smoothedRad, integratedRad, alpha)
        return compensation()
    }

    fun compensation(): Double = EisMath.compensate(integratedRad, smoothedRad, maxCompensationRad)

    fun reset() {
        integratedRad = 0.0
        smoothedRad = 0.0
    }
}
