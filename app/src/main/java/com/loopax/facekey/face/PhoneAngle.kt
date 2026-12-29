package com.loopax.facekey.face

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sqrt

/** What is wrong with how the phone is held, from the user's point of view. */
enum class PhoneAngle {
    OK,
    TOO_LOW,          // the camera looks up at the face
    TOO_HIGH,         // the camera looks down on the face
    MOVE_LEFT,        // phone should go to the user's left
    MOVE_RIGHT,
    TILTED,           // face appears rotated in the picture
    MOVED,            // phone was turned during the sweep, instead of the head
}

/**
 * Phone angle checks. Before the sweep the face angle seen by the camera tells how the phone is held.
 * During the sweep the head turns on purpose, so there the phone's own gravity sensor is used instead.
 */
object PhoneAngles {
    // Largest face angle (degrees) at which the phone still counts as straight in front.
    private const val MAX_UP = 16f
    private const val MAX_DOWN = 18f
    private const val MAX_SIDE = 12f
    private const val MAX_ROLL = 15f
    private const val MARGIN = 3f        // once a warning shows, come this much closer to clear it
    private const val MAX_PHONE_TURN = 20f

    /** Pitch is negative when the face appears to look up; yaw is negative when it points to the user's right. */
    fun beforeSweep(o: FaceObservation, previous: PhoneAngle): PhoneAngle {
        fun limit(base: Float, warning: PhoneAngle) = if (previous == warning) base - MARGIN else base
        return when {
            abs(o.rollDeg) > limit(MAX_ROLL, PhoneAngle.TILTED) -> PhoneAngle.TILTED
            o.pitchDeg < -limit(MAX_UP, PhoneAngle.TOO_LOW) -> PhoneAngle.TOO_LOW
            o.pitchDeg > limit(MAX_DOWN, PhoneAngle.TOO_HIGH) -> PhoneAngle.TOO_HIGH
            o.yawDeg < -limit(MAX_SIDE, PhoneAngle.MOVE_RIGHT) -> PhoneAngle.MOVE_RIGHT
            o.yawDeg > limit(MAX_SIDE, PhoneAngle.MOVE_LEFT) -> PhoneAngle.MOVE_LEFT
            else -> PhoneAngle.OK
        }
    }

    /** [start] and [now] are gravity readings; without a sensor the phone is assumed to be still. */
    fun duringSweep(start: FloatArray?, now: FloatArray?, previous: PhoneAngle): PhoneAngle {
        if (start == null || now == null) return PhoneAngle.OK
        val limit = if (previous == PhoneAngle.MOVED) MAX_PHONE_TURN - MARGIN else MAX_PHONE_TURN
        return if (degreesBetween(start, now) > limit) PhoneAngle.MOVED else PhoneAngle.OK
    }

    private fun degreesBetween(a: FloatArray, b: FloatArray): Float {
        val dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        val la = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2])
        val lb = sqrt(b[0] * b[0] + b[1] * b[1] + b[2] * b[2])
        if (la < 0.1f || lb < 0.1f) return 0f
        return Math.toDegrees(acos((dot / (la * lb)).coerceIn(-1f, 1f)).toDouble()).toFloat()
    }
}
