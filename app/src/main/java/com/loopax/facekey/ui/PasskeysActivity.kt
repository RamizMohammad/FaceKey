package com.loopax.facekey.ui

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.loopax.facekey.R
import com.loopax.facekey.store.Passkey
import com.loopax.facekey.store.PasskeyStore

/** All passkeys, latest first, with search. */
class PasskeysActivity : AppCompatActivity() {

    private val store by lazy { PasskeyStore(this) }
    private val adapter = PasskeyAdapter { startActivity(PasskeyDetailActivity.intent(this, it)) }
    private var query = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_passkeys)
        findViewById<View>(R.id.back).setOnClickListener { finish() }
        findViewById<View>(R.id.btn_try).setOnClickListener { openTestSite() }
        findViewById<RecyclerView>(R.id.list).apply {
            layoutManager = LinearLayoutManager(this@PasskeysActivity)
            adapter = this@PasskeysActivity.adapter
        }
        findViewById<EditText>(R.id.search).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                query = s?.toString().orEmpty()
                refresh()
            }
        })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val q = query.trim().lowercase()
        val all = store.all()
        val items = all
            .filter { q.isEmpty() || listOf(it.rpId, it.userName, it.displayName).any { f -> f.lowercase().contains(q) } }
            .sortedWith(UiFormat.recentFirst)
        adapter.submitList(items)

        findViewById<View>(R.id.empty).visibility = if (all.isEmpty()) View.VISIBLE else View.GONE
        findViewById<EditText>(R.id.search).apply {
            hint = if (all.size == 1) "Search 1 passkey" else "Search ${all.size} passkeys"
            visibility = if (all.isEmpty()) View.GONE else View.VISIBLE
        }
        findViewById<View>(R.id.list).visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
        findViewById<View>(R.id.no_results).visibility = if (all.isNotEmpty() && items.isEmpty()) View.VISIBLE else View.GONE
    }
}

private class PasskeyAdapter(private val onClick: (Passkey) -> Unit) :
    ListAdapter<Passkey, PasskeyAdapter.Holder>(PasskeyDiff) {

    class Holder(view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_passkey, parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val pk = getItem(position)
        UiFormat.bindPasskey(holder.itemView, pk, showDivider = position < itemCount - 1)
        holder.itemView.setOnClickListener { onClick(pk) }
    }

    override fun onCurrentListChanged(previousList: MutableList<Passkey>, currentList: MutableList<Passkey>) {
        notifyDataSetChanged() // keep the last-row divider correct after filtering
    }
}

private object PasskeyDiff : DiffUtil.ItemCallback<Passkey>() {
    override fun areItemsTheSame(a: Passkey, b: Passkey) = a.credentialId == b.credentialId
    override fun areContentsTheSame(a: Passkey, b: Passkey) = a == b
}
