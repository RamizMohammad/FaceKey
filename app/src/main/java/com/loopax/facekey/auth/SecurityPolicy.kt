package com.loopax.facekey.auth

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/**
 * Trust window (Apple Duo model): face unlock is only allowed for [windowMinutes] after
 * a strong auth (fingerprint / PIN). Rules:
 *  - A reboot ends the window (boot count + monotonic clock, so changing the wall clock does nothing).
 *  - [MAX_FACE_FAILURES] face failures in a row end the window (lockout).
 *  - A face success does NOT extend the window. Only a strong auth starts a new one.
 *  - The user can end it any time with [lock].
 */
class SecurityPolicy private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("security_policy", Context.MODE_PRIVATE)
    private val resolver = context.contentResolver

    var windowMinutes: Int
        get() = prefs.getInt(K_WINDOW, DEFAULT_WINDOW_MINUTES)
        set(value) {
            prefs.edit().putInt(K_WINDOW, value.coerceIn(WINDOW_CHOICES.first(), WINDOW_CHOICES.last())).commit()
        }

    val faceFailures: Int get() = prefs.getInt(K_FAILS, 0)

    fun recordStrongAuth() {
        prefs.edit()
            .putLong(K_LAST_STRONG, SystemClock.elapsedRealtime())
            .putInt(K_BOOT, bootCount())
            .putInt(K_FAILS, 0)
            .commit()
    }

    /** Milliseconds of face unlock left; 0 when a strong auth is required. */
    fun trustRemainingMs(): Long {
        val last = prefs.getLong(K_LAST_STRONG, -1L)
        if (last < 0) return 0
        if (prefs.getInt(K_BOOT, -1) != bootCount()) return 0
        val now = SystemClock.elapsedRealtime()
        if (now < last) return 0 // clock went backwards: treat as reboot
        val windowMs = windowMinutes * 60_000L
        return (windowMs - (now - last)).coerceAtLeast(0)
    }

    fun isTrusted(): Boolean = trustRemainingMs() > 0

    fun recordFaceSuccess() {
        prefs.edit().putInt(K_FAILS, 0).commit()
    }

    /** @return true when this failure caused a lockout (window ended). */
    fun recordFaceFailure(): Boolean {
        val fails = faceFailures + 1
        if (fails >= MAX_FACE_FAILURES) {
            lock()
            return true
        }
        prefs.edit().putInt(K_FAILS, fails).commit()
        return false
    }

    /** Ends the trust window now. */
    fun lock() {
        prefs.edit().remove(K_LAST_STRONG).remove(K_BOOT).putInt(K_FAILS, 0).commit()
    }

    private fun bootCount(): Int = Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, -1)

    companion object {
        const val DEFAULT_WINDOW_MINUTES = 45
        const val MAX_FACE_FAILURES = 3
        val WINDOW_CHOICES = listOf(15, 30, 45, 60, 120)

        private const val K_WINDOW = "window_minutes"
        private const val K_LAST_STRONG = "last_strong_elapsed"
        private const val K_BOOT = "last_strong_boot"
        private const val K_FAILS = "face_failures"

        @Volatile
        private var instance: SecurityPolicy? = null

        fun get(context: Context): SecurityPolicy = instance ?: synchronized(this) {
            instance ?: SecurityPolicy(context.applicationContext).also { instance = it }
        }
    }
}
