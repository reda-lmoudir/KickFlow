package com.reda.kickflow.ui

import com.reda.kickflow.player.PlayerItem
import com.reda.kickflow.ui.screens.formatUptime
import com.reda.kickflow.ui.screens.shareUrlFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoInfoPanelTest {

    @Test
    fun uptimeToTheMinute() {
        assertEquals("0m", formatUptime(0))
        assertEquals("0m", formatUptime(59_000))
        assertEquals("45m", formatUptime(45 * 60_000L))
        assertEquals("1h 0m", formatUptime(60 * 60_000L))
        assertEquals("2h 13m", formatUptime((2 * 60 + 13) * 60_000L))
        assertEquals("0m", formatUptime(-5_000))
    }

    @Test
    fun shareLinkIsTheChannelPage() {
        val item = PlayerItem(
            slug = "xqc", title = "t", streamerName = "xQc", thumbnailUrl = null,
            channelSlug = "xqc",
        )
        assertEquals("https://kick.com/xqc", shareUrlFor(item))
        assertNull(shareUrlFor(item.copy(channelSlug = null)))
        assertNull(shareUrlFor(item.copy(channelSlug = " ")))
    }
}
