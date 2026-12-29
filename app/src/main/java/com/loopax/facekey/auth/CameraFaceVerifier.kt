package com.loopax.facekey.auth

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.loopax.facekey.BuildConfig
import com.loopax.facekey.face.FaceModels
import com.loopax.facekey.face.FaceTemplateStore
import com.loopax.facekey.ui.FaceVerifyDialog

/** Real face check: camera challenge + anti-spoof + template match (see VerifyProcessor). */
object CameraFaceVerifier : FaceVerifier {

    override fun isEnrolled(context: Context): Boolean {
        // Face unlock only makes sense on top of a real screen lock.
        if (context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure != true) return false
        // A release build that has been repackaged as debuggable is treated as tampered.
        if (!BuildConfig.DEBUG && (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) return false
        if (!FaceTemplateStore(context).isEnrolled()) return false
        if (!FaceModels.recognitionReady(context)) return false
        // Release builds never run face unlock without liveness detection.
        if (!FaceModels.antiSpoofReady(context) && !BuildConfig.DEBUG) return false
        return ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    override fun verify(activity: FragmentActivity, title: String, subject: String, onResult: (FaceResult) -> Unit) {
        val template = FaceTemplateStore(activity).load()
        if (template == null) {
            onResult(FaceResult.UsePin)
            return
        }
        val dialog = FaceVerifyDialog().apply {
            this.template = template
            heading = title
            this.subject = subject
            this.onResult = onResult
        }
        dialog.show(activity.supportFragmentManager, "face_verify")
    }
}
