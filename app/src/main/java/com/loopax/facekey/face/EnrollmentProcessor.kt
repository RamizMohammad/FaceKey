package com.loopax.facekey.face

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import com.loopax.facekey.face.EnrollConfig as C
import java.io.Closeable
import kotlin.math.abs

data class EnrollUiState(
    val hint: String,
    val completed: Set<Int>,
    val activeSlot: Int? = null,
    val debug: String = "",
    val template: FaceTemplate? = null, // non-null once enrollment is finished
    val guide: GuideState? = null,
    val light: LightLevel = LightLevel.UNKNOWN,
    val colorCast: String? = null,
    val distance: FaceDistance = FaceDistance.UNKNOWN,
    val covered: BooleanArray? = null,  // 72 ring ticks lit so far
    val arcsCovered: Set<Int> = emptySet(),
    val coverage: Float = 0f,
    val headAngle: Float? = null,       // where the ring should stretch towards
    val headMag: Float = 0f,
    val centerDone: Boolean = false,
    val angle: PhoneAngle = PhoneAngle.OK,
)

/**
 * Runs on the camera analysis thread: frame → landmarks → direction/coverage → opportunistic samples.
 * Setup is restricted: no sample is taken under strong coloured light or at the wrong distance.
 */
class EnrollmentProcessor(context: Context) : Closeable {

    private val tracker = FaceTracker(context)
    private val embedder = FaceEmbedder(context)
    private var session = EnrollmentSession()
    private var lastEmbedAt = 0L

    private var guide: GuideState? = null
    private val conditions = ScanConditions()

    /** Last quality failure from [grab], for a helpful hint. */
    private var qualityHint: String? = null

    /** [ev]: scene brightness (see ExposureMeter), [gravity]: how the phone is held (see GravityMeter); null = unknown. */
    fun process(frame: Bitmap, ev: Float?, gravity: FloatArray?): EnrollUiState = processFrame(frame, ev, gravity).copy(
        guide = guide,
        light = conditions.lighting.level,
        colorCast = conditions.lighting.colorCast,
        distance = conditions.distance,
        covered = session.covered.copyOf(),
        arcsCovered = session.arcsCovered(),
        coverage = session.coverage(),
        headAngle = session.headAngle,
        headMag = session.headMag,
        centerDone = session.centerDone(),
        angle = conditions.angle,
    )

