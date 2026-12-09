package com.reda.kickflow.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import com.reda.kickflow.R
import com.reda.kickflow.kick.models.ChatMessage
import com.reda.kickflow.ui.screens.ChatUiState
import com.reda.kickflow.ui.screens.PinnedChatMessage

// Chat content is split into renderable pieces: plain text, 7TV emotes (exact
// word matches against the loaded emote set, shown as images), Kick native
// emotes ([emote:id:name] tokens, shown as images from Kick's emote CDN with
// the name as a fallback), links and @mentions.
sealed interface ChatSegment {
    data class Text(val text: String) : ChatSegment
    data class Emote(val name: String, val imageUrl: String) : ChatSegment
    data class NativeEmote(val name: String, val id: String = "") : ChatSegment
    data class Link(val text: String, val url: String) : ChatSegment
    data class Mention(val text: String) : ChatSegment
}

private val nativeEmoteRegex = Regex("""\[emote:(\d+):([^\]]+)\]""")
private val linkRegex = Regex("""^(https?://|www\.)\S+""", RegexOption.IGNORE_CASE)

// Kick's own emote CDN: the image of a native emote by id.
fun kickEmoteUrl(id: String): String = "https://files.kick.com/emotes/$id/fullsize"

fun tokenizeChatContent(content: String, emotes: Map<String, String>): List<ChatSegment> {
    val segments = mutableListOf<ChatSegment>()
    var cursor = 0
    for (match in nativeEmoteRegex.findAll(content)) {
        if (match.range.first > cursor) {
            segments += tokenizeWords(content.substring(cursor, match.range.first), emotes)
        }
        segments += ChatSegment.NativeEmote(name = match.groupValues[2], id = match.groupValues[1])
        cursor = match.range.last + 1
    }
    if (cursor < content.length) {
        segments += tokenizeWords(content.substring(cursor), emotes)
    }
    return segments
}

private fun tokenizeWords(text: String, emotes: Map<String, String>): List<ChatSegment> {
    val segments = mutableListOf<ChatSegment>()
    text.split(' ').forEachIndexed { index, word ->
        if (index > 0) segments += ChatSegment.Text(" ")
        if (word.isEmpty()) return@forEachIndexed
        val url = emotes[word]
        segments += when {
            url != null -> ChatSegment.Emote(word, url)
            linkRegex.containsMatchIn(word) -> ChatSegment.Link(
                text = word,
                url = if (word.startsWith("www.", ignoreCase = true)) "https://$word" else word,
            )
            word.length > 1 && word[0] == '@' -> ChatSegment.Mention(word)
            else -> ChatSegment.Text(word)
        }
    }
    return segments
}

// True when the text is nothing but emoji (and joiners/selectors/spaces).
fun isEmojiOnly(text: String): Boolean {
    val trimmed = text.filterNot { it.isWhitespace() }
    if (trimmed.isEmpty()) return false
    var i = 0
    while (i < trimmed.length) {
        val cp = trimmed.codePointAt(i)
        i += Character.charCount(cp)
        val emoji = cp >= 0x1F000 ||
            cp in 0x2190..0x21FF || cp in 0x2300..0x23FF || cp in 0x2460..0x24FF ||
            cp in 0x25A0..0x27BF || cp in 0x2900..0x297F || cp in 0x2B00..0x2BFF ||
            cp in 0xFE00..0xFE0F || cp == 0x200D || cp == 0x20E3 ||
            cp == 0xA9 || cp == 0xAE || cp == 0x203C || cp == 0x2049
        if (!emoji) return false
    }
    return true
}

// A message made only of emotes and/or emoji is drawn larger ("jumbo").
fun isJumboChat(segments: List<ChatSegment>): Boolean {
    val visible = segments.filterNot { it is ChatSegment.Text && it.text.isBlank() }
    if (visible.isEmpty() || visible.size > 6) return false
    return visible.all {
        it is ChatSegment.Emote ||
            it is ChatSegment.NativeEmote ||
            (it is ChatSegment.Text && isEmojiOnly(it.text))
    }
}

// Compact emoji for the badges Kick sends, most important first; at most three.
private val badgeOrder = listOf(
    "broadcaster" to "🎥",
    "moderator" to "🛡️",
    "vip" to "💎",
    "og" to "🏅",
    "founder" to "🏆",
    "verified" to "✅",
    "sub_gifter" to "🎁",
    "subscriber" to "⭐",
)

fun chatBadgeEmojis(badges: List<String>): String =
    badgeOrder.filter { (type, _) -> type in badges }.take(3).joinToString("") { it.second }

