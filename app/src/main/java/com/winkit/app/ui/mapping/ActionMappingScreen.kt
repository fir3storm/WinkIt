package com.winkit.app.ui.mapping

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.winkit.app.actions.ActionExecutor
import com.winkit.app.data.ActionMappingEntity
import com.winkit.app.data.GestureEntity
import com.winkit.app.data.GestureRepository
import com.winkit.app.model.ActionType
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionMappingScreen(
    gestureId: Long,
    repository: GestureRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val actionExecutor = remember { ActionExecutor(context) }

    var gesture by remember { mutableStateOf<GestureEntity?>(null) }
    var actions by remember { mutableStateOf<List<ActionMappingEntity>>(emptyList()) }
    var selectedAction by remember { mutableStateOf(ActionType.LOCK_SCREEN) }
    var selectedPackage by remember { mutableStateOf("com.whatsapp") }
    var packageExpanded by remember { mutableStateOf(false) }
    var threshold by remember { mutableFloatStateOf(0.15f) }

    val installedApps = remember {
        val pm = context.packageManager
        pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }
    }

    LaunchedEffect(gestureId) {
        gesture = repository.getGesture(gestureId)
        actions = repository.getActionsForGesture(gestureId)
        gesture?.let { threshold = it.threshold }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(gesture?.name ?: "Map actions") },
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
            Text("Sensitivity (lower = stricter)", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = threshold,
                onValueChange = { threshold = it },
                valueRange = 0.05f..0.35f,
                onValueChangeFinished = {
                    scope.launch { repository.updateGestureThreshold(gestureId, threshold) }
                }
            )
            Text("Threshold: ${"%.2f".format(threshold)}")

            Spacer(modifier = Modifier.height(16.dp))
            Text("Add action", style = MaterialTheme.typography.titleMedium)

            ActionTypeDropdown(selectedAction) { selectedAction = it }

            if (selectedAction == ActionType.OPEN_APP || selectedAction == ActionType.FORCE_STOP_APP) {
                Spacer(modifier = Modifier.height(8.dp))
                ExposedDropdownMenuBox(
                    expanded = packageExpanded,
                    onExpandedChange = { packageExpanded = it }
                ) {
                    val label = installedApps.find { it.packageName == selectedPackage }
                        ?.let { context.packageManager.getApplicationLabel(it).toString() }
                        ?: selectedPackage
                    OutlinedTextField(
                        value = label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Target app") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(packageExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = packageExpanded,
                        onDismissRequest = { packageExpanded = false }
                    ) {
                        installedApps.take(50).forEach { app ->
                            DropdownMenuItem(
                                text = {
                                    Text(context.packageManager.getApplicationLabel(app).toString())
                                },
                                onClick = {
                                    selectedPackage = app.packageName
                                    packageExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            repository.saveActionMapping(
                                gestureId,
                                selectedAction,
                                if (selectedAction == ActionType.OPEN_APP ||
                                    selectedAction == ActionType.FORCE_STOP_APP
                                ) selectedPackage else null
                            )
                            actions = repository.getActionsForGesture(gestureId)
                        }
                    }
                ) { Text("Add") }
                Button(
                    onClick = {
                        actionExecutor.executeTest(
                            selectedAction,
                            if (selectedAction == ActionType.OPEN_APP ||
                                selectedAction == ActionType.FORCE_STOP_APP
                            ) selectedPackage else null
                        )
                    }
                ) { Text("Test") }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text("Mapped actions", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(actions, key = { it.id }) { action ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(action.actionType.name.replace('_', ' '))
                                action.packageName?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    repository.deleteActionMapping(action.id)
                                    actions = repository.getActionsForGesture(gestureId)
                                }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionTypeDropdown(selected: ActionType, onSelect: (ActionType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected.name.replace('_', ' '),
            onValueChange = {},
            readOnly = true,
            label = { Text("Action type") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ActionType.entries.forEach { type ->
                DropdownMenuItem(
                    text = { Text(type.name.replace('_', ' ')) },
                    onClick = {
                        onSelect(type)
                        expanded = false
                    }
                )
            }
        }
    }
}
