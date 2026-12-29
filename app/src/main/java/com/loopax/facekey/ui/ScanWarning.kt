package com.loopax.facekey.ui

import android.view.View
import android.view.Window
import android.widget.TextView
import com.loopax.facekey.R
import com.loopax.facekey.face.FaceDistance
import com.loopax.facekey.face.LightLevel
import com.loopax.facekey.face.PhoneAngle

/**
 * The one thing in the way of a scan, most important first:
 * too dark → coloured light → distance → phone angle → light behind → low light → too bright → half in shadow.
 * [title] and [helper] are set when the scan is paused until it is fixed; otherwise only the pill shows.
 */
data class ScanAdvice(val pill: String, val icon: Int, val title: String? = null, val helper: String? = null)

object ScanWarning {

    /** [setup] = face scan setup, which also pauses under strong coloured light. */
    fun advice(light: LightLevel, colorCast: String?, distance: FaceDistance, angle: PhoneAngle, setup: Boolean): ScanAdvice? = when {
        light == LightLevel.VERY_LOW ->
            ScanAdvice("Too dark to see your face", R.drawable.ic_bulb, "Turn on a light", "Your screen is now at full brightness.")
        colorCast != null && setup ->
            ScanAdvice(
                "Strong $colorCast light", R.drawable.ic_drop, "Switch to white light",
                "Coloured light changes how your face looks, so setup is paused.",
            )
        colorCast != null -> ScanAdvice("Strong $colorCast light, face unlock may fail", R.drawable.ic_drop)
        distance == FaceDistance.TOO_FAR ->
            ScanAdvice("Too far away", R.drawable.ic_expand, "Bring the phone nearer", "Your face should fill most of the circle.")
        distance == FaceDistance.TOO_CLOSE ->
            ScanAdvice("Too close", R.drawable.ic_shrink, "Move the phone back a little", "Your whole face should fit in the circle.")
        angle == PhoneAngle.TOO_LOW ->
            ScanAdvice("Phone is too low", R.drawable.ic_arrow_up, "Raise the phone to eye level", "The camera is looking up at your face.")
        angle == PhoneAngle.TOO_HIGH ->
            ScanAdvice("Phone is too high", R.drawable.ic_arrow_down, "Lower the phone to eye level", "Or lift your chin a little.")
        angle == PhoneAngle.MOVE_LEFT ->
            ScanAdvice("Phone is off to the side", R.drawable.ic_arrow_left, "Move the phone to your left", "Hold it straight in front of your face.")
        angle == PhoneAngle.MOVE_RIGHT ->
            ScanAdvice("Phone is off to the side", R.drawable.ic_arrow_right, "Move the phone to your right", "Hold it straight in front of your face.")
        angle == PhoneAngle.TILTED ->
            ScanAdvice("Phone is tilted", R.drawable.ic_phone_line, "Hold the phone upright", "Your face looks tilted in the circle.")
        angle == PhoneAngle.MOVED ->
            ScanAdvice("The phone moved", R.drawable.ic_phone_line, "Keep the phone still", "Hold it where it was and move only your head.")
        light == LightLevel.BACKLIT -> ScanAdvice("Light behind you, turn to face it", R.drawable.ic_sun)
        light == LightLevel.LOW -> ScanAdvice("Low light, face unlock may fail", R.drawable.ic_bulb)
        light == LightLevel.BRIGHT -> ScanAdvice("Too bright, avoid direct light", R.drawable.ic_sun)
        light == LightLevel.UNEVEN -> ScanAdvice("Half your face is in shadow", R.drawable.ic_bulb)
        else -> null
    }

    fun showPill(pill: TextView, advice: ScanAdvice?) {
        if (advice == null) {
            pill.visibility = View.GONE
            return
        }
        if (pill.text.toString() != advice.pill) {
            pill.text = advice.pill
            pill.setCompoundDrawablesRelativeWithIntrinsicBounds(advice.icon, 0, 0, 0)
        }
        if (pill.visibility != View.VISIBLE) {
            pill.alpha = 0f
            pill.visibility = View.VISIBLE
            pill.animate().alpha(1f).setDuration(200).start()
        }
    }

    /** One-way brightness boost in the dark: the white scan screen works as a fill light. */
    fun boostIfDark(window: Window?, level: LightLevel, alreadyBoosted: Boolean): Boolean {
        if (alreadyBoosted || window == null) return alreadyBoosted
        if (level != LightLevel.LOW && level != LightLevel.VERY_LOW && level != LightLevel.BACKLIT) return false
        window.attributes = window.attributes.apply { screenBrightness = 1f }
        return true
    }
}
