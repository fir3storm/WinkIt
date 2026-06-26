package com.winkit.app.detection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import kotlin.math.sqrt

class HandDetector(context: Context) {
    private var landmarker: HandLandmarker? = null

    init {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("hand_landmarker.task")
            .build()
        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.IMAGE)
            .setNumHands(1)
            .build()
        landmarker = HandLandmarker.createFromOptions(context, options)
    }

    fun detect(bitmap: Bitmap, rotation: Int): FloatArray? {
        val rotated = rotateBitmap(bitmap, rotation)
        val mpImage = BitmapImageBuilder(rotated).build()
        val result: HandLandmarkerResult = landmarker?.detect(mpImage) ?: return null
        if (result.landmarks().isEmpty()) return null
        val landmarks = result.landmarks()[0]
        return normalizeLandmarks(landmarks.map { floatArrayOf(it.x(), it.y(), it.z()) })
    }

    fun close() {
        landmarker?.close()
        landmarker = null
    }

    companion object {
        fun normalizeLandmarks(landmarks: List<FloatArray>): FloatArray {
            if (landmarks.size < 21) return FloatArray(63)
            val wrist = landmarks[0]
            val middleMcp = landmarks[9]
            val scale = sqrt(
                (middleMcp[0] - wrist[0]) * (middleMcp[0] - wrist[0]) +
                    (middleMcp[1] - wrist[1]) * (middleMcp[1] - wrist[1])
            ).coerceAtLeast(0.001f)

            val normalized = FloatArray(63)
            landmarks.forEachIndexed { i, lm ->
                normalized[i * 3] = (lm[0] - wrist[0]) / scale
                normalized[i * 3 + 1] = (lm[1] - wrist[1]) / scale
                normalized[i * 3 + 2] = lm[2] / scale
            }
            return normalized
        }

        fun euclideanDistance(a: FloatArray, b: FloatArray): Float {
            var sum = 0f
            val len = minOf(a.size, b.size)
            for (i in 0 until len) {
                val d = a[i] - b[i]
                sum += d * d
            }
            return sqrt(sum / len)
        }
    }

    private fun rotateBitmap(bitmap: Bitmap, rotation: Int): Bitmap {
        if (rotation == 0) return bitmap
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
