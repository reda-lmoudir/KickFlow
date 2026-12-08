package com.reda.kickflow.data.auth

import android.webkit.CookieManager
import android.webkit.WebStorage

// The login WebView keeps its own cookies. The session is copied into the
// encrypted store at login, so the WebView's copy is wiped right after (and on
// sign-out) — otherwise it would keep the account signed in on the Kick page
// after the user signs out of the app. WebView may be missing or unusable
// (e.g. in unit tests), which must never crash the app.
fun clearWebViewSession() {
    runCatching {
        CookieManager.getInstance().apply {
            removeAllCookies(null)
            flush()
        }
        WebStorage.getInstance().deleteAllData()
    }
}

// The login WebView presents itself as a regular mobile Chrome. The stock
// WebView user agent carries two markers ("; wv" and "Version/4.0") that
// Kick's bot checks and sign-in providers such as Google treat differently.
fun browserUserAgent(webViewUserAgent: String): String =
    webViewUserAgent.replace("; wv", "").replace(" Version/4.0", "")
