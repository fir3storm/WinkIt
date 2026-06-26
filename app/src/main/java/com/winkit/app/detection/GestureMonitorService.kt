package com.winkit.app.detection

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.winkit.app.MainActivity
import com.winkit.app.R
import com.winkit.app.actions.ActionExecutor
import com.winkit.app.data.GestureRepository
import com.winkit.app.data.WinkItDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class GestureMonitorService : Service(), LifecycleOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
  override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var cameraExecutor: ExecutorService? = null
    private var detectionEngine: DetectionEngine? = null
    private var cameraPipeline: CameraPipeline? = null
    private var gestureMatcher: GestureMatcher? = null
    private var repository: GestureRepository? = null
    private var actionExecutor: ActionExecutor? = null

    private var cachedGestures = emptyList<com.winkit.app.data.GestureEntity>()

    override fun onCreate() {
        super.onCreate()
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        repository = GestureRepository(WinkItDatabase.get(this))
        actionExecutor = ActionExecutor(this)
        detectionEngine = DetectionEngine(this)
        gestureMatcher = GestureMatcher()
        cameraExecutor = Executors.newSingleThreadExecutor()
        createNotificationChannel()
        scope.launch {
            val settings = repository?.getSettings()
            gestureMatcher?.updateCooldown(settings?.cooldownMs ?: 2000L)
            cachedGestures = repository?.getAllGestures() ?: emptyList()
            while (true) {
                kotlinx.coroutines.delay(10_000)
                cachedGestures = repository?.getAllGestures() ?: emptyList()
                val s = repository?.getSettings()
                gestureMatcher?.updateCooldown(s?.cooldownMs ?: 2000L)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        val notification = buildNotification()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        )
        startCamera()
        scope.launch {
            repository?.setMonitoringEnabled(true)
        }
        return START_STICKY
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val pipeline = CameraPipeline(onFrame = { bitmap, rotation ->
                processFrame(bitmap, rotation)
            })
            cameraPipeline = pipeline

            val preview = Preview.Builder().build()
            val imageAnalysis = androidx.camera.core.ImageAnalysis.Builder()
                .setBackpressureStrategy(androidx.camera.core.ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { it.setAnalyzer(cameraExecutor!!, pipeline.analyzer) }

            val cameraSelector = CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                .build()

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this,
                    cameraSelector,
                    preview,
                    imageAnalysis
                )
                lifecycleRegistry.currentState = Lifecycle.State.RESUMED
            } catch (e: Exception) {
                stopSelf()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun processFrame(bitmap: android.graphics.Bitmap, rotation: Int) {
        val engine = detectionEngine ?: return
        val matcher = gestureMatcher ?: return
        val (face, hand) = engine.processFrame(bitmap, rotation)

        var match: MatchResult? = null
        if (hand != null) {
            match = matcher.matchHand(hand, cachedGestures)
        }
        if (match == null && face != null) {
            match = matcher.matchFace(face, cachedGestures)
        }

        if (match != null) {
            scope.launch {
                val actions = repository?.getActionsForGesture(match.gestureId) ?: emptyList()
                actions.forEach { action ->
                    actionExecutor?.execute(action)
                }
                MonitoringState.lastMatch = match
            }
        }
    }

    override fun onDestroy() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        cameraPipeline?.shutdown()
        detectionEngine?.close()
        cameraExecutor?.shutdown()
        scope.launch {
            repository?.setMonitoringEnabled(false)
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_monitoring_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_monitoring_desc)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.monitoring_notification_title))
            .setContentText(getString(R.string.monitoring_notification_text))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.winkit.app.STOP_MONITORING"
        private const val CHANNEL_ID = "winkit_monitoring"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, GestureMonitorService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, GestureMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun isRunning(context: Context): Boolean {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            return manager.getRunningServices(Int.MAX_VALUE)
                .any { it.service.className == GestureMonitorService::class.java.name }
        }
    }
}

object MonitoringState {
    @Volatile
    var lastMatch: MatchResult? = null
}
