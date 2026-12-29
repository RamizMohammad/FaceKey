package com.loopax.facekey.ui

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import kotlin.math.log2

/**
 * How bright the scene really is, worked out from the exposure the camera chose. Cameras brighten dark
 * rooms by themselves, so the picture alone can look fine when there is hardly any light.
 */
class ExposureMeter {
    /** Exposure value at ISO 100: about 0 = nearly dark, 5 = dim room, 8 = normal room. Null if not reported. */
    @Volatile
    var ev: Float? = null
        private set

    val callback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
            val ns = result.get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: return
            val sensorIso = result.get(CaptureResult.SENSOR_SENSITIVITY) ?: return
            val boost = result.get(CaptureResult.CONTROL_POST_RAW_SENSITIVITY_BOOST) ?: 100
            val iso = sensorIso * boost / 100f
            if (ns <= 0L || iso <= 0f) return
            val aperture = result.get(CaptureResult.LENS_APERTURE) ?: 2.2f
            ev = log2(aperture * aperture / (ns / 1e9f) * 100f / iso)
        }
    }
}

object ScanCamera {

    @OptIn(ExperimentalCamera2Interop::class)
    fun analysis(meter: ExposureMeter): ImageAnalysis {
        val builder = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
        Camera2Interop.Extender(builder).setSessionCaptureCallback(meter.callback)
        return builder.build()
    }

    /** Expose for the middle of the picture, where the face is, instead of a bright window behind it. */
    fun exposeForFace(camera: Camera) {
        val middle = SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(0.5f, 0.5f, 0.4f)
        val action = FocusMeteringAction.Builder(middle, FocusMeteringAction.FLAG_AE).disableAutoCancel().build()
        if (camera.cameraInfo.isFocusMeteringSupported(action)) camera.cameraControl.startFocusAndMetering(action)
    }
}
