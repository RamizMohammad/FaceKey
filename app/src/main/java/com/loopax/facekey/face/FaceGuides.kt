package com.loopax.facekey.face

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class LightLevel { UNKNOWN, OK, LOW, VERY_LOW, BRIGHT, BACKLIT, UNEVEN }
enum class FaceDistance { UNKNOWN, OK, TOO_FAR, TOO_CLOSE }

/** Light on the face: brightness level plus a strong colour cast (e.g. "red" under an RGB lamp). */
data class Lighting(val level: LightLevel, val colorCast: String?, val debug: String = "")

/**
 * Where the guide rails sit, in camera-image pixels (upright, NOT mirrored). Rails are currently
 * hidden in favour of the animated ring, but the geometry is kept for overlays/debugging.
 */
data class GuideState(
    val imageWidth: Int,
    val imageHeight: Int,
    val eyeLeft: PointF,
    val eyeRight: PointF,
    val forehead: PointF,
    val chin: PointF,
    val level: Boolean,
    val centered: Boolean,
)

/** A reading must hold for [holdMs] before it is reported or cleared, so one odd frame never pauses a scan. */
class Stabilizer<T>(initial: T, private val holdMs: Long) {
    private var candidate = initial
    private var since = 0L
    var current = initial
        private set

    fun update(value: T, now: Long): T {
        if (value != candidate) {
            candidate = value
            since = now
        }
        if (now - since >= holdMs) current = candidate
        return current
    }
}

/** Light, distance and phone angle for one scan, steadied over time. Use from the analysis thread only. */
class ScanConditions {
    private val level = Stabilizer(LightLevel.UNKNOWN, HOLD_MS)
    private val cast = Stabilizer<String?>(null, HOLD_MS)
    private val range = Stabilizer(FaceDistance.UNKNOWN, HOLD_MS)
    private val hold = Stabilizer(PhoneAngle.OK, HOLD_MS)
    private var sweeping = false
    private var gravityAtStart: FloatArray? = null
    private var movedSince = 0L

    var lighting = Lighting(LightLevel.UNKNOWN, null)
        private set
    var distance = FaceDistance.UNKNOWN
        private set
    var angle = PhoneAngle.OK
        private set

    /** Call when the straight step is done: from here on the head turns and the phone should stay put. */
    fun startSweep(gravity: FloatArray?) {
        sweeping = true
        gravityAtStart = gravity
        movedSince = 0L
    }

    /** Back to the straight step. */
    fun stopSweep() {
        sweeping = false
        gravityAtStart = null
        movedSince = 0L
    }

    /** How long the phone has been held differently than when the sweep started. */
    fun movedForMs(now: Long): Long = if (movedSince == 0L) 0L else now - movedSince

    /** [ev] = how bright the scene really is, from the camera's exposure; null when the phone doesn't report it. */
    fun update(frame: Bitmap, o: FaceObservation?, ev: Float?, gravity: FloatArray?, now: Long) {
        val raw = FaceGuides.lighting(frame, o, ev)
        lighting = Lighting(
            level.update(raw.level, now),
            if (o == null) cast.current else cast.update(raw.colorCast, now),
            raw.debug,
        )
        distance = if (o == null) FaceDistance.UNKNOWN else range.update(FaceGuides.distance(o, range.current), now)
        angle = when {
            sweeping -> hold.update(PhoneAngles.duringSweep(gravityAtStart, gravity, hold.current), now)
            o != null -> hold.update(PhoneAngles.beforeSweep(o, hold.current), now)
            else -> PhoneAngle.OK
        }
        if (angle != PhoneAngle.MOVED) movedSince = 0L else if (movedSince == 0L) movedSince = now
    }

    private companion object {
        const val HOLD_MS = 350L
    }
}

object FaceGuides {
    private const val EYE_A_OUT = 33
    private const val EYE_A_IN = 133
    private const val EYE_B_IN = 362
    private const val EYE_B_OUT = 263
    private const val FOREHEAD = 10
    private const val CHIN = 152

    const val LEVEL_MAX_ROLL_DEG = 6f
    const val CENTER_MAX_OFFSET = 0.10f

    /** Face size as a fraction of frame width (see [FaceGeometry.faceSizeFraction]). */
    const val TOO_FAR_SIZE = 0.26f
    const val TOO_CLOSE_SIZE = 0.66f
    const val RANGE_MARGIN = 0.03f // once a warning shows, move this much past the limit to clear it

