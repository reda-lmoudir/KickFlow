package com.reda.kickflow.player

import androidx.annotation.StringRes
import com.reda.kickflow.R
import kotlin.math.roundToInt

// "1080p60", "720p60", "480p": the frame-rate suffix only shows above 30fps.
fun qualityLabel(height: Int, frameRate: Float): String {
    if (height <= 0) return "Auto"
    val fps = frameRate.roundToInt()
    return if (fps > 30) "${height}p$fps" else "${height}p"
}

// Secondary hint shown next to a rendition in the quality menu: 1080p and
// up is Full HD, 720p is HD, 480p is SD. Lower heights get no hint.
@StringRes
fun qualityDescriptionRes(height: Int): Int? = when {
    height >= 1080 -> R.string.player_quality_full_hd
    height >= 720 -> R.string.player_quality_hd
    height >= 480 -> R.string.player_quality_sd
    else -> null
}
