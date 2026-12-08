package com.reda.kickflow.kick.models

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull

// One channel the signed-in Kick account follows.
// isLive is null when Kick's answer did not say (the app then asks the
// channel endpoint); the other live fields are only meaningful when live.
data class AccountFollowedChannel(
    val slug: String,
    val username: String,
    val avatarUrl: String?,
    val channelId: Long?,
    val isLive: Boolean?,
    val title: String?,
    val categoryName: String?,
    val viewerCount: Long?,
)

data class AccountFollowedPage(
    val channels: List<AccountFollowedChannel>,
    val nextCursor: String?,
)

data class AccountUser(
    val username: String?,
    val avatarUrl: String?,
)

private val listKeys = listOf("channels", "data", "followed", "results")
private val cursorKeys = listOf("nextCursor", "next_cursor", "cursor")

// Kick's followed-channels endpoint is undocumented and its shape has varied
// (a bare array, or an object wrapping the list), so everything is read
// leniently: unknown shapes give an empty page instead of an exception, and
// entries without a slug are skipped.
fun parseAccountFollowed(root: JsonElement): AccountFollowedPage {
    val items: JsonArray = when (root) {
        is JsonArray -> root
        is JsonObject -> findList(root) ?: JsonArray(emptyList())
        else -> JsonArray(emptyList())
    }
    val cursor = (root as? JsonObject)?.let { obj ->
        cursorKeys.firstNotNullOfOrNull { key ->
            (obj[key] as? JsonPrimitive)
                ?.takeIf { it !is JsonNull }
                ?.content
                ?.takeIf { it.isNotBlank() }
        }
    }
    return AccountFollowedPage(
        channels = items.mapNotNull { it.toAccountChannel() }.distinctBy { it.slug.lowercase() },
        nextCursor = cursor,
    )
}

private fun findList(obj: JsonObject): JsonArray? {
    for (key in listKeys) {
        when (val value = obj[key]) {
            is JsonArray -> return value
            is JsonObject -> findList(value)?.let { return it }
            else -> Unit
        }
    }
    return null
}

private fun JsonElement.toAccountChannel(): AccountFollowedChannel? {
    val obj = this as? JsonObject ?: return null
    // Some shapes nest the channel ({"channel": {...}, "livestream": {...}}).
    val channel = obj["channel"] as? JsonObject
    val user = (obj["user"] as? JsonObject) ?: (channel?.get("user") as? JsonObject)
    val slug = obj.text("channel_slug", "slug", "channelSlug") ?: channel?.text("slug") ?: return null

    val livestreamElement = obj["livestream"] ?: channel?.get("livestream")
    val livestream = livestreamElement as? JsonObject
    val isLive = obj.flag("is_live", "isLive")
        ?: livestream?.flag("is_live", "isLive")
        ?: when {
            livestream != null -> true
            livestreamElement is JsonNull -> false
            else -> null
        }

    val category = (obj["category"] as? JsonObject)
        ?: (livestream?.get("category") as? JsonObject)
    val firstCategory = ((livestream?.get("categories") ?: obj["categories"]) as? JsonArray)
        ?.firstOrNull() as? JsonObject

    return AccountFollowedChannel(
        slug = slug,
        username = obj.text("user_username", "username", "display_name")
            ?: user?.text("username")
            ?: slug,
        avatarUrl = obj.text("profile_picture", "profile_pic", "profilePic", "avatar")
            ?: user?.text("profile_pic", "profilePic", "profile_picture"),
        channelId = obj.number("channel_id", "channelId")
            ?: channel?.number("id")
            ?: obj.number("id"),
        isLive = isLive,
        title = obj.text("session_title", "stream_title")
            ?: livestream?.text("session_title", "stream_title"),
        categoryName = obj.text("category_name", "categoryName")
            ?: category?.text("name")
            ?: firstCategory?.text("name"),
        viewerCount = obj.number("viewer_count", "viewers", "viewerCount")
            ?: livestream?.number("viewer_count", "viewers"),
    )
}

// GET /api/v1/user — only used to show who is signed in.
fun parseAccountUser(root: JsonElement): AccountUser {
    val obj = root as? JsonObject ?: return AccountUser(null, null)
    val streamer = obj["streamer_channel"] as? JsonObject
    return AccountUser(
        username = obj.text("username", "name"),
        avatarUrl = obj.text("profile_pic", "profilepic", "profile_picture", "avatar")
            ?: streamer?.text("profile_pic", "profilepic"),
    )
}

private fun JsonObject.text(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
}

private fun JsonObject.flag(vararg keys: String): Boolean? = keys.firstNotNullOfOrNull { key ->
    (this[key] as? JsonPrimitive)?.booleanOrNull
}

private fun JsonObject.number(vararg keys: String): Long? = keys.firstNotNullOfOrNull { key ->
    (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.longOrNull
}
