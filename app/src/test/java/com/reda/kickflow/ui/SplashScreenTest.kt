package com.reda.kickflow.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SplashScreenTest {

    private fun pathPoints(): List<Pair<Float, Float>> =
        LOGO_PATH_DATA.trim().split(" ").map { token ->
            val coords = token.drop(1).split(",")
            coords[0].toFloat() to coords[1].toFloat()
        }

    private fun polylineLength(points: List<Pair<Float, Float>>): Float {
        var total = 0f
        for (i in 1 until points.size) {
            total += hypot(
                points[i].first - points[i - 1].first,
                points[i].second - points[i - 1].second,
            )
        }
        return total
    }

    @Test
    fun tracedPathHas54Points() {
        assertEquals(54, pathPoints().size)
    }

    @Test
    fun tracedPathStartsAndEndsAtLogoEndpoints() {
        val points = pathPoints()
        assertEquals(322f to 194f, points.first())
        assertEquals(384f to 406f, points.last())
    }

    @Test
    fun tracedPathPointsAreInsideViewBox() {
        assertTrue(pathPoints().all { (x, y) -> x in 0f..760f && y in 0f..760f })
    }

    @Test
    fun tracedPathHasPositiveLength() {
        assertTrue(polylineLength(pathPoints()) > 1000f)
    }

    @Test
    fun logoPathParsesAndSegmentsWithoutError() {
        parseLogoPath()
        logoSegment(0f)
        logoSegment(0.5f)
        logoSegment(1f)
    }

    @Test
    fun splashTimingMatchesSpec() {
        assertEquals(2600, SplashDrawMs)
        assertEquals(300, SplashHoldMs)
        assertEquals(400, SplashFadeMs)
    }
}
