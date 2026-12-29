package com.loopax.facekey.face

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.loopax.facekey.BuildConfig
import com.loopax.facekey.auth.FaceResult
import java.io.Closeable
import kotlin.math.abs

data class VerifyUiState(
    val hint: String,
    val debug: String = "",
    val outcome: FaceResult? = null, // non-null = finished
    val guide: GuideState? = null,
    val light: LightLevel = LightLevel.UNKNOWN,
    val colorCast: String? = null,
    val distance: FaceDistance = FaceDistance.UNKNOWN,
    val covered: BooleanArray? = null,
    val coverage: Float = 0f,
    val headAngle: Float? = null,
    val headMag: Float = 0f,
    val centerDone: Boolean = false,
    val angle: PhoneAngle = PhoneAngle.OK,
    val finishing: Boolean = false, // ring done, looking straight once more
)

/**
 * Sign-in = the same Face ID-style sweep as enrollment: look straight, then move the head in a
 * circle until most of the ring is lit. Samples (match score + liveness) are taken along the way
 * and the decision is made over all of them. The liveness model judges straight-on frames only, both
 * before and after the sweep: a turned face is distorted and real people were flagged as photos.
 * The match is checked on every sample, turned ones included.
 */
class VerifyProcessor(context: Context, private val template: FaceTemplate) : Closeable {

    private val appContext = context.applicationContext
    private val tracker = FaceTracker(context)
    private val embedder = FaceEmbedder(context)
    private val antiSpoof: AntiSpoof? = if (FaceModels.antiSpoofReady(context)) AntiSpoof(context) else null
    private var session = EnrollmentSession() // same tracking/coverage logic as enrollment
    private val allSamples: List<FloatArray> = template.slots.values.flatten()

    private val startedAt = SystemClock.elapsedRealtime()
    private var lastFaceAt = startedAt
    private var lastFrameAt = startedAt
    private var firstFaceAt = 0L
    private var usableMs = 0L            // time with a face in view, good light and the right distance
    private var problem: String? = null  // what last got in the way, for the "no clear look" screen
    private var lastEmbedAt = 0L

    private val sims = mutableListOf<Float>()
    /** DEBUG switch: liveness is scored and logged but never fails sign-in (for calibration). */
    private val observeOnly = BuildConfig.DEBUG && com.loopax.facekey.auth.DevSettings.livenessObserveOnly(context)
    private var livenessChecks = 0
    private var spoofFlags = 0
    private var finalChecks = 0         // liveness judgements made after the sweep
    private var finishing = false
    private var clarityRef = 0          // sharpness of the user's own steady look-straight frames
    private var holdStartedAt = 0L
    private var qualityHint: String? = null

    private var guide: GuideState? = null
    private val conditions = ScanConditions()

    /** Template made with another embedding model can't be compared. */
    val modelMatches: Boolean = template.modelId == embedder.modelId

    init {
        check(antiSpoof != null || BuildConfig.DEBUG) { "Anti-spoof model missing" }
    }

    /** [ev]: scene brightness (see ExposureMeter), [gravity]: how the phone is held (see GravityMeter); null = unknown. */
    fun process(frame: Bitmap, ev: Float?, gravity: FloatArray?): VerifyUiState = processFrame(frame, ev, gravity).let { s ->
        if (s.outcome != null) s else s.copy(
            guide = guide,
            light = conditions.lighting.level,
            colorCast = conditions.lighting.colorCast,
            distance = conditions.distance,
            covered = session.covered.copyOf(),
            coverage = session.coverage(),
            headAngle = session.headAngle,
            headMag = session.headMag,
            centerDone = session.centerDone(),
            angle = conditions.angle,
            finishing = finishing,
        )
    }

