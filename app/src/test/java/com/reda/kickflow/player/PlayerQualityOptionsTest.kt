package com.reda.kickflow.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerQualityOptionsTest {

    private fun group(vararg formats: Format): Tracks.Group =
        Tracks.Group(
            TrackGroup(*formats),
            false,
            IntArray(formats.size) { C.FORMAT_HANDLED },
            BooleanArray(formats.size) { false },
        )

    private fun videoFormat(height: Int, frameRate: Float): Format =
        Format.Builder()
            .setSampleMimeType(MimeTypes.VIDEO_H264)
            .setHeight(height)
            .setFrameRate(frameRate)
            .build()

    private fun audioFormat(): Format =
        Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC).build()

    @Test
    fun renditionsSortedHighestFirstAndDedupedByLabel() {
        val tracks = Tracks(
            listOf(
                group(videoFormat(720, 60f), videoFormat(720, 60f)),
                group(videoFormat(1080, 60f)),
                group(videoFormat(480, 30f)),
            ),
        )
        val qualities = qualitiesFromTracks(tracks)
        assertEquals(listOf("1080p60", "720p60", "480p"), qualities.map { it.label })
    }

    @Test
    fun zeroHeightFormatsAreSkipped() {
        val tracks = Tracks(listOf(group(videoFormat(0, 0f))))
        assertEquals(emptyList<VideoQuality>(), qualitiesFromTracks(tracks))
    }

    @Test
    fun audioGroupsAreIgnored() {
        val tracks = Tracks(listOf(group(audioFormat())))
        assertEquals(emptyList<VideoQuality>(), qualitiesFromTracks(tracks))
    }

    @Test
    fun emptyTracksGiveNoQualities() {
        assertEquals(emptyList<VideoQuality>(), qualitiesFromTracks(Tracks(emptyList())))
    }
}
