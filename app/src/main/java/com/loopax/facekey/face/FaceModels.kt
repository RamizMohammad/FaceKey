package com.loopax.facekey.face

import android.content.Context

object FaceModels {
    fun hasAsset(context: Context, name: String): Boolean =
        context.assets.list("")?.contains(name) == true

    fun recognitionReady(context: Context): Boolean =
        hasAsset(context, FaceTracker.MODEL_ASSET) && hasAsset(context, FaceEmbedder.MODEL_ASSET)

    /** Both models are needed; with one missing, face unlock counts as having no liveness check. */
    fun antiSpoofReady(context: Context): Boolean =
        hasAsset(context, AntiSpoof.CLOSE_ASSET) && hasAsset(context, AntiSpoof.WIDE_ASSET)
}