    private fun processFrame(frame: Bitmap, ev: Float?, gravity: FloatArray?): VerifyUiState {
        val now = SystemClock.elapsedRealtime()
        val frameMs = (now - lastFrameAt).coerceIn(0L, 250L)
        lastFrameAt = now
        if (usableMs > VerifyConfig.TOTAL_TIMEOUT_MS || now - startedAt > VerifyConfig.MAX_OPEN_MS) {
            return stopWithoutDecision("timeout")
        }

        guide = null
        val r = tracker.detect(frame)
        conditions.update(frame, (r as? TrackResult.Face)?.observation, ev, gravity, now)
        val lighting = conditions.lighting
        val distance = conditions.distance
        val o = when (r) {
            TrackResult.NoFace -> {
                if (started() && now - lastFaceAt > VerifyConfig.MAX_FACE_GAP_MS) return startOver("face left the frame")
                problem = if (lighting.level == LightLevel.VERY_LOW) "It was too dark." else "Your face wasn't inside the circle."
                return state(if (lighting.level == LightLevel.VERY_LOW) "Too dark to see your face" else "Put your face inside the circle")
            }
            TrackResult.MultipleFaces -> {
                if (started()) return startOver("second face appeared")
                problem = "There was more than one face."
                return state("Only one face should be visible")
            }
            is TrackResult.Face -> r.observation
        }
        lastFaceAt = now
        guide = FaceGuides.guide(o)

        val offset = session.smooth(FaceGeometry.screenOffset(o), now)
        val slot = session.track(o, offset, now)
        val dbg = StringBuilder()
            .append("cover %.0f%%  samples %d  spoof %d/%d  clarityRef %d".format(session.coverage() * 100, sims.size, spoofFlags, livenessChecks, clarityRef))
        if (antiSpoof == null) dbg.append("  NO ANTI-SPOOF MODEL")
        if (sims.isNotEmpty()) dbg.append("\nsim avg %.2f best %.2f last %.2f".format(sims.average(), sims.max(), sims.last()))

        dbg.append("\nsize %.2f".format(FaceGeometry.faceSizeFraction(o)))
        dbg.append("  hold ${conditions.angle} yaw ${o.yawDeg.toInt()} pitch ${o.pitchDeg.toInt()}  light ${lighting.level}  ${lighting.debug}") // not through format(): the text contains %

        // The clock stands still while something is in the way.
        if (abs(o.rollDeg) > if (session.centerDone()) EnrollConfig.MAX_ROLL_SWEEP_DEG else EnrollConfig.MAX_ROLL_DEG) {
            return state("Keep your head upright", dbg)
        }
        if (distance == FaceDistance.TOO_FAR) {
            problem = "The phone was too far away."
            return state("Move closer", dbg)
        }
        if (distance == FaceDistance.TOO_CLOSE) {
            problem = "The phone was too close."
            return state("Move back a little", dbg)
        }
        if (lighting.level == LightLevel.VERY_LOW) {
            problem = "It was too dark."
            return state("Too dark to see your face", dbg)
        }
        if (conditions.angle != PhoneAngle.OK) {
            problem = if (conditions.angle == PhoneAngle.MOVED) "The phone moved during the scan." else "The phone wasn't level with your face."
            return state("Hold the phone at eye level", dbg)
        }
        usableMs += frameMs

        // ---- Phase 1: straight-ahead (also sets the baseline for the sweep)
        if (!session.centerDone()) {
            if (slot != FaceTemplate.CENTER) return state("Look straight at the camera", dbg)
            if (o.eyeBlink > EnrollConfig.MAX_EYE_BLINK) return state("Keep your eyes open", dbg)
            // The camera needs a moment to settle its exposure; its first frames look unlike a normal face.
            if (firstFaceAt == 0L) firstFaceAt = now
            if (now - firstFaceAt < VerifyConfig.SETTLE_MS) return state("Hold still", dbg)
            if (!session.centerSteady()) return state("Hold still", dbg)
            val emb = sample(frame, o, FaceTemplate.CENTER, dbg) ?: return state(qualityHint ?: "Hold still", dbg)
            session.add(FaceTemplate.CENTER, emb, offset)
            if (session.centerDone()) conditions.startSweep(gravity)
            // A clearly different person fails here, judged on all the straight samples rather than one odd frame.
            if (session.centerDone() && sims.average() < VerifyConfig.MIN_SIM_HARD) {
                return done(FaceResult.NoMatch(reason("face didn't match", "sim %.2f".format(sims.average()))))
            }
            return state(if (session.centerDone()) SWEEP else "Keep looking straight", dbg)
        }

        // ---- Phase 2: sweep; sample opportunistically along the way. Open eyes were already required in phase 1;
        // eyelids drop when the head points down, so checking again here blocked those directions.
        val relaxed = session.ringLit()
        val captureSlot = when {
            slot != null && slot != FaceTemplate.CENTER && session.needs(slot) -> slot
            relaxed -> session.nearestMissing(session.headAngle)
            else -> null
        }
        if (captureSlot != null && (relaxed || session.isSteady()) &&
            now - lastEmbedAt >= EnrollConfig.EMBED_INTERVAL_MS
        ) {
            lastEmbedAt = now
            sample(frame, o, captureSlot, dbg)?.let { session.add(captureSlot, it, offset) }
        }

        val ringSamples = sims.size - EnrollConfig.SAMPLES_CENTER
        if (session.coverage() >= VerifyConfig.SWEEP_COVERAGE && ringSamples >= VerifyConfig.MIN_RING_SAMPLES) {
            // Finish looking straight again: the same face must still match and still look alive.
            finishing = true
            if (antiSpoof != null && (finalChecks < VerifyConfig.FINAL_CHECKS || livenessChecks < VerifyConfig.MIN_LIVENESS_CHECKS)) {
                if (!session.nearStraight()) return state(LOOK_BACK, dbg)
                if (holdStartedAt == 0L) holdStartedAt = now
                if (session.isSteady() && now - lastEmbedAt >= EnrollConfig.EMBED_INTERVAL_MS) {
                    lastEmbedAt = now
                    // After 1.5 s of holding, judge regardless of sharpness rather than hang.
                    val gate = if (now - holdStartedAt > 1500) 0 else (clarityRef * AntiSpoof.RELATIVE_CLARITY).toInt()
                    val before = livenessChecks
                    sample(frame, o, FaceTemplate.CENTER, dbg, gate)
                    if (livenessChecks > before) finalChecks++
                }
                return state("Hold still for a moment", dbg)
            }
            return decide()
        }
        return state(if (session.turnedTooFar || overTurned(o)) "Turn your head a little less" else SWEEP, dbg)
    }