    private fun processFrame(frame: Bitmap, ev: Float?, gravity: FloatArray?): EnrollUiState {
        val now = SystemClock.elapsedRealtime()
        guide = null
        val r = tracker.detect(frame)
        conditions.update(frame, (r as? TrackResult.Face)?.observation, ev, gravity, now)
        val lighting = conditions.lighting
        val distance = conditions.distance
        val o = when (r) {
            TrackResult.NoFace -> {
                session.resetTracking()
                return state(if (lighting.level == LightLevel.VERY_LOW) "Too dark to see your face" else "Put your face inside the circle")
            }
            TrackResult.MultipleFaces -> {
                session.resetTracking()
                return state("Only one face should be visible")
            }
            is TrackResult.Face -> r.observation
        }
        guide = FaceGuides.guide(o)

        val offset = session.smooth(FaceGeometry.screenOffset(o), now)
        val rel = session.relative(offset)
        val dbg = StringBuilder()
            .append("yaw %.0f pitch %.0f roll %.0f  size %.2f\n".format(o.yawDeg, o.pitchDeg, o.rollDeg, FaceGeometry.faceSizeFraction(o)))
            .append("off %.3f, %.3f  cover %.0f%%  slots %d/8".format(rel.x, rel.y, session.coverage() * 100, session.ringSlotsWithSamples()))
            .append("\nhold ${conditions.angle}  light ${lighting.level}${lighting.colorCast?.let { " cast=$it" } ?: ""}  ${lighting.debug}")

        if (abs(o.rollDeg) > if (session.centerDone()) C.MAX_ROLL_SWEEP_DEG else C.MAX_ROLL_DEG) return state("Keep your head upright", dbg)

        // Track first so the ring keeps animating even while capture is paused
        val slot = session.track(o, offset, now)

        // ---- Restrictions for setup: right distance, no strong coloured light, not pitch dark
        when (distance) {
            FaceDistance.TOO_FAR -> return state("Move closer", dbg)
            FaceDistance.TOO_CLOSE -> return state("Move back a little", dbg)
            else -> Unit
        }
        lighting.colorCast?.let { return state("Switch to white light to set up face scan", dbg) }
        if (lighting.level == LightLevel.VERY_LOW) return state("Too dark to see your face", dbg)

        // ---- Phone angle: in front of the face before the sweep, and still during it
        if (conditions.angle != PhoneAngle.OK) {
            // The straight step no longer fits how the phone is held now, so take it again.
            if (conditions.movedForMs(now) > C.MOVED_RESTART_MS) {
                session = EnrollmentSession()
                conditions.stopSweep()
            }
            return state("Hold the phone at eye level", dbg)
        }

        // ---- Phase 1: straight-ahead baseline
        if (!session.centerDone()) {
            if (slot != FaceTemplate.CENTER) return state("Look straight at the camera", dbg)
            if (o.eyeBlink > C.MAX_EYE_BLINK) return state("Keep your eyes open", dbg)
            if (!session.centerSteady()) return state("Hold still", dbg)
            val emb = grab(frame, o, dbg) ?: return state(qualityHint ?: "Hold still", dbg)
            val mean = session.centerMean()
            if (mean != null && FaceEmbedder.cosine(emb, mean) < C.MIN_SIM_CENTER) {
                session.rejectCenter()
                return state("Keep the same face in view", dbg)
            }
            session.add(FaceTemplate.CENTER, emb, offset)
            if (session.centerDone()) conditions.startSweep(gravity)
            return state(if (session.centerDone()) SWEEP else "Keep looking straight", dbg)
        }

        // ---- Phase 2: continuous sweep; grab samples for directions that still need them.
        // No eyes-open check here: eyelids drop when the head points down, which used to block those directions.
        // Once the ring is lit, capture relaxes: no stillness needed and the nearest missing direction is accepted.
        val relaxed = session.ringLit()
        val captureSlot = when {
            slot != null && slot != FaceTemplate.CENTER && session.needs(slot) -> slot
            relaxed -> session.nearestMissing(session.headAngle)
            else -> null
        }
        if (captureSlot != null && (relaxed || session.isSteady()) &&
            now - lastEmbedAt >= C.EMBED_INTERVAL_MS
        ) {
            lastEmbedAt = now
            val emb = grab(frame, o, dbg, relaxed)
            if (emb != null) {
                val mean = session.centerMean()
                val sim = if (mean != null) FaceEmbedder.cosine(emb, mean) else 1f
                dbg.append("  sim %.2f".format(sim))
                if (sim >= C.MIN_SIM_RING) {
                    session.add(captureSlot, emb, offset)
                } else {
                    return state("Keep the same face in view", dbg)
                }
            } else {
                val hint = qualityHint
                if (hint != null) return state(hint, dbg)
            }
        }

        if (session.isComplete(now)) {
            return EnrollUiState("Done", session.completed(), template = session.toTemplate(embedder.modelId, embedder.dim))
        }
        if (relaxed) {
            val missing = session.missingSlot()
            if (missing != null) {
                return state("Almost done · tilt a little more ${EnrollmentSession.directionName(missing)}", dbg, missing)
            }
        }
        val overTurned = abs(o.yawDeg) > C.COMFORT_TURN_DEG || abs(o.pitchDeg) > C.COMFORT_TURN_DEG
        return state(if (session.turnedTooFar || overTurned) "Turn your head a little less" else SWEEP, dbg)
    }

    private fun grab(frame: Bitmap, o: FaceObservation, dbg: StringBuilder, relaxed: Boolean = false): FloatArray? {
        val crop = FaceGeometry.alignedCrop(frame, o, embedder.inputSize)
        val q = FaceQuality.measure(crop)
        dbg.append("\nbright %.0f sharp %.0f".format(q.brightness, q.sharpness))
        val minSharp = if (relaxed) C.MIN_SHARPNESS * 0.6f else C.MIN_SHARPNESS
        qualityHint = when {
            q.brightness < C.MIN_BRIGHTNESS -> "More light, please"
            q.brightness > C.MAX_BRIGHTNESS -> "Too bright, avoid direct light"
            q.sharpness < minSharp -> "Move a little slower"
            else -> null
        }
        return if (qualityHint == null) embedder.embed(crop) else null
    }

    private fun state(hint: String, debug: CharSequence = "", slot: Int? = null) =
        EnrollUiState(hint, session.completed(), slot, debug.toString())

    override fun close() {
        tracker.close()
        embedder.close()
    }

    private companion object {
        const val SWEEP = "Slowly move your head in a circle"
    }
}