    /** Brightness = median over skin of each pixel's strongest channel (0–255), so coloured light isn't "dark". */
    const val VERY_LOW_FACE = 45
    const val LOW_FACE = 75
    const val BRIGHT_FACE = 238
    const val CLIPPED_LEVEL = 248        // a pixel this bright in two channels has lost its detail
    const val MAX_CLIPPED = 0.30f        // share of such skin pixels that counts as "too bright"
    const val BACKLIT_SURROUND = 150     // face dark while the edges of the picture are this bright
    const val UNEVEN_RATIO = 0.45f       // darker cheek / brighter cheek
    const val VERY_LOW_FRAME = 35
    const val LOW_FRAME = 60

    /** Exposure value (EV at ISO 100). The camera brightens dark rooms, so pixels alone can't tell. */
    const val DIM_EV = 2f
    const val DARK_EV = 0f

    /**
     * Colour cast, judged by channel ratios rather than saturation (skin is naturally reddish:
     * under white light its G/R and B/R stay around 0.5–0.85).
     *  - single-colour light (red / green / blue LED): 2nd-strongest channel < 45% of the strongest
     *  - two-colour light (purple, cyan…): weakest < 22% of strongest, and hue outside skin tones
     * The surroundings must lean the same way (or be black), so skin tone alone never triggers it.
     */
    const val SINGLE_CAST_RATIO = 0.45
    const val DUAL_CAST_RATIO = 0.22
    private const val SCENE_CAST_RATIO = 0.70
    private const val SKIN_HUE_MAX = 55f

    /** Bare skin: forehead, nose bridge, both cheeks. Away from hair, beard, eyes and background. */
    private val FOREHEAD_SKIN = intArrayOf(151, 9, 108, 337, 6)
    private val CHEEK_A_SKIN = intArrayOf(50, 205, 101)
    private val CHEEK_B_SKIN = intArrayOf(280, 425, 330)

    fun guide(o: FaceObservation): GuideState {
        fun p(i: Int) = PointF(o.landmarks[i].x() * o.imageWidth, o.landmarks[i].y() * o.imageHeight)
        fun mid(a: PointF, b: PointF) = PointF((a.x + b.x) / 2f, (a.y + b.y) / 2f)
        val eyeA = mid(p(EYE_A_OUT), p(EYE_A_IN))
        val eyeB = mid(p(EYE_B_IN), p(EYE_B_OUT))
        val (l, r) = if (eyeA.x <= eyeB.x) eyeA to eyeB else eyeB to eyeA
        val midX = (l.x + r.x) / 2f / o.imageWidth
        return GuideState(
            o.imageWidth, o.imageHeight, l, r, p(FOREHEAD), p(CHIN),
            level = abs(o.rollDeg) < LEVEL_MAX_ROLL_DEG,
            centered = abs(midX - 0.5f) < CENTER_MAX_OFFSET,
        )
    }

    fun distance(o: FaceObservation, previous: FaceDistance): FaceDistance {
        val size = FaceGeometry.faceSizeFraction(o)
        val far = if (previous == FaceDistance.TOO_FAR) TOO_FAR_SIZE + RANGE_MARGIN else TOO_FAR_SIZE
        val close = if (previous == FaceDistance.TOO_CLOSE) TOO_CLOSE_SIZE - RANGE_MARGIN else TOO_CLOSE_SIZE
        return when {
            size < far -> FaceDistance.TOO_FAR
            size > close -> FaceDistance.TOO_CLOSE
            else -> FaceDistance.OK
        }
    }

    private class Patch {
        val values = ArrayList<Int>()
        var r = 0L
        var g = 0L
        var b = 0L
        var clipped = 0

        fun add(c: Int) {
            val cr = (c shr 16) and 0xff
            val cg = (c shr 8) and 0xff
            val cb = c and 0xff
            r += cr; g += cg; b += cb
            values += max(cr, max(cg, cb))
            val second = cr + cg + cb - max(cr, max(cg, cb)) - min(cr, min(cg, cb))
            if (second >= CLIPPED_LEVEL) clipped++
        }

        fun median(): Int = if (values.isEmpty()) 0 else values.sorted()[values.size / 2]

        operator fun plusAssign(o: Patch) {
            values += o.values
            r += o.r; g += o.g; b += o.b
            clipped += o.clipped
        }
    }

    private fun skin(frame: Bitmap, o: FaceObservation, points: IntArray): Patch {
        val patch = Patch()
        val step = max(1, (FaceGeometry.faceSizeFraction(o) * frame.width / 60f).toInt())
        for (p in points) {
            val cx = (o.landmarks[p].x() * frame.width).toInt()
            val cy = (o.landmarks[p].y() * frame.height).toInt()
            for (dy in -2..2) for (dx in -2..2) {
                val x = cx + dx * step
                val y = cy + dy * step
                if (x in 0 until frame.width && y in 0 until frame.height) patch.add(frame.getPixel(x, y))
            }
        }
        return patch
    }

