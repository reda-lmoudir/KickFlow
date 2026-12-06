package com.reda.kickflow.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
const val SplashDrawMs = 2600
const val SplashHoldMs = 300
const val SplashFadeMs = 400

private val SplashGreen = Color(0xFF64FF0F)
private val SplashBg = Color(0xFF050505)
private const val TrackAlpha = 0.13f
private const val ViewBoxSize = 760f
private const val StrokeWidth = 56f

// Traced from logo.png (54 points, viewBox 760x760).
internal const val LOGO_PATH_DATA =
    "M322,194 L292,191 L263,198 L240,216 L225,241 L218,280 L220,320 L228,369 " +
        "L246,404 L366,524 L390,541 L418,552 L476,566 L516,565 L561,546 L586,516 " +
        "L599,478 L595,429 L577,394 L537,350 L527,333 L523,304 L530,255 L527,236 " +
        "L517,220 L491,209 L452,214 L368,246 L216,342 L185,381 L164,426 L159,465 " +
        "L163,495 L183,529 L224,556 L273,562 L321,551 L383,520 L416,497 L441,467 " +
        "L460,431 L469,393 L466,364 L452,338 L419,318 L390,316 L370,320 L347,337 " +
        "L337,353 L335,372 L342,390 L356,402 L374,408 L384,406"

fun parseLogoPath(): Path = PathParser().parsePathString(LOGO_PATH_DATA).toPath()

fun logoSegment(progress: Float): Path {
    val fullPath = parseLogoPath()
    val measure = PathMeasure().apply { setPath(fullPath, false) }
    return Path().apply {
        measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), this, true)
    }
}

@Composable
fun LogoSplash(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val hold = remember { Animatable(0f) }
    val fullPath = remember { parseLogoPath() }
    val measure = remember { PathMeasure().apply { setPath(fullPath, false) } }
    val partial = remember { Path() }

    LaunchedEffect(Unit) {
        progress.animateTo(
            1f,
            tween(SplashDrawMs, easing = CubicBezierEasing(0.55f, 0.1f, 0.35f, 1f)),
        )
        hold.animateTo(1f, tween(SplashHoldMs))
        onFinished()
    }

    Box(
        modifier = Modifier.fillMaxSize().background(SplashBg),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(48.dp)
                .aspectRatio(1f),
        ) {
            val s = size.width / ViewBoxSize
            val stroke = Stroke(width = StrokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

            partial.reset()
            measure.getSegment(0f, measure.length * progress.value, partial, true)

            withTransform({
                scale(s, s, pivot = Offset.Zero)
            }) {
                drawPath(fullPath, SplashGreen.copy(alpha = TrackAlpha), style = stroke)
                drawPath(partial, SplashGreen, style = stroke)
            }
        }
    }
}
