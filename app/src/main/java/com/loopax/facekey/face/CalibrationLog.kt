package com.loopax.facekey.face

import android.content.Context
import android.content.Intent
import com.loopax.facekey.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * DEBUG ONLY: CSV of face-verification scores, so thresholds in [VerifyConfig] can be tuned
 * from real data. Label each session (me / other person / photo / screen) in settings first.
 */
object CalibrationLog {
    private const val FILE = "calibration2.csv"
    private const val HEADER = "time,label,step,target,similarity,real,result,yaw,pitch,roll,size,light\n"

    private fun file(context: Context) = File(context.applicationContext.filesDir, FILE)

    private fun prefs(context: Context) = context.getSharedPreferences("dev_settings", Context.MODE_PRIVATE)

    var labels = listOf("me", "other-person", "photo", "screen", "mask")

    fun label(context: Context): String = prefs(context).getString("calibration_label", "me") ?: "me"

    fun setLabel(context: Context, label: String) {
        prefs(context).edit().putString("calibration_label", label).apply()
    }

    @Synchronized
    fun record(context: Context, step: Int, target: Int, similarity: Float, real: Float?, result: String, extra: String) {
        if (!BuildConfig.DEBUG) return
        val f = file(context)
        if (!f.exists()) f.writeText(HEADER)
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        f.appendText("$time,${label(context)},$step,$target,%.4f,%s,$result,$extra\n".format(Locale.US, similarity, real?.let { "%.4f".format(Locale.US, it) } ?: ""))
    }

    fun lineCount(context: Context): Int = file(context).takeIf { it.exists() }?.readLines()?.size?.minus(1) ?: 0

    fun shareIntent(context: Context): Intent? {
        val f = file(context).takeIf { it.exists() } ?: return null
        return Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "FaceKey calibration")
            .putExtra(Intent.EXTRA_TEXT, f.readText())
    }

    fun clear(context: Context) {
        file(context).delete()
    }
}
