package com.reda.kickflow.player

import kotlin.math.roundToInt

// "1080p60", "720p60", "480p": the frame-rate suffix only shows above 30fps.
fun qualityLabel(height: Int, frameRate: Float): String {
    if (height <= 0) return "Auto"
    val fps = frameRate.roundToInt()
    return if (fps > 30) "${height}p$fps" else "${height}p"
}
