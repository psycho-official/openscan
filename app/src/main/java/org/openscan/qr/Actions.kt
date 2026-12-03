package org.openscan.qr

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.widget.Toast

/** Intent helpers shared by the scanner and the history screen. */
object Actions {

    fun start(ctx: Context, i: Intent) {
        if (ctx !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(i)
        } catch (e: Exception) {
            Toast.makeText(ctx, R.string.no_app, Toast.LENGTH_SHORT).show()
        }
    }

    fun view(ctx: Context, uri: String) = start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(uri)))

    fun copy(ctx: Context, text: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("openscan", text))
        Toast.makeText(ctx, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    fun share(ctx: Context, text: String) {
        val i = Intent(Intent.ACTION_SEND)
        i.type = "text/plain"
        i.putExtra(Intent.EXTRA_TEXT, text)
        start(ctx, Intent.createChooser(i, null))
    }

    /** Whether the result has a dedicated "open" action. */
    fun canOpen(p: QrResult): Boolean =
        p.kind != QrKind.WIFI && p.kind != QrKind.BARCODE && p.kind != QrKind.TEXT

    /** The main action for each kind of content. */
    fun openPrimary(ctx: Context, p: QrResult) {
        val t = p.raw.trim()
        when (p.kind) {
            QrKind.URL, QrKind.OTP, QrKind.GEO -> view(ctx, t)
            QrKind.EMAIL -> start(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse(t)))
            QrKind.PHONE -> start(ctx, Intent(Intent.ACTION_DIAL, Uri.parse(t)))
            QrKind.SMS -> sms(ctx, t)
            QrKind.CONTACT -> addContact(ctx, t)
            QrKind.EVENT -> addEvent(ctx, t)
            else -> {}
        }
    }

    private fun sms(ctx: Context, raw: String) {
        val (num, body) = QrParser.smsParts(raw)
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(num)))
        i.putExtra("sms_body", body)
        start(ctx, i)
    }

    private fun addContact(ctx: Context, raw: String) {
        val f = QrParser.fields(raw)
        val i = Intent(ContactsContract.Intents.Insert.ACTION)
        i.type = ContactsContract.RawContacts.CONTENT_TYPE
        val name = QrParser.contactName(f)
        if (name.isNotBlank()) i.putExtra(ContactsContract.Intents.Insert.NAME, name)
        f["TEL"]?.firstOrNull()?.let { i.putExtra(ContactsContract.Intents.Insert.PHONE, it) }
        f["EMAIL"]?.firstOrNull()?.let { i.putExtra(ContactsContract.Intents.Insert.EMAIL, it) }
        f["ORG"]?.firstOrNull()?.let {
            i.putExtra(ContactsContract.Intents.Insert.COMPANY, it.replace(';', ' ').trim())
        }
        f["TITLE"]?.firstOrNull()?.let { i.putExtra(ContactsContract.Intents.Insert.JOB_TITLE, it) }
        f["ADR"]?.firstOrNull()?.let {
            i.putExtra(ContactsContract.Intents.Insert.POSTAL, it.replace(';', ' ').trim())
        }
        start(ctx, i)
    }

    private fun addEvent(ctx: Context, raw: String) {
        val f = QrParser.fields(raw)
        val i = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
        f["SUMMARY"]?.firstOrNull()?.let { i.putExtra(CalendarContract.Events.TITLE, it) }
        f["LOCATION"]?.firstOrNull()?.let { i.putExtra(CalendarContract.Events.EVENT_LOCATION, it) }
        f["DESCRIPTION"]?.firstOrNull()?.let { i.putExtra(CalendarContract.Events.DESCRIPTION, it) }
        val startRaw = f["DTSTART"]?.firstOrNull()
        val startMs = startRaw?.let { QrParser.icalTime(it) }
        val endMs = f["DTEND"]?.firstOrNull()?.let { QrParser.icalTime(it) }
        if (startMs != null) i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
        if (endMs != null) i.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
        if (startRaw != null && startRaw.trim().length == 8) {
            i.putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
        }
        start(ctx, i)
    }
}
