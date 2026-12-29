package com.loopax.facekey.provider

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/**
 * Browsers allowed to pass a website origin (Chrome, Edge, Firefox, Brave…).
 * Source: Google's published list, refreshed at most daily; bundled asset as fallback.
 */
object BrowserAllowlist {
    private const val TAG = "FaceKey"
    private const val URL = "https://www.gstatic.com/gpm-passkeys-privileged-apps/apps.json"
    private const val ASSET = "privileged_browsers.json"
    private const val CACHE = "privileged_browsers.json"
    private const val MAX_AGE_MS = 24 * 60 * 60 * 1000L

    private val io = Executors.newSingleThreadExecutor()

    @Volatile private var memo: Pair<Long, String>? = null

    fun get(context: Context): String {
        val file = File(context.filesDir, CACHE)
        val stamp = if (file.exists()) file.lastModified() else 0L
        memo?.let { if (it.first == stamp) return it.second }
        val text = file.takeIf { it.exists() }?.readText()?.takeIf { isValid(it) }
            ?: context.assets.open(ASSET).bufferedReader().use { it.readText() }
        memo = stamp to text
        return text
    }

    /** Fire-and-forget refresh when the cached copy is missing or older than a day. */
    fun refreshIfStale(context: Context) {
        val app = context.applicationContext
        val file = File(app.filesDir, CACHE)
        if (file.exists() && System.currentTimeMillis() - file.lastModified() < MAX_AGE_MS) return
        io.execute {
            val text = Http.getText(URL)
            if (text != null && isValid(text)) {
                val tmp = File(app.filesDir, "$CACHE.tmp")
                tmp.writeText(text)
                if (!tmp.renameTo(file)) { file.writeText(text); tmp.delete() }
                Log.i(TAG, "Browser allowlist refreshed")
            } else {
                Log.w(TAG, "Browser allowlist refresh failed; keeping current copy")
            }
        }
    }

    private fun isValid(text: String): Boolean = try {
        val apps = JSONObject(text).getJSONArray("apps")
        apps.length() > 0 && (0 until apps.length()).all { i ->
            val info = apps.getJSONObject(i).getJSONObject("info")
            info.getString("package_name").isNotEmpty() && info.getJSONArray("signatures").length() > 0
        }
    } catch (e: Exception) {
        false
    }
}
