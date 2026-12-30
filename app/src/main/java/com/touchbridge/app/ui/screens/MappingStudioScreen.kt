package com.touchbridge.app.ui.screens

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.touchbridge.app.engine.ControllerEngine
import com.touchbridge.app.model.ActionType
import com.touchbridge.app.model.AnalogStickConfig
import com.touchbridge.app.model.ButtonMapping
import com.touchbridge.app.model.LiveControllerState
import com.touchbridge.app.model.NormalizedPoint
import com.touchbridge.app.model.PlayMode
import com.touchbridge.app.ui.theme.TbAccent
import com.touchbridge.app.ui.theme.TbSecondary
import com.touchbridge.app.ui.theme.TbSurface
import com.touchbridge.app.ui.theme.TbTextSecondary
import com.touchbridge.app.ui.viewmodel.MainViewModel
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

// Virtual keycodes for directional Left/Right joystick mappings
private const val KEYCODE_LS_UP = -101
private const val KEYCODE_LS_DOWN = -102
private const val KEYCODE_LS_LEFT = -103
private const val KEYCODE_LS_RIGHT = -104
private const val KEYCODE_RS_UP = -201
private const val KEYCODE_RS_DOWN = -202
private const val KEYCODE_RS_LEFT = -203
private const val KEYCODE_RS_RIGHT = -204

private val PRESET_KEY_CODES = listOf(
    KeyEvent.KEYCODE_BUTTON_A,
    KeyEvent.KEYCODE_BUTTON_B,
    KeyEvent.KEYCODE_BUTTON_X,
    KeyEvent.KEYCODE_BUTTON_Y,
    KeyEvent.KEYCODE_BUTTON_L1,
    KeyEvent.KEYCODE_BUTTON_R1,
    KeyEvent.KEYCODE_BUTTON_L2,
    KeyEvent.KEYCODE_BUTTON_R2,
    KeyEvent.KEYCODE_BUTTON_START,
    KeyEvent.KEYCODE_BUTTON_SELECT,
    KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT,
    KEYCODE_LS_UP,
    KEYCODE_LS_DOWN,
    KEYCODE_LS_LEFT,
    KEYCODE_LS_RIGHT,
    KEYCODE_RS_UP,
    KEYCODE_RS_DOWN,
    KEYCODE_RS_LEFT,
    KEYCODE_RS_RIGHT
)

private fun mappingKeyLabel(code: Int): String = when (code) {
    KEYCODE_LS_UP -> "LS ↑"
    KEYCODE_LS_DOWN -> "LS ↓"
    KEYCODE_LS_LEFT -> "LS ←"
    KEYCODE_LS_RIGHT -> "LS →"
    KEYCODE_RS_UP -> "RS ↑"
    KEYCODE_RS_DOWN -> "RS ↓"
    KEYCODE_RS_LEFT -> "RS ←"
    KEYCODE_RS_RIGHT -> "RS →"
    else -> ControllerEngine.keyCodeLabel(code)
}

