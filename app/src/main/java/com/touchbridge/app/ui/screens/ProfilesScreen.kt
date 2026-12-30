package com.touchbridge.app.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.touchbridge.app.ui.theme.TbAccent
import com.touchbridge.app.ui.theme.TbSurface
import com.touchbridge.app.ui.viewmodel.MainViewModel

@Composable
fun ProfilesScreen(viewModel: MainViewModel) {
    val profiles by viewModel.profiles.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val exportedJson by viewModel.exportedJson.collectAsState()

    var showCreateDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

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
            Column {
                Text("Profiles", style = MaterialTheme.typography.headlineSmall)
                Text("Stored offline in Room database", style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Create Profile", tint = TbAccent)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.exportAllProfiles() }, modifier = Modifier.weight(1f)) {
                Text("Export JSON")
            }
            OutlinedButton(onClick = { showImportDialog = true }, modifier = Modifier.weight(1f)) {
                Text("Import JSON")
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(profiles, key = { it.id }) { p ->
                val isSelected = p.id == prefs.selectedProfileId
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = TbSurface)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${p.gameName} • ${p.mappings.size} mappings • ${p.gestures.size} gestures",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (isSelected) StatusPill("ACTIVE", TbAccent)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = { viewModel.selectProfile(p) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) Color(0xFF233042) else TbAccent
                                )
                            ) {
                                Text(
                                    if (isSelected) "Active" else "Load",
                                    color = if (isSelected) Color.White else Color(0xFF062318),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(onClick = { viewModel.duplicateProfile(p) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate")
                            }
                            if (!p.isDefault) {
                                IconButton(onClick = { viewModel.deleteProfile(p) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var game by remember { mutableStateOf("EA SPORTS FC Mobile") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Profile Name") }, singleLine = true)
                    OutlinedTextField(value = game, onValueChange = { game = it }, label = { Text("Game Name") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.createBlankProfile(name, game)
                    showCreateDialog = false
                }) { Text("Create") }
            },
            dismissButton = { OutlinedButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    if (showImportDialog) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Profile JSON") },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    placeholder = { Text("Paste exported TouchBridge JSON...") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.importProfilesJson(raw)
                    showImportDialog = false
                }) { Text("Import") }
            },
            dismissButton = { OutlinedButton(onClick = { showImportDialog = false }) { Text("Cancel") } }
        )
    }

    exportedJson?.let { json ->
        AlertDialog(
            onDismissRequest = { viewModel.clearExportedJson() },
            title = { Text("Exported Profile Backup") },
            text = {
                OutlinedTextField(
                    value = json,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().height(220.dp)
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.clearExportedJson() }) { Text("Close") }
            }
        )
    }
}
