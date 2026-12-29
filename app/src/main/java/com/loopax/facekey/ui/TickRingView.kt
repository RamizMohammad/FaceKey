package com.loopax.facekey.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Animated scan ring: 72 radial ticks around the camera window.
 *  - Ticks stretch outward toward the direction the head is pointing ([setHead]), following it smoothly.
 *  - Swept ticks ([coveredTicks]) ease from grey to cobalt; the whole ring turns green or red at the end.
 * Every tick is its own little spring, animated on the display's frame clock.
 * Geometry is in a 340-unit design box scaled to the view; the camera window is radius 128.
 */
class TickRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    enum class Mode { SCANNING, SUCCESS, FAILED, IDLE }

    var mode: Mode = Mode.IDLE
        set(value) { field = value; postInvalidateOnAnimation() }

    var look: ScanLook = ScanLook.scanning(context)
        set(value) { field = value; postInvalidateOnAnimation() }

    /** Which of the 72 ticks have been swept. */
    var coveredTicks: BooleanArray = BooleanArray(TICKS)
        set(value) { field = value.copyOf(TICKS); postInvalidateOnAnimation() }

    private val ext = FloatArray(TICKS)        // 0..1 current stretch
    private val extTarget = FloatArray(TICKS)  // 0..1 desired stretch (from head direction)
    private val lit = FloatArray(TICKS)        // 0..1 how far the tick has turned from idle to lit

    private val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }

    /**
     * Head direction in screen degrees (0 = right, clockwise) and how far it's turned (0..1).
     * null angle = looking straight: the ring relaxes.
     */
    fun setHead(angleDeg: Float?, magnitude: Float) {
        for (i in 0 until TICKS) {
            extTarget[i] = if (angleDeg == null) 0f else {
                val d = angularDistance(i * 5f, angleDeg)
                magnitude * exp(-(d / SPREAD_DEG) * (d / SPREAD_DEG))
            }
        }
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        val s = min(width, height) / 340f
        val cx = width / 2f
        val cy = height / 2f
        var animating = false
        val litColor = when (mode) {
            Mode.SUCCESS -> look.success
            Mode.FAILED -> look.fail
            else -> look.lit
        }

        for (i in 0 until TICKS) {
            val wantExt = if (mode == Mode.SCANNING) extTarget[i] else 0f
            val e = ext[i] + (wantExt - ext[i]) * 0.22f
            if (abs(e - wantExt) < 0.002f) ext[i] = wantExt else { ext[i] = e; animating = true }

            val wantLit = when (mode) {
                Mode.SUCCESS, Mode.FAILED -> 1f
                Mode.SCANNING -> if (coveredTicks[i]) 1f else 0f
                Mode.IDLE -> 0f
            }
            val g = lit[i] + (wantLit - lit[i]) * 0.16f
            if (abs(g - wantLit) < 0.01f) lit[i] = wantLit else { lit[i] = g; animating = true }

            // base tick 137→150; lit ticks a bit longer; head stretch adds up to 14 (stays inside the box)
            val r1 = 137f * s
            val r2 = (150f + 4f * lit[i] + 14f * ext[i]) * s
            tick.strokeWidth = 3.3f * s
            tick.color = blend(look.idle, litColor, lit[i])
            val a = Math.toRadians(i * 5.0)
            val c = cos(a).toFloat()
            val sn = sin(a).toFloat()
            canvas.drawLine(cx + r1 * c, cy + r1 * sn, cx + r2 * c, cy + r2 * sn, tick)
        }
        if (animating) postInvalidateOnAnimation()
    }

    private fun blend(from: Int, to: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(from) + (Color.red(to) - Color.red(from)) * k).toInt(),
            (Color.green(from) + (Color.green(to) - Color.green(from)) * k).toInt(),
            (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * k).toInt(),
        )
    }

    private fun angularDistance(a: Float, b: Float): Float {
        val d = abs(a - b) % 360f
        return if (d > 180f) 360f - d else d
    }

    companion object {
        const val TICKS = 72
        private const val SPREAD_DEG = 32f // width of the stretch "bulge" around the head direction
    }
}
