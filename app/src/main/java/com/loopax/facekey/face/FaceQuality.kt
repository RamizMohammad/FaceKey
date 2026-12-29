package com.loopax.facekey.face

import android.graphics.Bitmap
import kotlin.math.max

data class Quality(val brightness: Float, val sharpness: Float)

object FaceQuality {
    /**
     * Brightness = mean of each pixel's strongest channel (so a face lit by red/blue light isn't
     * reported as dark), and variance of Laplacian on luma (blur measure), of an aligned crop.
     */
    fun measure(crop: Bitmap): Quality {
        val w = crop.width; val h = crop.height
        val px = IntArray(w * h)
        crop.getPixels(px, 0, w, 0, 0, w, h)
        val gray = FloatArray(w * h)
        var sum = 0.0
        for (i in px.indices) {
            val c = px[i]
            val r = (c shr 16) and 0xff; val g = (c shr 8) and 0xff; val b = c and 0xff
            gray[i] = 0.299f * r + 0.587f * g + 0.114f * b
            sum += max(r, max(g, b))
        }
        var lapSum = 0.0; var lapSq = 0.0; var count = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val lap = 4 * gray[i] - gray[i - 1] - gray[i + 1] - gray[i - w] - gray[i + w]
            lapSum += lap; lapSq += lap * lap; count++
        }
        val mean = lapSum / count
        val variance = lapSq / count - mean * mean
        return Quality((sum / px.size).toFloat(), variance.toFloat())
    }
}
