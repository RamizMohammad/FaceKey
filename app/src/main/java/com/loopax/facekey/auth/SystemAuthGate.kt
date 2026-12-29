package com.loopax.facekey.auth

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** Strong biometric (fingerprint / Class 3 face) or the device PIN/pattern/password. */
class SystemAuthGate : AuthGate {
    private val authenticators = BIOMETRIC_STRONG or DEVICE_CREDENTIAL

    override fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        description: String?,
        onResult: (AuthResult) -> Unit,
    ) {
        val status = BiometricManager.from(activity).canAuthenticate(authenticators)
        if (status != BiometricManager.BIOMETRIC_SUCCESS) {
            onResult(AuthResult.Failed("No screen lock set up (code $status). Set a PIN or fingerprint first."))
            return
        }

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onResult(AuthResult.Success)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    onResult(if (cancelled) AuthResult.Cancelled else AuthResult.Failed(errString.toString()))
                }
                // onAuthenticationFailed = one bad attempt; the prompt stays open, so ignore it.
            },
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .apply { if (description != null) setDescription(description) }
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }
}