    /** Embeds + scores one frame (match and liveness). Returns the embedding, or null on poor quality. */
    private fun sample(frame: Bitmap, o: FaceObservation, slot: Int, dbg: StringBuilder, minClarity: Int = 0): FloatArray? {
        val crop = FaceGeometry.alignedCrop(frame, o, embedder.inputSize)
        val q = FaceQuality.measure(crop)
        qualityHint = when {
            q.brightness < EnrollConfig.MIN_BRIGHTNESS -> "More light, please"
            q.brightness > EnrollConfig.MAX_BRIGHTNESS -> "Too bright, avoid direct light"
            q.sharpness < EnrollConfig.MIN_SHARPNESS * 0.6f -> "Move a little slower"
            else -> null
        }
        if (qualityHint != null) return null

        val emb = embedder.embed(crop)
        val own = template.slots[slot].orEmpty().maxOfOrNull { FaceEmbedder.cosine(emb, it) } ?: 0f
        val any = allSamples.maxOfOrNull { FaceEmbedder.cosine(emb, it) } ?: 0f
        val sim = maxOf(own, any)
        sims += sim

        // Liveness on straight-on frames only (see the class comment). Frames blurrier than [minClarity] are not judged.
        val live = if (slot == FaceTemplate.CENTER) antiSpoof?.check(frame, o, minClarity) else null
        if (slot == FaceTemplate.CENTER && live != null) clarityRef = maxOf(clarityRef, live.clarity)
        if (live != null && live.judged) {
            livenessChecks++
            if (!live.live) spoofFlags++
        }
        val verdict = when {
            live == null -> "sample"
            !live.judged -> "blurry"
            !live.live -> if (observeOnly) "spoof-observed" else "spoof"
            else -> "live"
        }
        CalibrationLog.record(appContext, sims.size - 1, slot, sim, live?.raw, verdict, "%.0f,%.0f,%.0f,%.2f,%s".format(java.util.Locale.US, o.yawDeg, o.pitchDeg, o.rollDeg, FaceGeometry.faceSizeFraction(o), conditions.lighting.level))
        log("sample ${sims.size} slot $slot sim=$sim live=${live?.raw}")
        dbg.append("\nslot $slot sim %.2f live %s".format(sim, live?.let { if (it.judged) "%.3f".format(it.raw) else "blurry(${it.clarity})" } ?: "-"))
        return emb
    }

