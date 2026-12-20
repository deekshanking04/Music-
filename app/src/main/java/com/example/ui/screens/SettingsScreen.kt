package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.BlacklistedFolderEntity
import com.example.domain.model.AppPreferences
import com.example.domain.model.FolderItem
import com.example.domain.model.ShakeSensitivity
import com.example.domain.model.ThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    isScanning: Boolean,
    blacklistedFolders: List<BlacklistedFolderEntity>,
    allFolders: List<FolderItem>,
    bottomContentPadding: Dp,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicAlbumColorsChange: (Boolean) -> Unit,
    onCrossfadeSecChange: (Int) -> Unit,
    onShakeToSkipChange: (Boolean) -> Unit,
    onShakeSensitivityChange: (ShakeSensitivity) -> Unit,
    onMinDurationSecChange: (Int) -> Unit,
    onBlacklistFolder: (String, String) -> Unit,
    onUnblacklistFolder: (String) -> Unit,
    onRescanLibrary: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }

        // Appearance & Theme
        item {
            SettingsCard(icon = Icons.Rounded.Palette, title = "Appearance") {
                Text(
                    "Theme Mode",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dynamic Album-Art Colors", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Tint accents & backdrop from current track cover",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.dynamicAlbumColors,
                        onCheckedChange = onDynamicAlbumColorsChange
                    )
                }
            }
        }

        // Playback & Crossfade
        item {
            SettingsCard(icon = Icons.Rounded.Tune, title = "Playback & Audio") {
                Text(
                    "Crossfade Duration: ${if (preferences.crossfadeSec == 0) "Off (Gapless)" else "${preferences.crossfadeSec}s"}",
                    style = MaterialTheme.typography.titleSmall
                )
                Slider(
                    value = preferences.crossfadeSec.toFloat(),
                    onValueChange = { onCrossfadeSecChange(it.roundToInt()) },
                    valueRange = 0f..10f,
                    steps = 9
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Text(
                    "Minimum Track Duration Filter",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    "Ignore short ringtones and notification clips",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60).forEach { sec ->
                        FilterChip(
                            selected = preferences.minDurationSec == sec,
                            onClick = { onMinDurationSecChange(sec) },
                            label = { Text("< ${sec}s") }
                        )
                    }
                }
            }
        }

        // Shake to Skip
        item {
            SettingsCard(icon = Icons.Rounded.Sensors, title = "Motion Gestures") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Shake Phone to Skip", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Skip to the next song with a quick shake",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.shakeToSkip,
                        onCheckedChange = onShakeToSkipChange,
                        modifier = Modifier.testTag("shake_to_skip_switch")
                    )
                }
                if (preferences.shakeToSkip) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "Sensitivity",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShakeSensitivity.entries.forEach { sens ->
                            FilterChip(
                                selected = preferences.shakeSensitivity == sens,
                                onClick = { onShakeSensitivityChange(sens) },
                                label = { Text(sens.label) }
                            )
                        }
                    }
                }
            }
        }

        // Blacklisted Folders Manager
        item {
            SettingsCard(icon = Icons.Rounded.FolderOff, title = "Hidden & Blacklisted Folders") {
                if (blacklistedFolders.isEmpty()) {
                    Text(
                        "No folders hidden yet. Tap the eye icon on any folder in Library to hide it (e.g., WhatsApp Audio).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    blacklistedFolders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    folder.folderPath,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            IconButton(onClick = { onUnblacklistFolder(folder.folderPath) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Restore,
                                    contentDescription = "Restore folder",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                val visibleQuickHide = allFolders.filterNot { it.isBlacklisted }.take(3)
                if (visibleQuickHide.isNotEmpty()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Text(
                        "Quick Hide Folder",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        visibleQuickHide.forEach { f ->
                            FilterChip(
                                selected = false,
                                onClick = { onBlacklistFolder(f.path, f.name) },
                                label = { Text("Hide ${f.name}") }
                            )
                        }
                    }
                }
            }
        }

        // Rescan Library
        item {
            SettingsCard(icon = Icons.Rounded.Timer, title = "Media Library") {
                Button(
                    onClick = onRescanLibrary,
                    enabled = !isScanning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_rescan_button")
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Scanning Device Storage…")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Rescan Media Library")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}
