package com.reda.kickflow.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KickSessionTest {

    @Test
    fun cookieHeaderIsSplitIntoNamesAndValues() {
        val cookies = parseCookieHeader("a=1; b=two=2;  c=3 ;broken; =x")
        assertEquals(mapOf("a" to "1", "b" to "two=2", "c" to "3"), cookies)
    }

    @Test
    fun sessionTokenIsUrlDecoded() {
        val header = "kick_session=zzz; session_token=12345%7CabcDEF; XSRF-TOKEN=x"
        assertEquals("12345|abcDEF", sessionTokenFromCookies(header))
    }

    @Test
    fun anonymousVisitorHasNoSessionToken() {
        assertNull(sessionTokenFromCookies("kick_session=zzz; XSRF-TOKEN=x"))
        assertNull(sessionTokenFromCookies(""))
        assertNull(sessionTokenFromCookies("session_token="))
    }

    @Test
    fun xsrfTokenIsUrlDecoded() {
        assertEquals("a=b", xsrfTokenFromCookies("XSRF-TOKEN=a%3Db; other=1"))
        assertNull(xsrfTokenFromCookies("other=1"))
    }
}

class BrowserUserAgentTest {
    @Test
    fun webViewMarkersAreRemoved() {
        val webView = "Mozilla/5.0 (Linux; Android 13; SM-A135F Build/TP1A; wv) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Version/4.0 Chrome/120.0.0.0 Mobile Safari/537.36"
        assertEquals(
            "Mozilla/5.0 (Linux; Android 13; SM-A135F Build/TP1A) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36",
            browserUserAgent(webView),
        )
    }

    @Test
    fun aPlainBrowserAgentIsLeftAlone() {
        val chrome = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36"
        assertEquals(chrome, browserUserAgent(chrome))
    }
}
