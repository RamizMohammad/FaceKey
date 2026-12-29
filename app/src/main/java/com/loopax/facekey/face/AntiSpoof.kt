package com.loopax.facekey.face

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.Closeable
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.max
import kotlin.math.min

/**
 * Passive liveness: tells a real face from a printed photo or a screen.
 *
 * Two small MiniFASNet models (Silent-Face-Anti-Spoofing, Apache-2.0) look at the face with different amounts
 * of surroundings, 2.7x and 4x the face box, and their "real" probabilities are averaged. Input is a plain
 * 80x80 BGR crop with values 0-255. Not trained for masks.
 */
class AntiSpoof(context: Context) : Closeable {

    /**
     * [raw] = probability that the face is real, 0..1. [judged] = false when the frame was too blurry
     * to judge; it then counts neither way.
     */
    data class Result(val raw: Float, val live: Boolean, val judged: Boolean = true, val clarity: Int = 0)

    private class Model(context: Context, asset: String, val scale: Float) {
        val interpreter: Interpreter

        init {
            val fd = context.assets.openFd(asset)
            val data = FileInputStream(fd.fileDescriptor).channel
                .map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
            interpreter = Interpreter(data, Interpreter.Options().setNumThreads(2))
            val shape = interpreter.getInputTensor(0).shape()
            require(interpreter.getInputTensor(0).dataType() == DataType.FLOAT32 && shape.contentEquals(intArrayOf(1, 3, SIZE, SIZE))) {
                "$asset: unexpected input ${shape.contentToString()}"
            }
        }
    }

    private val models = listOf(Model(context, CLOSE_ASSET, 2.7f), Model(context, WIDE_ASSET, 4.0f))

    private class Box(val x: Float, val y: Float, val w: Float, val h: Float)

    /** [minClarity]: frames less sharp than this are not judged; 0 = always judge. */
    fun check(frame: Bitmap, o: FaceObservation, minClarity: Int = 0): Result {
        val box = faceBox(frame, o)
        val clarity = clarity(frame, box)
        if (clarity < minClarity) return Result(-1f, live = false, judged = false, clarity = clarity)
        val real = models.map { realProbability(it, frame, box) }.average().toFloat()
        return Result(real, real >= MIN_REAL, clarity = clarity)
    }

    private fun realProbability(model: Model, frame: Bitmap, box: Box): Float {
        val out = Array(1) { FloatArray(3) }
        model.interpreter.run(toInput(frame, box, model.scale), out)
        return out[0][REAL_INDEX]
    }

    /**
     * Crop around the face, pushed back inside the picture where it would stick out, sampled to 80x80.
     * Mirrors the model authors' own cropping and resizing, so scores match the original.
     */
    private fun toInput(frame: Bitmap, box: Box, wanted: Float): ByteBuffer {
        val fw = frame.width
        val fh = frame.height
        val scale = min(wanted, min((fh - 1) / box.h, (fw - 1) / box.w))
        val nw = box.w * scale
        val nh = box.h * scale
        val left = (box.x + box.w / 2f - nw / 2f).coerceIn(0f, max(0f, fw - 1 - nw))
        val top = (box.y + box.h / 2f - nh / 2f).coerceIn(0f, max(0f, fh - 1 - nh))
        val x0 = left.toInt()
        val y0 = top.toInt()
        val cw = min((left + nw).toInt(), fw - 1) - x0 + 1
        val ch = min((top + nh).toInt(), fh - 1) - y0 + 1
        val px = IntArray(cw * ch)
        frame.getPixels(px, 0, cw, x0, y0, cw, ch)

        val input = ByteBuffer.allocateDirect(3 * SIZE * SIZE * 4).order(ByteOrder.nativeOrder())
        for (shift in intArrayOf(0, 8, 16)) { // blue, green, red planes
            for (j in 0 until SIZE) {
                val sy = ((j + 0.5f) * ch / SIZE - 0.5f).coerceIn(0f, ch - 1f)
                val y = sy.toInt()
                val y2 = min(y + 1, ch - 1)
                val ay = sy - y
                for (i in 0 until SIZE) {
                    val sx = ((i + 0.5f) * cw / SIZE - 0.5f).coerceIn(0f, cw - 1f)
                    val x = sx.toInt()
                    val x2 = min(x + 1, cw - 1)
                    val ax = sx - x
                    fun at(cx: Int, cy: Int) = ((px[cy * cw + cx] shr shift) and 0xff).toFloat()
                    val upper = at(x, y) * (1 - ax) + at(x2, y) * ax
                    val lower = at(x, y2) * (1 - ax) + at(x2, y2) * ax
                    input.putFloat(upper * (1 - ay) + lower * ay)
                }
            }
        }
        input.rewind()
        return input
    }

    /** Sharpness: how many pixels of the face, scaled to 256x256, sit on a clear edge. Only compared with other frames. */
    private fun clarity(frame: Bitmap, box: Box): Int {
        val side = min(max(box.w, box.h), min(frame.width, frame.height).toFloat())
        val left = (box.x + box.w / 2f - side / 2f).coerceIn(0f, frame.width - side)
        val top = (box.y + box.h / 2f - side / 2f).coerceIn(0f, frame.height - side)
        val s = 256
        val face = Bitmap.createBitmap(frame, left.toInt(), top.toInt(), max(1, side.toInt()), max(1, side.toInt()))
        val px = IntArray(s * s)
        Bitmap.createScaledBitmap(face, s, s, true).getPixels(px, 0, s, 0, 0, s, s)
        val g = IntArray(s * s) { i ->
            val c = px[i]
            (((c shr 16) and 0xff) * 299 + ((c shr 8) and 0xff) * 587 + (c and 0xff) * 114) / 1000
        }
        var score = 0
        for (y in 1 until s - 1) for (x in 1 until s - 1) {
            val i = y * s + x
            if (g[i - 1] + g[i + 1] + g[i - s] + g[i + s] - 4 * g[i] > EDGE) score++
        }
        return score
    }

    private fun faceBox(frame: Bitmap, o: FaceObservation): Box {
        val minX = o.landmarks.minOf { it.x() } * frame.width
        val maxX = o.landmarks.maxOf { it.x() } * frame.width
        val minY = o.landmarks.minOf { it.y() } * frame.height
        val maxY = o.landmarks.maxOf { it.y() } * frame.height
        return Box(minX, minY, max(1f, maxX - minX), max(1f, maxY - minY))
    }

    override fun close() = models.forEach { it.interpreter.close() }

    companion object {
        const val CLOSE_ASSET = "anti_spoof_27.tflite"
        const val WIDE_ASSET = "anti_spoof_40.tflite"

        /** Average "real" probability a frame needs. Strict on purpose; tune only from the calibration log. */
        const val MIN_REAL = 0.80f

        /** Frames must be at least this sharp compared with the user's own steady frames to be judged. */
        const val RELATIVE_CLARITY = 0.40f

        private const val SIZE = 80
        private const val REAL_INDEX = 1
        private const val EDGE = 50
    }
}
