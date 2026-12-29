package com.loopax.facekey.auth

import androidx.fragment.app.FragmentActivity

sealed interface AuthResult {
    data object Success : AuthResult
    data object Cancelled : AuthResult
    data class Failed(val message: String) : AuthResult
}

/**
 * Decides whether the user may use a passkey right now.
 * [SystemAuthGate] = fingerprint/PIN. [PolicyAuthGate] = trust window + face, falling back to system.
 */
interface AuthGate {
    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        description: String? = null,
        onResult: (AuthResult) -> Unit,
    )
}
