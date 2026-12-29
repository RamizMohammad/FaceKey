package com.loopax.facekey.provider

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Tiny HTTPS GET: no redirects, short timeouts, size-capped. Call off the main thread. */
internal object Http {
    fun getText(url: String, maxBytes: Int = 512 * 1024): String? {
        require(url.startsWith("https://")) { "HTTPS only" }
        val conn = URL(url).openConnection() as HttpURLConnection
        return try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 5_000
            conn.readTimeout = 5_000
            conn.setRequestProperty("Accept", "application/json")
            if (conn.responseCode != 200) return null
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > maxBytes) return null
                }
                out.toString(Charsets.UTF_8.name())
            }
        } catch (e: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }
}
