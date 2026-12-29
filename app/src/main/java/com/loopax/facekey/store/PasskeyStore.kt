package com.loopax.facekey.store

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Passkey(
    val credentialId: String, // base64url
    val rpId: String,
    val userHandle: String,   // base64url, as given by the RP
    val userName: String,
    val displayName: String,
    val createdAt: Long,
    val lastUsedAt: Long = 0L,
) {
    val keyAlias: String get() = "facekey_$credentialId"

    fun toJson(): JSONObject = JSONObject()
        .put("credentialId", credentialId)
        .put("rpId", rpId)
        .put("userHandle", userHandle)
        .put("userName", userName)
        .put("displayName", displayName)
        .put("createdAt", createdAt)
        .put("lastUsedAt", lastUsedAt)

    companion object {
        fun fromJson(o: JSONObject) = Passkey(
            credentialId = o.getString("credentialId"),
            rpId = o.getString("rpId"),
            userHandle = o.getString("userHandle"),
            userName = o.optString("userName"),
            displayName = o.optString("displayName"),
            createdAt = o.optLong("createdAt"),
            lastUsedAt = o.optLong("lastUsedAt"),
        )
    }
}

/** Passkey metadata (not secrets) in app-private storage. Private keys live in Keystore. */
class PasskeyStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "passkeys.json")

    @Synchronized
    fun all(): List<Passkey> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { Passkey.fromJson(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun forRp(rpId: String): List<Passkey> = all().filter { it.rpId == rpId }

    fun find(credentialId: String): Passkey? = all().firstOrNull { it.credentialId == credentialId }

    /** Saves a passkey. An existing one for the same RP + user is replaced (WebAuthn semantics). */
    @Synchronized
    fun save(passkey: Passkey) {
        val current = all()
        val replaced = current.filter { it.rpId == passkey.rpId && it.userHandle == passkey.userHandle }
        replaced.forEach { KeyManager.delete(it.keyAlias) }
        write(current - replaced.toSet() + passkey)
    }

    /** Marks a passkey as just used (for ordering and the manager screen). */
    @Synchronized
    fun touch(credentialId: String) {
        val now = System.currentTimeMillis()
        write(all().map { if (it.credentialId == credentialId) it.copy(lastUsedAt = now) else it })
    }

    @Synchronized
    fun delete(credentialId: String) {
        val current = all()
        current.filter { it.credentialId == credentialId }.forEach { KeyManager.delete(it.keyAlias) }
        write(current.filter { it.credentialId != credentialId })
    }

    private fun write(list: List<Passkey>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(arr.toString())
            tmp.delete()
        }
    }
}
