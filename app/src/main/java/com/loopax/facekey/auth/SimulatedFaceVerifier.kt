package com.loopax.facekey.auth

import android.content.Context
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.FragmentActivity

/** DEBUG ONLY: stands in for the face scan so the trust-window logic can be tested before Phase 4. */
object SimulatedFaceVerifier : FaceVerifier {
    override fun isEnrolled(context: Context): Boolean = true

    override fun verify(activity: FragmentActivity, title: String, subject: String, onResult: (FaceResult) -> Unit) {
        var delivered = false
        fun deliver(r: FaceResult) {
            if (!delivered) {
                delivered = true
                onResult(r)
            }
        }
        AlertDialog.Builder(activity)
            .setTitle("Simulated face scan · $subject")
            .setMessage("Debug build. Pick the outcome of the face scan.")
            .setPositiveButton("Face matches") { _, _ -> deliver(FaceResult.Match) }
            .setNegativeButton("No match") { _, _ -> deliver(FaceResult.NoMatch("Simulated mismatch")) }
            .setNeutralButton("Use PIN") { _, _ -> deliver(FaceResult.UsePin) }
            .setOnCancelListener { deliver(FaceResult.Cancelled) }
            .show()
    }
}
