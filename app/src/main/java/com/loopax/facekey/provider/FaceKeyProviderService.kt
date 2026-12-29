package com.loopax.facekey.provider

import android.os.CancellationSignal
import android.os.OutcomeReceiver
import android.util.Log
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.provider.BeginCreateCredentialRequest
import androidx.credentials.provider.BeginCreateCredentialResponse
import androidx.credentials.provider.BeginCreatePublicKeyCredentialRequest
import androidx.credentials.provider.BeginGetCredentialRequest
import androidx.credentials.provider.BeginGetCredentialResponse
import androidx.credentials.provider.BeginGetPublicKeyCredentialOption
import androidx.credentials.provider.CreateEntry
import androidx.credentials.provider.CredentialEntry
import androidx.credentials.provider.CredentialProviderService
import androidx.credentials.provider.ProviderClearCredentialStateRequest
import androidx.credentials.provider.PublicKeyCredentialEntry
import com.loopax.facekey.R
import com.loopax.facekey.store.PasskeyStore
import com.loopax.facekey.ui.ProviderStatus
import com.loopax.facekey.webauthn.B64
import org.json.JSONObject
import java.time.Instant

/**
 * Entry point Android calls for passkey requests. The "begin" calls must be fast and
 * must not show UI: they only list options. The real work happens in [PasskeyActivity].
 */
class FaceKeyProviderService : CredentialProviderService() {

    private val store by lazy { PasskeyStore(this) }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "Provider service bound by the system")
        BrowserAllowlist.refreshIfStale(this)
    }

    override fun onBeginCreateCredentialRequest(
        request: BeginCreateCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginCreateCredentialResponse, CreateCredentialException>,
    ) {
        Log.i(TAG, "onBeginCreate: ${request.javaClass.simpleName} from ${request.callingAppInfo?.packageName}")
        ProviderStatus.markCalledBySystem(this)
        if (request !is BeginCreatePublicKeyCredentialRequest) {
            callback.onResult(BeginCreateCredentialResponse())
            return
        }
        val entry = CreateEntry.Builder(
            getString(R.string.create_entry_account),
            PasskeyActivity.createPendingIntent(this),
        ).setDescription(getString(R.string.create_entry_desc)).build()

        callback.onResult(BeginCreateCredentialResponse(createEntries = listOf(entry)))
    }

    override fun onBeginGetCredentialRequest(
        request: BeginGetCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginGetCredentialResponse, GetCredentialException>,
    ) {
        val caller = request.callingAppInfo?.let { CallerResolver.resolve(this, it) }
        Log.i(TAG, "onBeginGet: ${request.beginGetCredentialOptions.size} option(s) from ${request.callingAppInfo?.packageName}, origin=${caller?.origin}")
        ProviderStatus.markCalledBySystem(this)
        val entries = mutableListOf<CredentialEntry>()

        for (option in request.beginGetCredentialOptions) {
            if (option !is BeginGetPublicKeyCredentialOption) continue
            try {
                val json = JSONObject(option.requestJson)
                val rpId = json.optString("rpId").ifEmpty { caller?.let { CallerResolver.defaultRpId(it) }.orEmpty() }
                if (rpId.isEmpty()) continue
                if (caller != null && !CallerResolver.rpIdAllowedFast(this, caller, rpId)) {
                    Log.w(TAG, "rpId $rpId not allowed for ${caller.origin}")
                    continue
                }

                val allowed = json.optJSONArray("allowCredentials")?.let { arr ->
                    (0 until arr.length()).map { B64.normalize(arr.getJSONObject(it).getString("id")) }.toSet()
                }

                for (pk in store.forRp(rpId)) {
                    if (!allowed.isNullOrEmpty() && pk.credentialId !in allowed) continue
                    entries += PublicKeyCredentialEntry.Builder(
                        this,
                        pk.userName.ifEmpty { pk.displayName },
                        PasskeyActivity.getPendingIntent(this, pk.credentialId),
                        option,
                    ).setDisplayName(pk.displayName.ifEmpty { null })
                        .setLastUsedTime(if (pk.lastUsedAt > 0) Instant.ofEpochMilli(pk.lastUsedAt) else null)
                        .build()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Bad get option", e)
            }
        }

        Log.i(TAG, "onBeginGet: returning ${entries.size} passkey entr${if (entries.size == 1) "y" else "ies"}")
        callback.onResult(BeginGetCredentialResponse(credentialEntries = entries))
    }

    override fun onClearCredentialStateRequest(
        request: ProviderClearCredentialStateRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<Void?, ClearCredentialException>,
    ) {
        // No per-session state kept yet.
        callback.onResult(null)
    }

    private companion object {
        const val TAG = "FaceKey"
    }
}
