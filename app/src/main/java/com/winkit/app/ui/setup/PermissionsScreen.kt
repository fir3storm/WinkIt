package com.winkit.app.ui.setup

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.winkit.app.actions.WinkItAccessibilityService
import com.winkit.app.util.PermissionHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsScreen(onBack: () -> Unit, onComplete: () -> Unit) {
    val context = LocalContext.current
    var cameraGranted by remember { mutableStateOf(PermissionHelper.hasCameraPermission(context)) }
    var notifGranted by remember { mutableStateOf(PermissionHelper.hasNotificationPermission(context)) }
    var a11yEnabled by remember { mutableStateOf(PermissionHelper.isAccessibilityEnabled(context)) }
    var batteryIgnored by remember { mutableStateOf(PermissionHelper.isBatteryOptimizationIgnored(context)) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> cameraGranted = granted }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Setup permissions") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "WinkIt needs these permissions to detect gestures and run actions.",
                style = MaterialTheme.typography.bodyMedium
            )

            PermissionCard(
                title = "Camera",
                description = "Required for gesture detection",
                granted = cameraGranted,
                buttonText = "Grant camera",
                onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) }
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionCard(
                    title = "Notifications",
                    description = "Shows monitoring status while running in background",
                    granted = notifGranted,
                    buttonText = "Grant notifications",
                    onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                )
            }

            PermissionCard(
                title = "Accessibility",
                description = "Required to lock screen, go home, and force-stop apps",
                granted = a11yEnabled,
                buttonText = "Open accessibility settings",
                onClick = { WinkItAccessibilityService.openSettings(context) }
            )

            PermissionCard(
                title = "Battery optimization (recommended)",
                description = "Helps keep gesture monitoring alive in background",
                granted = batteryIgnored,
                buttonText = "Request exemption",
                onClick = { PermissionHelper.openBatterySettings(context) }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    a11yEnabled = PermissionHelper.isAccessibilityEnabled(context)
                    cameraGranted = PermissionHelper.hasCameraPermission(context)
                    notifGranted = PermissionHelper.hasNotificationPermission(context)
                    batteryIgnored = PermissionHelper.isBatteryOptimizationIgnored(context)
                    if (PermissionHelper.allCriticalGranted(context)) onComplete()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Refresh & continue")
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    buttonText: String,
    onClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (granted) "Granted" else "Needed",
                    color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(description, style = MaterialTheme.typography.bodySmall)
            if (!granted) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = onClick) { Text(buttonText) }
            }
        }
    }
}
