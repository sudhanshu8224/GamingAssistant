package com.example.gamingassistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.atomic.AtomicBoolean

class ScreenCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val processing = AtomicBoolean(false)
    private var lastAnalysisAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCapture()
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action != ACTION_START) return START_NOT_STICKY
        startCaptureNotification()
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val data = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        if (data == null) { stopSelf(); return START_NOT_STICKY }

        try {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopCapture(); stopSelf() }
            }, null)
            val metrics = resources.displayMetrics
            val width = metrics.widthPixels.coerceAtLeast(1)
            val height = metrics.heightPixels.coerceAtLeast(1)
            imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader?.setOnImageAvailableListener({ reader ->
                val now = System.currentTimeMillis()
                if (now - lastAnalysisAt >= 1200 && processing.compareAndSet(false, true)) {
                    val frame = reader.acquireLatestImage()
                    if (frame != null) {
                        lastAnalysisAt = now
                        analyzeFrame(frame)
                    } else processing.set(false)
                } else {
                    reader.acquireLatestImage()?.close()
                }
            }, null)
            virtualDisplay = projection?.createVirtualDisplay(
                "GamingAssistantScreenCapture", width, height, metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, imageReader?.surface, null, null
            )
            isCapturing = virtualDisplay != null
            analysisStatus = if (isCapturing) "Waiting for screen text…" else "Capture failed"
        } catch (e: Exception) {
            analysisStatus = "Capture error: ${e.message ?: "unknown"}"
            stopCapture()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun analyzeFrame(image: Image) {
        try {
            val plane = image.planes[0]
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val paddedWidth = rowStride / pixelStride
            val paddedBitmap = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
            val buffer = plane.buffer
            buffer.rewind()
            paddedBitmap.copyPixelsFromBuffer(buffer)
            val bitmap = Bitmap.createBitmap(paddedBitmap, 0, 0, image.width, image.height)
            paddedBitmap.recycle()
            image.close()
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { result ->
                    val text = result.text.trim()
                    latestRecognizedText = if (text.isBlank()) "No readable text detected in the latest frame." else text.take(1800)
                    analysisStatus = "On-device text recognition running"
                }
                .addOnFailureListener { error ->
                    analysisStatus = "Text recognition error: ${error.localizedMessage ?: "unknown"}"
                }
                .addOnCompleteListener {
                    bitmap.recycle()
                    processing.set(false)
                }
        } catch (e: Exception) {
            try { image.close() } catch (_: Exception) {}
            analysisStatus = "Frame processing error: ${e.localizedMessage ?: "unknown"}"
            processing.set(false)
        }
    }

    private fun startCaptureNotification() {
        val channelId = "game_screen_capture"
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channelId, "Game screen capture", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = Notification.Builder(this, channelId)
            .setContentTitle("Gaming Assistant screen analysis")
            .setContentText("On-device text recognition is active with your permission")
            .setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(41, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else startForeground(41, notification)
    }

    private fun stopCapture() {
        isCapturing = false
        virtualDisplay?.release(); virtualDisplay = null
        imageReader?.close(); imageReader = null
        projection?.stop(); projection = null
        latestRecognizedText = "Capture stopped."
        analysisStatus = "Stopped"
    }

    override fun onDestroy() {
        stopCapture()
        recognizer.close()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.gamingassistant.START_CAPTURE"
        const val ACTION_STOP = "com.example.gamingassistant.STOP_CAPTURE"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        @Volatile var isCapturing: Boolean = false
            private set
        @Volatile var latestRecognizedText: String = "No screen data yet."
            private set
        @Volatile var analysisStatus: String = "Not started"
            private set
    }
}
