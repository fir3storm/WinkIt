package com.winkit.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.winkit.app.data.GestureEntity
import com.winkit.app.data.GestureRepository
import com.winkit.app.detection.GestureMonitorService
import com.winkit.app.detection.MonitoringState
import com.winkit.app.util.PermissionHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: GestureRepository,
    onRecordGesture: () -> Unit,
    onMapActions: (Long) -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gestures by repository.observeGestures().collectAsState(initial = emptyList())
    val settings by repository.observeSettings().collectAsState(initial = null)
    var monitoring by remember { mutableStateOf(GestureMonitorService.isRunning(context)) }
    var lastMatch by remember { mutableStateOf(MonitoringState.lastMatch) }

    LaunchedEffect(Unit) {
        while (true) {
            lastMatch = MonitoringState.lastMatch
            monitoring = GestureMonitorService.isRunning(context)
            kotlinx.coroutines.delay(500)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("WinkIt") },
                actions = {
                    IconButton(onClick = onOpenPermissions) {
                        Icon(Icons.Default.Shield, contentDescription = "Permissions")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onRecordGesture) {
                Icon(Icons.Default.Add, contentDescription = "Record gesture")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Monitoring", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (monitoring) "Active — camera watching for gestures"
                            else "Off",
                            style = MaterialTheme.typography.bodySmall
                        )
                        lastMatch?.let {
                            Text(
                                "Last: ${it.gestureName} (${(it.confidence * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Switch(
                        checked = monitoring,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                if (!PermissionHelper.allCriticalGranted(context)) {
                                    onOpenPermissions()
                                    return@Switch
                                }
                                GestureMonitorService.start(context)
                                monitoring = true
                            } else {
                                GestureMonitorService.stop(context)
                                monitoring = false
                            }
                            scope.launch {
                                repository.setMonitoringEnabled(enabled)
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text("Saved gestures", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            if (gestures.isEmpty()) {
                Text(
                    "No gestures yet. Tap + to record your first wink or hand pose.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(gestures, key = { it.id }) { gesture ->
                        GestureItem(
                            gesture = gesture,
                            onMapActions = { onMapActions(gesture.id) },
                            onDelete = {
                                scope.launch { repository.deleteGesture(gesture.id) }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GestureItem(
    gesture: GestureEntity,
    onMapActions: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onMapActions
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(gesture.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${gesture.type.name.lowercase().replaceFirstChar { it.uppercase() }} · sensitivity ${gesture.threshold}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
            }
        }
    }
}
