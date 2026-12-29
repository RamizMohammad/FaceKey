package com.loopax.facekey.webauthn

import java.io.ByteArrayOutputStream

/** Minimal CBOR encoder: just what COSE keys and attestation objects need. */
class CborWriter {
    private val out = ByteArrayOutputStream()

    private fun head(major: Int, value: Long) {
        val mt = major shl 5
        when {
            value < 24 -> out.write(mt or value.toInt())
            value < 0x100 -> {
                out.write(mt or 24)
                out.write(value.toInt())
            }
            value < 0x10000 -> {
                out.write(mt or 25)
                out.write((value shr 8).toInt() and 0xff)
                out.write(value.toInt() and 0xff)
            }
            else -> {
                out.write(mt or 26)
                for (i in 3 downTo 0) out.write((value shr (8 * i)).toInt() and 0xff)
            }
        }
    }

    fun int(v: Long): CborWriter = apply { if (v >= 0) head(0, v) else head(1, -1 - v) }
    fun int(v: Int): CborWriter = int(v.toLong())
    fun bytes(b: ByteArray): CborWriter = apply { head(2, b.size.toLong()); out.write(b) }
    fun text(s: String): CborWriter = apply {
        val b = s.toByteArray(Charsets.UTF_8)
        head(3, b.size.toLong())
        out.write(b)
    }
    fun map(size: Int): CborWriter = apply { head(5, size.toLong()) }

    fun toByteArray(): ByteArray = out.toByteArray()
}
