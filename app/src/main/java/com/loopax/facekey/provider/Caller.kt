package com.loopax.facekey.provider

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.credentials.provider.CallingAppInfo
import com.loopax.facekey.webauthn.B64
import java.security.MessageDigest

/** Who is asking for a passkey, and the WebAuthn origin to put in clientDataJSON. */
data class Caller(
    val origin: String,
    val packageName: String,
    val isBrowser: Boolean,
    /** "AB:CD:…" SHA-256 of the app's signing cert (native apps only), as in assetlinks.json. */
    val certFingerprint: String? = null,
)

object CallerResolver {
    private const val TAG = "FaceKey"

    fun resolve(context: Context, info: CallingAppInfo): Caller? {
        // Privileged browsers (Chrome, etc.) pass the website's origin.
        val webOrigin = try {
            info.getOrigin(BrowserAllowlist.get(context))
        } catch (e: Exception) {
            Log.w(TAG, "getOrigin failed for ${info.packageName}", e)
            null
        }
        if (!webOrigin.isNullOrEmpty()) {
            return Caller(webOrigin.trimEnd('/'), info.packageName, isBrowser = true)
        }

        // Native app: origin is the hash of its signing certificate.
        val signers = info.signingInfo.apkContentsSigners
        if (signers.isNullOrEmpty()) return null
        val hash = MessageDigest.getInstance("SHA-256").digest(signers[0].toByteArray())
        return Caller(
            origin = "android:apk-key-hash:${B64.enc(hash)}",
            packageName = info.packageName,
            isBrowser = false,
            certFingerprint = hash.joinToString(":") { "%02X".format(it) },
        )
    }

    /** Browser rule: rpId must be the origin's host or a registrable parent of it. */
    private fun browserAllowed(caller: Caller, rpId: String): Boolean {
        if (!DomainRules.isValidRpId(rpId)) return false
        val host = Uri.parse(caller.origin).host?.lowercase() ?: return false
        val id = rpId.lowercase()
        return host == id || host.endsWith(".$id")
    }

    /**
     * Fast check for listing passkeys (no network). Apps with no cached asset-links verdict
     * are allowed here; the full check runs in [PasskeyActivity] before any key is used.
     */
    fun rpIdAllowedFast(context: Context, caller: Caller, rpId: String): Boolean {
        if (caller.isBrowser) return browserAllowed(caller, rpId)
        if (!DomainRules.isValidRpId(rpId)) return false
        val fp = caller.certFingerprint ?: return false
        return AssetLinks.cached(context, rpId, caller.packageName, fp) != false
    }

    /** Full check, may hit the network for apps. Call off the main thread. */
    fun rpIdAllowedFull(context: Context, caller: Caller, rpId: String): Boolean {
        if (caller.isBrowser) return browserAllowed(caller, rpId)
        if (!DomainRules.isValidRpId(rpId) || rpId.equals("localhost", ignoreCase = true)) return false
        val fp = caller.certFingerprint ?: return false
        return AssetLinks.verify(context, rpId, caller.packageName, fp)
    }

    /** WebAuthn default: rpId = origin's host when the RP doesn't specify one. */
    fun defaultRpId(caller: Caller): String? =
        if (caller.isBrowser) Uri.parse(caller.origin).host else null
}
