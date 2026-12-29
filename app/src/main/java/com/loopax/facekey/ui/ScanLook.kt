package com.loopax.facekey.ui

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.Window
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.loopax.facekey.R

/**
 * Colours of a scan screen. While the camera is live the screen is white in both themes, because it
 * lights the face. Result screens follow the theme (true black in dark mode).
 */
data class ScanLook(
    @ColorInt val background: Int,
    @ColorInt val text: Int,
    @ColorInt val muted: Int,
    @ColorInt val disc: Int,
    @ColorInt val idle: Int,
    @ColorInt val lit: Int,
    @ColorInt val success: Int,
    @ColorInt val successDisc: Int,
    @ColorInt val fail: Int,
    val darkBarIcons: Boolean,
) {
    fun applyTo(window: Window?, root: View) {
        root.setBackgroundColor(background)
        paintWindow(window, background, darkBarIcons)
    }

    companion object {
        fun scanning(context: Context): ScanLook {
            fun c(res: Int) = ContextCompat.getColor(context, res)
            return ScanLook(
                background = c(R.color.scan_background), text = c(R.color.scan_text), muted = c(R.color.scan_muted),
                disc = c(R.color.scan_disc), idle = c(R.color.scan_idle), lit = c(R.color.scan_lit),
                success = c(R.color.scan_success), successDisc = c(R.color.scan_success_disc), fail = c(R.color.scan_fail),
                darkBarIcons = true,
            )
        }

        fun result(context: Context): ScanLook {
            fun c(res: Int) = ContextCompat.getColor(context, res)
            return ScanLook(
                background = c(R.color.fk_background), text = c(R.color.fk_on_surface), muted = c(R.color.fk_on_surface_variant),
                disc = c(R.color.fk_disc), idle = c(R.color.fk_tick_idle), lit = c(R.color.fk_accent),
                success = c(R.color.fk_success), successDisc = c(R.color.fk_success_disc), fail = c(R.color.fk_fail),
                darkBarIcons = context.resources.getBoolean(R.bool.fk_light_bars),
            )
        }

        /** Window colour shows behind the system bars. */
        fun paintWindow(window: Window?, @ColorInt background: Int, darkBarIcons: Boolean) {
            if (window == null) return
            window.setBackgroundDrawable(ColorDrawable(background))
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = darkBarIcons
                isAppearanceLightNavigationBars = darkBarIcons
            }
        }
    }
}
