package com.loopax.facekey.auth

import android.content.Context
import androidx.fragment.app.FragmentActivity
import com.loopax.facekey.BuildConfig

sealed interface FaceResult {
    data object Match : FaceResult

    /**
     * Face check failed. Always counted toward lockout by [PolicyAuthGate], whatever the user
     * picks next, so cancelling from the failure screen can't be used to dodge the limit.
     */
    data class NoMatch(val reason: String, val next: Next = Next.RETRY) : FaceResult {
        enum class Next { RETRY, PIN, CANCEL }
    }

    /**
     * The camera never got a clear enough look to decide (too dark, too far, face out of view) and nothing
     * suspicious was seen. Not counted as a failure, exactly like cancelling. [reason] is shown to the user.
     */
    data class Unclear(val reason: String, val next: NoMatch.Next = NoMatch.Next.RETRY) : FaceResult

    data object UsePin : FaceResult   // user chose fingerprint/PIN instead (no failure)
    data object Cancelled : FaceResult
}

/** One face check: [CameraFaceVerifier] for real, [SimulatedFaceVerifier] in debug. */
interface FaceVerifier {
    fun isEnrolled(context: Context): Boolean

    /** [title] = "Sign in to site", [subject] = "site · username". Both are shown at the top. */
    fun verify(activity: FragmentActivity, title: String, subject: String, onResult: (FaceResult) -> Unit)
}

object FaceVerifiers {
    /** The active verifier, or null when face unlock isn't available. */
    fun current(context: Context): FaceVerifier? {
        if (BuildConfig.DEBUG && DevSettings.simulateFace(context)) return SimulatedFaceVerifier
        return CameraFaceVerifier.takeIf { it.isEnrolled(context) }
    }
}

object DevSettings {
    private fun prefs(context: Context) = context.getSharedPreferences("dev_settings", Context.MODE_PRIVATE)

    fun simulateFace(context: Context): Boolean =
        BuildConfig.DEBUG && prefs(context).getBoolean("simulate_face", false)

    fun setSimulateFace(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("simulate_face", enabled).apply()
    }

    /** Liveness is scored and logged but never blocks sign-in (debug calibration aid). */
    fun livenessObserveOnly(context: Context): Boolean =
        BuildConfig.DEBUG && prefs(context).getBoolean("liveness_observe", false)

    fun setLivenessObserveOnly(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("liveness_observe", enabled).apply()
    }
}
