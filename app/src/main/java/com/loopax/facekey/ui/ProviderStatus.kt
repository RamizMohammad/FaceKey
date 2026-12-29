package com.loopax.facekey.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.credentials.CredentialManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import com.loopax.facekey.provider.FaceKeyProviderService

object ProviderStatus {

    private const val PREFS = "provider_status"
    private const val KEY_LAST_CALLED = "last_called"

    /** Called by the provider service: proof that Android routes passkey requests to FaceKey. */
    fun markCalledBySystem(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_LAST_CALLED, System.currentTimeMillis()).apply()
    }

    fun lastCalledBySystem(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_LAST_CALLED, 0L)

    /**
     * true/false when known, null when it can't be determined.
     * Some ROMs (seen on Xiaomi HyperOS) throw a NullPointerException inside the system service
     * for isEnabledCredentialProviderService, so we fall back to "Android has called us".
     */
    fun isEnabled(context: Context): Boolean? {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CREDENTIALS)) {
            Log.w("FaceKey", "Device lacks android.software.credentials: third-party passkey providers unsupported")
            return false
        }
        val fromApi = try {
            context.getSystemService(CredentialManager::class.java)
                ?.isEnabledCredentialProviderService(ComponentName(context, FaceKeyProviderService::class.java))
        } catch (e: Exception) {
            Log.w("FaceKey", "isEnabledCredentialProviderService failed on this ROM: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
        if (fromApi != null) {
            Log.i("FaceKey", "isEnabledCredentialProviderService = $fromApi")
            return fromApi
        }
        return if (lastCalledBySystem(context) > 0) true else null
    }

    /** Opens the system screen where FaceKey can be turned on as a passkey provider. */
    fun openSettings(context: Context) {
        val intents = listOf(
            Intent(ACTION_CREDENTIAL_PROVIDER).setData(Uri.parse("package:${context.packageName}")),
            Intent(ACTION_CREDENTIAL_PROVIDER),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in intents) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Exception) {
            }
        }
    }

    private const val ACTION_CREDENTIAL_PROVIDER = "android.settings.CREDENTIAL_PROVIDER"
    private const val LAUNCHER_ALIAS = "com.loopax.facekey.Launcher"

    fun isLauncherShown(context: Context): Boolean {
        val state = context.packageManager.getComponentEnabledSetting(ComponentName(context.packageName, LAUNCHER_ALIAS))
        return state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }

    fun setLauncherShown(context: Context, shown: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context.packageName, LAUNCHER_ALIAS),
            if (shown) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }
}
