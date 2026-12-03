package org.openscan.qr

import android.content.Context
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class QrKind(val label: Int) {
    URL(R.string.kind_url),
    WIFI(R.string.kind_wifi),
    EMAIL(R.string.kind_email),
    PHONE(R.string.kind_phone),
    SMS(R.string.kind_sms),
    GEO(R.string.kind_geo),
    CONTACT(R.string.kind_contact),
    EVENT(R.string.kind_event),
    OTP(R.string.kind_otp),
    BARCODE(R.string.kind_barcode),
    TEXT(R.string.kind_text)
}

data class QrResult(
    val kind: QrKind,
    val raw: String,
    val display: String,
    val copyValue: String,
    val format: String? = null
) {
    fun title(ctx: Context): String {
        val base = ctx.getString(kind.label)
        return if (kind == QrKind.BARCODE && format != null) {
            base + " · " + format.replace('_', '-')
        } else {
            base
        }
    }
}

object QrParser {

    fun parse(ctx: Context, raw: String, format: String? = null): QrResult {
        val t = raw.trim()
        val low = t.lowercase()
        if (format != null && format != "QR_CODE") {
            return QrResult(QrKind.BARCODE, raw, raw, raw, format)
        }
        return when {
            low.startsWith("http://") || low.startsWith("https://") ->
                QrResult(QrKind.URL, raw, t, UrlTools.clean(t))
            low.startsWith("otpauth://") ->
                QrResult(QrKind.OTP, raw, maskSecret(t), t)
            low.startsWith("wifi:") -> wifi(ctx, raw, t)
            low.startsWith("mailto:") ->
                QrResult(QrKind.EMAIL, raw, t.substring(7), t.substring(7).substringBefore('?'))
            low.startsWith("tel:") ->
                QrResult(QrKind.PHONE, raw, t.substring(4), t.substring(4))
            low.startsWith("smsto:") || low.startsWith("sms:") -> {
                val (num, body) = smsParts(t)
                QrResult(QrKind.SMS, raw, if (body.isEmpty()) num else "$num\n$body", num)
            }
            low.startsWith("geo:") ->
                QrResult(QrKind.GEO, raw, t.substring(4).substringBefore('?'), t)
            low.startsWith("begin:vcard") -> contact(raw, t)
            low.startsWith("begin:vevent") || low.startsWith("begin:vcalendar") -> event(raw, t)
            else -> QrResult(QrKind.TEXT, raw, raw, raw)
        }
    }

    /** Replaces the TOTP/HOTP secret with bullets. */
    fun maskSecret(t: String): String =
        t.replace(Regex("(?i)(secret=)[^&]*"), "$1••••••••")

    /** Returns (number, body) for sms:/smsto: payloads. */
    fun smsParts(raw: String): Pair<String, String> {
        val rest = raw.trim().substringAfter(':')
        val num = rest.substringBefore(':').substringBefore('?')
        val body = when {
            rest.contains("?body=") -> android.net.Uri.decode(rest.substringAfter("?body="))
            rest.contains(':') -> rest.substringAfter(':')
            else -> ""
        }
        return num to body
    }

    /** Parses "KEY;params:value" lines (vCard / iCalendar) into key -> values. */
    fun fields(text: String): Map<String, List<String>> {
        val m = LinkedHashMap<String, MutableList<String>>()
        for (line in text.lines()) {
            val i = line.indexOf(':')
            if (i <= 0) continue
            val key = line.substring(0, i).substringBefore(';').trim().uppercase()
            val v = line.substring(i + 1).trim()
            m.getOrPut(key) { ArrayList() }.add(v)
        }
        return m
    }

    fun contactName(f: Map<String, List<String>>): String {
        val fn = f["FN"]?.firstOrNull()
        if (!fn.isNullOrBlank()) return fn
        val n = f["N"]?.firstOrNull() ?: return ""
        val p = n.split(';')
        return (p.getOrElse(1) { "" } + " " + p.getOrElse(0) { "" }).trim()
    }

    /** Parses iCalendar date/date-time values into epoch millis. */
    fun icalTime(v: String): Long? {
        val s = v.trim()
        val pattern = when {
            s.length == 8 -> "yyyyMMdd"
            s.endsWith("Z") -> "yyyyMMdd'T'HHmmss'Z'"
            else -> "yyyyMMdd'T'HHmmss"
        }
        return try {
            val f = SimpleDateFormat(pattern, Locale.US)
            if (s.endsWith("Z")) f.timeZone = TimeZone.getTimeZone("UTC")
            f.parse(s)?.time
        } catch (e: Exception) {
            null
        }
    }

    private fun wifi(ctx: Context, raw: String, t: String): QrResult {
        val fields = t.substring(5).split(';')
        fun field(key: String): String =
            fields.firstOrNull { it.startsWith("$key:") }?.substring(key.length + 1) ?: ""

        val ssid = field("S")
        val pass = field("P")
        val sec = field("T")
        val text = buildString {
            append(ctx.getString(R.string.wifi_network)).append(" : ").append(ssid)
            if (pass.isNotBlank()) {
                append('\n').append(ctx.getString(R.string.wifi_password)).append(" : ").append(pass)
            }
            if (sec.isNotBlank()) {
                append('\n').append(ctx.getString(R.string.wifi_security)).append(" : ").append(sec)
            }
        }
        return QrResult(QrKind.WIFI, raw, text, if (pass.isNotBlank()) pass else ssid)
    }

    private fun contact(raw: String, t: String): QrResult {
        val f = fields(t)
        val lines = ArrayList<String>()
        val name = contactName(f)
        if (name.isNotBlank()) lines.add(name)
        f["ORG"]?.firstOrNull()?.let { lines.add(it.replace(';', ' ').trim()) }
        f["TEL"]?.forEach { lines.add(it) }
        f["EMAIL"]?.forEach { lines.add(it) }
        val shown = if (lines.isEmpty()) t else lines.joinToString("\n")
        return QrResult(QrKind.CONTACT, raw, shown, shown)
    }

    private fun event(raw: String, t: String): QrResult {
        val f = fields(t)
        val lines = ArrayList<String>()
        f["SUMMARY"]?.firstOrNull()?.let { lines.add(it) }
        f["DTSTART"]?.firstOrNull()?.let { s ->
            val ms = icalTime(s)
            lines.add(
                if (ms != null) {
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))
                } else {
                    s
                }
            )
        }
        f["LOCATION"]?.firstOrNull()?.let { lines.add(it) }
        val shown = if (lines.isEmpty()) t else lines.joinToString("\n")
        return QrResult(QrKind.EVENT, raw, shown, t)
    }
}
