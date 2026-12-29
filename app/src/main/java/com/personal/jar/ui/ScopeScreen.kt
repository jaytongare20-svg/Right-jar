package com.personal.jar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.jar.BiometricExit
import com.personal.jar.JarUiState
import com.personal.jar.ProfileEngine
import com.personal.jar.ui.theme.JarTheme

@Composable
fun ScopeScreen(
    state: JarUiState,
    onAddPackage: (String) -> Unit,
    onRemovePackage: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onToggleBiometricExit: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenWriteSystemSettings: () -> Unit,
    onOpenListenerSettings: () -> Unit,
    onCopyAdbGrant: () -> Unit,
    modifier: Modifier = Modifier
) {
    var manualPkg by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }

    val filteredInstalled = remember(state.installedApps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) state.installedApps
        else state.installedApps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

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
                    text = "jar_packages & Gate",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Manage container scope, biometric exit gate, and local permissions",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // System Readiness & Biometric Exit Gate Card
        item {
            JarCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Biometric Exit Gate",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            val readyText = when (state.permissions.biometricReadiness) {
                                BiometricExit.Readiness.Ready -> "Hardware ready"
                                BiometricExit.Readiness.NotEnrolled -> "No PIN/biometric enrolled"
                                BiometricExit.Readiness.Unavailable -> "Biometric unavailable"
                            }
                            Text(
                                text = readyText,
                                style = MaterialTheme.typography.labelSmall,
                                color = JarTheme.extended.textMuted
                            )
                        }
                    }
                    Switch(
                        checked = state.biometricExitRequired,
                        onCheckedChange = onToggleBiometricExit,
                        modifier = Modifier.testTag("biometric_gate_switch")
                    )
                }

                Spacer(Modifier.height(12.dp))

                PermissionRow(
                    title = "WRITE_SECURE_SETTINGS",
                    subtitle = if (state.permissions.writeSecureSettings) "Granted (animation scales writable)" else "Grant once via ADB — no helper app",
                    granted = state.permissions.writeSecureSettings,
                    actionLabel = "Copy ADB",
                    actionIcon = Icons.Default.ContentCopy,
                    onAction = onCopyAdbGrant,
                    testTag = "copy_adb_grant_button"
                )
                Spacer(Modifier.height(8.dp))
                PermissionRow(
                    title = "Modify system settings",
                    subtitle = if (state.permissions.writeSystemSettings) "Granted (Hz preference writable)" else "Needed for peak/min refresh rate",
                    granted = state.permissions.writeSystemSettings,
                    actionLabel = "Open",
                    onAction = onOpenWriteSystemSettings,
                    testTag = "open_write_settings_button"
                )
                Spacer(Modifier.height(8.dp))
                PermissionRow(
                    title = "Notification Listener",
                    subtitle = if (state.permissions.notiListenerGranted) "Granted (NotiVault active)" else "Required to hold jar_packages alerts",
                    granted = state.permissions.notiListenerGranted,
                    actionLabel = "Open",
                    onAction = onOpenListenerSettings,
                    testTag = "open_noti_access_button"
                )
                Spacer(Modifier.height(8.dp))
                PermissionRow(
                    title = "Display over other apps",
                    subtitle = if (state.permissions.overlayAllowed) "Granted (Focus Pill ready)" else "Optional for floating return pill",
                    granted = state.permissions.overlayAllowed,
                    actionLabel = "Open",
                    onAction = onOpenOverlaySettings,
                    testTag = "open_overlay_settings_button"
                )
            }
        }

        // Manual Package Add
        item {
            JarCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ADD PACKAGE ID",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onResetDefaults,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reset_defaults_button")
                    ) {
                        Icon(Icons.Default.Restore, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Defaults")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualPkg,
                        onValueChange = { manualPkg = it.trim() },
                        placeholder = { Text("com.dts.freefiremax") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_package_input")
                    )
                    Button(
                        onClick = {
                            if (manualPkg.isNotBlank()) {
                                onAddPackage(manualPkg)
                                manualPkg = ""
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("add_package_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add package")
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
        }

        // Active jar_packages
        item {
            SectionHeader(
                title = "Active jar_packages (${state.scopedApps.size})",
                subtitle = "Default: Free Fire MAX, NewPipe, Telegram"
            )
        }

        items(state.scopedApps, key = { "scoped_${it.packageName}" }) { app ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIconBadge(
                        label = app.label,
                        drawable = app.icon,
                        accent = MaterialTheme.colorScheme.primary,
                        size = 38.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${app.packageName}${if (!app.isInstalled) " • not installed" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = JarTheme.extended.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onRemovePackage(app.packageName) },
                        modifier = Modifier.testTag("remove_pkg_${app.packageName}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove ${app.label}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Device Installed Apps Picker
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Installed Device Apps (${filteredInstalled.size})",
                subtitle = "Toggle to include in jar_packages"
            )
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Search installed apps or package ID") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_installed_apps_input")
            )
        }

        items(filteredInstalled, key = { "inst_${it.packageName}" }) { app ->
            val inScope = app.packageName in state.jarPackages
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, JarTheme.extended.hairline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIconBadge(
                        label = app.label,
                        drawable = app.icon,
                        accent = if (inScope) MaterialTheme.colorScheme.primary else JarTheme.extended.textMuted,
                        size = 38.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = JarTheme.extended.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = inScope,
                        onCheckedChange = { checked ->
                            if (checked) onAddPackage(app.packageName)
                            else onRemovePackage(app.packageName)
                        },
                        modifier = Modifier.testTag("toggle_scope_${app.packageName}")
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String,
    actionIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                contentDescription = null,
                tint = if (granted) JarTheme.extended.focusAccent else JarTheme.extended.gamingAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = JarTheme.extended.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(
            onClick = onAction,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(testTag),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) {
            if (actionIcon != null) {
                Icon(actionIcon, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(actionLabel, style = MaterialTheme.typography.labelMedium)
        }
    }
}
