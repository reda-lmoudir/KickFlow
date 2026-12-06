package com.reda.kickflow.offline

import androidx.media3.exoplayer.offline.Download
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineModelsTest {

    private val master = """
        #EXTM3U
        #EXT-X-MEDIA:TYPE=VIDEO,GROUP-ID="chunked",NAME="1080p60 (source)",AUTOSELECT=YES,DEFAULT=YES
        #EXT-X-STREAM-INF:BANDWIDTH=8000000,RESOLUTION=1920x1080,CODECS="avc1.64002A,mp4a.40.2",VIDEO="chunked",FRAME-RATE=60.000
        1080p60/playlist.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720,CODECS="avc1.4D401F,mp4a.40.2",FRAME-RATE=30.000
        720p30/playlist.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=128000,CODECS="mp4a.40.2"
        audio_only/playlist.m3u8
    """.trimIndent()

    private val base = "https://example.com/vod/master.m3u8"

    @Test
    fun parsesVariantsWithResolvedUrls() {
        val variants = parseHlsVariants(master, base)
        assertEquals(3, variants.size)
        assertEquals("https://example.com/vod/1080p60/playlist.m3u8", variants[0].url)
        assertEquals(1080, variants[0].height)
        assertEquals(8_000_000L, variants[0].bandwidth)
        assertEquals(60.0, variants[0].frameRate!!, 0.001)
        assertEquals(720, variants[1].height)
        // The audio-only variant has no resolution.
        assertEquals(0, variants[2].height)
    }

    @Test
    fun absoluteVariantUrlsAreKept() {
        val playlist = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1,RESOLUTION=640x360\nhttps://cdn.example.org/a/360.m3u8"
        assertEquals(
            "https://cdn.example.org/a/360.m3u8",
            parseHlsVariants(playlist, base).single().url,
        )
    }

    @Test
    fun mediaPlaylistHasNoVariants() {
        val media = "#EXTM3U\n#EXT-X-TARGETDURATION:10\n#EXTINF:10.0,\nseg0.ts\n#EXT-X-ENDLIST"
        assertTrue(parseHlsVariants(media, base).isEmpty())
    }

    @Test
    fun qualitiesAreBestFirstWithoutAudioOnlyAndWithSizeEstimate() {
        val qualities = downloadQualities(parseHlsVariants(master, base), base, durationMs = 3_600_000)
        assertEquals(listOf("1080p60", "720p"), qualities.map { it.label })
        assertEquals(3_600_000_000L, qualities[0].estimatedBytes)
        assertEquals("https://example.com/vod/720p30/playlist.m3u8", qualities[1].url)
    }

    @Test
    fun noEstimateWithoutDuration() {
        val qualities = downloadQualities(parseHlsVariants(master, base), base, durationMs = 0)
        assertTrue(qualities.all { it.estimatedBytes == 0L })
    }

    @Test
    fun withoutVideoVariantsTheOriginalIsTheOnlyChoice() {
        val qualities = downloadQualities(emptyList(), "https://x/clip.mp4", 1000)
        assertEquals(1, qualities.size)
        assertEquals("Original", qualities[0].label)
        assertEquals("https://x/clip.mp4", qualities[0].url)
    }

    @Test
    fun sameHeightKeepsTheHighestBandwidth() {
        val variants = listOf(
            HlsVariant("a", 1_000_000, 720, 30.0),
            HlsVariant("b", 2_000_000, 720, 30.0),
        )
        val qualities = downloadQualities(variants, "o", 0)
        assertEquals(1, qualities.size)
        assertEquals("b", qualities[0].url)
    }

    @Test
    fun downloadStatesMapToOfflineStates() {
        assertEquals(OfflineState.COMPLETED, offlineStateOf(Download.STATE_COMPLETED))
        assertEquals(OfflineState.FAILED, offlineStateOf(Download.STATE_FAILED))
        assertEquals(OfflineState.PAUSED, offlineStateOf(Download.STATE_STOPPED))
        assertEquals(OfflineState.DOWNLOADING, offlineStateOf(Download.STATE_DOWNLOADING))
        assertEquals(OfflineState.DOWNLOADING, offlineStateOf(Download.STATE_RESTARTING))
        assertEquals(OfflineState.REMOVING, offlineStateOf(Download.STATE_REMOVING))
        assertEquals(OfflineState.QUEUED, offlineStateOf(Download.STATE_QUEUED))
    }

    @Test
    fun metaBuildsAPlayerItemWithTheSameSlug() {
        val meta = OfflineMeta(
            title = "t", streamerName = "s", kind = "VOD", durationMs = 5,
            channelSlug = "xqc", videoId = 7, startTime = "2026-01-01 00:00:00",
            playbackUrl = "u", qualityLabel = "720p", createdAtEpochMs = 1,
        )
        val item = meta.toPlayerItem("vod:xqc:7")
        assertEquals("vod:xqc:7", item.slug)
        assertEquals(7L, item.videoId)
        assertTrue(!item.isLive)
    }
}
