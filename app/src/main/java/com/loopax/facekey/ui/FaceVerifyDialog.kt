package com.loopax.facekey.ui

import android.animation.ObjectAnimator
import android.content.DialogInterface
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import com.google.android.material.button.MaterialButton
import com.loopax.facekey.BuildConfig
import com.loopax.facekey.R
import com.loopax.facekey.auth.FaceResult
import com.loopax.facekey.auth.FaceResult.NoMatch.Next
import com.loopax.facekey.auth.SecurityPolicy
import com.loopax.facekey.face.FaceTemplate
import com.loopax.facekey.face.VerifyConfig
import com.loopax.facekey.face.VerifyProcessor
import com.loopax.facekey.face.VerifyUiState
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Full-screen face check over the passkey request, plus its result states.
 * Set [template], [heading], [subject] and [onResult] before showing. Delivers exactly one result.
 */
class FaceVerifyDialog : DialogFragment() {

    var template: FaceTemplate? = null
    /** "Sign in to github.com" */
    var heading: String = ""
    /** "site · username" */
    var subject: String = ""
    var onResult: ((FaceResult) -> Unit)? = null

    private lateinit var root: View
    private lateinit var camera: CircleCameraView
    private lateinit var ring: TickRingView
    private lateinit var stage: View
    private lateinit var title: TextView
    private lateinit var helper: TextView
    private lateinit var debug: TextView
    private lateinit var lightWarning: TextView
    private var brightnessBoosted = false
    private var lookApplied = false
    private lateinit var footerChallenge: View
    private lateinit var footerResult: View
    private lateinit var btnResultPrimary: MaterialButton
    private lateinit var btnResultSecondary: MaterialButton

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private lateinit var mainExecutor: Executor
    private var processor: VerifyProcessor? = null // only touched on executor
    private var cameraProvider: ProcessCameraProvider? = null
    private val exposure = ExposureMeter()
    @Volatile private var gravity: GravityMeter? = null
    @Volatile private var delivered = false
    @Volatile private var stopped = false
    /** Set once a scan failed; the failure is delivered (and counted) whatever the user taps next. */
    private var pendingFailure: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_FRAME, R.style.Theme_FaceKey_ScanDialog)
        mainExecutor = ContextCompat.getMainExecutor(requireContext().applicationContext)
        gravity = GravityMeter(requireContext().applicationContext)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.dialog_face_verify, container, false)

    override fun onStop() {
        super.onStop()
        gravity?.stop()
    }

    override fun onStart() {
        super.onStart()
        gravity?.start()
        dialog?.window?.apply {
            addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            // Only on the first start: coming back from the background must keep a result screen's colours.
            if (!lookApplied) {
                lookApplied = true
                applyLook(ScanLook.scanning(requireContext()))
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        root = view.findViewById(R.id.root)
        stage = view.findViewById(R.id.stage)
        camera = stage.findViewById(R.id.camera)
        ring = stage.findViewById(R.id.ring)
        title = view.findViewById(R.id.title)
        helper = view.findViewById(R.id.helper)
        debug = view.findViewById(R.id.debug)
        lightWarning = view.findViewById(R.id.light_warning)
        footerChallenge = view.findViewById(R.id.footer_challenge)
        footerResult = view.findViewById(R.id.footer_result)
        btnResultPrimary = view.findViewById(R.id.btn_result_primary)
        btnResultSecondary = view.findViewById(R.id.btn_result_secondary)

        val user = subject.substringAfter(SEPARATOR, "")
        UiFormat.styleTile(view.findViewById(R.id.site_avatar), site)
        view.findViewById<TextView>(R.id.site_text).text = heading.ifEmpty { site }
        view.findViewById<TextView>(R.id.user_text).apply {
            text = user
            visibility = if (user.isEmpty()) View.GONE else View.VISIBLE
        }
        view.findViewById<View>(R.id.btn_use_pin).setOnClickListener { deliver(FaceResult.UsePin) }
        view.findViewById<View>(R.id.btn_cancel).setOnClickListener { deliver(FaceResult.Cancelled) }

        if (BuildConfig.DEBUG) debug.visibility = View.VISIBLE

        ring.mode = TickRingView.Mode.SCANNING
        ring.coveredTicks = BooleanArray(TickRingView.TICKS)
        title.text = "Look straight at the camera"
        helper.text = "Getting ready…"

        val t = template
        if (t == null) {
            deliver(FaceResult.UsePin)
            return
        }
        val appContext = requireContext().applicationContext
        executor.execute {
            try {
                val p = VerifyProcessor(appContext, t)
                if (!p.modelMatches) {
                    p.close()
                    Log.w(TAG, "Face template was made with another model; redo face scan")
                    mainExecutor.execute { deliver(FaceResult.UsePin) }
                    return@execute
                }
                processor = p
                view.post { startCamera() }
            } catch (e: Exception) {
                Log.e(TAG, "Verify models failed to load", e)
                mainExecutor.execute { deliver(FaceResult.UsePin) }
            }
        }
    }

    // ------------------------------------------------------------------ challenge

    private val site: String get() = subject.substringBefore(SEPARATOR)

    private fun applyLook(look: ScanLook) {
        look.applyTo(dialog?.window, root)
        ring.look = look
        title.setTextColor(look.text)
        helper.setTextColor(look.muted)
        root.findViewById<TextView>(R.id.site_text).setTextColor(look.text)
        root.findViewById<TextView>(R.id.user_text).setTextColor(look.muted)
        btnResultSecondary.setTextColor(look.text)
    }

    private fun render(state: VerifyUiState) {
        if (delivered || stopped) return
        state.covered?.let { ring.coveredTicks = it }
        ring.setHead(state.headAngle, state.headMag)

        val advice = ScanWarning.advice(state.light, state.colorCast, state.distance, state.angle, setup = false)
        ScanWarning.showPill(lightWarning, advice)
        val pausedBy = advice?.title
        val percent = (state.coverage / VerifyConfig.SWEEP_COVERAGE * 100).toInt().coerceIn(0, 100)
        when {
            pausedBy != null -> say(pausedBy, advice?.helper.orEmpty())
            state.finishing -> say("Now look straight again", "Hold still for a moment")
            !state.centerDone -> say(
                "Look straight at the camera",
                when (state.hint) {
                    "", "Look straight at the camera", "Put your face inside the circle" -> "Keep your face inside the circle"
                    else -> state.hint
                },
            )
            else -> say(
                "Move your head in a slow circle",
                if (state.hint.isEmpty() || state.hint == "Slowly move your head in a circle") "$percent% done" else state.hint,
            )
        }
        debug.text = state.debug
        camera.guides.update(state.guide, state.light)
        brightnessBoosted = ScanWarning.boostIfDark(dialog?.window, state.light, brightnessBoosted)
    }

    /** Only touches the text when it changed, so screen readers don't repeat it every frame. */
    private fun say(headline: String, body: String) {
        if (title.text.toString() != headline) title.text = headline
        if (helper.text.toString() != body) helper.text = body
    }

    private fun onOutcome(result: FaceResult) {
        val frozen = result is FaceResult.NoMatch && camera.freeze()
        stopCamera()
        lightWarning.visibility = View.GONE
        when (result) {
            FaceResult.Match -> showSuccess()
            is FaceResult.NoMatch -> {
                pendingFailure = result.reason
                val failures = SecurityPolicy.get(requireContext()).faceFailures + 1
                val left = SecurityPolicy.MAX_FACE_FAILURES - failures
                if (left <= 0) showLocked() else showFailed(left, frozen)
            }
            is FaceResult.Unclear -> showUnclear(result.reason)
            else -> deliver(result)
        }
    }

    private fun showUnclear(reason: String) {
        val look = ScanLook.result(requireContext())
        applyLook(look)
        camera.showIcon(R.drawable.ic_brand, look.text, look.disc)
        ring.mode = TickRingView.Mode.IDLE
        say("Couldn't get a clear look", "$reason This doesn't count as a failed try.")
        showResultFooter(
            "Try again", { deliver(FaceResult.Unclear(reason, Next.RETRY)) },
            "Use fingerprint or PIN",
        ) { deliver(FaceResult.Unclear(reason, Next.PIN)) }
    }

    private fun showSuccess() {
        val look = ScanLook.result(requireContext())
        applyLook(look)
        camera.showIcon(R.drawable.ic_check_big, look.success, look.successDisc, 128)
        ring.mode = TickRingView.Mode.SUCCESS
        say("It's you", "Taking you back to $site")
        footerChallenge.visibility = View.INVISIBLE
        view?.postDelayed({ deliver(FaceResult.Match) }, 700)
    }

    private fun showFailed(triesLeft: Int, frozen: Boolean) {
        val look = ScanLook.result(requireContext())
        applyLook(look)
        if (!frozen) camera.showIcon(R.drawable.ic_warning_big, look.fail, look.disc)
        ring.mode = TickRingView.Mode.FAILED
        shake()
        val tries = if (triesLeft == 1) "1 try" else "$triesLeft tries"
        say(
            when {
                pendingFailure?.startsWith("liveness") == true -> "Couldn't confirm a live face"
                pendingFailure?.startsWith("interrupted") == true -> "The scan was interrupted"
                else -> "That didn't look like you"
            },
            "$tries left before FaceKey asks for your fingerprint or PIN.",
        )
        if (BuildConfig.DEBUG) debug.text = "reason: $pendingFailure"
        showResultFooter("Try again", { failWith(Next.RETRY) }, "Use fingerprint or PIN") { failWith(Next.PIN) }
    }

    private fun showLocked() {
        val look = ScanLook.result(requireContext())
        applyLook(look)
        camera.showIcon(R.drawable.ic_lock_big, look.text, look.disc)
        ring.mode = TickRingView.Mode.IDLE
        say("Face unlock is paused", "Three tries didn't match. Use your fingerprint or PIN to turn it back on.")
        showResultFooter("Use fingerprint or PIN", { failWith(Next.PIN) }, null) {}
    }

    private fun showResultFooter(primary: String, onPrimary: () -> Unit, secondary: String?, onSecondary: () -> Unit) {
        footerChallenge.visibility = View.GONE
        footerResult.visibility = View.VISIBLE
        btnResultPrimary.text = primary
        btnResultPrimary.setOnClickListener { onPrimary() }
        btnResultSecondary.text = secondary.orEmpty()
        btnResultSecondary.setOnClickListener { onSecondary() }
        btnResultSecondary.visibility = if (secondary == null) View.GONE else View.VISIBLE
    }

    private fun failWith(next: Next) = deliver(FaceResult.NoMatch(pendingFailure ?: "no match", next))

    private fun shake() {
        ObjectAnimator.ofFloat(stage, View.TRANSLATION_X, 0f, 22f, -22f, 14f, -14f, 6f, -6f, 0f).apply {
            duration = 420
            start()
        }
    }

    // ------------------------------------------------------------------ camera

    private fun startCamera() {
        if (delivered || !isAdded) return
        val future = ProcessCameraProvider.getInstance(requireContext())
        future.addListener({
            if (delivered || !isAdded) return@addListener
            try {
                val provider = future.get().also { cameraProvider = it }
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(camera.preview.surfaceProvider) }
                val analysis = ScanCamera.analysis(exposure)
                analysis.setAnalyzer(executor, ::analyze)
                provider.unbindAll()
                val bound = provider.bindToLifecycle(viewLifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
                ScanCamera.exposeForFace(bound)
                helper.text = "Keep your face inside the circle"
            } catch (e: Exception) {
                Log.e(TAG, "Camera bind failed", e)
                deliver(FaceResult.UsePin)
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }

    private fun stopCamera() {
        stopped = true
        try { cameraProvider?.unbindAll() } catch (_: Exception) {}
    }

    private fun analyze(image: ImageProxy) {
        try {
            val p = processor
            if (p == null || delivered || stopped) return
            val state = p.process(upright(image.toBitmap(), image.imageInfo.rotationDegrees), exposure.ev, gravity?.gravity)
            val outcome = state.outcome
            if (outcome != null) {
                stopped = true
                mainExecutor.execute { if (!delivered && isAdded) onOutcome(outcome) }
            } else {
                mainExecutor.execute { render(state) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Verify frame failed", e)
        } finally {
            image.close()
        }
    }

    private fun upright(bitmap: Bitmap, rotation: Int): Bitmap {
        if (rotation == 0) return bitmap
        val m = Matrix().apply { postRotate(rotation.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
    }

    // ------------------------------------------------------------------ result delivery

    private fun deliver(result: FaceResult) {
        if (delivered) return
        delivered = true
        val callback = onResult
        onResult = null
        if (isAdded) dismissAllowingStateLoss()
        callback?.invoke(result)
    }

    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)
        // Back button: a failure that already happened still counts.
        val failure = pendingFailure
        deliver(if (failure != null) FaceResult.NoMatch(failure, Next.CANCEL) else FaceResult.Cancelled)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        pendingFailure?.let { if (!delivered) deliver(FaceResult.NoMatch(it, Next.CANCEL)) }
        delivered = true
        executor.execute {
            processor?.close()
            processor = null
        }
        executor.shutdown()
    }

    private companion object {
        const val TAG = "FaceKey"
        const val SEPARATOR = " · "
    }
}
