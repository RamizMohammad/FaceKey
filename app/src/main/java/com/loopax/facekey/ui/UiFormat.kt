package com.loopax.facekey.ui

import android.content.res.ColorStateList
import android.view.View
import android.widget.TextView
import com.loopax.facekey.R
import com.loopax.facekey.store.Passkey
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

object UiFormat {
    fun date(millis: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))

    /** "Today", "Yesterday", "3 days ago", "2 weeks ago", else a date. */
    fun relative(millis: Long, now: Long = System.currentTimeMillis()): String {
        val days = daysBetween(millis, now)
        return when {
            days <= 0 -> "Today"
            days == 1 -> "Yesterday"
            days < 7 -> "$days days ago"
            days < 14 -> "1 week ago"
            days < 35 -> "${days / 7} weeks ago"
            else -> date(millis)
        }
    }

    private fun daysBetween(a: Long, b: Long): Int {
        fun dayStart(t: Long) = Calendar.getInstance().apply {
            timeInMillis = t
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return ((dayStart(b) - dayStart(a)) / 86_400_000L).toInt()
    }

    // All dark enough for a white letter (4.5:1 or better).
    private val TILES = intArrayOf(
        0xFFC23F2A.toInt(), 0xFF2F5FA8.toInt(), 0xFF5B3FA8.toInt(), 0xFF9A5B00.toInt(), 0xFF444C63.toInt(),
        0xFF1F5F9E.toInt(), 0xFF27418F.toInt(), 0xFF3F6B21.toInt(), 0xFFA34A00.toInt(), 0xFF4650B8.toInt(),
    )

    /** Letter tile in a colour picked from the site name (stable per site). */
    fun styleTile(view: TextView, site: String) {
        view.text = site.removePrefix("www.").firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
        view.backgroundTintList = ColorStateList.valueOf(TILES[(site.hashCode() and 0x7fffffff) % TILES.size])
    }

    fun windowLabel(minutes: Int, long: Boolean = false): String = when {
        minutes % 60 == 0 && minutes >= 60 -> (minutes / 60).let { if (it == 1) "1 hour" else "$it hours" }
        long -> "$minutes minutes"
        else -> "$minutes min"
    }

    /** Fills an item_passkey row; shared by Home and the passkey list. */
    fun bindPasskey(row: View, pk: Passkey, showDivider: Boolean) {
        styleTile(row.findViewById(R.id.avatar), pk.rpId)
        row.findViewById<TextView>(R.id.site).text = pk.rpId
        row.findViewById<TextView>(R.id.user).text = pk.userName.ifEmpty { pk.displayName }
        row.findViewById<TextView>(R.id.meta).text = if (pk.lastUsedAt > 0) relative(pk.lastUsedAt) else "New"
        row.findViewById<View>(R.id.divider).visibility = if (showDivider) View.VISIBLE else View.INVISIBLE
    }

    val recentFirst: Comparator<Passkey> =
        compareByDescending<Passkey> { maxOf(it.lastUsedAt, it.createdAt) }.thenBy { it.rpId }
}
