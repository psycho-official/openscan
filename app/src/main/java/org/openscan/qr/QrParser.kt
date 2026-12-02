package org.openscan.qr

import android.content.Context

enum class QrKind(val label: Int) {
    URL(R.string.kind_url),
    WIFI(R.string.kind_wifi),
    EMAIL(R.string.kind_email),
    PHONE(R.string.kind_phone),
    SMS(R.string.kind_sms),
    GEO(R.string.kind_geo),
    CONTACT(R.string.kind_contact),
    TEXT(R.string.kind_text)
}

data class QrResult(
    val kind: QrKind,
    val raw: String,
    val display: String,
    val copyValue: String,
    val openUri: String?
)

object QrParser {

    fun parse(ctx: Context, raw: String): QrResult {
        val t = raw.trim()
        val low = t.lowercase()
        return when {
            low.startsWith("http://") || low.startsWith("https://") ->
                QrResult(QrKind.URL, raw, t, t, t)
            low.startsWith("wifi:") -> wifi(ctx, raw, t)
            low.startsWith("mailto:") ->
                QrResult(QrKind.EMAIL, raw, t.substring(7), t.substring(7), t)
            low.startsWith("tel:") ->
                QrResult(QrKind.PHONE, raw, t.substring(4), t.substring(4), t)
            low.startsWith("smsto:") || low.startsWith("sms:") ->
                QrResult(QrKind.SMS, raw, t.substringAfter(':'), t.substringAfter(':'), t)
            low.startsWith("geo:") ->
                QrResult(QrKind.GEO, raw, t.substring(4), t.substring(4), t)
            low.startsWith("begin:vcard") ->
                QrResult(QrKind.CONTACT, raw, t, t, null)
            else -> QrResult(QrKind.TEXT, raw, raw, raw, null)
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
        return QrResult(QrKind.WIFI, raw, text, if (pass.isNotBlank()) pass else ssid, null)
    }
}
