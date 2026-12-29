package com.loopax.facekey.ui

import android.content.Context
import android.graphics.Outline
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.loopax.facekey.R
import com.loopax.facekey.face.LightLevel

/** Circular camera window. Can swap the live preview for a centred icon or the last frame. */
class CircleCameraView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    val preview: PreviewView = PreviewView(context).apply {
        scaleType = PreviewView.ScaleType.FILL_CENTER
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE // needed for clipping to a circle
        setBackgroundColor(ContextCompat.getColor(context, R.color.scan_disc)) // shown until the camera starts
    }
    private val still = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        visibility = View.GONE
    }
    private val icon = ImageView(context).apply { visibility = View.GONE }

    /** Low-light glow over the live preview. */
    val guides: FaceGuideView = FaceGuideView(context)

    init {
        setBackgroundColor(ContextCompat.getColor(context, R.color.scan_disc))
        addView(preview, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(guides, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(still, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(icon, LayoutParams(0, 0, Gravity.CENTER))
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setOval(0, 0, view.width, view.height)
        }
        clipToOutline = true
    }

    fun showCamera() {
        preview.visibility = View.VISIBLE
        guides.visibility = View.VISIBLE
        still.setImageDrawable(null)
        still.visibility = View.GONE
        icon.visibility = View.GONE
    }

    /** Keeps the last frame on screen. Call before the camera is unbound. False if there is no frame. */
    fun freeze(): Boolean {
        val frame = preview.bitmap ?: return false
        still.setImageBitmap(frame)
        still.visibility = View.VISIBLE
        hideCamera()
        return true
    }

    fun showIcon(@DrawableRes res: Int, @ColorInt tint: Int, @ColorInt disc: Int, sizeDp: Int = 104) {
        hideCamera()
        still.setImageDrawable(null)
        still.visibility = View.GONE
        setBackgroundColor(disc)
        icon.setImageResource(res)
        icon.setColorFilter(tint)
        val px = (resources.displayMetrics.density * sizeDp).toInt()
        icon.layoutParams = LayoutParams(px, px, Gravity.CENTER)
        icon.visibility = View.VISIBLE
        icon.alpha = 0f
        icon.animate().alpha(1f).setDuration(200).start()
    }

    private fun hideCamera() {
        preview.visibility = View.INVISIBLE // keep surface alive if the camera is still bound
        guides.visibility = View.GONE
        guides.update(null, LightLevel.UNKNOWN)
    }
}
