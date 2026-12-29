package com.loopax.facekey.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.loopax.facekey.R
import com.loopax.facekey.face.FaceModels
import com.loopax.facekey.face.FaceTemplateStore

/** Welcome: three steps, and one button that always does the next open step. Shown once. */
class OnboardingActivity : AppCompatActivity() {

    private lateinit var step1: View
    private lateinit var step2: View
    private lateinit var step3: View

    /** Some ROMs never tell us whether FaceKey is on, so after one visit to settings we move on. */
    private var openedSettings = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openedSettings = savedInstanceState?.getBoolean(STATE_OPENED) == true
        setContentView(R.layout.activity_onboarding)
        drawHeroEdgeToEdge(findViewById(R.id.root), findViewById(R.id.hero))
        markShown(this) // never loop back here, even if the user leaves early

        val steps = findViewById<LinearLayout>(R.id.steps)
        fun add(n: Int, title: String, onClick: () -> Unit): View =
            LayoutInflater.from(this).inflate(R.layout.item_step, steps, false).also { row ->
                row.findViewById<TextView>(R.id.number).text = n.toString()
                row.findViewById<TextView>(R.id.title).text = title
                row.setOnClickListener { onClick() }
                steps.addView(row)
            }
        step1 = add(1, "Turn on FaceKey", ::turnOn)
        step2 = add(2, "Set up face scan", ::setUpFace)
        step3 = add(3, "Try it on a site") { openTestSite() }
        setStep(step3, done = false, helper = "Create a passkey on webauthn.io")

        findViewById<View>(R.id.btn_later).setOnClickListener { finish() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_OPENED, openedSettings)
    }

    override fun onResume() {
        super.onResume()
        val provider = ProviderStatus.isEnabled(this)
        val enrolled = FaceTemplateStore(this).isEnrolled()
        val modelsReady = FaceModels.recognitionReady(this)

        setStep(
            step1, done = provider == true,
            helper = if (provider == true) "Passkey provider is active" else "Choose FaceKey under Passwords, passkeys & accounts",
        )
        setStep(
            step2, done = enrolled,
            helper = when {
                enrolled -> "Your face scan is saved"
                !modelsReady -> "Face models aren't in this build yet"
                else -> "Optional, takes about 15 seconds"
            },
        )
        step2.isEnabled = modelsReady

        val next = findViewById<MaterialButton>(R.id.btn_next)
        val later = findViewById<MaterialButton>(R.id.btn_later)
        val providerDone = provider == true || (provider == null && openedSettings)
        when {
            !providerDone -> {
                next.text = "Turn on FaceKey"
                next.setOnClickListener { turnOn() }
            }
            !enrolled && modelsReady -> {
                next.text = "Set up face scan"
                next.setOnClickListener { setUpFace() }
            }
            else -> {
                next.text = "Try it on webauthn.io"
                next.setOnClickListener { openTestSite() }
            }
        }
        later.text = if (providerDone && (enrolled || !modelsReady)) "Done" else "Not now"
    }

    private fun turnOn() {
        openedSettings = true
        ProviderStatus.openSettings(this)
    }

    private fun setUpFace() = startActivity(Intent(this, EnrollActivity::class.java))

    private fun setStep(step: View, done: Boolean, helper: String) {
        step.findViewById<View>(R.id.number).visibility = if (done) View.GONE else View.VISIBLE
        step.findViewById<View>(R.id.done).visibility = if (done) View.VISIBLE else View.GONE
        step.findViewById<TextView>(R.id.helper).text = helper
    }

    companion object {
        private const val STATE_OPENED = "opened_settings"
        private const val PREFS = "onboarding"
        private const val KEY_SHOWN = "shown_v1"

        fun shouldShow(context: Context): Boolean =
            !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SHOWN, false)

        private fun markShown(context: Context) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_SHOWN, true).apply()
        }
    }
}
