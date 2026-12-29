package com.loopax.facekey.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.loopax.facekey.R
import com.loopax.facekey.store.Passkey
import com.loopax.facekey.store.PasskeyStore

class PasskeyDetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = PasskeyStore(this)
        val pk = intent.getStringExtra(EXTRA_ID)?.let { store.find(it) }
        if (pk == null) {
            finish()
            return
        }
        setContentView(R.layout.activity_passkey_detail)
        findViewById<View>(R.id.back).setOnClickListener { finish() }

        val user = pk.userName.ifEmpty { pk.displayName }
        UiFormat.styleTile(findViewById(R.id.avatar), pk.rpId)
        findViewById<TextView>(R.id.site).text = pk.rpId
        findViewById<TextView>(R.id.user).apply {
            text = "Signs you in as $user"
            visibility = if (user.isEmpty()) View.GONE else View.VISIBLE
        }
        findViewById<TextView>(R.id.note).text =
            "If you lose this phone, you lose this passkey. Keep a second way to sign in to ${pk.rpId}."

        val rows = findViewById<LinearLayout>(R.id.rows)
        listOf(
            "Name" to pk.displayName,
            "Created" to UiFormat.date(pk.createdAt),
            "Last used" to if (pk.lastUsedAt > 0) UiFormat.relative(pk.lastUsedAt) else "Never",
            "Stored" to "Only on this phone",
        ).filter { it.second.isNotEmpty() }.forEach { (label, value) ->
            val row = LayoutInflater.from(this).inflate(R.layout.item_detail_row, rows, false)
            row.findViewById<TextView>(R.id.label).text = label
            row.findViewById<TextView>(R.id.value).text = value
            rows.addView(row)
        }

        findViewById<View>(R.id.btn_delete).setOnClickListener {
            confirmSheet(
                title = "Delete this passkey?",
                message = "You won't be able to sign in to ${pk.rpId}${if (user.isEmpty()) "" else " as $user"} with it. " +
                    "Make sure you have another way in, and remove it from the site's settings too.",
                confirm = "Delete passkey",
                keep = "Keep it",
            ) {
                store.delete(pk.credentialId)
                finish()
            }
        }
    }

    companion object {
        private const val EXTRA_ID = "credential_id"

        fun intent(context: Context, pk: Passkey): Intent =
            Intent(context, PasskeyDetailActivity::class.java).putExtra(EXTRA_ID, pk.credentialId)
    }
}
