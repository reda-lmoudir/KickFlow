package com.reda.kickflow.data.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionTokenTest {

    @Test
    fun extractsAndDecodesTheSessionCookie() {
        val header = "XSRF-TOKEN=abc; session_token=123%7CAbCdEf; kick_session=zzz"
        assertEquals("123|AbCdEf", extractSessionToken(header))
    }

    @Test
    fun missingOrBlankCookieIsNull() {
        assertNull(extractSessionToken(null))
        assertNull(extractSessionToken(""))
        assertNull(extractSessionToken("kick_session=zzz; other=1"))
    }

    @Test
    fun cookieWithALongerNameIsNotTheSessionCookie() {
        assertNull(extractSessionToken("not_session_token=abc"))
    }

    @Test
    fun pastedBareTokenIsKept() {
        assertEquals("123|AbCdEf", parseSessionTokenInput("  123|AbCdEf \n"))
    }

    @Test
    fun pastedEncodedValueIsDecoded() {
        assertEquals("123|AbCdEf", parseSessionTokenInput("123%7CAbCdEf"))
    }

    @Test
    fun pastedBearerPrefixIsRemoved() {
        assertEquals("123|AbCdEf", parseSessionTokenInput("Bearer 123|AbCdEf"))
    }

    @Test
    fun pastedCookiePairOrWholeHeaderWorks() {
        assertEquals("123|AbCdEf", parseSessionTokenInput("session_token=123%7CAbCdEf"))
        assertEquals(
            "123|AbCdEf",
            parseSessionTokenInput("a=b; session_token=123%7CAbCdEf; c=d"),
        )
    }

    @Test
    fun quotesAroundThePastedValueAreIgnored() {
        assertEquals("123|AbCdEf", parseSessionTokenInput("\"123%7CAbCdEf\""))
    }

    @Test
    fun plusStaysAPlus() {
        assertEquals("12+3|x", parseSessionTokenInput("12+3%7Cx"))
    }

    @Test
    fun emptyOrSpacedInputIsNotAToken() {
        assertNull(parseSessionTokenInput(""))
        assertNull(parseSessionTokenInput("   "))
        assertNull(parseSessionTokenInput("two words"))
        assertNull(parseSessionTokenInput("a=b; c=d"))
    }

    @Test
    fun webViewUserAgentBecomesPlainChrome() {
        val webView = "Mozilla/5.0 (Linux; Android 14; Pixel 7 Build/UP1A.231005.007; wv) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0.6778.39 Mobile Safari/537.36"
        assertEquals(
            "Mozilla/5.0 (Linux; Android 14; Pixel 7 Build/UP1A.231005.007) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.39 Mobile Safari/537.36",
            browserUserAgent(webView),
        )
        assertEquals(
            "Mozilla/5.0 (X11; Linux x86_64) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.39 Safari/537.36",
            desktopUserAgent(webView),
        )
    }
}