fun chatUsernameColor(hex: String?): Color? = try {
    hex?.let { Color(android.graphics.Color.parseColor(it)) }
} catch (_: IllegalArgumentException) {
    null
}

@Composable
fun ChatPanel(
    chatState: ChatUiState,
    onRetryChat: () -> Unit,
    modifier: Modifier = Modifier,
    isReplay: Boolean = false,
    // True while the messages on screen come from the device (a downloaded
    // VOD's stored replay chat) instead of the network.
    isOfflineChat: Boolean = false,
    // True while the video is still loading: only the header shows, so the
    // chat does not compete with the player for attention.
    hold: Boolean = false,
    // Pinned messages (the streamer's first, then the viewer's own) and the
    // callbacks behind the long-press menu.
    pinned: List<PinnedChatMessage> = emptyList(),
    onPinMessage: (ChatMessage) -> Unit = {},
    onUnpinMessage: (String) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    if (isReplay) R.string.chat_replay_title else R.string.chat_title,
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            if (isOfflineChat) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.chat_offline),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(4.dp),
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        HorizontalDivider()
        if (!hold && chatState is ChatUiState.Ready && pinned.isNotEmpty()) {
            PinnedMessagesBar(
                pinned = pinned,
                emotes = chatState.emotes,
                onUnpin = onUnpinMessage,
            )
            HorizontalDivider()
        }
        if (!hold) when (chatState) {
            ChatUiState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.padding(16.dp))
            }

            ChatUiState.Unavailable -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.chat_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onRetryChat) {
                        Text(text = stringResource(R.string.retry))
                    }
                }
            }

            is ChatUiState.Ready -> {
                if (chatState.messages.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.chat_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val listState = rememberLazyListState()
                    val scope = rememberCoroutineScope()
                    val pinnedIds = remember(pinned) { pinned.mapTo(HashSet()) { it.message.id } }
                    // Follow the newest message until the user scrolls away
                    // from the bottom, and again once they scroll back. The
                    // decision is taken when a scroll ends, never from a list
                    // that just grew — a burst of messages must not read as
                    // "scrolled up". It also scrolls to the bottom on first
                    // show, instead of opening on the oldest message.
                    var following by remember { mutableStateOf(true) }
                    LaunchedEffect(listState) {
                        // The first value is just the idle state before anything
                        // has been laid out: only real scrolls decide.
                        snapshotFlow { listState.isScrollInProgress }.drop(1).collect { scrolling ->
                            if (!scrolling) following = !listState.canScrollForward
                        }
                    }
                    // Keyed on the newest id as well as the size: the list is
                    // capped, so once full its size stops changing. Guarded:
                    // the list can shrink (replay seek-back) mid-scroll.
                    LaunchedEffect(chatState.messages.lastOrNull()?.id, chatState.messages.size) {
                        val count = chatState.messages.size
                        if (count == 0 || !following) return@LaunchedEffect
                        runCatching { listState.scrollToItem(count - 1) }
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(chatState.messages, key = { it.id }) { message ->
                                ChatMessageRow(
                                    message = message,
                                    emotes = chatState.emotes,
                                    isPinned = message.id in pinnedIds,
                                    onPin = { onPinMessage(message) },
                                    onUnpin = { onUnpinMessage(message.id) },
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                        // Shown once the viewer has scrolled up: one tap to
                        // get back to the live edge.
                        if (!following) {
                            FilledTonalButton(
                                onClick = {
                                    following = true
                                    scope.launch {
                                        runCatching {
                                            listState.scrollToItem(chatState.messages.lastIndex)
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 8.dp)
                                    .height(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.chat_jump_latest),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// The pinned strip above the messages: the first pin (2 lines at most), with
// a tap to expand when there are more. Each pin has its own close button.
@Composable
private fun PinnedMessagesBar(
    pinned: List<PinnedChatMessage>,
    emotes: Map<String, String>,
    onUnpin: (String) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shown = if (expanded) pinned else pinned.take(1)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .animateContentSize()
                .clickable(enabled = pinned.size > 1) { expanded = !expanded }
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        ) {
            shown.forEach { pin ->
                key(pin.message.id) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    if (pin.byStreamer) R.string.chat_pinned_by_streamer
                                    else R.string.chat_pinned_by_you,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            ChatMessageText(
                                message = pin.message,
                                emotes = emotes,
                                maxLines = if (expanded) 8 else 2,
                            )
                        }
                        IconButton(
                            onClick = { onUnpin(pin.message.id) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.chat_unpin),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
            if (pinned.size > 1) {
                Text(
                    text = if (expanded) {
                        stringResource(R.string.chat_pins_show_less)
                    } else {
                        stringResource(R.string.chat_pins_more, pinned.size - 1)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, top = 2.dp),
                )
            }
        }
    }
}

// One chat line. Long-press opens the menu: pin / unpin and copy.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageRow(
    message: ChatMessage,
    emotes: Map<String, String>,
    isPinned: Boolean,
    onPin: () -> Unit,
    onUnpin: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    Box(modifier = Modifier.fillMaxWidth()) {
        ChatMessageText(
            message = message,
            emotes = emotes,
            showReply = true,
            modifier = Modifier.combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                },
            ),
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(if (isPinned) R.string.chat_unpin else R.string.chat_pin),
                    )
                },
                leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    if (isPinned) onUnpin() else onPin()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.chat_copy)) },
                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    clipboard.setText(AnnotatedString("${message.username}: ${message.content}"))
                },
            )
        }
    }
}

