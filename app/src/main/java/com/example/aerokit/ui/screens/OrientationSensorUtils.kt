package com.example.aerokit.ui.screens

import android.content.Context
import android.hardware.SensorManager
import android.os.Build
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

private val CARDINAL_POINTS = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
internal val COMPASS_CARDINAL_ANGLES = listOf(
    0 to "N", 45 to "NE", 90 to "E", 135 to "SE",
    180 to "S", 225 to "SW", 270 to "W", 315 to "NW"
)

enum class MagneticFieldState(val label: String) {
    NORMAL("Normal Earth Field"),
    LOW("Weak Field"),
    INTERFERENCE("Magnetic Interference")
}

fun azimuthToCardinal(degrees: Float): String {
    val normalized = ((degrees % 360f) + 360f) % 360f
    val index = ((normalized + 22.5f) / 45f).toInt() % 8
    return CARDINAL_POINTS[index]
}

fun cardinalFullName(code: String): String = when (code) {
    "N" -> "North"
    "NE" -> "North-East"
    "E" -> "East"
    "SE" -> "South-East"
    "S" -> "South"
    "SW" -> "South-West"
    "W" -> "West"
    "NW" -> "North-West"
    else -> code
}

fun smoothAzimuthDegrees(current: Float, target: Float, alpha: Float = 0.22f): Float {
    val curNorm = ((current % 360f) + 360f) % 360f
    val tgtNorm = ((target % 360f) + 360f) % 360f
    val delta = ((tgtNorm - curNorm + 540f) % 360f) - 180f
    return ((curNorm + alpha * delta) % 360f + 360f) % 360f
}

/**
 * Shortest signed angular difference from [currentDegrees] to [targetDegrees] in [-180, 180].
 * Positive indicates target is clockwise (to the right); negative indicates counter-clockwise (left).
 */
fun signedHeadingDeltaDegrees(targetDegrees: Float, currentDegrees: Float): Float {
    val curNorm = ((currentDegrees % 360f) + 360f) % 360f
    val tgtNorm = ((targetDegrees % 360f) + 360f) % 360f
    val delta = ((tgtNorm - curNorm + 540f) % 360f) - 180f
    return if (delta == -180f) 180f else delta
}

/**
 * Maps Android [Surface] display rotation constants to [SensorManager.remapCoordinateSystem] axes.
 */
@Suppress("DEPRECATION")
fun remapAxesForSurfaceRotation(surfaceRotation: Int): Pair<Int, Int> = when (surfaceRotation) {
    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
}

/**
 * Extracts normalized azimuth [0, 360) from a 3x3 rotation matrix while respecting display rotation.
 */
fun extractAzimuthFromRotationMatrix(
    rawRotationMatrix: FloatArray,
    surfaceRotation: Int,
    remappedMatrix: FloatArray = FloatArray(9),
    orientationAngles: FloatArray = FloatArray(3)
): Float {
    val (axisX, axisY) = remapAxesForSurfaceRotation(surfaceRotation)
    val matrixToUse = if (
        axisX == SensorManager.AXIS_X && axisY == SensorManager.AXIS_Y
    ) {
        rawRotationMatrix
    } else if (SensorManager.remapCoordinateSystem(rawRotationMatrix, axisX, axisY, remappedMatrix)) {
        remappedMatrix
    } else {
        rawRotationMatrix
    }
    SensorManager.getOrientation(matrixToUse, orientationAngles)
    return ((Math.toDegrees(orientationAngles[0].toDouble()).toFloat()) + 360f) % 360f
}

/**
 * Returns (pitchDegrees, rollDegrees) in [-90, 90] from a device gravity/acceleration vector,
 * automatically adjusting for the active [surfaceRotation].
 * When flat face-up (gx = 0, gy = 0, gz = 9.81), returns (0f, 0f).
 */
fun computePitchRollDegrees(
    gx: Float,
    gy: Float,
    gz: Float,
    surfaceRotation: Int = Surface.ROTATION_0
): Pair<Float, Float> {
    val (screenX, screenY) = when (surfaceRotation) {
        Surface.ROTATION_90 -> -gy to gx
        Surface.ROTATION_180 -> -gx to -gy
        Surface.ROTATION_270 -> gy to -gx
        else -> gx to gy
    }
    val pitch = Math.toDegrees(
        atan2(screenY.toDouble(), hypot(screenX.toDouble(), gz.toDouble()))
    ).toFloat()
    val roll = Math.toDegrees(
        atan2(screenX.toDouble(), hypot(screenY.toDouble(), gz.toDouble()))
    ).toFloat()
    return pitch to roll
}

fun computeMagneticFluxMicroTesla(mx: Float, my: Float, mz: Float): Float =
    sqrt((mx * mx + my * my + mz * mz).toDouble()).toFloat()

fun classifyMagneticField(fluxMicroTesla: Float): MagneticFieldState = when {
    fluxMicroTesla < 20f -> MagneticFieldState.LOW
    fluxMicroTesla > 75f -> MagneticFieldState.INTERFERENCE
    else -> MagneticFieldState.NORMAL
}

@Suppress("DEPRECATION")
internal fun resolveDisplayRotation(context: Context): Int {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display?.rotation
        } else {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val display: Display? = wm?.defaultDisplay
            display?.rotation
        } ?: Surface.ROTATION_0
    } catch (_: Exception) {
        Surface.ROTATION_0
    }
}
