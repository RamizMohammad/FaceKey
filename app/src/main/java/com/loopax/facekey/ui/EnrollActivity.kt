package com.loopax.facekey.ui

import android.Manifest
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.loopax.facekey.BuildConfig
import com.loopax.facekey.R
import com.loopax.facekey.auth.AuthResult
import com.loopax.facekey.auth.SecurityPolicy
import com.loopax.facekey.auth.SystemAuthGate
import com.loopax.facekey.face.EnrollUiState
import com.loopax.facekey.face.EnrollmentProcessor
import com.loopax.facekey.face.FaceModels
import com.loopax.facekey.face.FaceTemplateStore
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Face scan setup, one screen with four states:
 * consent → (fingerprint/PIN, camera permission) → scan → saved, or something in the way.
 */
class EnrollActivity : AppCompatActivity() {

    private lateinit var root: View
    private lateinit var consent: View
    private lateinit var scan: View
    private lateinit var close: ImageButton
    private lateinit var camera: CircleCameraView
    private lateinit var ring: TickRingView
    private lateinit var title: TextView
    private lateinit var helper: TextView
    private lateinit var percent: TextView
    private lateinit var btnPrimary: MaterialButton
    private lateinit var btnSecondary: MaterialButton
    private lateinit var debug: TextView
    private lateinit var lightWarning: TextView
    private var brightnessBoosted = false

    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var processor: EnrollmentProcessor? = null // only touched on analysisExecutor
    private var cameraProvider: ProcessCameraProvider? = null
    private val exposure = ExposureMeter()
    private val gravity by lazy { GravityMeter(applicationContext) }
    @Volatile private var finished = false

    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startScan() else showCameraError()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) // no screenshots of the face camera
        setContentView(R.layout.activity_enroll)

        root = findViewById(R.id.root)
        consent = findViewById(R.id.consent)
        scan = findViewById(R.id.scan)
        close = findViewById(R.id.close)
        val stage = findViewById<View>(R.id.stage)
        camera = stage.findViewById(R.id.camera)
        ring = stage.findViewById(R.id.ring)
        title = findViewById(R.id.title)
        helper = findViewById(R.id.helper)
        percent = findViewById(R.id.percent)
        btnPrimary = findViewById(R.id.btn_primary)
        btnSecondary = findViewById(R.id.btn_secondary)
        debug = findViewById(R.id.debug)
        lightWarning = findViewById(R.id.light_warning)

        findViewById<View>(R.id.consent_close).setOnClickListener { finish() }
        findViewById<View>(R.id.btn_decline).setOnClickListener { finish() }
        findViewById<View>(R.id.btn_agree).setOnClickListener { onConsent() }
        close.setOnClickListener { finish() }

        if (savedInstanceState != null) finish() // a scan can't be resumed; consent is the first state in the layout
    }

    // ------------------------------------------------------------------ states

    private fun onConsent() {
        if (getSystemService(KeyguardManager::class.java)?.isDeviceSecure != true) {
            showNoScreenLockError()
            return
        }
        SystemAuthGate().authenticate(this, "Set up face scan", "Confirm it's you first") { result ->
            when (result) {
                AuthResult.Success -> {
                    SecurityPolicy.get(this).recordStrongAuth()
                    if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        startScan()
                    } else {
                        cameraPermission.launch(Manifest.permission.CAMERA)
                    }
                }
                AuthResult.Cancelled -> Unit // stay on consent
                is AuthResult.Failed -> showNoScreenLockError()
            }
        }
    }

    private fun applyLook(look: ScanLook) {
        look.applyTo(window, root)
        ring.look = look
        title.setTextColor(look.text)
        helper.setTextColor(look.muted)
        close.imageTintList = ColorStateList.valueOf(look.text)
        btnSecondary.setTextColor(look.text)
        consent.visibility = View.GONE
        scan.visibility = View.VISIBLE
    }

    private fun startScan() {
        if (!FaceModels.recognitionReady(this)) {
            showModelsError()
            return
        }
        applyLook(ScanLook.scanning(this))
        title.text = "Look straight at the camera"
        helper.text = "Getting ready…"
        camera.showCamera()
        ring.mode = TickRingView.Mode.SCANNING
        ring.coveredTicks = BooleanArray(TickRingView.TICKS)
        ring.setHead(null, 0f)
        btnPrimary.visibility = View.GONE
        secondary("Cancel")
        if (BuildConfig.DEBUG) debug.visibility = View.VISIBLE

        analysisExecutor.execute {
            try {
                processor = EnrollmentProcessor(applicationContext)
                runOnUiThread { bindCamera() }
            } catch (e: Exception) {
                Log.e(TAG, "Model load failed", e)
                runOnUiThread { showModelsError() }
            }
        }
    }

    private fun render(state: EnrollUiState) {
        if (finished || isFinishing) return
        state.covered?.let { ring.coveredTicks = it }
        ring.setHead(state.headAngle, state.headMag)

        val advice = ScanWarning.advice(state.light, state.colorCast, state.distance, state.angle, setup = true)
        ScanWarning.showPill(lightWarning, advice)
        val pausedBy = advice?.title
        when {
            pausedBy != null -> say(pausedBy, advice?.helper.orEmpty())
            !state.centerDone -> say(
                "Look straight at the camera",
                when (state.hint) {
                    "Look straight at the camera", "Put your face inside the circle" -> "Keep your face inside the circle"
                    else -> state.hint
                },
            )
            else -> say(
                "Move your head in a slow circle",
                if (state.hint == "Slowly move your head in a circle") "Keep going until the ring is lit" else state.hint,
            )
        }
        percent.visibility = if (state.centerDone) View.VISIBLE else View.GONE
        percent.text = "${(state.coverage * 100).toInt().coerceIn(0, 100)}%"
        debug.text = state.debug
        camera.guides.update(state.guide, state.light)
        brightnessBoosted = ScanWarning.boostIfDark(window, state.light, brightnessBoosted)
    }

    /** Only touches the text when it changed, so screen readers don't repeat it every frame. */
    private fun say(heading: String, body: String) {
        if (title.text.toString() != heading) title.text = heading
        if (helper.text.toString() != body) helper.text = body
    }

    private fun showComplete() {
        stopCamera()
        val look = ScanLook.result(this)
        applyLook(look)
        hideScanExtras()
        close.visibility = View.INVISIBLE
        camera.showIcon(R.drawable.ic_check_big, look.success, look.successDisc, 128)
        ring.mode = TickRingView.Mode.SUCCESS
        val window = UiFormat.windowLabel(SecurityPolicy.get(this).windowMinutes, long = true)
        say("Face scan saved", "After each fingerprint or PIN, your face unlocks passkeys for $window.")
        primary("Done") { finish() }
        btnSecondary.visibility = View.GONE
    }

    private fun showError(icon: Int, heading: String, body: String, primaryLabel: String, onPrimary: () -> Unit, secondaryLabel: String?) {
        stopCamera()
        val look = ScanLook.result(this)
        applyLook(look)
        hideScanExtras()
        camera.showIcon(icon, look.text, look.disc)
        ring.mode = TickRingView.Mode.IDLE
        say(heading, body)
        primary(primaryLabel, onPrimary)
        if (secondaryLabel != null) secondary(secondaryLabel) else btnSecondary.visibility = View.GONE
    }

    private fun hideScanExtras() {
        lightWarning.visibility = View.GONE
        percent.visibility = View.GONE
        debug.visibility = View.GONE
    }

    private fun showCameraError() = showError(
        R.drawable.ic_camera_blocked, "Allow camera access",
        "FaceKey uses the camera only to scan your face, on this phone.",
        "Open phone settings", {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            finish()
        },
        "Not now",
    )

    private fun showModelsError() = showError(
        R.drawable.ic_warning_big, "Face models not found",
        "Add face_landmarker.task and face_embedder.tflite to the app's assets.",
        "Close", { finish() }, null,
    )

    private fun showNoScreenLockError() = showError(
        R.drawable.ic_lock_big, "Set a screen lock first",
        "Face unlock works on top of your fingerprint or PIN.",
        "Open phone settings", {
            startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
            finish()
        },
        "Not now",
    )

    private fun primary(label: String, onClick: () -> Unit) {
        btnPrimary.text = label
        btnPrimary.setOnClickListener { onClick() }
        btnPrimary.visibility = View.VISIBLE
    }

    private fun secondary(label: String) {
        btnSecondary.text = label
        btnSecondary.setOnClickListener { finish() }
        btnSecondary.visibility = View.VISIBLE
    }

    // ------------------------------------------------------------------ camera

    private fun bindCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (finished || isFinishing) return@addListener
            try {
                val provider = future.get().also { cameraProvider = it }
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(camera.preview.surfaceProvider) }
                val analysis = ScanCamera.analysis(exposure)
                analysis.setAnalyzer(analysisExecutor, ::analyze)
                provider.unbindAll()
                val bound = provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
                ScanCamera.exposeForFace(bound)
                helper.text = "Keep your face inside the circle"
            } catch (e: Exception) {
                Log.e(TAG, "Camera bind failed", e)
                showCameraError()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun stopCamera() {
        try { cameraProvider?.unbindAll() } catch (_: Exception) {}
    }

    private fun analyze(image: ImageProxy) {
        try {
            val proc = processor
            if (proc == null || finished) return
            val state = proc.process(upright(image.toBitmap(), image.imageInfo.rotationDegrees), exposure.ev, gravity.gravity)
            val template = state.template
            if (template != null) {
                finished = true
                FaceTemplateStore(applicationContext).save(template)
                runOnUiThread { showComplete() }
            } else {
                runOnUiThread { render(state) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Frame failed", e)
        } finally {
            image.close()
        }
    }

    private fun upright(bitmap: Bitmap, rotation: Int): Bitmap {
        if (rotation == 0) return bitmap
        val m = Matrix().apply { postRotate(rotation.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
    }

    override fun onStart() {
        super.onStart()
        gravity.start()
    }

    override fun onStop() {
        super.onStop()
        gravity.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        finished = true
        analysisExecutor.execute {
            processor?.close()
            processor = null
        }
        analysisExecutor.shutdown()
    }

    private companion object {
        const val TAG = "FaceKey"
    }
}
