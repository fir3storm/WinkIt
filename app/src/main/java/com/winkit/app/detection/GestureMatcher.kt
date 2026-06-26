package com.winkit.app.detection

import com.winkit.app.data.GestureEntity
import com.winkit.app.model.GestureType
import com.winkit.app.model.WinkSample
import kotlin.math.abs

data class MatchResult(
    val gestureId: Long,
    val gestureName: String,
    val confidence: Float,
    val distance: Float
)

class GestureMatcher(
    private var cooldownMs: Long = 2000L
) {
    private val lastTriggerTime = mutableMapOf<Long, Long>()
    private var faceWinkState = WinkTracker()

    fun updateCooldown(ms: Long) {
        cooldownMs = ms
    }

    fun matchHand(
        landmarks: FloatArray,
        gestures: List<GestureEntity>
    ): MatchResult? {
        val handGestures = gestures.filter { it.type == GestureType.HAND }
        if (handGestures.isEmpty()) return null

        var best: MatchResult? = null
        for (gesture in handGestures) {
            val prototypes = gesture.profileData.prototypes
            if (prototypes.isEmpty()) continue
            var minDist = Float.MAX_VALUE
            for (proto in prototypes) {
                val dist = HandDetector.euclideanDistance(landmarks, proto)
                if (dist < minDist) minDist = dist
            }
            val threshold = gesture.threshold
            if (minDist < threshold && (best == null || minDist < best.distance)) {
                best = MatchResult(
                    gestureId = gesture.id,
                    gestureName = gesture.name,
                    confidence = 1f - (minDist / threshold).coerceIn(0f, 1f),
                    distance = minDist
                )
            }
        }
        return best?.let { applyCooldown(it) }
    }

    fun matchFace(
        frame: FaceFrame,
        gestures: List<GestureEntity>
    ): MatchResult? {
        val faceGestures = gestures.filter { it.type == GestureType.FACE }
        if (faceGestures.isEmpty()) return null

        val winkEvent = faceWinkState.update(frame)
        if (winkEvent == null) return null

        var best: MatchResult? = null
        for (gesture in faceGestures) {
            val samples = gesture.profileData.winkSamples
            if (samples.isEmpty()) continue

            var minDist = Float.MAX_VALUE
            for (sample in samples) {
                val asymDist = abs(winkEvent.asymmetry - sample.asymmetry)
                val durDist = abs(winkEvent.durationMs - sample.durationMs) / 500f
                val eyeMatch = if (winkEvent.dominantEye == sample.dominantEye) 0f else 0.5f
                val dist = asymDist + durDist * 0.3f + eyeMatch
                if (dist < minDist) minDist = dist
            }

            val threshold = gesture.threshold * 2f
            if (minDist < threshold && (best == null || minDist < best.distance)) {
                best = MatchResult(
                    gestureId = gesture.id,
                    gestureName = gesture.name,
                    confidence = 1f - (minDist / threshold).coerceIn(0f, 1f),
                    distance = minDist
                )
            }
        }
        return best?.let { applyCooldown(it) }
    }

    private fun applyCooldown(result: MatchResult): MatchResult? {
        val now = System.currentTimeMillis()
        val last = lastTriggerTime[result.gestureId] ?: 0L
        if (now - last < cooldownMs) return null
        lastTriggerTime[result.gestureId] = now
        return result
    }

    fun reset() {
        faceWinkState = WinkTracker()
        lastTriggerTime.clear()
    }
}

private data class DetectedWink(
    val asymmetry: Float,
    val durationMs: Long,
    val dominantEye: String
)

private class WinkTracker {
    private var winkStartMs: Long = 0
    private var inWink = false
    private var peakAsymmetry = 0f
    private var dominantEye = "left"

    fun update(frame: FaceFrame): DetectedWink? {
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
                return DetectedWink(peakAsymmetry, duration, dominantEye)
            }
        }
        return null
    }
}

object GestureRecorder {
    const val SAMPLE_COUNT = 5

    fun buildHandProfile(takes: List<List<FloatArray>>, threshold: Float = 0.15f) =
        com.winkit.app.model.GestureProfileData(
            type = GestureType.HAND,
            prototypes = takes.map { take -> averageVectors(take) },
            threshold = threshold
        )

    fun buildFaceProfile(
        baseline: FloatArray,
        winkSamples: List<WinkSample>,
        threshold: Float = 0.15f
    ) = com.winkit.app.model.GestureProfileData(
        type = GestureType.FACE,
        baseline = baseline,
        winkSamples = winkSamples,
        threshold = threshold
    )

    fun averageVectors(frames: List<FloatArray>): FloatArray {
        if (frames.isEmpty()) return FloatArray(63)
        val size = frames[0].size
        val sum = FloatArray(size)
        frames.forEach { frame ->
            for (i in frame.indices) sum[i] += frame[i]
        }
        return FloatArray(size) { i -> sum[i] / frames.size }
    }

    fun baselineFromFrames(frames: List<FaceFrame>): FloatArray {
        if (frames.isEmpty()) return floatArrayOf(0f, 0f, 0f)
        var l = 0f
        var r = 0f
        var s = 0f
        frames.forEach {
            l += it.eyeBlinkLeft
            r += it.eyeBlinkRight
            s += it.mouthSmile
        }
        val n = frames.size.toFloat()
        return floatArrayOf(l / n, r / n, s / n)
    }
}
