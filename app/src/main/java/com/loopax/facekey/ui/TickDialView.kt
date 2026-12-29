package com.loopax.facekey.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.loopax.facekey.R
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Still 72-tick ring (FaceKey's signature): minutes left on Home, window length, decoration. */
class TickDialView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    /** 0..1 of the ring that is lit, clockwise from the top. */
    var progress: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }

    private val litColor: Int
    private val idleColor: Int
    private val inner: Float
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    init {
        val a = context.obtainStyledAttributes(attrs, R.styleable.TickDialView)
        litColor = a.getColor(R.styleable.TickDialView_dialLitColor, ContextCompat.getColor(context, R.color.fk_accent))
        idleColor = a.getColor(R.styleable.TickDialView_dialIdleColor, ContextCompat.getColor(context, R.color.fk_tick_idle))
        inner = a.getFloat(R.styleable.TickDialView_dialInner, 0.81f)
        progress = a.getFloat(R.styleable.TickDialView_dialProgress, 0f)
        a.recycle()
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val half = min(width, height) / 2f
        val cx = width / 2f
        val cy = height / 2f
        val lit = (TickRingView.TICKS * progress).roundToInt()
        paint.strokeWidth = half * 0.026f
        for (i in 0 until TickRingView.TICKS) {
            val on = i < lit
            val a = Math.toRadians(i * 5.0 - 90.0)
            val c = cos(a).toFloat()
            val s = sin(a).toFloat()
            val r1 = half * inner
            val r2 = half * if (on) 0.974f else 0.938f
            paint.color = if (on) litColor else idleColor
            canvas.drawLine(cx + r1 * c, cy + r1 * s, cx + r2 * c, cy + r2 * s, paint)
        }
    }
}
