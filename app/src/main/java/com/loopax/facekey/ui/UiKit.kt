package com.loopax.facekey.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.loopax.facekey.R

/** Draws [hero] behind the status bar and keeps [root]'s content above the navigation bar. */
fun AppCompatActivity.drawHeroEdgeToEdge(root: View, hero: View) {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    val heroTop = hero.paddingTop
    val rootBottom = root.paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        hero.updatePadding(top = heroTop + bars.top)
        root.updatePadding(left = bars.left, right = bars.right, bottom = rootBottom + bars.bottom)
        insets
    }
}

/** Bottom sheet for something that can't be undone. */
fun Activity.confirmSheet(title: String, message: String, confirm: String, keep: String, onConfirm: () -> Unit) {
    val sheet = BottomSheetDialog(this)
    val view = LayoutInflater.from(this).inflate(R.layout.sheet_confirm, null)
    view.findViewById<TextView>(R.id.title).text = title
    view.findViewById<TextView>(R.id.message).text = message
    view.findViewById<MaterialButton>(R.id.btn_confirm).apply {
        text = confirm
        setOnClickListener {
            sheet.dismiss()
            onConfirm()
        }
    }
    view.findViewById<MaterialButton>(R.id.btn_keep).apply {
        text = keep
        setOnClickListener { sheet.dismiss() }
    }
    sheet.setContentView(view)
    sheet.show()
}

fun Activity.openTestSite() {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://webauthn.io")))
    } catch (_: Exception) {
        Toast.makeText(this, "No browser found. Open webauthn.io yourself to try it.", Toast.LENGTH_LONG).show()
    }
}