// The rendered message: badges, coloured name, reply context, then the text
// with emote images, links and mentions. Emote-only / emoji-only messages are
// drawn larger.
@Composable
private fun ChatMessageText(
    message: ChatMessage,
    emotes: Map<String, String>,
    modifier: Modifier = Modifier,
    showReply: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
) {
    val segments = remember(message.content, emotes) {
        tokenizeChatContent(message.content, emotes)
    }
    val jumbo = remember(segments) { isJumboChat(segments) }
    val emoteSize: TextUnit = if (jumbo) 32.sp else 22.sp
    val inlineContent = remember(segments, emoteSize) {
        segments.mapIndexedNotNull { index, segment ->
            when (segment) {
                is ChatSegment.Emote -> "emote-$index" to InlineTextContent(
                    Placeholder(emoteSize, emoteSize, PlaceholderVerticalAlign.Center),
                ) {
                    AsyncImage(
                        model = segment.imageUrl,
                        contentDescription = segment.name,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                is ChatSegment.NativeEmote -> if (segment.id.isBlank()) {
                    null
                } else {
                    "emote-$index" to InlineTextContent(
                        Placeholder(emoteSize, emoteSize, PlaceholderVerticalAlign.Center),
                    ) {
                        SubcomposeAsyncImage(
                            model = kickEmoteUrl(segment.id),
                            contentDescription = segment.name,
                            modifier = Modifier.fillMaxSize(),
                            error = { NativeEmoteFallback(segment.name) },
                        )
                    }
                }

                else -> null
            }
        }.toMap()
    }
    val linkColor = MaterialTheme.colorScheme.primary
    val badges = remember(message.badges) { chatBadgeEmojis(message.badges) }
    val annotated = remember(segments, linkColor, badges, jumbo, message.username, message.colorHex) {
        buildAnnotatedString {
            if (badges.isNotEmpty()) append("$badges ")
            withStyle(
                SpanStyle(
                    fontWeight = FontWeight.Bold,
                    color = chatUsernameColor(message.colorHex) ?: Color.Unspecified,
                ),
            ) {
                append(message.username)
            }
            append(": ")
            segments.forEachIndexed { index, segment ->
                when (segment) {
                    is ChatSegment.Text -> if (jumbo && segment.text.isNotBlank()) {
                        withStyle(SpanStyle(fontSize = 24.sp)) { append(segment.text) }
                    } else {
                        append(segment.text)
                    }

                    is ChatSegment.NativeEmote ->
                        if (segment.id.isBlank()) {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(segment.name) }
                        } else {
                            appendInlineContent("emote-$index", segment.name)
                        }

                    is ChatSegment.Emote -> appendInlineContent("emote-$index", segment.name)
                    is ChatSegment.Mention ->
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = linkColor)) {
                            append(segment.text)
                        }

                    is ChatSegment.Link -> withLink(
                        LinkAnnotation.Url(
                            url = segment.url,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    textDecoration = TextDecoration.Underline,
                                ),
                            ),
                        ),
                    ) {
                        append(segment.text)
                    }
                }
            }
        }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        if (showReply && message.replyToUsername != null && message.replyToContent != null) {
            Text(
                text = stringResource(
                    R.string.chat_reply_to,
                    message.replyToUsername,
                    message.replyToContent,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = annotated,
            inlineContent = inlineContent,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// Shown in place of a native emote whose image could not be loaded.
@Composable
private fun NativeEmoteFallback(name: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name,
            fontSize = 8.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
