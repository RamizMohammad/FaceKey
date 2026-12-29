package com.loopax.facekey.face

import android.graphics.PointF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Tunables. Enrollment is a continuous Face ID-style sweep: look straight once, then move your
 * head in a slow circle; ticks fill as you pass them and samples are grabbed along the way.
 */
object EnrollConfig {
    // Straight-ahead baseline
    const val SAMPLES_CENTER = 3
    const val CENTER_STABLE_FRAMES = 3
    const val FRONTAL_MAX_DEG = 14f           // left/right
    const val FRONTAL_MAX_PITCH_DEG = 25f     // up/down: a phone held below the face already reads 15–20°
    const val MOVED_RESTART_MS = 4000L        // phone held differently this long mid-sweep → take the straight step again
    const val MAX_CENTER_REJECTS = 3          // this many odd straight samples → start the straight step again

    // Ring sweep
    const val SAMPLES_RING = 2                // per direction slot, grabbed opportunistically (1 is enough to finish)
    const val FINISH_GRACE_MS = 3000L         // ring fully green this long → finish if MIN_RING_SLOTS have samples
    const val MIN_RING_SLOTS = 6
    const val NEAREST_MISSING_DEG = 60f       // once the ring is lit, a sample may fill the nearest missing direction
    const val CENTER_MAX = 0.05f              // relative offset still counted as straight
    const val STRAIGHT_AGAIN_MAX = 0.10f      // looser: "straight again" at the end of a sign-in sweep
    const val RING_MIN = 0.06f                // relative offset that counts as "turned"
    const val RING_MAX = 0.45f
    const val COMFORT_TURN_DEG = 38f          // beyond this the screen asks to turn less
    const val HEAD_FULL_MAG = 0.20f           // offset that fully stretches the ring ticks
    const val COVER_HALF_WIDTH_DEG = 14f      // ticks lit either side of the head direction
    const val COVERAGE_DONE = 0.94f           // fraction of the 72 ticks
    const val EMBED_INTERVAL_MS = 150L        // at most ~6 embeddings/s keeps the preview smooth
    const val SMOOTHING_MS = 95f              // time constant on the head-direction signal
    const val MAX_SPEED = 0.55f               // offset per second; the same on slow and fast phones
    const val SWEEP_GAP_MS = 300L             // between two readings this close in time…
    const val SWEEP_GAP_DEG = 70f             // …and in angle, the ticks passed on the way are lit too
    const val MAX_MOVE_PER_FRAME = 0.035f     // VerifySession only

    // Kept for VerifySession compatibility
    const val STABLE_FRAMES = 3

    // Gates (looser than before; quality still checked on each grabbed sample)
    const val MIN_FACE_WIDTH = 0.22f
    const val MAX_ROLL_DEG = 25f
    const val MAX_ROLL_SWEEP_DEG = 38f        // heads tilt naturally while circling
    const val MAX_EYE_BLINK = 0.6f
    const val MIN_BRIGHTNESS = 45f
    const val MAX_BRIGHTNESS = 220f
    const val MIN_SHARPNESS = 18f

    const val MIN_SIM_CENTER = 0.50f
    const val MIN_SIM_RING = 0.20f
}

/** Pure state for one enrollment. Use from the analysis thread only. */
class EnrollmentSession {

    private val samples = HashMap<Int, MutableList<FloatArray>>()
    val covered = BooleanArray(TICKS)
    private val centerOffsets = mutableListOf<PointF>()
    private var baseline: PointF? = null
    private var smooth: PointF? = null
    private var speed = 0f
    private var smoothAt = 0L
    private var lastAngle: Float? = null
    private var lastAngleAt = 0L
    private var centerRejects = 0

    private var offsetMag = 0f

    /** Roughly back to the straight position the sweep started from. */
    fun nearStraight(): Boolean = centerDone() && offsetMag < EnrollConfig.STRAIGHT_AGAIN_MAX

    /** Head is turned further than a sample can use. */
    var turnedTooFar = false
        private set
    private var centerStable = 0

