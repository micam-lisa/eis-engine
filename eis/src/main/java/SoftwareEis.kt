package org.micam.lisa.eis

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import java.io.File
import java.io.FileWriter
import java.io.PrintWriter

/** One compensated sample emitted by [SoftwareEisController]. */
data class EisSample(
    val timestampNs: Long,
    /** Rotation about the camera X axis (pitch), radians, compensated. */
    val pitchRad: Double,
    /** Rotation about the camera Y axis (yaw), radians, compensated. */
    val yawRad: Double,
    /** Rotation about the optical Z axis (roll), radians, compensated. */
    val rollRad: Double,
)

/**
 * Gyroscope-driven software stabilisation fallback.
 *
 * Used only when the HAL does not advertise a usable
 * `CONTROL_VIDEO_STABILIZATION_MODE` for the active stream (see
 * [EisNegotiator]). The controller integrates gyroscope samples through
 * [AxisSmoother]s and pushes compensation angles to [onCompensation], which
 * the UI applies as a small crop/translation of the preview surface.
 *
 * This compensates the *preview during recording* and records a CSV
 * (`timestamp_ns,pitch_rad,yaw_rad,roll_rad`) so the compensation applied to
 * any given frame can be audited offline. It is labelled `SW EIS (fallback)`
 * in the UI and is never presented as Xiaomi SuperEIS (a CamX-private HAL mode).
 */
class SoftwareEisController(
    context: Context,
    private val onCompensation: (EisSample) -> Unit,
    alpha: Double = 0.02,
    maxCompensationRad: Double = 0.06,
) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gyroscope: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val pitch = AxisSmoother(alpha = alpha, maxCompensationRad = maxCompensationRad)
    private val yaw = AxisSmoother(alpha = alpha, maxCompensationRad = maxCompensationRad)
    private val roll = AxisSmoother(alpha = alpha, maxCompensationRad = maxCompensationRad)

    private var lastTimestampNs: Long = -1
    private var csvWriter: PrintWriter? = null
    private var running = false

    val isAvailable: Boolean get() = gyroscope != null
    val isRunning: Boolean get() = running

    /** Start listening; appends compensation CSV to [csvFile] when non-null. */
    fun start(csvFile: File? = null) {
        val gyro = gyroscope ?: run {
            Log.w(TAG, "no gyroscope sensor; software EIS unavailable")
            return
        }
        reset()
        if (csvFile != null) {
            csvFile.parentFile?.mkdirs()
            csvWriter = PrintWriter(FileWriter(csvFile, true)).also {
                it.println("timestamp_ns,pitch_rad,yaw_rad,roll_rad")
            }
        }
        sensorManager.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME)
        running = true
        Log.i(TAG, "software EIS started (csv=${csvFile?.name ?: "none"})")
    }

    fun stop() {
        if (!running) return
        sensorManager.unregisterListener(this)
        csvWriter?.flush()
        csvWriter?.close()
        csvWriter = null
        running = false
        Log.i(TAG, "software EIS stopped")
    }

    fun reset() {
        pitch.reset(); yaw.reset(); roll.reset()
        lastTimestampNs = -1
    }

    @Volatile var verboseEnabled: Boolean = true
    private var sampleCount: Int = 0

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_GYROSCOPE) return
        val ts = event.timestamp
        if (lastTimestampNs < 0) {
            lastTimestampNs = ts
            return
        }
        val dtSec = (ts - lastTimestampNs) / 1e9
        lastTimestampNs = ts
        val sample = EisSample(
            timestampNs = ts,
            pitchRad = pitch.step(event.values[0].toDouble(), dtSec),
            yawRad = yaw.step(event.values[1].toDouble(), dtSec),
            rollRad = roll.step(event.values[2].toDouble(), dtSec),
        )
        csvWriter?.println("${sample.timestampNs},${sample.pitchRad},${sample.yawRad},${sample.rollRad}")
        if (verboseEnabled && ++sampleCount % 120 == 0) {
            Log.v(TAG, "V/ gyro #$sampleCount pitch=${sample.pitchRad} yaw=${sample.yawRad} roll=${sample.rollRad}")
        }
        onCompensation(sample)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object { const val TAG = "EisEngine" }
}
