package com.touchbridge.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.touchbridge.app.engine.ControllerEngine
import com.touchbridge.app.ui.theme.TbAccent
import com.touchbridge.app.ui.theme.TbSecondary
import com.touchbridge.app.ui.theme.TbWarning
import com.touchbridge.app.ui.viewmodel.MainViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControllerScreen(viewModel: MainViewModel) {
    val state by viewModel.controllerState.collectAsState()
    var deadZone by remember { mutableFloatStateOf(0.14f) }
    var sensitivity by remember { mutableFloatStateOf(1.0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Controller & Calibration", style = MaterialTheme.typography.headlineSmall)
                Text("Press buttons or move sticks to inspect live codes", style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = { viewModel.refreshControllers() }) {
                Text("Scan")
            }
        }

        DashboardCard(title = "Connected Device") {
            val device = state.activeDevice
            if (device == null) {
                Text("No gamepad detected", color = TbWarning, fontWeight = FontWeight.SemiBold)
                Text("Ensure Bluetooth is paired with your phone, then press any button on the pad.", style = MaterialTheme.typography.bodySmall)
            } else {
                Text(device.name, color = TbAccent, fontWeight = FontWeight.SemiBold)
                Text(
                    "ID: ${device.deviceId} • VID/PID: ${device.vendorId}/${device.productId} • Axes: ${device.supportedAxes.size}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        DashboardCard(title = "Dual Analog Visualizer") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StickCanvas("Left Stick", state.leftX, state.leftY, deadZone)
                StickCanvas("Right Stick", state.rightX, state.rightY, deadZone)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(state.lastAxisSummary, style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = { viewModel.recenterSticks() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Recenter / Zero Sticks (Fix Drift)")
            }
        }

        DashboardCard(title = "Triggers & D-Pad") {
            Text("L2 / LT Trigger: ${(state.leftTrigger * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(
                progress = { state.leftTrigger.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = TbAccent
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text("R2 / RT Trigger: ${(state.rightTrigger * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(
                progress = { state.rightTrigger.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = TbSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text("Hat / D-Pad: X=${state.hatX.toInt()}  Y=${state.hatY.toInt()}", style = MaterialTheme.typography.bodySmall)
        }

        DashboardCard(title = "Live Buttons") {
            Text(
                text = "Last KeyCode: ${state.lastKeyCode?.let { "$it (${ControllerEngine.keyCodeLabel(it)})" } ?: "None yet"}",
                fontWeight = FontWeight.Medium
            )
            if (state.pressedKeys.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.pressedKeys.forEach { code ->
                        StatusPill(ControllerEngine.keyCodeLabel(code), TbAccent)
                    }
                }
            } else {
                Text("Hold one or more buttons to verify simultaneous presses.", style = MaterialTheme.typography.bodySmall)
            }
        }

        DashboardCard(title = "Calibration Wizard") {
            Text("Dead Zone: ${(deadZone * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            Slider(value = deadZone, onValueChange = { deadZone = it }, valueRange = 0.02f..0.45f)
            Text("Sensitivity: ${"%.2f".format(sensitivity)}x", style = MaterialTheme.typography.bodySmall)
            Slider(value = sensitivity, onValueChange = { sensitivity = it }, valueRange = 0.5f..1.8f)
            Button(
                onClick = { viewModel.saveCalibration(deadZone, sensitivity) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = TbAccent)
            ) {
                Text("Save Calibration", color = Color(0xFF062318), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StickCanvas(label: String, x: Float, y: Float, deadZone: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(modifier = Modifier.size(112.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 6f
            drawCircle(color = Color(0xFF1E293B), radius = radius, center = center)
            drawCircle(color = TbSecondary.copy(alpha = 0.5f), radius = radius, center = center, style = Stroke(2f))
            drawCircle(
                color = TbWarning.copy(alpha = 0.45f),
                radius = radius * deadZone.coerceIn(0f, 1f),
                center = center,
                style = Stroke(1.5f)
            )
            val knob = Offset(
                center.x + (x.coerceIn(-1f, 1f) * radius * 0.85f),
                center.y + (y.coerceIn(-1f, 1f) * radius * 0.85f)
            )
            drawCircle(color = TbAccent, radius = 11f, center = knob)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}
