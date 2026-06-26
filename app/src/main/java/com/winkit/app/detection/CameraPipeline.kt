package com.winkit.app.detection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

typealias FrameCallback = (Bitmap, Int) -> Unit

class CameraPipeline(
    private val onFrame: FrameCallback,
    private val targetFps: Int = 15
) {
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val lastFrameTime = AtomicLong(0)
    private val isProcessing = AtomicBoolean(false)

    val analyzer = ImageAnalysis.Analyzer { imageProxy ->
        val now = System.currentTimeMillis()
        val minInterval = 1000L / targetFps
        if (now - lastFrameTime.get() < minInterval) {
            imageProxy.close()
            return@Analyzer
        }
        if (!isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return@Analyzer
        }
        executor.execute {
            try {
                val bitmap = imageProxyToBitmap(imageProxy)
                val rotation = imageProxy.imageInfo.rotationDegrees
                lastFrameTime.set(now)
                onFrame(bitmap, rotation)
            } catch (_: Exception) {
            } finally {
                isProcessing.set(false)
                imageProxy.close()
            }
        }
    }

    fun shutdown() {
        executor.shutdown()
    }

    private fun imageProxyToBitmap(image: ImageProxy): Bitmap {
        val yBuffer = image.planes[0].buffer
        val uBuffer = image.planes[1].buffer
        val vBuffer = image.planes[2].buffer
        val ySize = yBuffer.remaining()
        val uSize = uBuffer.remaining()
        val vSize = vBuffer.remaining()
        val nv21 = ByteArray(ySize + uSize + vSize)
        yBuffer.get(nv21, 0, ySize)
        vBuffer.get(nv21, ySize, vSize)
        uBuffer.get(nv21, ySize + vSize, uSize)
        val yuv = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)
        val out = ByteArrayOutputStream()
        yuv.compressToJpeg(Rect(0, 0, image.width, image.height), 80, out)
        val jpegBytes = out.toByteArray()
        return android.graphics.BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
    }
}

class DetectionEngine(context: Context) {
    val faceDetector = FaceDetector(context)
    val handDetector = HandDetector(context)

    fun processFrame(bitmap: Bitmap, rotation: Int): Pair<FaceFrame?, FloatArray?> {
        val face = faceDetector.detect(bitmap, rotation)
        val hand = handDetector.detect(bitmap, rotation)
        return face to hand
    }

    fun close() {
        faceDetector.close()
        handDetector.close()
    }
}
