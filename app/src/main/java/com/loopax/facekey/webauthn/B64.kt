package com.loopax.facekey.webauthn

import android.util.Base64

/** Base64url without padding, as used throughout WebAuthn JSON. */
object B64 {
    private const val FLAGS = Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP

    fun enc(bytes: ByteArray): String = Base64.encodeToString(bytes, FLAGS)

    /** Accepts base64url or standard base64, with or without padding. */
    fun dec(s: String): ByteArray {
        val clean = s.trim().replace('+', '-').replace('/', '_').trimEnd('=')
        return Base64.decode(clean, FLAGS)
    }

    /** Re-encode to canonical base64url so IDs can be compared as strings. */
    fun normalize(s: String): String = enc(dec(s))
}
