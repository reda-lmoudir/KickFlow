package com.reda.kickflow.player

// The real aspect ratio of the decoded video, for sizing the video box:
// portrait video must not be squeezed into a fixed 16:9 box. No clamping —
// like Flow, the ratio is used as decoded (a 9:16 phone stream is 0.5625);
// only unknown or invalid sizes fall back to 16:9.
fun videoAspectRatio(width: Int, height: Int): Float {
    if (width <= 0 || height <= 0) return 16f / 9f
    val ratio = width.toFloat() / height.toFloat()
    return if (ratio.isFinite() && ratio > 0f) ratio else 16f / 9f
}
