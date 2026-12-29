package com.personal.jar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.jar.JarUiState
import com.personal.jar.ProfileEngine
import com.personal.jar.ui.theme.JarTheme

@Composable
fun ProfilesScreen(
    state: JarUiState,
    onSelectAndApply: (ProfileEngine.JarProfile) -> Unit,
    onUpdateProfile: (ProfileEngine.JarProfile) -> Unit,
    onPickWallpaper: (String) -> Unit,
    onCaptureBackup: () -> Unit,
    onRevert: () -> Unit,
    onCopyText: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingId by remember(state.activeProfileId) { mutableStateOf(state.activeProfileId) }
    val selected = state.profiles.firstOrNull { it.id == editingId } ?: state.activeProfile

    var customWidth by remember(selected?.id, selected?.width) {
        mutableStateOf(selected?.width?.toString() ?: "505")
    }
    var customHeight by remember(selected?.id, selected?.height) {
        mutableStateOf(selected?.height?.toString() ?: "1150")
    }
    var customDpi by remember(selected?.id, selected?.dpi) {
        mutableStateOf(selected?.dpi?.toString() ?: "220")
    }

    val accent = profileAccentColor(selected?.id ?: "focus")
    val bgAccent = profileContainerColor(selected?.id ?: "focus")

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Display Profiles",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Local JSON profiles for Redmi 14C • Real display: ${state.currentDisplaySize} @ ${state.currentDisplayDpi} DPI",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Profile selector row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.profiles.forEach { profile ->
                    val isSelected = profile.id == selected?.id
                    val pAccent = profileAccentColor(profile.id)
                    val pBg = profileContainerColor(profile.id)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { editingId = profile.id }
                            .testTag("profile_tab_${profile.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) pBg else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (isSelected) pAccent else JarTheme.extended.hairline)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelected) pAccent else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = profile.resolutionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${profile.dpi} DPI • ${profile.refreshLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) pAccent else JarTheme.extended.textMuted
                            )
                        }
                    }
                }
            }
        }

        if (selected != null) {
            // Resolution Presets & Custom Inputs
            item {
                JarCard(borderColor = accent.copy(alpha = 0.35f)) {
                    Text(
                        text = "RESOLUTION PRESETS (${selected.name.uppercase()})",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileEngine.PRESET_RESOLUTIONS.forEach { preset ->
                            val active = selected.width == preset.width && selected.height == preset.height
                            FilterChip(
                                selected = active,
                                onClick = {
                                    onUpdateProfile(
                                        selected.copy(
                                            width = preset.width,
                                            height = preset.height,
                                            dpi = preset.recommendedDpi
                                        )
                                    )
                                },
                                label = {
                                    Text(
                                        text = "${preset.label} · ${preset.recommendedDpi}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("preset_${preset.width}x${preset.height}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = bgAccent,
                                    selectedLabelColor = accent
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customWidth,
                            onValueChange = { customWidth = it.filter(Char::isDigit).take(4) },
                            label = { Text("Width") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_width_input")
                        )
                        OutlinedTextField(
                            value = customHeight,
                            onValueChange = { customHeight = it.filter(Char::isDigit).take(4) },
                            label = { Text("Height") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_height_input")
                        )
                        OutlinedTextField(
                            value = customDpi,
                            onValueChange = { customDpi = it.filter(Char::isDigit).take(3) },
                            label = { Text("DPI") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(0.85f)
                                .testTag("custom_dpi_input")
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            val w = (customWidth.toIntOrNull() ?: selected.width).coerceIn(240, 2400)
                            val h = (customHeight.toIntOrNull() ?: selected.height).coerceIn(320, 4800)
                            val d = (customDpi.toIntOrNull() ?: selected.dpi).coerceIn(100, 640)
                            onUpdateProfile(selected.copy(width = w, height = h, dpi = d))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("save_custom_resolution_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Custom Resolution / DPI")
                    }
                }
            }

            // Refresh Rate Preference + Hardware Caveat
            item {
                JarCard {
                    Text(
                        text = "REFRESH RATE PREFERENCE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileEngine.REFRESH_OPTIONS.forEach { hz ->
                            val active = selected.refreshRateHz == hz
                            FilterChip(
                                selected = active,
                                onClick = { onUpdateProfile(selected.copy(refreshRateHz = hz)) },
                                label = { Text("${hz}Hz", style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("refresh_${hz}hz"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = bgAccent,
                                    selectedLabelColor = accent
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = JarTheme.extended.gamingAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = ProfileEngine.REFRESH_RATE_CAVEAT,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Animation Scales
            item {
                JarCard {
                    Text(
                        text = "ANIMATION SCALES",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    ScaleSelectorRow(
                        label = "Window",
                        value = selected.windowAnimScale,
                        onSelect = { onUpdateProfile(selected.copy(windowAnimScale = it)) }
                    )
                    Spacer(Modifier.height(8.dp))
                    ScaleSelectorRow(
                        label = "Transition",
                        value = selected.transitionAnimScale,
                        onSelect = { onUpdateProfile(selected.copy(transitionAnimScale = it)) }
                    )
                    Spacer(Modifier.height(8.dp))
                    ScaleSelectorRow(
                        label = "Animator",
                        value = selected.animatorDurationScale,
                        onSelect = { onUpdateProfile(selected.copy(animatorDurationScale = it)) }
                    )
                }
            }

            // Wallpaper URI Picker
            item {
                JarCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PROFILE WALLPAPER URI",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = selected.wallpaperUri?.substringAfterLast('/') ?: "No custom wallpaper selected",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!selected.wallpaperUri.isNullOrBlank()) {
                            IconButton(
                                onClick = { onUpdateProfile(selected.copy(wallpaperUri = null)) },
                                modifier = Modifier.testTag("clear_wallpaper_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Clear wallpaper",
                                    tint = JarTheme.extended.killAccent
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onPickWallpaper(selected.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("pick_wallpaper_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Local Image (Zero Permission)")
                    }
                }
            }

            // Apply Profile Action
            item {
                Button(
                    onClick = { onSelectAndApply(selected) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("apply_profile_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.background
                    )
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Apply ${selected.name} (${selected.resolutionLabel} • ${selected.refreshLabel})",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Last apply result report
        state.lastApplyResult?.let { result ->
            item {
                JarCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LAST RUN: ${result.profileName.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = { onCopyText("JAR Shell Commands", result.shellCommands) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("copy_shell_commands_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Cmds")
                        }
                    }
                    result.appliedDirectly.forEach { line ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Icon(Icons.Default.CheckCircle, null, tint = JarTheme.extended.focusAccent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    result.requiresShellOrGrant.forEach { line ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Icon(Icons.Default.Info, null, tint = JarTheme.extended.gamingAccent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .border(1.dp, JarTheme.extended.hairline, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = result.shellCommands,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Original Backup & 1-Tap Revert
        item {
            val backup = state.originalBackup
            JarCard {
                Text(
                    text = "ORIGINAL DISPLAY BACKUP",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (backup != null) {
                        "${backup.sizeLabel}  •  ${backup.densityDpi} DPI  •  Anim ${backup.windowAnimScale}/${backup.transitionAnimScale}/${backup.animatorDurationScale}x  •  Max ${backup.peakRefreshRateHz.toInt()}Hz"
                    } else {
                        "No baseline captured yet"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCaptureBackup,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("capture_backup_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Recapture")
                    }
                    Button(
                        onClick = onRevert,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("profiles_revert_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(Icons.Default.Restore, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("1-Tap Revert")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ScaleSelectorRow(
    label: String,
    value: Float,
    onSelect: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                ProfileEngine.formatScale(value),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ProfileEngine.ANIMATION_SCALE_OPTIONS.forEach { option ->
                val selected = option == value
                FilterChip(
                    selected = selected,
                    onClick = { onSelect(option) },
                    label = {
                        Text(
                            text = ProfileEngine.formatScale(option),
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
    }
}
