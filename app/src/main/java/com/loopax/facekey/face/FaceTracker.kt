package com.loopax.facekey.face

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import java.io.Closeable
import kotlin.math.max

/** One detected face on an upright (already rotated) camera frame. */
data class FaceObservation(
    val landmarks: List<NormalizedLandmark>,
    val imageWidth: Int,
    val imageHeight: Int,
    /** Absolute head angles from MediaPipe's transformation matrix (sign convention not relied on). */
    val yawDeg: Float,
    val pitchDeg: Float,
    val rollDeg: Float,
    /** Max of eyeBlinkLeft/eyeBlinkRight blendshapes, 0 = open, 1 = closed. */
    val eyeBlink: Float,
)

sealed interface TrackResult {
    data object NoFace : TrackResult
    data object MultipleFaces : TrackResult
    data class Face(val observation: FaceObservation) : TrackResult
}

/** MediaPipe Face Landmarker (468-point mesh + blendshapes + head pose). Use from one thread. */
class FaceTracker(context: Context) : Closeable {

    private val landmarker: FaceLandmarker
    private var lastTimestamp = 0L

    init {
        val base = BaseOptions.builder()
            .setModelAssetPath(MODEL_ASSET)
            .setDelegate(Delegate.CPU)
            .build()
        val options = FaceLandmarker.FaceLandmarkerOptions.builder()
            .setBaseOptions(base)
            .setRunningMode(RunningMode.VIDEO)
            .setNumFaces(2) // so we can reject frames with two faces
            .setMinFaceDetectionConfidence(0.5f)
            .setMinFacePresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .setOutputFaceBlendshapes(true)
            .setOutputFacialTransformationMatrixes(true)
            .build()
        landmarker = FaceLandmarker.createFromOptions(context, options)
    }

    fun detect(bitmap: Bitmap): TrackResult {
        val ts = max(SystemClock.uptimeMillis(), lastTimestamp + 1)
        lastTimestamp = ts
        val result = landmarker.detectForVideo(BitmapImageBuilder(bitmap).build(), ts)

        val faces = result.faceLandmarks()
        if (faces.isEmpty()) return TrackResult.NoFace
        // Biggest face = the user. A small one behind them (a poster, a passer-by) doesn't matter.
        val sizes = faces.map { area(it) }
        val main = sizes.indices.maxBy { sizes[it] }
        if (sizes.indices.any { it != main && sizes[it] > sizes[main] * SECOND_FACE_RATIO }) return TrackResult.MultipleFaces

        val matrix = result.facialTransformationMatrixes().orElse(null)?.getOrNull(main)
        val (yaw, pitch, roll) = matrix?.let { FaceGeometry.eulerFromMatrix(it) } ?: Triple(0f, 0f, 0f)

        val blink = result.faceBlendshapes().orElse(null)?.getOrNull(main)
            ?.filter { it.categoryName() == "eyeBlinkLeft" || it.categoryName() == "eyeBlinkRight" }
            ?.maxOfOrNull { it.score() } ?: 0f

        return TrackResult.Face(
            FaceObservation(faces[main], bitmap.width, bitmap.height, yaw, pitch, roll, blink),
        )
    }

    private fun area(face: List<NormalizedLandmark>): Float =
        (face.maxOf { it.x() } - face.minOf { it.x() }) * (face.maxOf { it.y() } - face.minOf { it.y() })

    override fun close() = landmarker.close()

    companion object {
        const val MODEL_ASSET = "face_landmarker.task"
        private const val SECOND_FACE_RATIO = 0.35f
    }
}
