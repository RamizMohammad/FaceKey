package com.loopax.facekey.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.CancellationSignal
import android.util.Log
import androidx.credentials.CreateCredentialResponse
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.exceptions.CreateCredentialException
import com.loopax.facekey.webauthn.B64
import java.security.SecureRandom
import android.view.View
import android.widget.ImageView
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.loopax.facekey.BuildConfig
import com.loopax.facekey.R
import com.loopax.facekey.auth.DevSettings
import com.loopax.facekey.auth.SecurityPolicy
import com.loopax.facekey.face.CalibrationLog
import com.loopax.facekey.face.FaceModels
import com.loopax.facekey.face.FaceTemplateStore
import com.loopax.facekey.provider.BrowserAllowlist
import com.loopax.facekey.store.PasskeyStore

/** FaceKey settings. Also opened by Android from Passwords, passkeys & accounts. */
class SettingsActivity : AppCompatActivity() {

    private val store by lazy { PasskeyStore(this) }
    private val policy by lazy { SecurityPolicy.get(this) }
    private val faceStore by lazy { FaceTemplateStore(this) }

    private fun <T : View> v(id: Int): T = findViewById(id)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        v<View>(R.id.back).setOnClickListener { finish() }
        v<View>(R.id.row_face_scan).setOnClickListener { startActivity(Intent(this, EnrollActivity::class.java)) }
        v<View>(R.id.row_face_delete).setOnClickListener { confirmDeleteFace() }
        v<View>(R.id.row_window).setOnClickListener { startActivity(Intent(this, UnlockWindowActivity::class.java)) }
        v<View>(R.id.row_provider).setOnClickListener { ProviderStatus.openSettings(this) }
        v<View>(R.id.row_passkeys).setOnClickListener { startActivity(Intent(this, PasskeysActivity::class.java)) }
        v<TextView>(R.id.version_text).text = "Your face never leaves this phone. FaceKey ${BuildConfig.VERSION_NAME}"
        setUpThemePicker()

