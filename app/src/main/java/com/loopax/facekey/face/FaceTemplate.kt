package com.loopax.facekey.face

import org.json.JSONArray
import org.json.JSONObject

/**
 * Enrolled face: L2-normalised embeddings per pose slot.
 * Slots 0–7 are directions around a ring (0 = screen-right, clockwise in 45° steps), [CENTER] = straight.
 */
data class FaceTemplate(
    val modelId: String,
    val dim: Int,
    val createdAt: Long,
    val slots: Map<Int, List<FloatArray>>,
) {
    fun toJson(): String {
        val s = JSONObject()
        slots.forEach { (slot, list) ->
            val arr = JSONArray()
            list.forEach { v -> arr.put(JSONArray().apply { v.forEach { put(it.toDouble()) } }) }
            s.put(slot.toString(), arr)
        }
        return JSONObject()
            .put("v", 1)
            .put("model", modelId)
            .put("dim", dim)
            .put("createdAt", createdAt)
            .put("slots", s)
            .toString()
    }

    companion object {
        const val CENTER = 8
        val ALL_SLOTS = (0..8).toList()

        fun fromJson(json: String): FaceTemplate {
            val o = JSONObject(json)
            val s = o.getJSONObject("slots")
            val slots = mutableMapOf<Int, List<FloatArray>>()
            for (key in s.keys()) {
                val arr = s.getJSONArray(key)
                slots[key.toInt()] = (0 until arr.length()).map { i ->
                    val v = arr.getJSONArray(i)
                    FloatArray(v.length()) { v.getDouble(it).toFloat() }
                }
            }
            return FaceTemplate(o.getString("model"), o.getInt("dim"), o.getLong("createdAt"), slots)
        }
    }
}
