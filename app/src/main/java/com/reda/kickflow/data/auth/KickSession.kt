package com.reda.kickflow.data.auth

import java.net.URLDecoder
import kotlinx.serialization.Serializable

// A signed-in Kick web session, captured from the login WebView.
//
// token        – the value of Kick's `session_token` cookie, URL-decoded; sent as
//                `Authorization: Bearer <token>` (this is what kick.com itself does).
// cookieHeader – every kick.com cookie at the moment of login, ready to be sent as
//                the `Cookie` header (Cloudflare's clearance cookie is part of it).
// userAgent    – the WebView's User-Agent; Cloudflare ties its clearance cookie to
//                it, so API calls must present the same one.
@Serializable
data class KickSession(
    val token: String,
    val cookieHeader: String,
    val userAgent: String,
    val username: String? = null,
    val avatarUrl: String? = null,
)

private const val SESSION_COOKIE = "session_token"
private const val XSRF_COOKIE = "XSRF-TOKEN"

// Splits a raw `Cookie` header ("a=1; b=2") into name -> raw value.
fun parseCookieHeader(header: String): Map<String, String> =
    header.split(';')
        .mapNotNull { part ->
            val trimmed = part.trim()
            val index = trimmed.indexOf('=')
            if (index <= 0) null else trimmed.substring(0, index).trim() to trimmed.substring(index + 1).trim()
        }
        .toMap()

private fun String.urlDecoded(): String = runCatching { URLDecoder.decode(this, "UTF-8") }.getOrDefault(this)

// The bearer token inside a cookie header, or null when the user is not signed in
// (an anonymous visitor has no `session_token` cookie).
fun sessionTokenFromCookies(cookieHeader: String): String? =
    parseCookieHeader(cookieHeader)[SESSION_COOKIE]
        ?.urlDecoded()
        ?.takeIf { it.isNotBlank() }

// Laravel-style anti-forgery token, sent back as X-XSRF-TOKEN when present.
fun xsrfTokenFromCookies(cookieHeader: String): String? =
    parseCookieHeader(cookieHeader)[XSRF_COOKIE]
        ?.urlDecoded()
        ?.takeIf { it.isNotBlank() }
