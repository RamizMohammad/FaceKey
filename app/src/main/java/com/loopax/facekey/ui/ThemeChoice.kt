package com.loopax.facekey.ui

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

/** Light, dark or whatever the phone uses. Saved on this phone and applied to every FaceKey screen. */
enum class ThemeChoice(private val nightMode: Int) {
    SYSTEM(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM),
    LIGHT(AppCompatDelegate.MODE_NIGHT_NO),
    DARK(AppCompatDelegate.MODE_NIGHT_YES);

    companion object {
        private const val PREFS = "appearance"
        private const val KEY = "theme"

        private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        fun saved(context: Context): ThemeChoice {
            val name = prefs(context).getString(KEY, null)
            return entries.firstOrNull { it.name == name } ?: SYSTEM
        }

        /** Call once when the app starts, before any screen opens. */
        fun applySaved(context: Context) = AppCompatDelegate.setDefaultNightMode(saved(context).nightMode)

        /** Saves the choice; open screens redraw themselves right away. */
        fun choose(context: Context, choice: ThemeChoice) {
            if (choice == saved(context)) return
            prefs(context).edit().putString(KEY, choice.name).apply()
            AppCompatDelegate.setDefaultNightMode(choice.nightMode)
        }
    }
}
