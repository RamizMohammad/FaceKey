package com.loopax.facekey

import android.app.Application
import com.loopax.facekey.ui.ThemeChoice

class FaceKeyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ThemeChoice.applySaved(this)
    }
}
