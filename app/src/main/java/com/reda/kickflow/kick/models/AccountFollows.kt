package com.reda.kickflow.kick.models

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

// A channel the signed-in Kick account follows, from
// kick.com/api/v2/channels/followed.
data class AccountFollow(
    val slug: String,
    val name: String,
    val avatarUrl: String?,
    val isLive: Boolean,
    val title: String?,
    val categoryName: String?,
    val viewerCount: Long,
)

data class AccountFollowsPage(
    val channels: List<AccountFollow>,
    val nextCursor: Long?,
)

private val listKeys = listOf("channels", "data")

// The endpoint is undocumented, so fields are read leniently and entries
// without a slug are dropped instead of failing the whole list.
fun parseAccountFollows(root: JsonElement): AccountFollowsPage {
    val items: JsonArray = when (root) {
        is JsonArray -> root
        is JsonObject -> listKeys.firstNotNullOfOrNull { root[it] as? JsonArray } ?: JsonArray(emptyList())
        else -> JsonArray(emptyList())
    }
    val cursor = (root as? JsonObject)?.long("nextCursor", "next_cursor")
    return AccountFollowsPage(
        channels = items.mapNotNull { it.toAccountFollow() },
        nextCursor = cursor,
    )
}

private fun JsonElement.toAccountFollow(): AccountFollow? {
    val obj = this as? JsonObject ?: return null
    val slug = obj.string("channel_slug", "slug") ?: return null
    return AccountFollow(
        slug = slug,
        name = obj.string("user_username", "username") ?: slug,
        avatarUrl = obj.string("profile_picture", "profile_pic"),
        isLive = obj.bool("is_live") ?: false,
        title = obj.string("session_title", "title"),
        categoryName = obj.string("category_name"),
        viewerCount = obj.long("viewer_count") ?: 0L,
    )
}

private fun JsonObject.string(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
    (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
}

private fun JsonObject.long(vararg keys: String): Long? = keys.firstNotNullOfOrNull { key ->
    (this[key] as? JsonPrimitive)?.longOrNull
}

private fun JsonObject.bool(vararg keys: String): Boolean? = keys.firstNotNullOfOrNull { key ->
    (this[key] as? JsonPrimitive)?.booleanOrNull
}