    /** Screen direction the head points (degrees, 0 = right, clockwise) or null when straight. */
    var headAngle: Float? = null
        private set
    /** 0..1 how far the head is turned (drives tick stretch). */
    var headMag: Float = 0f
        private set

    fun count(slot: Int): Int = samples[slot]?.size ?: 0
    private fun target(slot: Int) = if (slot == FaceTemplate.CENTER) EnrollConfig.SAMPLES_CENTER else EnrollConfig.SAMPLES_RING
    fun needs(slot: Int): Boolean = count(slot) < target(slot)
    fun centerDone(): Boolean = !needs(FaceTemplate.CENTER)
    fun completed(): Set<Int> = FaceTemplate.ALL_SLOTS.filter { !needs(it) }.toSet()
    fun coverage(): Float = covered.count { it } / TICKS.toFloat()
    fun hasSample(slot: Int): Boolean = count(slot) >= 1
    fun ringSlotsWithSamples(): Int = (0..7).count { hasSample(it) }
    fun ringLit(): Boolean = coverage() >= EnrollConfig.COVERAGE_DONE

    private var ringLitSince = 0L

    /**
     * Done when the ring is lit and every direction has a sample, or — so a fully green ring never
     * hangs — when it has been lit for [EnrollConfig.FINISH_GRACE_MS] with enough directions sampled.
     */
    fun isComplete(now: Long): Boolean {
        if (!centerDone() || !ringLit()) {
            ringLitSince = 0L
            return false
        }
        if (ringLitSince == 0L) ringLitSince = now
        if (ringSlotsWithSamples() == 8) return true
        return now - ringLitSince >= EnrollConfig.FINISH_GRACE_MS && ringSlotsWithSamples() >= EnrollConfig.MIN_RING_SLOTS
    }

    /** Direction arcs whose ticks are (almost) all lit: what the 8 progress segments show. */
    fun arcsCovered(): Set<Int> = (0..7).filter { k ->
        (-4..4).count { d -> covered[((k * 9 + d) % TICKS + TICKS) % TICKS] } >= 7
    }.toSet()

    /** Nearest direction still lacking a sample, if within [maxDeg] of [angle]. */
    fun nearestMissing(angle: Float?, maxDeg: Float = EnrollConfig.NEAREST_MISSING_DEG): Int? {
        val a = angle ?: return null
        return (0..7).filter { !hasSample(it) }
            .minByOrNull { angularDistance(it * 45f, a) }
            ?.takeIf { angularDistance(it * 45f, a) <= maxDeg }
    }

    /** First direction that still has no sample (to point the user at once the ring is lit). */
    fun missingSlot(): Int? = (0..7).firstOrNull { !hasSample(it) }

    fun centerMean(): FloatArray? = samples[FaceTemplate.CENTER]?.takeIf { it.isNotEmpty() }?.let { FaceEmbedder.mean(it) }

    /** Smoothed head-direction signal; also updates the speed estimate. Time-based, so frame rate doesn't matter. */
    fun smooth(raw: PointF, now: Long): PointF {
        val prev = smooth
        val dt = (now - smoothAt).coerceIn(1L, 500L)
        val next = if (prev == null) PointF(raw.x, raw.y) else {
            val a = 1f - exp(-dt / EnrollConfig.SMOOTHING_MS)
            PointF(prev.x + (raw.x - prev.x) * a, prev.y + (raw.y - prev.y) * a)
        }
        speed = if (prev == null) 0f else hypot(next.x - prev.x, next.y - prev.y) * 1000f / dt
        smooth = next
        smoothAt = now
        return next
    }

    fun isSteady(): Boolean = speed < EnrollConfig.MAX_SPEED

    fun resetTracking() {
        smooth = null
        centerStable = 0
        headAngle = null
        headMag = 0f
        lastAngle = null
        turnedTooFar = false
    }

    /** A straight sample didn't match the earlier ones. After a few, the earlier ones were the bad ones. */
    fun rejectCenter() {
        if (++centerRejects < EnrollConfig.MAX_CENTER_REJECTS) return
        centerRejects = 0
        samples.remove(FaceTemplate.CENTER)
        centerOffsets.clear()
        baseline = null
        centerStable = 0
    }

