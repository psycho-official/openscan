package org.openscan.qr

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class HistoryItem(
    val id: Long,
    val raw: String,
    val kind: String,
    val format: String?,
    val time: Long
)

/**
 * Scan history stored as a private JSON file (history.json in the app's internal storage).
 * It is never uploaded anywhere and is excluded from backups.
 */
object HistoryStore {
    private const val MAX = 500
    private var cache: MutableList<HistoryItem>? = null

    private fun file(c: Context) = File(c.filesDir, "history.json")

    @Synchronized
    private fun load(c: Context): MutableList<HistoryItem> {
        cache?.let { return it }
        val out = ArrayList<HistoryItem>()
        try {
            val f = file(c)
            if (f.exists()) {
                val arr = JSONArray(f.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val fmt = o.optString("f", "")
                    out.add(
                        HistoryItem(
                            o.getLong("id"), o.getString("c"), o.getString("t"),
                            if (fmt.isEmpty()) null else fmt, o.getLong("ts")
                        )
                    )
                }
            }
        } catch (e: Exception) {
            // corrupted file: start over with an empty history
        }
        cache = out
        return out
    }

    private fun save(c: Context, list: List<HistoryItem>) {
        try {
            val arr = JSONArray()
            for (h in list) {
                arr.put(
                    JSONObject().put("id", h.id).put("c", h.raw).put("t", h.kind)
                        .put("f", h.format ?: "").put("ts", h.time)
                )
            }
            val f = file(c)
            val tmp = File(f.path + ".tmp")
            tmp.writeText(arr.toString())
            if (!tmp.renameTo(f)) {
                f.writeText(arr.toString())
                tmp.delete()
            }
        } catch (e: Exception) {
            // storage unavailable: history is best effort
        }
    }

    /** Adds a scan. A scan identical to the most recent one only refreshes its timestamp. */
    @Synchronized
    fun add(c: Context, raw: String, kind: String, format: String?) {
        val list = load(c)
        val now = System.currentTimeMillis()
        val top = list.firstOrNull()
        if (top != null && top.raw == raw) {
            list[0] = top.copy(time = now)
        } else {
            val id = if (top != null && top.id >= now) top.id + 1 else now
            list.add(0, HistoryItem(id, raw, kind, format, now))
            while (list.size > MAX) list.removeAt(list.size - 1)
        }
        save(c, list)
    }

    @Synchronized
    fun all(c: Context): List<HistoryItem> = ArrayList(load(c))

    @Synchronized
    fun delete(c: Context, id: Long) {
        val list = load(c)
        list.removeAll { it.id == id }
        save(c, list)
    }

    @Synchronized
    fun clear(c: Context) {
        val list = load(c)
        list.clear()
        save(c, list)
    }
}
