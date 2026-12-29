package com.loopax.facekey.auth

import android.app.KeyguardManager
import android.util.Log
import androidx.fragment.app.FragmentActivity

/**
 * The gate FaceKey actually uses:
 *  1. No face set up            → fingerprint/PIN.
 *  2. Trust window expired      → fingerprint/PIN (which starts a new window).
 *  3. Inside the window         → face scan; every failure counts; lockout → fingerprint/PIN.
 */
class PolicyAuthGate(
    private val policy: SecurityPolicy,
    private val system: AuthGate = SystemAuthGate(),
) : AuthGate {

    override fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        description: String?,
        onResult: (AuthResult) -> Unit,
    ) {
        if (activity.getSystemService(KeyguardManager::class.java)?.isDeviceSecure != true) {
            policy.lock() // no screen lock → no trust window
        }
        val face = FaceVerifiers.current(activity)
        when {
            face == null || !face.isEnrolled(activity) ->
                strong(activity, title, subtitle, description, onResult)

            !policy.isTrusted() ->
                strong(activity, title, subtitle, "Face unlock needs a fingerprint or PIN check first.", onResult)

            else -> attemptFace(face, activity, title, subtitle, onResult)
        }
    }

    private fun attemptFace(
        face: FaceVerifier,
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onResult: (AuthResult) -> Unit,
    ) {
        if (!policy.isTrusted()) { // may have ended while an earlier try was open
            strong(activity, title, subtitle, "Face unlock window expired.", onResult)
            return
        }
        face.verify(activity, title, subtitle) { result ->
            when (result) {
                FaceResult.Match -> {
                    // Re-check: the window may have expired while the scan was open.
                    if (policy.isTrusted()) {
                        policy.recordFaceSuccess()
                        onResult(AuthResult.Success)
                    } else {
                        strong(activity, title, subtitle, "Face unlock window expired.", onResult)
                    }
                }

                is FaceResult.NoMatch -> {
                    val lockedOut = policy.recordFaceFailure()
                    Log.i(TAG, "Face no match (${result.reason}), next=${result.next}, lockedOut=$lockedOut")
                    when {
                        result.next == FaceResult.NoMatch.Next.CANCEL -> onResult(AuthResult.Cancelled)
                        lockedOut -> strong(activity, title, subtitle, "Too many face attempts. Use fingerprint or PIN.", onResult)
                        result.next == FaceResult.NoMatch.Next.PIN -> strong(activity, title, subtitle, null, onResult)
                        else -> attemptFace(face, activity, title, subtitle, onResult)
                    }
                }

                is FaceResult.Unclear -> when (result.next) {
                    FaceResult.NoMatch.Next.RETRY -> attemptFace(face, activity, title, subtitle, onResult)
                    FaceResult.NoMatch.Next.PIN -> strong(activity, title, subtitle, null, onResult)
                    FaceResult.NoMatch.Next.CANCEL -> onResult(AuthResult.Cancelled)
                }

                FaceResult.UsePin -> strong(activity, title, subtitle, null, onResult)
                FaceResult.Cancelled -> onResult(AuthResult.Cancelled)
            }
        }
    }

    /** Fingerprint/PIN. Success starts a new trust window. */
    private fun strong(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        description: String?,
        onResult: (AuthResult) -> Unit,
    ) {
        system.authenticate(activity, title, subtitle, description) { result ->
            if (result == AuthResult.Success) policy.recordStrongAuth()
            onResult(result)
        }
    }

    private companion object {
        const val TAG = "FaceKey"
    }
}