    fun relative(offset: PointF): PointF {
        val b = baseline ?: return offset
        return PointF(offset.x - b.x, offset.y - b.y)
    }

    /**
     * Updates head direction and lights ring ticks. Returns CENTER, the direction slot (0..7)
     * the head points at, or null (turned too far / not yet straight).
     */
    fun track(o: FaceObservation, offset: PointF, now: Long): Int? {
        turnedTooFar = false
        if (!centerDone()) {
            headAngle = null
            headMag = 0f
            val frontal = abs(o.yawDeg) < EnrollConfig.FRONTAL_MAX_DEG && abs(o.pitchDeg) < EnrollConfig.FRONTAL_MAX_PITCH_DEG
            return if (frontal) FaceTemplate.CENTER else null
        }
        val r = relative(offset)
        val mag = hypot(r.x, r.y)
        offsetMag = mag
        headMag = (mag / EnrollConfig.HEAD_FULL_MAG).coerceIn(0f, 1f)
        if (mag < EnrollConfig.CENTER_MAX) {
            headAngle = null
            lastAngle = null
            return FaceTemplate.CENTER
        }
        val angle = ((Math.toDegrees(atan2(r.y, r.x).toDouble()) + 360.0) % 360.0).toFloat()
        headAngle = angle
        if (mag < EnrollConfig.RING_MIN) return null

        light(angle)
        // The head moves between two frames; light what it passed on the way or a normal circle leaves holes.
        val prev = lastAngle
        if (prev != null && now - lastAngleAt <= EnrollConfig.SWEEP_GAP_MS) {
            val delta = ((angle - prev + 540f) % 360f) - 180f
            if (abs(delta) <= EnrollConfig.SWEEP_GAP_DEG) {
                var step = 5f
                while (step < abs(delta)) {
                    light(prev + if (delta > 0) step else -step)
                    step += 5f
                }
            }
        }
        lastAngle = angle
        lastAngleAt = now

        turnedTooFar = mag > EnrollConfig.RING_MAX
        if (turnedTooFar) return null
        return directionSlot(r)
    }

    private fun light(angle: Float) {
        for (i in 0 until TICKS) {
            if (angularDistance(i * 5f, angle) <= EnrollConfig.COVER_HALF_WIDTH_DEG) covered[i] = true
        }
    }

    /** Straight-ahead samples need a few steady frames; ring samples don't. */
    fun centerSteady(): Boolean {
        centerStable = if (isSteady()) centerStable + 1 else 0
        return centerStable >= EnrollConfig.CENTER_STABLE_FRAMES
    }

    fun add(slot: Int, embedding: FloatArray, offset: PointF) {
        samples.getOrPut(slot) { mutableListOf() }.add(embedding)
        if (slot == FaceTemplate.CENTER) {
            centerRejects = 0
            centerOffsets += offset
            baseline = PointF(centerOffsets.map { it.x }.average().toFloat(), centerOffsets.map { it.y }.average().toFloat())
            centerStable = 0
        }
    }

    fun toTemplate(modelId: String, dim: Int): FaceTemplate =
        FaceTemplate(modelId, dim, System.currentTimeMillis(), samples.mapValues { it.value.toList() })

    companion object {
        const val TICKS = 72

        /** Screen direction → ring slot 0..7 (0 = right, 2 = down, 4 = left, 6 = up; y grows downward). */
        fun directionSlot(r: PointF): Int {
            val k = (atan2(r.y, r.x) / (PI / 4)).roundToInt()
            return ((k % 8) + 8) % 8
        }

        fun angularDistance(a: Float, b: Float): Float {
            val d = abs(a - b) % 360f
            return if (d > 180f) 360f - d else d
        }

        private val NAMES = listOf("right", "down-right", "down", "down-left", "left", "up-left", "up", "up-right")
        fun directionName(slot: Int): String = NAMES[slot]
    }
}
