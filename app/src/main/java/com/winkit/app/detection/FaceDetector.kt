package com.winkit.app.detection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.components.containers.Category
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult

data class FaceFrame(
    val eyeBlinkLeft: Float,
    val eyeBlinkRight: Float,
    val mouthSmile: Float
)

class FaceDetector(context: Context) {
    private var landmarker: FaceLandmarker? = null

    init {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("face_landmarker.task")
            .build()
        val options = FaceLandmarker.FaceLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.IMAGE)
            .setNumFaces(1)
            .setOutputFaceBlendshapes(true)
            .build()
        landmarker = FaceLandmarker.createFromOptions(context, options)
    }

    fun detect(bitmap: Bitmap, rotation: Int): FaceFrame? {
        val rotated = rotateBitmap(bitmap, rotation)
        val mpImage = BitmapImageBuilder(rotated).build()
        val result: FaceLandmarkerResult = landmarker?.detect(mpImage) ?: return null
        val blendshapesOptional = result.faceBlendshapes()
        if (!blendshapesOptional.isPresent) return null
        val faceShapes = blendshapesOptional.get()
        if (faceShapes.isEmpty()) return null
        val shapes: List<Category> = faceShapes[0]
        var blinkLeft = 0f
        var blinkRight = 0f
        var smile = 0f
        for (cat in shapes) {
            when (cat.categoryName()) {
                "eyeBlinkLeft" -> blinkLeft = cat.score()
                "eyeBlinkRight" -> blinkRight = cat.score()
                "mouthSmileLeft", "mouthSmileRight" -> smile = maxOf(smile, cat.score())
            }
        }
        return FaceFrame(blinkLeft, blinkRight, smile)
    }

    fun close() {
        landmarker?.close()
        landmarker = null
    }

    private fun rotateBitmap(bitmap: Bitmap, rotation: Int): Bitmap {
        if (rotation == 0) return bitmap
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
