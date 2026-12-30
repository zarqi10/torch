package com.touchbridge.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.touchbridge.app.model.BackendType
import com.touchbridge.app.ui.theme.TbAccent
import com.touchbridge.app.ui.theme.TbWarning
import com.touchbridge.app.ui.viewmodel.MainViewModel

@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val prefs by viewModel.preferences.collectAsState()
    val diag by viewModel.diagnostics.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings & Activation", style = MaterialTheme.typography.headlineSmall)

        DashboardCard(title = "Input Injection Backend") {
            BackendOption(
                title = "Shizuku Multi-Touch (Recommended)",
                subtitle = "No root via Wireless Debugging. Full continuous joystick & multi-touch.",
                selected = prefs.preferredBackend == BackendType.SHIZUKU_PRIVILEGED,
                onClick = { viewModel.setPreferredBackend(BackendType.SHIZUKU_PRIVILEGED) }
            )
            BackendOption(
                title = "Accessibility Gesture Service",
                subtitle = "No Wireless Debugging needed. Limited simultaneous multi-touch.",
                selected = prefs.preferredBackend == BackendType.ACCESSIBILITY_GESTURE,
                onClick = { viewModel.setPreferredBackend(BackendType.ACCESSIBILITY_GESTURE) }
            )
            BackendOption(
                title = "ADB Shell Fallback",
                subtitle = "Single-touch tap/swipe only; not recommended for joystick movement.",
                selected = prefs.preferredBackend == BackendType.SHELL_COMMAND,
                onClick = { viewModel.setPreferredBackend(BackendType.SHELL_COMMAND) }
            )
        }

        DashboardCard(title = "No-Root Activation Actions") {
            Button(
                onClick = { viewModel.requestShizukuActivation() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = TbAccent)
            ) {
                Text("Connect / Bind Shizuku Helper", color = Color(0xFF062318), fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { viewModel.openAccessibilitySettings() }, modifier = Modifier.fillMaxWidth()) {
                Text("Open Accessibility Settings")
            }
            OutlinedButton(onClick = { viewModel.openOverlaySettings() }, modifier = Modifier.fillMaxWidth()) {
                Text("Grant Floating Overlay Permission")
            }
        }

        DashboardCard(title = "Floating Overlay") {
            Text("Overlay Transparency: ${(prefs.overlayAlpha * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = prefs.overlayAlpha,
                onValueChange = { viewModel.setOverlayAlpha(it) },
                valueRange = 0.25f..1.0f
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.toggleFloatingOverlay() }, modifier = Modifier.weight(1f)) {
                    Text("Show Overlay")
                }
                OutlinedButton(onClick = { viewModel.hideFloatingOverlay() }, modifier = Modifier.weight(1f)) {
                    Text("Hide Overlay")
                }
            }
        }

        DashboardCard(title = "Live Diagnostics") {
            StatusRow("Controller Connected", diag.controllerConnected)
            StatusRow("Backend Ready", diag.backendReady)
            StatusRow("Shizuku Running", diag.shizukuAvailable)
            StatusRow("Accessibility Active", diag.accessibilityEnabled)
            StatusRow("Overlay Permission", diag.overlayPermissionGranted)
            Spacer(modifier = Modifier.height(6.dp))
            Text("Active Backend: ${diag.activeBackend.name}", style = MaterialTheme.typography.bodySmall)
            Text("Input Frequency: ${diag.eventsPerSecond} events/sec", style = MaterialTheme.typography.bodySmall)
            Text("Avg Processing Time: ${diag.avgProcessingMicros} µs", style = MaterialTheme.typography.bodySmall)
            Text("Injections OK / Failed: ${diag.successfulInjections} / ${diag.failedInjections}", style = MaterialTheme.typography.bodySmall)
            Text("Foreground Package: ${diag.foregroundPackage.ifBlank { "Unknown" }}", style = MaterialTheme.typography.bodySmall)
            if (diag.lastError != "None") {
                Text("Last Error: ${diag.lastError}", color = TbWarning, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun BackendOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}
