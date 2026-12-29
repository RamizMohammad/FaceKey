package com.loopax.facekey.webauthn

import com.loopax.facekey.provider.Caller
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.interfaces.ECPublicKey
import java.util.UUID

/** Builds WebAuthn data structures for a device-bound, ES256, "none"-attestation authenticator. */
object WebAuthn {
    /** FaceKey's authenticator model ID (not registered with FIDO MDS). */
    private val AAGUID: ByteArray = UUID.fromString("f4ce4e7a-1d2b-4c8e-9a3f-6b2d0c9e7a51").let {
        ByteBuffer.allocate(16).putLong(it.mostSignificantBits).putLong(it.leastSignificantBits).array()
    }

    const val FLAG_UP = 0x01 // user present
    const val FLAG_UV = 0x04 // user verified
    const val FLAG_AT = 0x40 // attested credential data included

    const val COSE_ALG_ES256 = -7

    fun sha256(data: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(data)

    fun clientDataJson(type: String, challenge: String, caller: Caller): ByteArray {
        val o = JSONObject()
            .put("type", type)
            .put("challenge", challenge)
            .put("origin", caller.origin)
            .put("crossOrigin", false)
        if (!caller.isBrowser) o.put("androidPackageName", caller.packageName)
        return o.toString().toByteArray(Charsets.UTF_8)
    }

    fun authenticatorData(rpId: String, flags: Int, attestedCredentialData: ByteArray? = null): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(sha256(rpId.toByteArray(Charsets.UTF_8)))
        out.write(flags and 0xff)
        out.write(byteArrayOf(0, 0, 0, 0)) // signCount: always 0 for passkeys
        attestedCredentialData?.let { out.write(it) }
        return out.toByteArray()
    }

    fun attestedCredentialData(credentialId: ByteArray, publicKey: ECPublicKey): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(AAGUID)
        out.write((credentialId.size shr 8) and 0xff)
        out.write(credentialId.size and 0xff)
        out.write(credentialId)
        out.write(coseKey(publicKey))
        return out.toByteArray()
    }

    /** COSE_Key for EC2 / P-256 / ES256. */
    fun coseKey(pub: ECPublicKey): ByteArray = CborWriter()
        .map(5)
        .int(1).int(2)                 // kty: EC2
        .int(3).int(COSE_ALG_ES256)    // alg: ES256
        .int(-1).int(1)                // crv: P-256
        .int(-2).bytes(coord(pub.w.affineX))
        .int(-3).bytes(coord(pub.w.affineY))
        .toByteArray()

    /** attestationObject with fmt "none" (keys in canonical CBOR order). */
    fun attestationObject(authData: ByteArray): ByteArray = CborWriter()
        .map(3)
        .text("fmt").text("none")
        .text("attStmt").map(0)
        .text("authData").bytes(authData)
        .toByteArray()

    private fun coord(v: BigInteger): ByteArray {
        val raw = v.toByteArray()
        return when {
            raw.size == 32 -> raw
            raw.size > 32 -> raw.copyOfRange(raw.size - 32, raw.size) // strip sign byte
            else -> ByteArray(32 - raw.size) + raw                      // left-pad
        }
    }

    fun registrationResponseJson(
        credentialId: ByteArray,
        clientDataJson: ByteArray,
        attestationObject: ByteArray,
        authData: ByteArray,
        publicKey: ECPublicKey,
    ): String {
        val id = B64.enc(credentialId)
        val response = JSONObject()
            .put("clientDataJSON", B64.enc(clientDataJson))
            .put("attestationObject", B64.enc(attestationObject))
            .put("authenticatorData", B64.enc(authData))
            .put("transports", JSONArray().put("internal").put("hybrid"))
            .put("publicKeyAlgorithm", COSE_ALG_ES256)
            .put("publicKey", B64.enc(publicKey.encoded)) // SubjectPublicKeyInfo DER
        return JSONObject()
            .put("id", id)
            .put("rawId", id)
            .put("type", "public-key")
            .put("authenticatorAttachment", "platform")
            .put("response", response)
            .put("clientExtensionResults", JSONObject().put("credProps", JSONObject().put("rk", true)))
            .toString()
    }

    fun assertionResponseJson(
        credentialId: String,
        clientDataJson: ByteArray,
        authData: ByteArray,
        signature: ByteArray,
        userHandle: String,
    ): String {
        val response = JSONObject()
            .put("clientDataJSON", B64.enc(clientDataJson))
            .put("authenticatorData", B64.enc(authData))
            .put("signature", B64.enc(signature))
            .put("userHandle", userHandle)
        return JSONObject()
            .put("id", credentialId)
            .put("rawId", credentialId)
            .put("type", "public-key")
            .put("authenticatorAttachment", "platform")
            .put("response", response)
            .put("clientExtensionResults", JSONObject())
            .toString()
    }
}
