package com.winkit.app.actions

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.widget.Toast
import com.winkit.app.data.ActionMappingEntity
import com.winkit.app.model.ActionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ActionExecutor(private val context: Context) {
    private val scope = CoroutineScope(Dispatchers.Main)

    fun execute(action: ActionMappingEntity) {
        when (action.actionType) {
            ActionType.LOCK_SCREEN -> lockScreen()
            ActionType.GO_HOME -> goHome()
            ActionType.OPEN_APP -> openApp(action.packageName)
            ActionType.FORCE_STOP_APP -> forceStopApp(action.packageName)
            ActionType.TOGGLE_FLASHLIGHT -> toggleFlashlight()
        }
    }

    fun executeTest(actionType: ActionType, packageName: String?) {
        execute(
            ActionMappingEntity(
                gestureId = 0,
                actionType = actionType,
                packageName = packageName
            )
        )
    }

    private fun lockScreen() {
        val service = WinkItAccessibilityService.getInstance()
        if (service == null) {
            showError("Enable WinkIt accessibility service to lock screen")
            return
        }
        service.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
    }

    private fun goHome() {
        val service = WinkItAccessibilityService.getInstance()
        if (service == null) {
            showError("Enable WinkIt accessibility service")
            return
        }
        service.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
    }

    private fun openApp(packageName: String?) {
        if (packageName.isNullOrBlank()) {
            showError("No app selected")
            return
        }
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) {
            showError("App not found: $packageName")
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun forceStopApp(packageName: String?) {
        if (packageName.isNullOrBlank()) {
            showError("No app selected")
            return
        }
        val service = WinkItAccessibilityService.getInstance()
        if (service == null) {
            showError("Enable WinkIt accessibility service to force-stop apps")
            return
        }
        scope.launch {
            val automation = ForceStopAutomation(service)
            val success = automation.forceStop(packageName)
            if (!success) {
                showError("Could not force-stop $packageName. Check app settings UI language.")
            }
        }
    }

    private fun toggleFlashlight() {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        try {
            val cameraId = cameraManager.cameraIdList.firstOrNull() ?: return
            val current = FlashlightState.isOn
            cameraManager.setTorchMode(cameraId, !current)
            FlashlightState.isOn = !current
        } catch (e: Exception) {
            showError("Flashlight not available")
        }
    }

    private fun showError(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}

object FlashlightState {
    var isOn: Boolean = false
}