@Composable
fun MappingStudioScreen(viewModel: MainViewModel) {
    val profiles by viewModel.profiles.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val mode by viewModel.activePlayMode.collectAsState()
    val controllerState by viewModel.controllerState.collectAsState()
    val profile = profiles.firstOrNull { it.id == prefs.selectedProfileId } ?: profiles.firstOrNull()

    var showCreateWizard by remember { mutableStateOf(false) }
    var editingMapping by remember { mutableStateOf<ButtonMapping?>(null) }
    var editingLeftStick by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Mapping Studio", style = MaterialTheme.typography.headlineSmall)
                Text("Tap + to add any button or joystick movement", style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { viewModel.resetActiveProfileToDefaults() }) {
                Icon(Icons.Default.RestartAlt, contentDescription = "Reset to Defaults", tint = TbSecondary)
            }
            IconButton(onClick = { showCreateWizard = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add Custom Mapping", tint = TbAccent)
            }
        }

        // Mode selector
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.setPlayMode(PlayMode.ATTACK) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mode == PlayMode.ATTACK) TbAccent else Color(0xFF233042)
                )
            ) {
                Text("ATTACK", color = if (mode == PlayMode.ATTACK) Color(0xFF062318) else Color.White, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { viewModel.setPlayMode(PlayMode.DEFENCE) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mode == PlayMode.DEFENCE) TbSecondary else Color(0xFF233042)
                )
            ) {
                Text("DEFENCE", color = if (mode == PlayMode.DEFENCE) Color(0xFF061E2C) else Color.White, fontWeight = FontWeight.Bold)
            }
        }

        if (profile == null) {
            Text("No profile loaded yet.", style = MaterialTheme.typography.bodySmall)
            return@Column
        }

        val activeMappings = profile.mappings.filter { it.mode == mode }

        // Interactive Landscape Viewport
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(20f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF101B28))
                .border(1.dp, TbSecondary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }

            // Left Stick marker
            val stickRadiusPx = with(density) { 28.dp.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (profile.leftStick.center.x * widthPx - stickRadiusPx).roundToInt(),
                            (profile.leftStick.center.y * heightPx - stickRadiusPx).roundToInt()
                        )
                    }
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(TbSecondary.copy(alpha = 0.25f))
                    .border(2.dp, TbSecondary, CircleShape)
                    .pointerInput(profile.id, profile.leftStick.center) {
                        var cx = profile.leftStick.center.x * widthPx
                        var cy = profile.leftStick.center.y * heightPx
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            cx = (cx + dragAmount.x).coerceIn(0f, widthPx)
                            cy = (cy + dragAmount.y).coerceIn(0f, heightPx)
                            viewModel.updateLeftStickCenter(
                                NormalizedPoint(cx / widthPx, cy / heightPx)
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("LS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }

            // Button markers
            activeMappings.forEach { mapping ->
                val markerRadiusPx = with(density) { 20.dp.toPx() }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (mapping.position.x * widthPx - markerRadiusPx).roundToInt(),
                                (mapping.position.y * heightPx - markerRadiusPx).roundToInt()
                            )
                        }
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(TbAccent.copy(alpha = 0.28f))
                        .border(1.5.dp, TbAccent, CircleShape)
                        .pointerInput(mapping.id, mapping.position) {
                            var cx = mapping.position.x * widthPx
                            var cy = mapping.position.y * heightPx
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                cx = (cx + dragAmount.x).coerceIn(0f, widthPx)
                                cy = (cy + dragAmount.y).coerceIn(0f, heightPx)
                                viewModel.updateProfileMappingPosition(
                                    mapping.id,
                                    NormalizedPoint(cx / widthPx, cy / heightPx)
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        mappingKeyLabel(mapping.keyCode).take(4),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }
            }
        }

        // Dedicated Left Joystick calibration card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = TbSurface)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Left Virtual Joystick", fontWeight = FontWeight.SemiBold, color = TbSecondary)
                    Text(
                        "Center (${"%.3f".format(profile.leftStick.center.x)}, ${"%.3f".format(profile.leftStick.center.y)}) • Radius ${"%.3f".format(profile.leftStick.maxRadius)} • DZ ${(profile.leftStick.deadZone * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = { editingLeftStick = true }) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Joystick", modifier = Modifier.size(18.dp), tint = TbSecondary)
                }
            }
        }

        Text(
            "Mappings (${activeMappings.size}) — ${mode.name}",
            style = MaterialTheme.typography.labelMedium,
            color = TbTextSecondary
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(activeMappings, key = { it.id }) { m ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = TbSurface)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.label, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${mappingKeyLabel(m.keyCode)} • ${m.actionType.name} • (${"%.3f".format(m.position.x)}, ${"%.3f".format(m.position.y)})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        IconButton(onClick = { editingMapping = m }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp), tint = TbAccent)
                        }
                        IconButton(onClick = { viewModel.duplicateMapping(m) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.deleteMapping(m.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showCreateWizard && profile != null) {
        MappingEditorDialog(
            title = "Create Custom Movement",
            initialMapping = ButtonMapping(
                id = UUID.randomUUID().toString(),
                label = "",
                mode = mode,
                keyCode = KeyEvent.KEYCODE_BUTTON_A,
                actionType = ActionType.TAP,
                position = NormalizedPoint(0.50f, 0.50f),
                durationMs = 120L
            ),
            controllerState = controllerState,
            autoCaptureOnOpen = true,
            onDismiss = { showCreateWizard = false },
            onSave = { created ->
                viewModel.saveProfile(profile.copy(mappings = profile.mappings + created))
                showCreateWizard = false
            }
        )
    }

    editingMapping?.let { original ->
        MappingEditorDialog(
            title = "Edit Mapping & Calibration",
            initialMapping = original,
            controllerState = controllerState,
            autoCaptureOnOpen = false,
            onDismiss = { editingMapping = null },
            onSave = { updated ->
                viewModel.updateMapping(updated)
                editingMapping = null
            }
        )
    }

    if (editingLeftStick && profile != null) {
        EditJoystickDialog(
            config = profile.leftStick,
            onDismiss = { editingLeftStick = false },
            onSave = { updated ->
                viewModel.saveProfile(profile.copy(leftStick = updated))
                editingLeftStick = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MappingEditorDialog(
    title: String,
    initialMapping: ButtonMapping,
    controllerState: LiveControllerState,
    autoCaptureOnOpen: Boolean,
    onDismiss: () -> Unit,
    onSave: (ButtonMapping) -> Unit
) {
    var label by remember(initialMapping.id) { mutableStateOf(initialMapping.label) }
    var selectedKeyCode by remember(initialMapping.id) { mutableIntStateOf(initialMapping.keyCode) }
    var selectedAction by remember(initialMapping.id) { mutableStateOf(initialMapping.actionType) }
    var selectedMode by remember(initialMapping.id) { mutableStateOf(initialMapping.mode) }
    var posX by remember(initialMapping.id) { mutableFloatStateOf(initialMapping.position.x) }
    var posY by remember(initialMapping.id) { mutableFloatStateOf(initialMapping.position.y) }
    var durationMs by remember(initialMapping.id) { mutableFloatStateOf(initialMapping.durationMs.toFloat()) }
    var isCapturing by remember(initialMapping.id) { mutableStateOf(autoCaptureOnOpen) }

    // Remember starting keycode so we only react to a NEW button press or stick push
    val startKeyCode = remember(initialMapping.id) { controllerState.lastKeyCode }

    LaunchedEffect(
        isCapturing,
        controllerState.lastKeyCode,
        controllerState.leftX,
        controllerState.leftY,
        controllerState.rightX,
        controllerState.rightY
    ) {
        if (!isCapturing) return@LaunchedEffect
        val key = controllerState.lastKeyCode
        if (key != null && key != startKeyCode) {
            selectedKeyCode = key
            isCapturing = false
            return@LaunchedEffect
        }
        val thresh = 0.6f
        when {
            abs(controllerState.leftY) > thresh && controllerState.leftY < 0 -> {
                selectedKeyCode = KEYCODE_LS_UP; selectedAction = ActionType.JOYSTICK; isCapturing = false
            }
            abs(controllerState.leftY) > thresh && controllerState.leftY > 0 -> {
                selectedKeyCode = KEYCODE_LS_DOWN; selectedAction = ActionType.JOYSTICK; isCapturing = false
            }
            abs(controllerState.leftX) > thresh && controllerState.leftX < 0 -> {
                selectedKeyCode = KEYCODE_LS_LEFT; selectedAction = ActionType.JOYSTICK; isCapturing = false
            }
            abs(controllerState.leftX) > thresh && controllerState.leftX > 0 -> {
                selectedKeyCode = KEYCODE_LS_RIGHT; selectedAction = ActionType.JOYSTICK; isCapturing = false
            }
            abs(controllerState.rightY) > thresh && controllerState.rightY < 0 -> {
                selectedKeyCode = KEYCODE_RS_UP; selectedAction = ActionType.JOYSTICK; isCapturing = false
            }
            abs(controllerState.rightY) > thresh && controllerState.rightY > 0 -> {
                selectedKeyCode = KEYCODE_RS_DOWN; selectedAction = ActionType.JOYSTICK; isCapturing = false
            }
            abs(controllerState.rightX) > thresh && controllerState.rightX < 0 -> {
                selectedKeyCode = KEYCODE_RS_LEFT; selectedAction = ActionType.JOYSTICK; isCapturing = false
            }
            abs(controllerState.rightX) > thresh && controllerState.rightX > 0 -> {
                selectedKeyCode = KEYCODE_RS_RIGHT; selectedAction = ActionType.JOYSTICK; isCapturing = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Movement / Variable Name (e.g. Pass, Left Stick Up)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Live auto-detect capture box
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCapturing) TbAccent.copy(alpha = 0.16f) else Color(0xFF1A222E)
                    )
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isCapturing) {
                                "Listening... press ANY button or move Left/Right Joystick"
                            } else {
                                "Detected Input: ${mappingKeyLabel(selectedKeyCode)} (code $selectedKeyCode)"
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCapturing) TbAccent else Color.White,
                            fontSize = 12.sp
                        )
                        OutlinedButton(onClick = { isCapturing = !isCapturing }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (isCapturing) "Cancel Listening" else "Press Controller Key / Stick to Detect")
                        }
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PRESET_KEY_CODES.forEach { code ->
                        FilterChip(
                            selected = selectedKeyCode == code,
                            onClick = { selectedKeyCode = code; isCapturing = false },
                            label = { Text(mappingKeyLabel(code), fontSize = 11.sp) }
                        )
                    }
                }

                Text("Action Type", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ActionType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedAction == type,
                            onClick = { selectedAction = type },
                            label = { Text(type.name, fontSize = 11.sp) }
                        )
                    }
                }

                Text("Mode", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayMode.entries.forEach { pm ->
                        FilterChip(
                            selected = selectedMode == pm,
                            onClick = { selectedMode = pm },
                            label = { Text(pm.name) }
                        )
                    }
                }

                Text("Position X: ${"%.3f".format(posX)}  (or drag on canvas after saving)", style = MaterialTheme.typography.bodySmall)
                Slider(value = posX, onValueChange = { posX = it }, valueRange = 0f..1f)

                Text("Position Y: ${"%.3f".format(posY)}", style = MaterialTheme.typography.bodySmall)
                Slider(value = posY, onValueChange = { posY = it }, valueRange = 0f..1f)

                Text("Duration: ${durationMs.toInt()} ms", style = MaterialTheme.typography.bodySmall)
                Slider(value = durationMs, onValueChange = { durationMs = it }, valueRange = 40f..600f)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalLabel = label.ifBlank { mappingKeyLabel(selectedKeyCode) }
                    onSave(
                        initialMapping.copy(
                            label = finalLabel,
                            keyCode = selectedKeyCode,
                            actionType = selectedAction,
                            mode = selectedMode,
                            position = NormalizedPoint(posX, posY).clamped(),
                            durationMs = durationMs.toLong()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = TbAccent)
            ) {
                Text("Save", color = Color(0xFF062318), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditJoystickDialog(
    config: AnalogStickConfig,
    onDismiss: () -> Unit,
    onSave: (AnalogStickConfig) -> Unit
) {
    var centerX by remember { mutableFloatStateOf(config.center.x) }
    var centerY by remember { mutableFloatStateOf(config.center.y) }
    var maxRadius by remember { mutableFloatStateOf(config.maxRadius) }
    var deadZone by remember { mutableFloatStateOf(config.deadZone) }
    var sensitivity by remember { mutableFloatStateOf(config.sensitivity) }
    var invertX by remember { mutableStateOf(config.invertX) }
    var invertY by remember { mutableStateOf(config.invertY) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Calibrate Left Virtual Joystick") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Center X: ${"%.3f".format(centerX)}", style = MaterialTheme.typography.bodySmall)
                Slider(value = centerX, onValueChange = { centerX = it }, valueRange = 0f..1f)

                Text("Center Y: ${"%.3f".format(centerY)}", style = MaterialTheme.typography.bodySmall)
                Slider(value = centerY, onValueChange = { centerY = it }, valueRange = 0f..1f)

                Text("Max Radius: ${"%.3f".format(maxRadius)}", style = MaterialTheme.typography.bodySmall)
                Slider(value = maxRadius, onValueChange = { maxRadius = it }, valueRange = 0.03f..0.25f)

                Text("Dead Zone: ${(deadZone * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(value = deadZone, onValueChange = { deadZone = it }, valueRange = 0.02f..0.45f)

                Text("Sensitivity: ${"%.2f".format(sensitivity)}x", style = MaterialTheme.typography.bodySmall)
                Slider(value = sensitivity, onValueChange = { sensitivity = it }, valueRange = 0.5f..2.0f)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Invert X Axis")
                    Switch(checked = invertX, onCheckedChange = { invertX = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Invert Y Axis")
                    Switch(checked = invertY, onCheckedChange = { invertY = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        config.copy(
                            center = NormalizedPoint(centerX, centerY).clamped(),
                            maxRadius = maxRadius,
                            deadZone = deadZone,
                            sensitivity = sensitivity,
                            invertX = invertX,
                            invertY = invertY
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = TbAccent)
            ) {
                Text("Save", color = Color(0xFF062318), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
