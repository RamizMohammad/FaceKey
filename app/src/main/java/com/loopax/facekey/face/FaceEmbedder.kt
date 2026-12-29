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
import java.security.MessageDigest
import kotlin.math.sqrt

/**
 * Face recognition model (MobileFaceNet / ArcFace style): aligned RGB crop → L2-normalised embedding.
 * Expects a float32 NHWC model, input [batch, S, S, 3], output [batch, D]. Size and D are read from the model.
 */
class FaceEmbedder(context: Context) : Closeable {

    private val interpreter: Interpreter
    val inputSize: Int
    val dim: Int
    private val batch: Int

    /** Identifies the model; a template made with another model is rejected. */
    val modelId: String

    init {
        val fd = context.assets.openFd(MODEL_ASSET)
        val model = FileInputStream(fd.fileDescriptor).channel
            .map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
        modelId = MessageDigest.getInstance("SHA-256").run {
            update(model.duplicate())
            digest().take(8).joinToString("") { "%02x".format(it) }
        }
        interpreter = Interpreter(model, Interpreter.Options().setNumThreads(2))

        val inShape = interpreter.getInputTensor(0).shape()
        require(interpreter.getInputTensor(0).dataType() == DataType.FLOAT32) { "Embedding model must take float32 input" }
        require(inShape.size == 4 && inShape[3] == 3 && inShape[1] == inShape[2]) {
            "Embedding model input must be [N,S,S,3], got ${inShape.contentToString()}"
        }
        batch = inShape[0].coerceAtLeast(1)
        inputSize = inShape[1]
        dim = interpreter.getOutputTensor(0).shape().last()
    }

    fun embed(aligned: Bitmap): FloatArray {
        val s = inputSize
        val crop = if (aligned.width == s && aligned.height == s) aligned else Bitmap.createScaledBitmap(aligned, s, s, true)
        val px = IntArray(s * s)
        crop.getPixels(px, 0, s, 0, 0, s, s)

        val input = ByteBuffer.allocateDirect(batch * s * s * 3 * 4).order(ByteOrder.nativeOrder())
        repeat(batch) { // some exported models have a fixed batch of 2; fill every slot with the same face
            for (c in px) {
                input.putFloat((((c shr 16) and 0xff) - 127.5f) / 128f)
                input.putFloat((((c shr 8) and 0xff) - 127.5f) / 128f)
                input.putFloat(((c and 0xff) - 127.5f) / 128f)
            }
        }
        input.rewind()

        val output = Array(batch) { FloatArray(dim) }
        interpreter.run(input, output)
        return l2normalize(output[0])
    }

    override fun close() = interpreter.close()

    companion object {
        const val MODEL_ASSET = "face_embedder.tflite"

        fun l2normalize(v: FloatArray): FloatArray {
            var n = 0f
            for (x in v) n += x * x
            val inv = 1f / sqrt(n).coerceAtLeast(1e-6f)
            return FloatArray(v.size) { v[it] * inv }
        }

        /** Cosine similarity of two L2-normalised vectors. */
        fun cosine(a: FloatArray, b: FloatArray): Float {
            var d = 0f
            for (i in a.indices) d += a[i] * b[i]
            return d
        }

        fun mean(vectors: List<FloatArray>): FloatArray {
            val out = FloatArray(vectors.first().size)
            vectors.forEach { v -> for (i in out.indices) out[i] += v[i] }
            return l2normalize(out)
        }
    }
}
