package com.loopax.facekey.face

import android.graphics.PointF
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/** Tunables for verification. Similarity thresholds depend on the embedding model: tune with debug numbers. */
object VerifyConfig {
    const val RING_STEPS = 2                 // random directions after "look straight"
    const val STABLE_FRAMES = 2
    const val DIRECTION_TOLERANCE_DEG = 30f  // "up-right" accepts anything within ±30°
    const val TOTAL_TIMEOUT_MS = 20_000L     // of usable time: good light, right distance, face in view
    const val MAX_OPEN_MS = 45_000L          // whatever happens, stop after this long
    const val SETTLE_MS = 500L               // camera exposure settling before the first sample
    const val MAX_FACE_GAP_MS = 700L         // face lost longer than this after starting = start over

    // Decision is made over the whole challenge, not on one frame:
    const val MIN_SIM_HARD = 0.30f           // below this on any step = clearly someone else → fail at once
    const val MIN_SIM_AVERAGE = 0.45f        // mean over the 3 steps
    const val MIN_SIM_BEST = 0.52f           // at least one step must match well
    const val MAX_SPOOF_STEPS = 1            // (legacy 3-step challenge)

    // Sign-in sweep (same Face ID-style circle as enrollment)
    const val SWEEP_COVERAGE = 0.85f         // fraction of the ring to light before deciding
    const val MIN_RING_SAMPLES = 4           // turned samples needed besides the straight ones
    const val MIN_LIVENESS_CHECKS = 5       // sharp frames the liveness model must judge before a decision
    const val FINAL_CHECKS = 3               // of those, taken looking straight again after the sweep
    const val MAX_SPOOF_FRACTION = 0.34f     // liveness may flag up to a third of samples (model is noisy)
    // Kept for the debug overlay
    const val MIN_SIM_CENTER = MIN_SIM_HARD
    const val MIN_SIM_RING = MIN_SIM_HARD
}

/** Challenge = straight, then [VerifyConfig.RING_STEPS] random directions at least 90° apart. */
class VerifySession(private val template: FaceTemplate, random: Random = Random.Default) {

    val steps: List<Int> = buildList {
        add(FaceTemplate.CENTER)
        var prev = -1
        repeat(VerifyConfig.RING_STEPS) {
            var slot: Int
            do {
                slot = random.nextInt(8)
            } while (prev >= 0 && ringDistance(slot, prev) < 2)
            add(slot)
            prev = slot
        }
    }

    var stepIndex = 0
        private set
    val target: Int get() = steps.getOrElse(stepIndex) { steps.last() }
    val passed: Set<Int> get() = steps.take(stepIndex).toSet()
    val similarities = mutableListOf<Float>()
    val realScores = mutableListOf<Float>()

    private var baseline: PointF? = null
    private var lastOffset: PointF? = null
    private var stable = 0

    fun relative(offset: PointF): PointF {
        val b = baseline ?: return offset
        return PointF(offset.x - b.x, offset.y - b.y)
    }

    /** Is the face currently in the pose the challenge asks for? */
    fun atTarget(o: FaceObservation, offset: PointF): Boolean {
        if (target == FaceTemplate.CENTER) {
            return abs(o.yawDeg) < EnrollConfig.FRONTAL_MAX_DEG && abs(o.pitchDeg) < EnrollConfig.FRONTAL_MAX_DEG
        }
        val r = relative(offset)
        val mag = hypot(r.x, r.y)
        if (mag !in EnrollConfig.RING_MIN..EnrollConfig.RING_MAX) return false
        val angle = ((Math.toDegrees(kotlin.math.atan2(r.y, r.x).toDouble()) + 360.0) % 360.0).toFloat()
        return EnrollmentSession.angularDistance(angle, target * 45f) <= VerifyConfig.DIRECTION_TOLERANCE_DEG
    }

    fun updateStability(offset: PointF): Boolean {
        val prev = lastOffset
        val moved = prev != null && hypot(offset.x - prev.x, offset.y - prev.y) > EnrollConfig.MAX_MOVE_PER_FRAME
        stable = if (moved) 1 else stable + 1
        lastOffset = offset
        return stable >= VerifyConfig.STABLE_FRAMES
    }

    fun resetStability() {
        stable = 0
        lastOffset = null
    }

    /** Best cosine similarity of [embedding] against the enrolled samples for the current target. */
    private val allSamples: List<FloatArray> = template.slots.values.flatten()

    /**
     * Best match against the pose's own samples or any enrolled sample. Pose-only matching was
     * too fragile (a slightly different head angle than enrollment scored low).
     */
    fun similarity(embedding: FloatArray): Float {
        val own = template.slots[target].orEmpty().maxOfOrNull { FaceEmbedder.cosine(embedding, it) } ?: 0f
        val any = allSamples.maxOfOrNull { FaceEmbedder.cosine(embedding, it) } ?: 0f
        return maxOf(own, any)
    }

    var spoofSteps = 0

    fun minSimilarity(): Float =
        if (target == FaceTemplate.CENTER) VerifyConfig.MIN_SIM_CENTER else VerifyConfig.MIN_SIM_RING

    /** Records a passed step; returns true when the whole challenge is done. */
    fun pass(offset: PointF, similarity: Float, realScore: Float?): Boolean {
        if (target == FaceTemplate.CENTER) baseline = offset
        similarities += similarity
        realScore?.let { realScores += it }
        stepIndex++
        resetStability()
        return stepIndex >= steps.size
    }

    companion object {
        fun ringDistance(a: Int, b: Int): Int {
            val d = abs(a - b) % 8
            return minOf(d, 8 - d)
        }

        private val NAMES = listOf("right", "down-right", "down", "down-left", "left", "up-left", "up", "up-right")
        fun directionName(slot: Int): String = NAMES[slot]
    }
}