    /** The edges of the picture (background), or its middle when there is no face. */
    private fun scene(frame: Bitmap, edges: Boolean): Patch {
        val patch = Patch()
        val n = 20
        for (j in 0 until n) for (i in 0 until n) {
            val border = i < 3 || i >= n - 3 || j < 3
            val middle = i in 5..14 && j in 5..14
            if (if (edges) border else middle) {
                patch.add(frame.getPixel((frame.width - 1) * i / (n - 1), (frame.height - 1) * j / (n - 1)))
            }
        }
        return patch
    }

    /** One raw reading of brightness and colour cast; [ScanConditions] steadies it. */
    fun lighting(frame: Bitmap, o: FaceObservation?, ev: Float?): Lighting {
        val evText = ev?.let { " ev %.1f".format(it) } ?: ""
        if (o == null) {
            // In the dark the detector often fails, and that's exactly when to warn.
            val value = scene(frame, edges = false).median()
            val level = when {
                value < VERY_LOW_FRAME -> LightLevel.VERY_LOW
                value < LOW_FRAME -> LightLevel.LOW
                else -> LightLevel.UNKNOWN
            }
            return Lighting(level, null, "frame $value$evText")
        }

        val cheekA = skin(frame, o, CHEEK_A_SKIN)
        val cheekB = skin(frame, o, CHEEK_B_SKIN)
        val face = skin(frame, o, FOREHEAD_SKIN)
        face += cheekA
        face += cheekB
        if (face.values.isEmpty()) return Lighting(LightLevel.UNKNOWN, null)
        val surround = scene(frame, edges = true)

        val value = face.median()
        val clipped = face.clipped / face.values.size.toFloat()
        val around = surround.median()
        val a = cheekA.median(); val b = cheekB.median()
        // A turned head shades one cheek by itself, so only judge this when facing the camera.
        val uneven = abs(o.yawDeg) < 12f && max(a, b) > 90 && min(a, b) < max(a, b) * UNEVEN_RATIO
        val level = when {
            value < LOW_FACE && around > BACKLIT_SURROUND -> LightLevel.BACKLIT
            value < VERY_LOW_FACE -> LightLevel.VERY_LOW
            ev != null && ev < DARK_EV && value < LOW_FACE -> LightLevel.VERY_LOW
            value < LOW_FACE -> LightLevel.LOW
            value > BRIGHT_FACE || clipped > MAX_CLIPPED -> LightLevel.BRIGHT
            ev != null && ev < DIM_EV -> LightLevel.LOW
            uneven -> LightLevel.UNEVEN
            else -> LightLevel.OK
        }

        val n = face.values.size.toDouble()
        val rgb = doubleArrayOf(face.r / n, face.g / n, face.b / n)
        val order = listOf(0, 1, 2).sortedByDescending { rgb[it] }
        val top = rgb[order[0]].coerceAtLeast(1.0)
        val r2 = rgb[order[1]] / top
        val r3 = rgb[order[2]] / top
        val hsv = FloatArray(3)
        Color.RGBToHSV(rgb[0].toInt(), rgb[1].toInt(), rgb[2].toInt(), hsv)
        val skinHue = hsv[0] <= SKIN_HUE_MAX || hsv[0] >= 345f
        val tinted = top > 40 && (r2 < SINGLE_CAST_RATIO || (r3 < DUAL_CAST_RATIO && !skinHue))

        val m = surround.values.size.coerceAtLeast(1).toDouble()
        val back = doubleArrayOf(surround.r / m, surround.g / m, surround.b / m)
        val backTop = back.max().coerceAtLeast(1.0)
        val sceneAgrees = backTop < 40 || (back[order[2]] / backTop < SCENE_CAST_RATIO && back[order[0]] >= backTop * 0.9)
        val cast = if (tinted && sceneAgrees) hueName(hsv[0]) else null

        val dbg = "face %d clip %.0f%% cheeks %d/%d around %d r2 %.2f r3 %.2f hue %.0f%s"
            .format(value, clipped * 100, a, b, around, r2, r3, hsv[0], evText)
        return Lighting(level, cast, dbg)
    }

    private fun hueName(hue: Float): String {
        return when {
            hue < 15 || hue >= 330 -> "red"
            hue < 45 -> "orange"
            hue < 70 -> "yellow"
            hue < 160 -> "green"
            hue < 200 -> "cyan"
            hue < 255 -> "blue"
            hue < 290 -> "purple"
            else -> "pink"
        }
    }
}
