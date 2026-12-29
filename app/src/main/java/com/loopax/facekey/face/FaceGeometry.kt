package com.loopax.facekey.face

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

object FaceGeometry {
    // MediaPipe face mesh indices.
    private const val NOSE_TIP = 1
    private const val CHEEK_A = 234
    private const val CHEEK_B = 454
    private const val FOREHEAD = 10
    private const val CHIN = 152
    private const val EYE_A_OUT = 33
    private const val EYE_A_IN = 133
    private const val EYE_B_IN = 362
    private const val EYE_B_OUT = 263
    private const val MOUTH_A = 61
    private const val MOUTH_B = 291

    /** ArcFace 112x112 reference points: left eye, right eye, nose, left mouth, right mouth. */
    private val ARCFACE_REF = floatArrayOf(
        38.2946f, 51.6963f,
        73.5318f, 51.5014f,
        56.0252f, 71.7366f,
        41.5493f, 92.3655f,
        70.7299f, 92.2041f,
    )

    private fun FaceObservation.px(i: Int) =
        PointF(landmarks[i].x() * imageWidth, landmarks[i].y() * imageHeight)

    /** (yaw, pitch, roll) in degrees from MediaPipe's 4x4 column-major transform. */
    fun eulerFromMatrix(m: FloatArray): Triple<Float, Float, Float> {
        val r00 = m[0]; val r10 = m[1]; val r20 = m[2]
        val r21 = m[6]; val r22 = m[10]
        val pitch = Math.toDegrees(atan2(r21, r22).toDouble()).toFloat()
        val yaw = Math.toDegrees(atan2(-r20, sqrt(r21 * r21 + r22 * r22)).toDouble()).toFloat()
        val roll = Math.toDegrees(atan2(r10, r00).toDouble()).toFloat()
        return Triple(yaw, pitch, roll)
    }

    /**
     * Face size as a fraction of the image width, measured in 3D (landmark z uses the same scale as x).
     * The flat cheek-to-cheek width shrinks as soon as the head turns, which used to read as "too far".
     */
    fun faceSizeFraction(o: FaceObservation): Float {
        fun dist(i: Int, j: Int): Float {
            val a = o.landmarks[i]; val b = o.landmarks[j]
            val dx = (b.x() - a.x()) * o.imageWidth
            val dy = (b.y() - a.y()) * o.imageHeight
            val dz = (b.z() - a.z()) * o.imageWidth
            return sqrt(dx * dx + dy * dy + dz * dz)
        }
        return dist(CHEEK_A, CHEEK_B) / o.imageWidth
    }

    /**
     * Where the nose points, in MIRRORED screen space (what the user sees in the preview):
     * x < 0 = user turned to screen-left, y < 0 = looking up. Normalised by face size.
     */
    fun screenOffset(o: FaceObservation): PointF {
        val nose = o.px(NOSE_TIP)
        val a = o.px(CHEEK_A); val b = o.px(CHEEK_B)
        val faceW = abs(b.x - a.x).coerceAtLeast(1f)
        val faceH = abs(o.px(CHIN).y - o.px(FOREHEAD).y).coerceAtLeast(1f)
        val centerX = (a.x + b.x) / 2f
        val eyesY = (o.px(EYE_A_OUT).y + o.px(EYE_A_IN).y + o.px(EYE_B_IN).y + o.px(EYE_B_OUT).y) / 4f
        val mouthY = (o.px(MOUTH_A).y + o.px(MOUTH_B).y) / 2f
        val refY = (eyesY + mouthY) / 2f
        val dx = -(nose.x - centerX) / faceW // minus: camera frames are not mirrored, preview is
        val dy = (nose.y - refY) / faceH
        return PointF(dx, dy)
    }

    /** 5-point similarity-aligned square crop (ArcFace layout), [size] x [size]. */
    fun alignedCrop(src: Bitmap, o: FaceObservation, size: Int): Bitmap {
        val eyeA = mid(o.px(EYE_A_OUT), o.px(EYE_A_IN))
        val eyeB = mid(o.px(EYE_B_IN), o.px(EYE_B_OUT))
        val (eyeL, eyeR) = if (eyeA.x <= eyeB.x) eyeA to eyeB else eyeB to eyeA
        val mA = o.px(MOUTH_A); val mB = o.px(MOUTH_B)
        val (mouthL, mouthR) = if (mA.x <= mB.x) mA to mB else mB to mA
        val srcPts = listOf(eyeL, eyeR, o.px(NOSE_TIP), mouthL, mouthR)

        val scale = size / 112f
        val dstPts = (0 until 5).map { PointF(ARCFACE_REF[it * 2] * scale, ARCFACE_REF[it * 2 + 1] * scale) }

        val matrix = similarityTransform(srcPts, dstPts)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, matrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    /** Least-squares 2D similarity (scale + rotation + translation) mapping src → dst. */
    private fun similarityTransform(src: List<PointF>, dst: List<PointF>): Matrix {
        val n = src.size
        val sx = src.sumOf { it.x.toDouble() } / n; val sy = src.sumOf { it.y.toDouble() } / n
        val dx = dst.sumOf { it.x.toDouble() } / n; val dy = dst.sumOf { it.y.toDouble() } / n
        var numA = 0.0; var numB = 0.0; var den = 0.0
        for (i in 0 until n) {
            val ax = src[i].x - sx; val ay = src[i].y - sy
            val bx = dst[i].x - dx; val by = dst[i].y - dy
            numA += ax * bx + ay * by
            numB += ax * by - ay * bx
            den += ax * ax + ay * ay
        }
        if (den == 0.0) den = 1.0
        val a = numA / den
        val b = numB / den
        val tx = dx - (a * sx - b * sy)
        val ty = dy - (b * sx + a * sy)
        return Matrix().apply {
            setValues(floatArrayOf(a.toFloat(), (-b).toFloat(), tx.toFloat(), b.toFloat(), a.toFloat(), ty.toFloat(), 0f, 0f, 1f))
        }
    }

    private fun mid(p: PointF, q: PointF) = PointF((p.x + q.x) / 2f, (p.y + q.y) / 2f)
}
