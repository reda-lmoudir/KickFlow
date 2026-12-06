package com.reda.kickflow.ui

import com.reda.kickflow.kick.models.ChatMessage
import com.reda.kickflow.ui.screens.MAX_LOCAL_PINS
import com.reda.kickflow.ui.screens.addLocalPin
import com.reda.kickflow.ui.screens.combinePins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatPinTest {
    private fun msg(id: String) = ChatMessage(id, "user$id", null, "text $id", id.toLongOrNull())

    @Test
    fun streamerPinComesFirstThenLocalPinsNewestFirst() {
        val pins = combinePins(msg("100"), listOf(msg("1"), msg("2")))
        assertEquals(listOf("100", "2", "1"), pins.map { it.message.id })
        assertTrue(pins[0].byStreamer)
        assertFalse(pins[1].byStreamer)
    }

    @Test
    fun noStreamerPinOnlyShowsLocalPins() {
        val pins = combinePins(null, listOf(msg("1")))
        assertEquals(listOf("1"), pins.map { it.message.id })
        assertFalse(pins.single().byStreamer)
    }

    @Test
    fun aMessagePinnedByBothIsShownOnce() {
        val pins = combinePins(msg("5"), listOf(msg("5"), msg("6")))
        assertEquals(listOf("5", "6"), pins.map { it.message.id })
        assertTrue(pins[0].byStreamer)
    }

    @Test
    fun addingTheSameMessageTwiceKeepsOnePin() {
        val once = addLocalPin(emptyList(), msg("1"))
        assertEquals(once, addLocalPin(once, msg("1")))
    }

    @Test
    fun localPinsAreCappedDroppingTheOldest() {
        var pins = emptyList<ChatMessage>()
        for (i in 1..MAX_LOCAL_PINS + 2) pins = addLocalPin(pins, msg(i.toString()))
        assertEquals(MAX_LOCAL_PINS, pins.size)
        assertEquals("3", pins.first().id)
        assertEquals((MAX_LOCAL_PINS + 2).toString(), pins.last().id)
    }
}
