package com.touchbridge.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.touchbridge.app.ui.theme.TbSecondary
import com.touchbridge.app.ui.theme.TbSurface
import com.touchbridge.app.ui.viewmodel.MainViewModel

@Composable
fun GamesScreen(viewModel: MainViewModel) {
    val games by viewModel.installedGames.collectAsState()
    val isLoading by viewModel.isLoadingGames.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    var query by remember { mutableStateOf("") }

    val filtered = remember(games, query) {
        if (query.isBlank()) games
        else games.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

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
                Text("Game Manager", style = MaterialTheme.typography.headlineSmall)
                Text("Detected via Android PackageManager", style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { viewModel.refreshGames() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh Games")
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search installed games or packages...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        if (isLoading) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = TbAccent)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Scanning installed apps...", style = MaterialTheme.typography.bodySmall)
            }
        } else if (filtered.isEmpty()) {
            Text(
                "No matching launchable apps found. Tap refresh or clear search.",
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.packageName }) { game ->
                    val isSelected = prefs.selectedGamePackage == game.packageName
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = TbSurface)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(game.label, fontWeight = FontWeight.SemiBold)
                                    Text(game.packageName, style = MaterialTheme.typography.bodySmall)
                                }
                                if (game.isLikelyFcMobile) {
                                    StatusPill("FC MOBILE", TbAccent)
                                } else if (isSelected) {
                                    StatusPill("SELECTED", TbSecondary)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.selectGame(game) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isSelected) "Selected" else "Select")
                                }
                                Button(
                                    onClick = {
                                        viewModel.selectGame(game)
                                        viewModel.launchSelectedGame()
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = TbAccent)
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = Color(0xFF062318),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Launch", color = Color(0xFF062318), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
