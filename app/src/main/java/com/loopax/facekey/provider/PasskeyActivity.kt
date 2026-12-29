package com.loopax.facekey.provider

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.GetCredentialResponse
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PublicKeyCredential
import androidx.credentials.exceptions.CreateCredentialCancellationException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.CreateCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.domerrors.InvalidStateError
import androidx.credentials.exceptions.domerrors.NotSupportedError
import androidx.credentials.exceptions.domerrors.SecurityError
import androidx.credentials.exceptions.publickeycredential.CreatePublicKeyCredentialDomException
import androidx.credentials.exceptions.publickeycredential.GetPublicKeyCredentialDomException
import androidx.credentials.provider.PendingIntentHandler
import com.loopax.facekey.R
import com.loopax.facekey.auth.AuthGate
import com.loopax.facekey.auth.AuthResult
import com.loopax.facekey.auth.PolicyAuthGate
import com.loopax.facekey.auth.SecurityPolicy
import com.loopax.facekey.store.KeyManager
import com.loopax.facekey.store.Passkey
import com.loopax.facekey.store.PasskeyStore
import com.loopax.facekey.webauthn.B64
import com.loopax.facekey.webauthn.WebAuthn
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Transparent activity launched by the system when the user picks FaceKey.
 * Validates the request, runs the [AuthGate], then creates or uses the passkey.
 */
class PasskeyActivity : AppCompatActivity() {

    private val store by lazy { PasskeyStore(this) }
    private val io = Executors.newSingleThreadExecutor()

