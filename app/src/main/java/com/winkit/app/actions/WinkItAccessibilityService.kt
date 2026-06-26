package com.winkit.app.actions

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicReference

class WinkItAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceRef.set(this)
    }

    override fun onDestroy() {
        serviceRef.set(null)
        super.onDestroy()
    }

    companion object {
        private val serviceRef = AtomicReference<WinkItAccessibilityService?>()

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.contains(context.packageName)
        }

        fun getInstance(): WinkItAccessibilityService? = serviceRef.get()

        fun openSettings(context: Context) {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

class ForceStopAutomation(private val service: WinkItAccessibilityService) {
    private val handler = Handler(Looper.getMainLooper())

    suspend fun forceStop(packageName: String): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        handler.post {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            service.startActivity(intent)
        }
        handler.postDelayed({
            try {
                val success = clickForceStopButtons()
                deferred.complete(success)
            } catch (e: Exception) {
                deferred.complete(false)
            }
        }, 1500)
        return withTimeoutOrNull(8000) { deferred.await() } ?: false
    }

    private fun clickForceStopButtons(): Boolean {
        val root = service.rootInActiveWindow ?: return false
        val forceStopLabels = listOf(
            "Force stop", "FORCE STOP", "Force Stop",
            "强行停止", "Force stop app", "Forcer l'arrêt"
        )
        val confirmLabels = listOf(
            "OK", "Ok", "Force stop", "FORCE STOP", "确定", "Stop"
        )

        for (label in forceStopLabels) {
            val node = findByText(root, label)
            if (node != null && node.isEnabled) {
                node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                handler.postDelayed({
                    val root2 = service.rootInActiveWindow
                    if (root2 != null) {
                        for (confirm in confirmLabels) {
                            val confirmNode = findByText(root2, confirm)
                            if (confirmNode != null && confirmNode.isClickable) {
                                confirmNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                                return@postDelayed
                            }
                        }
                    }
                }, 800)
                return true
            }
        }
        return false
    }

    private fun findByText(root: AccessibilityNodeInfo, text: String): AccessibilityNodeInfo? {
        val nodes = root.findAccessibilityNodeInfosByText(text)
        return nodes.firstOrNull { it.isVisibleToUser }
    }
}