    private fun started() = sims.isNotEmpty()

    /** Only a hint: far turns still work but match worse, and the face can drop out of view. */
    private fun overTurned(o: FaceObservation) =
        abs(o.yawDeg) > EnrollConfig.COMFORT_TURN_DEG || abs(o.pitchDeg) > EnrollConfig.COMFORT_TURN_DEG

    /** Anything seen so far that speaks against this being the owner. */
    private fun suspicious(): Boolean =
        (!observeOnly && spoofFlags > 0) || (sims.isNotEmpty() && sims.average() < VerifyConfig.MIN_SIM_AVERAGE)

    /**
     * The scan was interrupted. With nothing suspicious so far it starts again from zero, because whoever
     * comes back into view must pass everything. Otherwise it counts as a failed try.
     */
    private fun startOver(why: String): VerifyUiState {
        if (suspicious()) return done(FaceResult.NoMatch(reason(interrupted(why), numbers())))
        log("start over: $why")
        session = EnrollmentSession()
        sims.clear()
        livenessChecks = 0
        spoofFlags = 0
        clarityRef = 0
        holdStartedAt = 0L
        finalChecks = 0
        finishing = false
        conditions.stopSweep()
        return state("Put your face inside the circle")
    }

    /** Time is up. Only a scan that saw nothing suspicious ends as "no clear look" instead of a failed try. */
    private fun stopWithoutDecision(why: String): VerifyUiState =
        if (suspicious()) done(FaceResult.NoMatch(reason(interrupted(why), numbers())))
        else done(FaceResult.Unclear(problem ?: "The scan didn't finish."))

    private fun interrupted(why: String) =
        if (!observeOnly && spoofFlags > VerifyConfig.MAX_SPOOF_FRACTION * livenessChecks) "liveness check failed, $why" else "interrupted, $why"

    private fun numbers(): String =
        "cover %.0f%% samples %d avg %.2f spoof %d/%d".format(
            session.coverage() * 100, sims.size, if (sims.isEmpty()) 0.0 else sims.average(), spoofFlags, livenessChecks,
        )

    private fun decide(): VerifyUiState {
        val avg = sims.average().toFloat()
        val best = sims.max()
        val spoofFrac = if (livenessChecks == 0) 0f else spoofFlags.toFloat() / livenessChecks
        log("sweep done avg=$avg best=$best spoof=$spoofFlags/$livenessChecks")
        val nums = "avg %.2f best %.2f spoof %d/%d".format(avg, best, spoofFlags, livenessChecks)
        return when {
            !observeOnly && spoofFrac > VerifyConfig.MAX_SPOOF_FRACTION -> done(FaceResult.NoMatch(reason("liveness check failed", nums)))
            avg < VerifyConfig.MIN_SIM_AVERAGE || best < VerifyConfig.MIN_SIM_BEST ->
                done(FaceResult.NoMatch(reason("face didn't match", nums)))
            else -> done(FaceResult.Match)
        }
    }

    private fun reason(text: String, numbers: String) = if (BuildConfig.DEBUG) "$text · $numbers" else text

    private fun state(hint: String, debug: CharSequence = "") = VerifyUiState(hint, debug.toString())

    private fun done(result: FaceResult) = VerifyUiState("", outcome = result)

    private fun log(msg: String) {
        if (BuildConfig.DEBUG) Log.d("FaceKey", msg)
    }

    override fun close() {
        tracker.close()
        embedder.close()
        antiSpoof?.close()
    }

    private companion object {
        const val SWEEP = "Slowly move your head in a circle"
        const val LOOK_BACK = "Look straight at the camera again"
    }
}
