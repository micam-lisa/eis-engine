package org.micam.lisa.eis

/**
 * Hardware/software EIS negotiation (pure logic, JVM-testable).
 *
 * Mirrors `CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE` values as ints so
 * this file needs no Android dependency:
 *  OFF=0, ON=1, PREVIEW_STABILIZATION=2 (API 31+).
 * OIS mirrors `LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION`: NONE=0, STABLE_VIDEO=1.
 *
 * Stock MiCam additionally gates EIS per resolution/fps via vendor caps
 * (`com.xiaomi.capabilities.videoStabilization.60fpsSupported` etc.); the
 * caller therefore re-runs [decide] per stream configuration and this engine
 * falls through to software compensation instead of silently disabling.
 */
object EisNegotiator {

    const val STAB_OFF = 0
    const val STAB_ON = 1
    const val STAB_PREVIEW = 2

    const val OIS_NONE = 0
    const val OIS_STABLE_VIDEO = 1

    enum class Path { HARDWARE_ON, HARDWARE_PREVIEW, SOFTWARE_FALLBACK, UNAVAILABLE }

    data class Decision(
        val path: Path,
        /** Camera2 value to program, or -1 when no HW mode applies. */
        val controlVideoStabilizationMode: Int,
        val oisMode: Int,
        val reason: String,
    )

    fun decide(
        userEnabled: Boolean,
        advertisedStabModes: IntArray,
        advertisedOisModes: IntArray,
        previewStabilizationRequested: Boolean = true,
    ): Decision {
        val ois = if (OIS_STABLE_VIDEO in advertisedOisModes) OIS_STABLE_VIDEO else OIS_NONE
        if (!userEnabled) {
            return Decision(Path.UNAVAILABLE, STAB_OFF, OIS_NONE, "user disabled EIS")
        }
        val hasOn = STAB_ON in advertisedStabModes
        val hasPreview = STAB_PREVIEW in advertisedStabModes
        return when {
            hasPreview && previewStabilizationRequested ->
                Decision(Path.HARDWARE_PREVIEW, STAB_PREVIEW, ois,
                    "HAL advertises PREVIEW_STABILIZATION (preview + record EIS)")
            hasOn ->
                Decision(Path.HARDWARE_ON, STAB_ON, ois,
                    "HAL advertises CONTROL_VIDEO_STABILIZATION_MODE_ON")
            else ->
                Decision(Path.SOFTWARE_FALLBACK, STAB_OFF, ois,
                    "HAL advertises no video stabilization mode " +
                        "(advertised=${advertisedStabModes.toList()}); using gyro software fallback")
        }
    }
}
