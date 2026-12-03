package org.openscan.qr

import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.graphics.drawable.ColorDrawable
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.util.concurrent.Executors

/** Local scan history: search, copy, open, share, delete one, clear all. */
class HistoryActivity : AppCompatActivity() {

    private lateinit var pal: Palette
    private val io = Executors.newSingleThreadExecutor()
    private val all = ArrayList<HistoryItem>()
    private val shown = ArrayList<HistoryItem>()
    private var query = ""

    private lateinit var adapter: RowAdapter
    private lateinit var empty: TextView
    private lateinit var btnClear: ImageButton

    private class Holder(
        val head: TextView,
        val text: TextView,
        val copy: ImageButton,
        val open: ImageButton,
        val share: ImageButton,
        val del: ImageButton
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        pal = Themes.palette(this)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(pal.bg)

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setPadding(dp(16), dp(12), dp(16), dp(8))
        bar.addView(circleButton(R.drawable.ic_back, R.string.back) { finish() },
            LinearLayout.LayoutParams(dp(48), dp(48)))
        val title = label(getString(R.string.history), 20f, Color.WHITE, true)
        title.setPadding(dp(14), 0, 0, 0)
        bar.addView(title, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        btnClear = circleButton(R.drawable.ic_delete, R.string.history_clear) { confirmClear() }
        bar.addView(btnClear, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // search field
        val search = EditText(this)
        search.hint = getString(R.string.search_hint)
        search.setHintTextColor(pal.muted)
        search.setTextColor(Color.WHITE)
        search.textSize = 15f
        search.isSingleLine = true
        search.background = roundBg(pal.surface, dp(22).toFloat())
        search.setPadding(dp(18), dp(12), dp(18), dp(12))
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                query = s?.toString()?.trim() ?: ""
                applyFilter()
            }
        })
        root.addView(search, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            marginStart = dp(16)
            marginEnd = dp(16)
            bottomMargin = dp(6)
        })

        val body = FrameLayout(this)
        val list = ListView(this)
        list.divider = null
        list.dividerHeight = 0
        list.selector = ColorDrawable(Color.TRANSPARENT)
        list.clipToPadding = false
        list.setPadding(0, dp(4), 0, dp(16))
        adapter = RowAdapter()
        list.adapter = adapter

        empty = label(getString(R.string.history_empty), 15f, pal.muted)
        empty.gravity = Gravity.CENTER
        empty.setLineSpacing(0f, 1.2f)
        empty.setPadding(dp(40), 0, dp(40), 0)

        body.addView(list, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        body.addView(empty, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        root.addView(body, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            root.setPadding(0, b.top, 0, b.bottom)
            insets
        }
        setContentView(root)
        load()
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdown()
    }

    // ---------- data

    private fun load() {
        val app = applicationContext
        io.execute {
            val items = HistoryStore.all(app)
            runOnUiThread {
                all.clear()
                all.addAll(items)
                applyFilter()
            }
        }
    }

    private fun applyFilter() {
        shown.clear()
        for (h in all) {
            if (query.isEmpty() || h.raw.contains(query, ignoreCase = true)) shown.add(h)
        }
        adapter.notifyDataSetChanged()
        val none = shown.isEmpty()
        empty.visibility = if (none) View.VISIBLE else View.GONE
        val noneAtAll = all.isEmpty()
        btnClear.isEnabled = !noneAtAll
        btnClear.alpha = if (noneAtAll) 0.4f else 1f
    }

    private fun remove(item: HistoryItem) {
        val app = applicationContext
        io.execute {
            HistoryStore.delete(app, item.id)
            runOnUiThread {
                all.remove(item)
                applyFilter()
            }
        }
    }

    private fun confirmClear() {
        AlertDialog.Builder(this)
            .setTitle(R.string.history_clear_title)
            .setMessage(R.string.history_clear_msg)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.confirm_clear) { _, _ ->
                val app = applicationContext
                io.execute {
                    HistoryStore.clear(app)
                    runOnUiThread {
                        all.clear()
                        applyFilter()
                    }
                }
            }
            .show()
    }

    // ---------- rows

    private fun smallButton(icon: Int, desc: Int): ImageButton {
        val b = ImageButton(this)
        b.setImageResource(icon)
        b.setColorFilter(pal.muted)
        b.scaleType = ImageView.ScaleType.CENTER
        b.background = ripple(circleBg(0x00000000))
        b.contentDescription = getString(desc)
        b.isFocusable = false
        return b
    }

    private fun newRow(): View {
        val wrap = FrameLayout(this)
        wrap.setPadding(dp(16), dp(5), dp(16), dp(5))

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(16), dp(12), dp(10), dp(6))
        card.background = roundBg(pal.surface, dp(18).toFloat())

        val head = label("", 12f, pal.accent, true)
        val text = label("", 15f, Color.WHITE)
        text.maxLines = 2
        text.ellipsize = TextUtils.TruncateAt.END
        text.setPadding(0, dp(4), 0, dp(2))
        card.addView(head)
        card.addView(text)

        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.HORIZONTAL
        actions.gravity = Gravity.END
        val copy = smallButton(R.drawable.ic_copy, R.string.copy)
        val open = smallButton(R.drawable.ic_open, R.string.open)
        val share = smallButton(R.drawable.ic_share, R.string.share)
        val del = smallButton(R.drawable.ic_delete, R.string.delete)
        for (b in listOf(copy, open, share, del)) {
            actions.addView(b, LinearLayout.LayoutParams(dp(40), dp(40)))
        }
        card.addView(actions, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        wrap.addView(card, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        wrap.tag = Holder(head, text, copy, open, share, del)
        return wrap
    }

    private inner class RowAdapter : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(position: Int): Any = shown[position]
        override fun getItemId(position: Int) = shown[position].id

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val v = convertView ?: newRow()
            val h = v.tag as Holder
            val item = shown[position]
            val p = QrParser.parse(this@HistoryActivity, item.raw, item.format)
            val time = DateUtils.getRelativeTimeSpanString(
                item.time, System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE
            )
            h.head.text = p.title(this@HistoryActivity) + "  ·  " + time
            h.text.text = p.display
            h.copy.setOnClickListener { Actions.copy(this@HistoryActivity, p.copyValue) }
            h.share.setOnClickListener { Actions.share(this@HistoryActivity, p.raw) }
            h.del.setOnClickListener { remove(item) }
            if (Actions.canOpen(p)) {
                h.open.visibility = View.VISIBLE
                h.open.setOnClickListener { Actions.openPrimary(this@HistoryActivity, p) }
            } else {
                h.open.visibility = View.GONE
            }
            return v
        }
    }
}
