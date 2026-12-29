package com.loopax.facekey.provider

import android.content.Context
import android.util.Log
import org.json.JSONArray

/**
 * Native apps may only use passkeys for an rpId whose website lists the app in
 * https://<rpId>/.well-known/assetlinks.json (Digital Asset Links), same rule as Google Password Manager.
 * Results are cached: allowed for 24 h, denied for 1 h. Network failures are not cached and deny.
 */
object AssetLinks {
    private const val TAG = "FaceKey"
    private const val ALLOW_TTL = 24 * 60 * 60 * 1000L
    private const val DENY_TTL = 60 * 60 * 1000L
    private val RELATIONS = setOf(
        "delegate_permission/common.get_login_creds",
        "delegate_permission/common.handle_all_urls",
    )

    private fun prefs(context: Context) = context.getSharedPreferences("asset_links", Context.MODE_PRIVATE)
    private fun key(rpId: String, pkg: String, fp: String) = "$rpId|$pkg|$fp"

    /** Cached verdict: true / false, or null when unknown or expired. Never touches the network. */
    fun cached(context: Context, rpId: String, pkg: String, fingerprint: String): Boolean? {
        val v = prefs(context).getString(key(rpId, pkg, fingerprint), null) ?: return null
        val parts = v.split(":")
        if (parts.size != 2) return null
        val ok = parts[0] == "1"
        val expiry = parts[1].toLongOrNull() ?: return null
        return if (System.currentTimeMillis() < expiry) ok else null
    }

    /** Blocking check (network if not cached). Call off the main thread. */
    fun verify(context: Context, rpId: String, pkg: String, fingerprint: String): Boolean {
        cached(context, rpId, pkg, fingerprint)?.let { return it }
        val text = Http.getText("https://$rpId/.well-known/assetlinks.json") ?: run {
            Log.w(TAG, "assetlinks.json unavailable for $rpId")
            return false
        }
        val ok = try {
            matches(JSONArray(text), pkg, fingerprint)
        } catch (e: Exception) {
            Log.w(TAG, "assetlinks.json invalid for $rpId", e)
            false
        }
        val expiry = System.currentTimeMillis() + if (ok) ALLOW_TTL else DENY_TTL
        prefs(context).edit().putString(key(rpId, pkg, fingerprint), "${if (ok) 1 else 0}:$expiry").apply()
        Log.i(TAG, "Asset links $rpId ↔ $pkg: $ok")
        return ok
    }

    private fun matches(statements: JSONArray, pkg: String, fingerprint: String): Boolean {
        for (i in 0 until statements.length()) {
            val st = statements.optJSONObject(i) ?: continue
            val relations = st.optJSONArray("relation") ?: continue
            if ((0 until relations.length()).none { relations.optString(it) in RELATIONS }) continue
            val target = st.optJSONObject("target") ?: continue
            if (target.optString("namespace") != "android_app") continue
            if (target.optString("package_name") != pkg) continue
            val fps = target.optJSONArray("sha256_cert_fingerprints") ?: continue
            if ((0 until fps.length()).any { fps.optString(it).equals(fingerprint, ignoreCase = true) }) return true
        }
        return false
    }
}
