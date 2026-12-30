package com.touchbridge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.touchbridge.app.model.PlayMode
import com.touchbridge.app.ui.theme.TbAccent
import com.touchbridge.app.ui.theme.TbDanger
import com.touchbridge.app.ui.theme.TbSecondary
import com.touchbridge.app.ui.theme.TbSurface
import com.touchbridge.app.ui.theme.TbTextSecondary
import com.touchbridge.app.ui.theme.TbWarning
import com.touchbridge.app.ui.viewmodel.MainViewModel

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onOpenStudio: () -> Unit,
    onOpenController: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val controller by viewModel.controllerState.collectAsState()
    val diagnostics by viewModel.diagnostics.collectAsState()
    val mode by viewModel.activePlayMode.collectAsState()
    val paused by viewModel.isMappingPaused.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val profiles by viewModel.profiles.collectAsState()
    val games by viewModel.installedGames.collectAsState()

    val selectedProfile = profiles.firstOrNull { it.id == prefs.selectedProfileId } ?: profiles.firstOrNull()
    val selectedGame = games.firstOrNull { it.packageName == prefs.selectedGamePackage }
        ?: games.firstOrNull { it.isLikelyFcMobile }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(TbAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Gamepad, contentDescription = null, tint = TbAccent)
                }
                Spacer(modifier = Modifier.size(12.dp))
                Column {
                    Text("TouchBridge", style = MaterialTheme.typography.headlineSmall)
                    Text("FC Mobile Controller Bridge • No-Root", style = MaterialTheme.typography.bodySmall)
                }
            }
            StatusPill(
                label = if (paused) "PAUSED" else if (diagnostics.backendReady) "READY" else "SETUP",
                color = when {
                    paused -> TbWarning
                    diagnostics.backendReady -> TbAccent
                    else -> TbDanger
                }
            )
        }

        // Controller status
        DashboardCard(title = "Controller") {
            val device = controller.activeDevice
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device?.name ?: "No Bluetooth gamepad detected",
                        fontWeight = FontWeight.SemiBold,
                        color = if (device != null) TbAccent else TbWarning
                    )
                    Text(
                        text = if (device != null) {
                            "VID ${device.vendorId} • PID ${device.productId} • ${controller.eventsPerSecond} evt/s"
                        } else {
                            "Pair your gamepad in Bluetooth settings and tap Scan."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedButton(onClick = { viewModel.refreshControllers() }) {
                    Text("Scan")
                }
            }
        }

        // Selected Game & Profile
        DashboardCard(title = "Active Game & Profile") {
            Text(
                text = selectedGame?.label ?: "EA SPORTS FC Mobile (not detected yet)",
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = selectedGame?.packageName ?: "Open Games tab to select installed package",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Profile: ${selectedProfile?.name ?: "Loading..."}",
                color = TbSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        // Attack / Defence Mode Card
        DashboardCard(title = "FC Mobile Mode") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.setPlayMode(PlayMode.ATTACK) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (mode == PlayMode.ATTACK) TbAccent else Color(0xFF233042)
                    )
                ) {
                    Text(
                        "ATTACK",
                        color = if (mode == PlayMode.ATTACK) Color(0xFF062318) else Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = { viewModel.setPlayMode(PlayMode.DEFENCE) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (mode == PlayMode.DEFENCE) TbSecondary else Color(0xFF233042)
                    )
                ) {
                    Text(
                        "DEFENCE",
                        color = if (mode == PlayMode.DEFENCE) Color(0xFF061E2C) else Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Helper & Diagnostics Status
        DashboardCard(title = "Helper Activation Status") {
            StatusRow("Shizuku Service", diagnostics.shizukuAvailable)
            StatusRow("Shizuku Permission", diagnostics.shizukuPermissionGranted)
            StatusRow("Accessibility Service", diagnostics.accessibilityEnabled)
            StatusRow("Overlay Permission", diagnostics.overlayPermissionGranted)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Active Backend: ${diagnostics.activeBackend.name}",
                style = MaterialTheme.typography.bodySmall
            )
            if (diagnostics.lastError != "None") {
                Text(
                    text = "Last Issue: ${diagnostics.lastError}",
                    color = TbWarning,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Quick Launch CTA
        Button(
            onClick = { viewModel.launchSelectedGame() },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TbAccent)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFF062318))
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                "Quick Launch Game & Overlay",
                color = Color(0xFF062318),
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onOpenStudio, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("Mapping Studio")
            }
            OutlinedButton(onClick = onOpenController, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Gamepad, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("Test Pad")
            }
        }

        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text("Helper Activation & Troubleshooting")
        }
    }
}

@Composable
fun DashboardCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = TbSurface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = TbTextSecondary)
            Spacer(modifier = Modifier.height(2.dp))
            content()
        }
    }
}

@Composable
fun StatusPill(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(label, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StatusRow(label: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(
            text = if (ok) "OK" else "Missing",
            color = if (ok) TbAccent else TbWarning,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
