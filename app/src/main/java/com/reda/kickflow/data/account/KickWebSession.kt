package com.reda.kickflow.data.account

import android.webkit.CookieManager

// The kick.com page used for signing in, and the cookie jar it fills.
object KickWebSession {
    const val START_URL = "https://kick.com/"
    const val COOKIE_URL = "https://kick.com"

    // The cookie header WebView holds for kick.com (includes HttpOnly cookies).
    fun cookieHeader(): String? = runCatching {
        CookieManager.getInstance().getCookie(COOKIE_URL)
    }.getOrNull()

    // Drops every WebView cookie so a stale login can neither be picked up
    // again nor stay on the device after signing out.
    fun clearCookies(onDone: () -> Unit = {}) {
        val manager = runCatching { CookieManager.getInstance() }.getOrNull()
        if (manager == null) {
            onDone()
            return
        }
        manager.removeAllCookies { onDone() }
        manager.flush()
    }
}

// WebView's default user agent says "; wv" and "Version/4.0", which marks it
// as an embedded view. Dropping both gives the plain Chrome Mobile user agent
// of the same engine version, which Kick's own pages treat as a normal browser.
fun browserUserAgent(webViewDefault: String): String =
    webViewDefault.replace("; wv", "").replace(" Version/4.0", "")

// The same Chrome as a desktop browser, for when Kick's mobile layout does
// not show the sign-in form.
fun desktopUserAgent(webViewDefault: String): String =
    browserUserAgent(webViewDefault)
        .replace(Regex("\\(Linux; Android[^)]*\\)"), "(X11; Linux x86_64)")
        .replace(" Mobile", "")
