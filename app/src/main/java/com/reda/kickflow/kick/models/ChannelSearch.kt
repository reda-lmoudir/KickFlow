package com.reda.kickflow.kick.models

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

data class ChannelSearchResult(
    val slug: String,
    val username: String,
    val avatarUrl: String?,
    val isLive: Boolean,
    val verified: Boolean,
)

fun Channel.toSearchResult(): ChannelSearchResult = ChannelSearchResult(
    slug = slug,
    username = username,
    avatarUrl = avatarUrl,
    isLive = live != null,
    verified = verified,
)

private val resultListKeys = listOf("channels", "data", "hits", "results")

// Kick's search endpoint is undocumented, so field names are read leniently
// and entries without a slug (or banned ones) are dropped instead of failing.
fun parseChannelSearch(root: JsonElement): List<ChannelSearchResult> {
    val items: JsonArray = when (root) {
        is JsonArray -> root
        is JsonObject -> resultListKeys.firstNotNullOfOrNull { root[it] as? JsonArray } ?: JsonArray(emptyList())
        else -> JsonArray(emptyList())
    }
    return items.mapNotNull { it.toSearchResult() }.distinctBy { it.slug }
}

private fun JsonElement.toSearchResult(): ChannelSearchResult? {
    val outer = this as? JsonObject ?: return null
    val obj = outer["document"] as? JsonObject ?: outer
    val user = obj["user"] as? JsonObject
    val livestream = obj["livestream"] as? JsonObject

    if (obj.flag("is_banned", "isBanned") == true) return null
    val slug = obj.text("slug", "channel_slug", "channelSlug") ?: return null

    return ChannelSearchResult(
        slug = slug,
        username = obj.text("username", "name", "displayName") ?: user?.text("username") ?: slug,
        avatarUrl = obj.text("profile_pic", "profilePic", "profile_picture", "avatar")
            ?: user?.text("profile_pic", "profilePic"),
        isLive = obj.flag("isLive", "is_live")
            ?: livestream?.flag("is_live", "isLive")
            ?: (livestream != null),
        verified = obj.flag("verified", "is_verified", "isVerified") ?: (obj["verified"] is JsonObject),
    )
}

private fun JsonObject.text(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
}

private fun JsonObject.flag(vararg keys: String): Boolean? = keys.firstNotNullOfOrNull { key ->
    (this[key] as? JsonPrimitive)?.booleanOrNull
}
