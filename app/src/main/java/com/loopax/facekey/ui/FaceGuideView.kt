package com.loopax.facekey.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.loopax.facekey.R
import com.loopax.facekey.face.GuideState
import com.loopax.facekey.face.LightLevel
import kotlin.math.hypot
import kotlin.math.max

/**
 * Two Face ID-style guide rails drawn over the circular camera preview:
 *  - horizontal rail through both eyes (follows head tilt), green when level
 *  - vertical rail down the centre of the face, green when centred
 * With no face, faint static rails show where to put it. Low light adds an amber/red edge glow.
 * Image coordinates are mapped like PreviewView FILL_CENTER and mirrored like the front preview.
 */
class FaceGuideView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val green = ContextCompat.getColor(context, R.color.accent_green)
    private val amber = ContextCompat.getColor(context, R.color.accent_amber)
    private val red = ContextCompat.getColor(context, R.color.accent_red)

    private val rail = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        strokeCap = Paint.Cap.ROUND
        pathEffect = DashPathEffect(floatArrayOf(10f * density, 7f * density), 0f)
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()

    /** Dotted alignment rails are off: the animated tick ring is the guide now. */
    var showRails = false

    private var target: GuideState? = null
    private var light: LightLevel = LightLevel.UNKNOWN

    // Smoothed rail geometry in view coordinates
    private var hasSmooth = false
    private val sEyeL = PointF(); private val sEyeR = PointF()

    fun update(guide: GuideState?, lightLevel: LightLevel) {
        if (guide == null) hasSmooth = false
        target = guide
        light = lightLevel
        invalidate()
    }

    private fun map(p: PointF, g: GuideState, out: PointF) {
        val s = width.toFloat()
        val scale = max(s / g.imageWidth, height.toFloat() / g.imageHeight)
        val dx = (s - g.imageWidth * scale) / 2f
        val dy = (height - g.imageHeight * scale) / 2f
        out.set(s - (p.x * scale + dx), p.y * scale + dy) // mirror X like the front-camera preview
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val r = w / 2f
        clip.reset()
        clip.addCircle(w / 2f, h / 2f, r, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clip)

        // Low-light edge glow
        if (light == LightLevel.LOW || light == LightLevel.VERY_LOW) {
            val c = if (light == LightLevel.VERY_LOW) red else amber
            glow.shader = RadialGradient(
                w / 2f, h / 2f, r,
                intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, withAlpha(c, 150)),
                floatArrayOf(0f, 0.72f, 1f), Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(w / 2f, h / 2f, r, glow)
        }

        val g = target
        if (!showRails) {
            canvas.restore()
            return
        }
        if (g == null) {
            // Static hint rails: eye line at 42% height, centre line
            rail.color = withAlpha(Color.WHITE, 70)
            canvas.drawLine(0f, h * 0.42f, w, h * 0.42f, rail)
            canvas.drawLine(w / 2f, 0f, w / 2f, h, rail)
            canvas.restore()
            return
        }

        val eL = PointF(); val eR = PointF()
        map(g.eyeLeft, g, eL); map(g.eyeRight, g, eR)
        if (!hasSmooth) {
            sEyeL.set(eL); sEyeR.set(eR); hasSmooth = true
        } else {
            val a = 0.45f
            sEyeL.set(sEyeL.x + (eL.x - sEyeL.x) * a, sEyeL.y + (eL.y - sEyeL.y) * a)
            sEyeR.set(sEyeR.x + (eR.x - sEyeR.x) * a, sEyeR.y + (eR.y - sEyeR.y) * a)
        }

        val mx = (sEyeL.x + sEyeR.x) / 2f; val my = (sEyeL.y + sEyeR.y) / 2f
        var dx = sEyeR.x - sEyeL.x; var dy = sEyeR.y - sEyeL.y
        val len = hypot(dx, dy).coerceAtLeast(1f)
        dx /= len; dy /= len
        val reach = w // long enough to cross the whole circle; clipped

        // Horizontal (eye) rail
        rail.color = if (g.level) green else withAlpha(Color.WHITE, 190)
        canvas.drawLine(mx - dx * reach, my - dy * reach, mx + dx * reach, my + dy * reach, rail)
        // Vertical (centre) rail, perpendicular through the eye midpoint
        rail.color = if (g.centered) green else withAlpha(Color.WHITE, 190)
        canvas.drawLine(mx + dy * reach, my - dx * reach, mx - dy * reach, my + dx * reach, rail)

        // Small anchor dots on the eyes
        dot.color = if (g.level && g.centered) green else Color.WHITE
        canvas.drawCircle(sEyeL.x, sEyeL.y, 3f * density, dot)
        canvas.drawCircle(sEyeR.x, sEyeR.y, 3f * density, dot)

        canvas.restore()
        // keep easing toward the latest target until it settles
        if (hypot(eL.x - sEyeL.x, eL.y - sEyeL.y) > 0.5f || hypot(eR.x - sEyeR.x, eR.y - sEyeR.y) > 0.5f) invalidate()
    }

    private fun withAlpha(c: Int, a: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
}
