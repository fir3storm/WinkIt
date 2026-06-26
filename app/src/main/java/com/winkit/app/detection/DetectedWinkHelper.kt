package com.winkit.app.detection

import com.winkit.app.model.WinkSample
import kotlin.math.abs

class DetectedWinkHelper {
    private var winkStartMs: Long = 0
    private var inWink = false
    private var peakAsymmetry = 0f
    private var dominantEye = "left"
    private val seen = mutableSetOf<String>()

    fun reset() {
        winkStartMs = 0
        inWink = false
        peakAsymmetry = 0f
        dominantEye = "left"
        seen.clear()
    }

    fun detect(frame: FaceFrame): WinkSample? {
        val asymmetry = frame.eyeBlinkLeft - frame.eyeBlinkRight
        val absAsym = abs(asymmetry)
        val isWinking = absAsym > 0.25f && (frame.eyeBlinkLeft > 0.4f || frame.eyeBlinkRight > 0.4f)
        val now = System.currentTimeMillis()

        if (isWinking && !inWink) {
            inWink = true
            winkStartMs = now
            peakAsymmetry = absAsym
            dominantEye = if (asymmetry > 0) "left" else "right"
        } else if (isWinking && inWink) {
            if (absAsym > peakAsymmetry) {
                peakAsymmetry = absAsym
                dominantEye = if (asymmetry > 0) "left" else "right"
            }
        } else if (!isWinking && inWink) {
            inWink = false
            val duration = now - winkStartMs
            if (duration in 80..500) {
                val key = "${dominantEye}_${duration / 50}"
                if (!seen.contains(key)) {
                    seen.add(key)
                    return WinkSample(peakAsymmetry, duration, dominantEye)
                }
            }
        }
        return null
    }
}
