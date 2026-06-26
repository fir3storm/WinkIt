package com.winkit.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.winkit.app.data.AppSettingsEntity
import com.winkit.app.data.GestureRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    repository: GestureRepository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settings by repository.observeSettings().collectAsState(initial = AppSettingsEntity())
    val current = settings ?: AppSettingsEntity()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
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
                .padding(16.dp)
        ) {
            Text("Action cooldown", style = MaterialTheme.typography.titleMedium)
            Text(
                "Minimum time between repeated triggers: ${current.cooldownMs} ms",
                style = MaterialTheme.typography.bodySmall
            )
            Slider(
                value = current.cooldownMs.toFloat(),
                onValueChange = { value ->
                    scope.launch {
                        repository.updateSettings(current.copy(cooldownMs = value.toLong()))
                    }
                },
                valueRange = 500f..5000f,
                steps = 8,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))
            Text("Global sensitivity", style = MaterialTheme.typography.titleMedium)
            Text(
                "Default threshold for new gestures: ${"%.2f".format(current.globalSensitivity)}",
                style = MaterialTheme.typography.bodySmall
            )
            Slider(
                value = current.globalSensitivity,
                onValueChange = { value ->
                    scope.launch {
                        repository.updateSettings(current.copy(globalSensitivity = value))
                    }
                },
                valueRange = 0.05f..0.35f,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = context.getString(com.winkit.app.R.string.created_by),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "Tips",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "• Start monitoring only while the app is open (Android 14+ camera rules).\n" +
                    "• Force-stop may fail on non-English device UI — use Test on the mapping screen.\n" +
                    "• Disable battery optimization for reliable background monitoring.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
