package com.loopax.facekey.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.loopax.facekey.R
import com.loopax.facekey.auth.AuthResult
import com.loopax.facekey.auth.FaceVerifiers
import com.loopax.facekey.auth.SecurityPolicy
import com.loopax.facekey.auth.SystemAuthGate
import com.loopax.facekey.provider.BrowserAllowlist
import com.loopax.facekey.store.PasskeyStore

/** Home: minutes of face unlock left, the latest passkeys, and whether Android uses FaceKey. */
class HomeActivity : AppCompatActivity() {

    private val store by lazy { PasskeyStore(this) }
    private val policy by lazy { SecurityPolicy.get(this) }

    private lateinit var dial: TickDialView
    private lateinit var number: TextView
    private lateinit var dialIcon: ImageView
    private lateinit var caption: TextView
    private lateinit var heroButton: MaterialButton

    private val handler = Handler(Looper.getMainLooper())
    private val countdown = object : Runnable {
        override fun run() {
            renderDial()
            handler.postDelayed(this, 5_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)
        drawHeroEdgeToEdge(findViewById(R.id.root), findViewById(R.id.hero))
        dial = findViewById(R.id.dial)
        number = findViewById(R.id.number)
        dialIcon = findViewById(R.id.dial_icon)
        caption = findViewById(R.id.caption)
        heroButton = findViewById(R.id.hero_button)

        findViewById<View>(R.id.settings).setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        findViewById<View>(R.id.see_all).setOnClickListener { startActivity(Intent(this, PasskeysActivity::class.java)) }

        if (savedInstanceState == null && OnboardingActivity.shouldShow(this)) {
            startActivity(Intent(this, OnboardingActivity::class.java))
        }
    }

    override fun onStart() {
        super.onStart()
        BrowserAllowlist.refreshIfStale(this)
    }

    override fun onResume() {
        super.onResume()
        renderPasskeys()
        renderProvider()
        handler.removeCallbacks(countdown)
        countdown.run()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(countdown)
    }

    private fun renderDial() {
        val ready = FaceVerifiers.current(this)?.isEnrolled(this) == true
        val remainingMs = policy.trustRemainingMs()
        when {
            !ready -> {
                showDialIcon(R.drawable.ic_brand)
                caption.text = "Face unlock\nis not set up"
                button("Set up face scan", R.drawable.ic_brand) { startActivity(Intent(this, EnrollActivity::class.java)) }
            }
            remainingMs > 0 -> {
                val minutes = ((remainingMs + 59_999) / 60_000).toInt()
                dial.progress = remainingMs / (policy.windowMinutes * 60_000f)
                dialIcon.visibility = View.GONE
                number.visibility = View.VISIBLE
                number.text = minutes.toString()
                caption.text = if (minutes == 1) "minute of face\nunlock left" else "minutes of face\nunlock left"
                button("Lock now", R.drawable.ic_lock_line) {
                    policy.lock()
                    renderDial()
                }
            }
            else -> {
                showDialIcon(R.drawable.ic_lock_line)
                caption.text = "Face unlock\nis paused"
                button("Use fingerprint or PIN", R.drawable.ic_lock_line) { startWindow() }
            }
        }
    }

    private fun showDialIcon(res: Int) {
        dial.progress = 0f
        number.visibility = View.GONE
        dialIcon.setImageResource(res)
        dialIcon.visibility = View.VISIBLE
    }

    private fun button(label: String, icon: Int, onClick: () -> Unit) {
        if (heroButton.text.toString() != label) {
            heroButton.text = label
            heroButton.setIconResource(icon)
        }
        heroButton.setOnClickListener { onClick() }
    }

    /** A fingerprint or PIN starts a new face unlock window, the same as during a passkey request. */
    private fun startWindow() {
        val window = UiFormat.windowLabel(policy.windowMinutes, long = true)
        SystemAuthGate().authenticate(this, "Turn face unlock back on", "It will work for $window") { result ->
            when (result) {
                AuthResult.Success -> {
                    policy.recordStrongAuth()
                    renderDial()
                }
                AuthResult.Cancelled -> Unit
                is AuthResult.Failed -> Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun renderPasskeys() {
        val all = store.all().sortedWith(UiFormat.recentFirst)
        val recent = all.take(3)
        val box = findViewById<LinearLayout>(R.id.recent)
        box.removeAllViews()
        recent.forEachIndexed { i, pk ->
            val row = LayoutInflater.from(this).inflate(R.layout.item_passkey, box, false)
            UiFormat.bindPasskey(row, pk, showDivider = i < recent.lastIndex)
            row.setOnClickListener { startActivity(PasskeyDetailActivity.intent(this, pk)) }
            box.addView(row)
        }
        findViewById<View>(R.id.recent_empty).visibility = if (all.isEmpty()) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.see_all).apply {
            text = "See all ${all.size}"
            visibility = if (all.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    private fun renderProvider() {
        val on = ProviderStatus.isEnabled(this) == true
        findViewById<TextView>(R.id.provider_status).apply {
            text = if (on) "FaceKey is your passkey provider" else "Android isn't using FaceKey yet. Tap to choose it in settings."
            setCompoundDrawablesRelativeWithIntrinsicBounds(if (on) R.drawable.ic_check_line else R.drawable.ic_warning_big, 0, 0, 0)
            compoundDrawableTintList = ColorStateList.valueOf(
                ContextCompat.getColor(context, if (on) R.color.fk_success else R.color.fk_error),
            )
            if (on) {
                setOnClickListener(null)
                isClickable = false
            } else {
                setOnClickListener { ProviderStatus.openSettings(this@HomeActivity) }
            }
        }
    }
}