    // Trust window + face scan, falling back to fingerprint/PIN.
    private val authGate: AuthGate by lazy { PolicyAuthGate(SecurityPolicy.get(this)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return // config changes are handled in the manifest
        when (intent.action) {
            ACTION_CREATE -> handleCreate()
            ACTION_GET -> handleGet()
            else -> finish()
        }
    }

    /**
     * Full rpId check before any key is created or used. For native apps this verifies
     * Digital Asset Links over the network, so it runs on a background thread.
     */
    private fun verifyRpThen(caller: Caller, rpId: String, onDenied: () -> Unit, onAllowed: () -> Unit) {
        if (caller.isBrowser) {
            if (CallerResolver.rpIdAllowedFull(this, caller, rpId)) onAllowed() else onDenied()
            return
        }
        val app = applicationContext
        io.execute {
            val ok = CallerResolver.rpIdAllowedFull(app, caller, rpId)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (ok) onAllowed() else onDenied()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdown()
    }

    // ---------------------------------------------------------------- create

    private fun handleCreate() {
        val request = PendingIntentHandler.retrieveProviderCreateCredentialRequest(intent)
        val pkRequest = request?.callingRequest as? CreatePublicKeyCredentialRequest
        if (request == null || pkRequest == null) {
            failCreate(CreateCredentialUnknownException("Missing create request"))
            return
        }

        try {
            val caller = CallerResolver.resolve(this, request.callingAppInfo)
                ?: return failCreate(CreateCredentialUnknownException("Unknown caller"))

            val json = JSONObject(pkRequest.requestJson)
            val rp = json.getJSONObject("rp")
            val rpId = rp.optString("id").ifEmpty { CallerResolver.defaultRpId(caller).orEmpty() }
            if (!CallerResolver.rpIdAllowedFast(this, caller, rpId)) {
                return failCreate(CreatePublicKeyCredentialDomException(SecurityError(), "rpId not allowed for origin"))
            }

            val params = json.optJSONArray("pubKeyCredParams")
            if (params != null && params.length() > 0) {
                val supportsEs256 = (0 until params.length())
                    .any { params.getJSONObject(it).optInt("alg") == WebAuthn.COSE_ALG_ES256 }
                if (!supportsEs256) {
                    return failCreate(CreatePublicKeyCredentialDomException(NotSupportedError(), "Only ES256 supported"))
                }
            }

            val existing = store.forRp(rpId).map { it.credentialId }.toSet()
            val excluded = json.optJSONArray("excludeCredentials")
            if (excluded != null) {
                for (i in 0 until excluded.length()) {
                    if (B64.normalize(excluded.getJSONObject(i).getString("id")) in existing) {
                        return failCreate(
                            CreatePublicKeyCredentialDomException(InvalidStateError(), "Passkey already exists"),
                        )
                    }
                }
            }

            val user = json.getJSONObject("user")
            val userHandle = B64.normalize(user.getString("id"))
            val userName = user.optString("name")
            val displayName = user.optString("displayName").ifEmpty { userName }
            val challenge = json.getString("challenge")

            val denied = { failCreate(CreatePublicKeyCredentialDomException(SecurityError(), "App not linked to $rpId")) }
            verifyRpThen(caller, rpId, denied) {
            authGate.authenticate(this, getString(R.string.auth_title_create, rpId), "$rpId · $userName") { result ->
                when (result) {
                    AuthResult.Success -> try {
                        completeCreate(caller, rpId, userHandle, userName, displayName, challenge)
                    } catch (e: Exception) {
                        Log.e(TAG, "Create failed", e)
                        failCreate(CreateCredentialUnknownException(e.message))
                    }
                    AuthResult.Cancelled -> failCreate(CreateCredentialCancellationException("Cancelled"))
                    is AuthResult.Failed -> failCreate(CreateCredentialUnknownException(result.message))
                }
            }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Bad create request", e)
            failCreate(CreateCredentialUnknownException(e.message))
        }
    }

    private fun completeCreate(
        caller: Caller,
        rpId: String,
        userHandle: String,
        userName: String,
        displayName: String,
        challenge: String,
    ) {
        val credentialId = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val passkey = Passkey(
            credentialId = B64.enc(credentialId),
            rpId = rpId,
            userHandle = userHandle,
            userName = userName,
            displayName = displayName,
            createdAt = System.currentTimeMillis(),
        )

        val publicKey = KeyManager.generate(passkey.keyAlias)
        val clientData = WebAuthn.clientDataJson("webauthn.create", challenge, caller)
        val authData = WebAuthn.authenticatorData(
            rpId,
            WebAuthn.FLAG_UP or WebAuthn.FLAG_UV or WebAuthn.FLAG_AT,
            WebAuthn.attestedCredentialData(credentialId, publicKey),
        )
        val responseJson = WebAuthn.registrationResponseJson(
            credentialId, clientData, WebAuthn.attestationObject(authData), authData, publicKey,
        )

        store.save(passkey)
        Log.i(TAG, "Passkey created for $rpId (${caller.packageName})")

        val result = Intent()
        PendingIntentHandler.setCreateCredentialResponse(result, CreatePublicKeyCredentialResponse(responseJson))
        setResult(Activity.RESULT_OK, result)
        finish()
    }

    private fun failCreate(e: CreateCredentialException) {
        Log.w(TAG, "Create error: ${e.type} ${e.errorMessage}")
        val result = Intent()
        PendingIntentHandler.setCreateCredentialException(result, e)
        setResult(Activity.RESULT_OK, result)
        finish()
    }

    // ---------------------------------------------------------------- get

    private fun handleGet() {
        val request = PendingIntentHandler.retrieveProviderGetCredentialRequest(intent)
            ?: return failGet(GetCredentialUnknownException("Missing get request"))
        val option = request.credentialOptions.filterIsInstance<GetPublicKeyCredentialOption>().firstOrNull()
            ?: return failGet(GetCredentialUnknownException("No passkey option"))
        val credentialId = intent.getStringExtra(EXTRA_CREDENTIAL_ID)
        val passkey = credentialId?.let { store.find(it) }
            ?: return failGet(GetCredentialUnknownException("Passkey not found"))

        try {
            val caller = CallerResolver.resolve(this, request.callingAppInfo)
                ?: return failGet(GetCredentialUnknownException("Unknown caller"))

            val json = JSONObject(option.requestJson)
            val rpId = json.optString("rpId").ifEmpty { CallerResolver.defaultRpId(caller).orEmpty() }
            if (rpId != passkey.rpId || !CallerResolver.rpIdAllowedFast(this, caller, rpId)) {
                return failGet(GetPublicKeyCredentialDomException(SecurityError(), "rpId mismatch"))
            }
            val challenge = json.getString("challenge")

            val denied = { failGet(GetPublicKeyCredentialDomException(SecurityError(), "App not linked to $rpId")) }
            verifyRpThen(caller, rpId, denied) {
            authGate.authenticate(this, getString(R.string.auth_title_get, rpId), "$rpId · ${passkey.userName}") { result ->
                when (result) {
                    AuthResult.Success -> try {
                        completeGet(caller, passkey, challenge, option.clientDataHash)
                    } catch (e: Exception) {
                        Log.e(TAG, "Get failed", e)
                        failGet(GetCredentialUnknownException(e.message))
                    }
                    AuthResult.Cancelled -> failGet(GetCredentialCancellationException("Cancelled"))
                    is AuthResult.Failed -> failGet(GetCredentialUnknownException(result.message))
                }
            }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Bad get request", e)
            failGet(GetCredentialUnknownException(e.message))
        }
    }

    private fun completeGet(caller: Caller, passkey: Passkey, challenge: String, providedHash: ByteArray?) {
        val clientData = WebAuthn.clientDataJson("webauthn.get", challenge, caller)
        // Browsers build clientDataJSON themselves and give us its hash; apps don't.
        val clientDataHash = providedHash ?: WebAuthn.sha256(clientData)
        val authData = WebAuthn.authenticatorData(passkey.rpId, WebAuthn.FLAG_UP or WebAuthn.FLAG_UV)
        val signature = KeyManager.sign(passkey.keyAlias, authData + clientDataHash)

        val responseJson = WebAuthn.assertionResponseJson(
            passkey.credentialId, clientData, authData, signature, passkey.userHandle,
        )
        store.touch(passkey.credentialId)
        Log.i(TAG, "Passkey used for ${passkey.rpId} (${caller.packageName})")

        val result = Intent()
        PendingIntentHandler.setGetCredentialResponse(result, GetCredentialResponse(PublicKeyCredential(responseJson)))
        setResult(Activity.RESULT_OK, result)
        finish()
    }

    private fun failGet(e: GetCredentialException) {
        Log.w(TAG, "Get error: ${e.type} ${e.errorMessage}")
        val result = Intent()
        PendingIntentHandler.setGetCredentialException(result, e)
        setResult(Activity.RESULT_OK, result)
        finish()
    }

    companion object {
        private const val TAG = "FaceKey"
        const val ACTION_CREATE = "com.loopax.facekey.action.CREATE_PASSKEY"
        const val ACTION_GET = "com.loopax.facekey.action.GET_PASSKEY"
        const val EXTRA_CREDENTIAL_ID = "com.loopax.facekey.extra.CREDENTIAL_ID"

        private val requestCodes = AtomicInteger(0)

        // FLAG_MUTABLE is required: the system fills the request into this intent.
        private const val PI_FLAGS = PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        fun createPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, PasskeyActivity::class.java).setAction(ACTION_CREATE)
            return PendingIntent.getActivity(context, requestCodes.incrementAndGet(), intent, PI_FLAGS)
        }

        fun getPendingIntent(context: Context, credentialId: String): PendingIntent {
            val intent = Intent(context, PasskeyActivity::class.java)
                .setAction(ACTION_GET)
                .putExtra(EXTRA_CREDENTIAL_ID, credentialId)
            return PendingIntent.getActivity(context, requestCodes.incrementAndGet(), intent, PI_FLAGS)
        }
    }
}
