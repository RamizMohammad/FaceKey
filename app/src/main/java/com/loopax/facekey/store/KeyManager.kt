package com.loopax.facekey.store

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.util.Log
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec

/**
 * Passkey private keys in Android Keystore (P-256, non-exportable).
 *
 * Keys are intentionally NOT bound to system user authentication:
 * FaceKey's own AuthGate decides when they may be used (see PLAN.md, security model).
 */
object KeyManager {
    private const val TAG = "FaceKey"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    /** Creates a P-256 key and returns its public half. Prefers StrongBox when the device has it. */
    fun generate(alias: String): ECPublicKey {
        return try {
            generate(alias, strongBox = true)
        } catch (e: StrongBoxUnavailableException) {
            Log.i(TAG, "StrongBox unavailable, using TEE")
            generate(alias, strongBox = false)
        }
    }

    private fun generate(alias: String, strongBox: Boolean): ECPublicKey {
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setUserAuthenticationRequired(false)
            .setIsStrongBoxBacked(strongBox)
            .build()
        val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
        kpg.initialize(spec)
        return kpg.generateKeyPair().public as ECPublicKey
    }

    /** ES256 signature, DER-encoded (the format WebAuthn expects). */
    fun sign(alias: String, data: ByteArray): ByteArray {
        val key = keyStore().getKey(alias, null) as? PrivateKey
            ?: error("No key for alias $alias")
        return Signature.getInstance("SHA256withECDSA").run {
            initSign(key)
            update(data)
            sign()
        }
    }

    fun delete(alias: String) {
        try {
            keyStore().deleteEntry(alias)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete key $alias", e)
        }
    }
}
