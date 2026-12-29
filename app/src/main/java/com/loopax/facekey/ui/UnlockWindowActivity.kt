package com.loopax.facekey.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.loopax.facekey.R
import com.loopax.facekey.auth.SecurityPolicy

/** How long face unlock works after a fingerprint or PIN. */
class UnlockWindowActivity : AppCompatActivity() {

    private val policy by lazy { SecurityPolicy.get(this) }
    private val rows = mutableMapOf<Int, View>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_unlock_window)
        findViewById<View>(R.id.back).setOnClickListener { finish() }

        val options = findViewById<LinearLayout>(R.id.options)
        SecurityPolicy.WINDOW_CHOICES.forEach { minutes ->
            val row = LayoutInflater.from(this).inflate(R.layout.item_option, options, false)
            row.findViewById<TextView>(R.id.label).text = UiFormat.windowLabel(minutes, long = true)
            row.setOnClickListener {
                policy.windowMinutes = minutes
                render()
            }
            options.addView(row)
            rows[minutes] = row
        }
        render()
    }

    private fun render() {
        val m = policy.windowMinutes
        findViewById<TickDialView>(R.id.dial).progress = m / SecurityPolicy.WINDOW_CHOICES.last().toFloat()
        findViewById<TextView>(R.id.number).text = (if (m >= 60) m / 60 else m).toString()
        findViewById<TextView>(R.id.unit).text = when {
            m < 60 -> "minutes"
            m == 60 -> "hour"
            else -> "hours"
        }
        findViewById<TextView>(R.id.note).text =
            if (m > SecurityPolicy.DEFAULT_WINDOW_MINUTES) {
                "Longer is more convenient, but gives someone holding your phone more time to try."
            } else {
                "Shorter is safer. Three failed face attempts end the window early."
            }
        rows.forEach { (minutes, row) ->
            val selected = minutes == m
            row.findViewById<RadioButton>(R.id.radio).isChecked = selected
            row.stateDescription = if (selected) "Selected" else "Not selected"
        }
    }
}
