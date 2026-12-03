package org.openscan.qr

import android.net.Uri

/** Local URL hygiene: tracking-parameter stripping and warnings. No network involved. */
object UrlTools {
    private val tracking = Regex("^(utm_.*|fbclid|gclid|si|ref|igshid)$", RegexOption.IGNORE_CASE)
    private val shorteners = setOf("bit.ly", "tinyurl.com", "t.co", "goo.gl", "ow.ly", "is.gd")

    /** Returns the URL without tracking query parameters (or the same string if there are none). */
    fun clean(url: String): String {
        return try {
            val u = Uri.parse(url)
            val names = u.queryParameterNames
            if (names.none { tracking.matches(it) }) {
                url
            } else {
                val b = u.buildUpon().clearQuery()
                for (n in names) {
                    if (!tracking.matches(n)) {
                        for (v in u.getQueryParameters(n)) b.appendQueryParameter(n, v)
                    }
                }
                b.build().toString()
            }
        } catch (e: Exception) {
            url
        }
    }

    /** String resource ids of the warnings that apply to this URL. */
    fun warnings(url: String): List<Int> {
        val out = ArrayList<Int>()
        val t = url.trim()
        if (t.startsWith("http://", ignoreCase = true)) out.add(R.string.warn_http)
        val host = try {
            Uri.parse(t).host?.lowercase() ?: ""
        } catch (e: Exception) {
            ""
        }
        if (shorteners.any { host == it || host.endsWith(".$it") }) out.add(R.string.warn_short)
        if (host.split('.').any { it.startsWith("xn--") }) out.add(R.string.warn_puny)
        return out
    }
}
