package com.reda.kickflow.data.account

import java.net.URLDecoder

private const val COOKIE_NAME = "session_token"

// kick.com keeps the viewer's session in the "session_token" cookie
// (URL-encoded, e.g. 123%7Cabc...) and sends it back as a bearer token.
// Reads it out of a Cookie header such as the one WebView's CookieManager
// returns; null when the cookie is not there (not signed in yet).
fun extractSessionToken(cookieHeader: String?): String? {
    if (cookieHeader.isNullOrBlank()) return null
    for (part in cookieHeader.split(';')) {
        val cookie = part.trim()
        if (cookie.startsWith("$COOKIE_NAME=")) {
            return decodeToken(cookie.removePrefix("$COOKIE_NAME="))
        }
    }
    return null
}

// What the user pastes by hand: the bare token, the URL-encoded cookie value,
// "Bearer <token>", "session_token=<value>", or a whole Cookie header.
fun parseSessionTokenInput(input: String): String? {
    var text = input.trim().trim('"', '\'')
    if (text.isEmpty()) return null
    if (text.startsWith("Bearer ", ignoreCase = true)) text = text.substring(7).trim()
    if (text.contains("$COOKIE_NAME=")) {
        return extractSessionToken(text)
    }
    return decodeToken(text)
}

// Only %XX escapes are decoded ('+' stays a plus); a token never has spaces.
private fun decodeToken(raw: String): String? {
    val value = raw.trim().trim('"')
    val decoded = runCatching { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }
        .getOrDefault(value)
    return decoded.takeIf { it.isNotEmpty() && it.none(Char::isWhitespace) }
}