        if (BuildConfig.DEBUG) {
            v<View>(R.id.dev_section).visibility = View.VISIBLE
            v<View>(R.id.row_test_picker).setOnClickListener { testSystemPicker() }
            v<View>(R.id.row_calib_label).setOnClickListener { chooseCalibrationLabel() }
            v<View>(R.id.row_calib_share).setOnClickListener {
                CalibrationLog.shareIntent(this)?.let { startActivity(Intent.createChooser(it, "Share calibration log")) }
            }
            v<View>(R.id.row_calib_clear).setOnClickListener {
                CalibrationLog.clear(this)
                render()
            }
        }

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
        render()
    }

    private fun render() {
        renderStatus()

        // FACE UNLOCK
        val enrolled = faceStore.isEnrolled()
        val createdAt = faceStore.createdAt()
        v<TextView>(R.id.face_scan_value).text = when {
            createdAt != null -> "Set up ${UiFormat.date(createdAt)}"
            enrolled -> "Needs to be set up again"
            else -> "Not set up"
        }
        v<TextView>(R.id.face_scan_action).text = if (enrolled) "Redo" else "Set up"
        v<View>(R.id.row_face_delete).visibility = if (enrolled) View.VISIBLE else View.GONE
        v<TextView>(R.id.window_value).text =
            "${UiFormat.windowLabel(policy.windowMinutes, long = true)} after fingerprint or PIN"
        val warning = modelWarning()
        v<TextView>(R.id.face_scan_warning).apply {
            text = warning
            visibility = if (warning.isEmpty()) View.GONE else View.VISIBLE
        }

        // APP
        v<TextView>(R.id.passkeys_value).text = store.all().size.toString()
        v<MaterialSwitch>(R.id.switch_launcher).apply {
            setOnCheckedChangeListener(null)
            isChecked = ProviderStatus.isLauncherShown(this@SettingsActivity)
            setOnCheckedChangeListener { _, checked -> ProviderStatus.setLauncherShown(this@SettingsActivity, checked) }
        }

        // DEVELOPER
        if (BuildConfig.DEBUG) {
            v<MaterialSwitch>(R.id.switch_simulate).apply {
                setOnCheckedChangeListener(null)
                isChecked = DevSettings.simulateFace(this@SettingsActivity)
                setOnCheckedChangeListener { _, checked ->
                    DevSettings.setSimulateFace(this@SettingsActivity, checked)
                    render()
                }
            }
            v<MaterialSwitch>(R.id.switch_liveness_observe).apply {
                setOnCheckedChangeListener(null)
                isChecked = DevSettings.livenessObserveOnly(this@SettingsActivity)
                setOnCheckedChangeListener { _, checked -> DevSettings.setLivenessObserveOnly(this@SettingsActivity, checked) }
            }
            v<TextView>(R.id.calib_label_value).text = CalibrationLog.label(this)
            v<TextView>(R.id.calib_share_text).text = "Share calibration log (${CalibrationLog.lineCount(this)})"
        }
    }

    /** Cobalt card when Android uses FaceKey, red-tinted card when it needs turning on. */
    private fun renderStatus() {
        val enabled = ProviderStatus.isEnabled(this)
        val on = enabled == true
        v<TextView>(R.id.status_title).text = if (enabled == false) "FaceKey is off" else if (on) "FaceKey is on" else "FaceKey isn't used yet"
        v<TextView>(R.id.status_sub).text = when (enabled) {
            true -> "Android uses it for your passkeys"
            false -> "Tap to turn it on in phone settings"
            null -> "Tap to choose FaceKey in phone settings" // this ROM won't say; see ProviderStatus
        }
        fun tint(res: Int) = ColorStateList.valueOf(ContextCompat.getColor(this, res))
        val main = tint(if (on) R.color.fk_hero_text else R.color.fk_error)
        v<View>(R.id.row_provider).backgroundTintList = tint(if (on) R.color.fk_status else R.color.fk_error_container)
        v<ImageView>(R.id.status_icon).imageTintList = main
        v<ImageView>(R.id.status_chevron).imageTintList = main
        v<TextView>(R.id.status_title).setTextColor(main)
        v<TextView>(R.id.status_sub).setTextColor(tint(if (on) R.color.fk_status_sub else R.color.fk_on_surface))
    }

    private fun setUpThemePicker() {
        val buttons = mapOf(
            R.id.theme_system to ThemeChoice.SYSTEM,
            R.id.theme_light to ThemeChoice.LIGHT,
            R.id.theme_dark to ThemeChoice.DARK,
        )
        buttons.keys.forEach { v<RadioButton>(it).buttonDrawable = null } // the filled segment shows the choice
        val saved = ThemeChoice.saved(this)
        v<RadioGroup>(R.id.theme_group).apply {
            check(buttons.entries.first { it.value == saved }.key)
            setOnCheckedChangeListener { _, id -> buttons[id]?.let { ThemeChoice.choose(this@SettingsActivity, it) } }
        }
    }

    private fun modelWarning(): String = when {
        !faceStore.isEnrolled() -> ""
        !FaceModels.recognitionReady(this) -> "Face models are missing from the app, so face unlock is off."
        !FaceModels.antiSpoofReady(this) && !BuildConfig.DEBUG -> "Liveness model is missing, so face unlock is off."
        !FaceModels.antiSpoofReady(this) -> "Debug: running WITHOUT liveness detection."
        else -> ""
    }

    private fun confirmDeleteFace() = confirmSheet(
        title = "Delete face data?",
        message = "Your face template will be erased. Your passkeys stay and will use fingerprint or PIN.",
        confirm = "Delete face data",
        keep = "Keep it",
    ) {
        faceStore.delete()
        render()
    }

    /**
     * DEBUG: ask Android's own passkey picker to create a passkey, bypassing Chrome.
     * If FaceKey is enabled at OS level, logcat shows "onBeginCreate" and FaceKey appears in the sheet.
     * (Creation itself is then refused by the asset-links check, which is expected for this fake site.)
     */
    private fun testSystemPicker() {
        val challenge = B64.enc(ByteArray(32).also { SecureRandom().nextBytes(it) })
        val userId = B64.enc(ByteArray(16).also { SecureRandom().nextBytes(it) })
        val json = """
            {"challenge":"$challenge",
             "rp":{"id":"facekey.test","name":"FaceKey picker test"},
             "user":{"id":"$userId","name":"picker-test","displayName":"Picker test"},
             "pubKeyCredParams":[{"type":"public-key","alg":-7}],
             "authenticatorSelection":{"residentKey":"required","userVerification":"required"},
             "timeout":60000}
        """.trimIndent()
        Log.i("FaceKey", "Picker test: calling CredentialManager.createCredential")
        CredentialManager.create(this).createCredentialAsync(
            this,
            CreatePublicKeyCredentialRequest(json),
            CancellationSignal(),
            ContextCompat.getMainExecutor(this),
            object : CredentialManagerCallback<CreateCredentialResponse, CreateCredentialException> {
                override fun onResult(result: CreateCredentialResponse) {
                    Log.i("FaceKey", "Picker test result: ${result.type}")
                    toast("Picker returned a credential (${result.type})")
                }
                override fun onError(e: CreateCredentialException) {
                    Log.w("FaceKey", "Picker test error: ${e.type}: ${e.errorMessage}")
                    toast("Picker: ${e.type.substringAfterLast('.')}: ${e.errorMessage ?: ""}")
                }
            },
        )
    }

    private fun toast(msg: String) = android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_LONG).show()

    private fun chooseCalibrationLabel() {
        val labels = CalibrationLog.labels
        MaterialAlertDialogBuilder(this)
            .setTitle("Who/what is in front of the camera?")
            .setSingleChoiceItems(labels.toTypedArray(), labels.indexOf(CalibrationLog.label(this))) { d, which ->
                CalibrationLog.setLabel(this, labels[which])
                d.dismiss()
                render()
            }
            .show()
    }
}
