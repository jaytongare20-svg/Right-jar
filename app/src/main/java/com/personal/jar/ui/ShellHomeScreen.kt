package com.personal.jar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.jar.DeviceAppInfo
import com.personal.jar.JarUiState
import com.personal.jar.ui.theme.JarTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ShellHomeScreen(
    state: JarUiState,
    heldCount: Int,
    vpnActive: Boolean,
    overlayShowing: Boolean,
    onToggleContainer: (Boolean) -> Unit,
    onToggleDataKill: () -> Unit,
    onToggleHoldNoti: () -> Unit,
    onToggleOverlay: () -> Unit,
    onRevert: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenScope: () -> Unit,
    onOpenVault: () -> Unit,
    onBiometricExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val timeText = remember(nowMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis) {
        SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date(nowMillis)).uppercase(Locale.getDefault())
    }

    val activeProfile = state.activeProfile
    val profileAccent = profileAccentColor(activeProfile?.id ?: "focus")
    val profileBg = profileContainerColor(activeProfile?.id ?: "focus")

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Tactical Launcher Header + Live Clock + Biometric Exit
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            text = if (state.containerActive) "JAR ACTIVE" else "STANDBY",
                            accent = if (state.containerActive) MaterialTheme.colorScheme.primary else JarTheme.extended.textMuted,
                            containerColor = if (state.containerActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "OFFLINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = JarTheme.extended.focusAccent
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$dateText  •  COM.PERSONAL.JAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Biometric Exit Action
                OutlinedButton(
                    onClick = onBiometricExit,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("biometric_exit_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = if (state.biometricExitRequired) Icons.Default.Fingerprint else Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "Exit JAR Shell",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Exit",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Active Profile Telemetry Card
        item {
            JarCard(
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = profileAccent.copy(alpha = 0.4f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ACTIVE PROFILE",
                            style = MaterialTheme.typography.labelSmall,
                            color = JarTheme.extended.textMuted
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = activeProfile?.name ?: "Focus",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    StatusPill(
                        text = activeProfile?.refreshLabel ?: "60Hz",
                        accent = profileAccent,
                        containerColor = profileBg,
                        showDot = false
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricChip(
                        icon = Icons.Default.DisplaySettings,
                        label = "TARGET",
                        value = activeProfile?.resolutionLabel ?: "505x1150",
                        accent = profileAccent,
                        modifier = Modifier.weight(1f)
                    )
                    MetricChip(
                        icon = Icons.Default.Layers,
                        label = "DPI",
                        value = "${activeProfile?.dpi ?: 220}",
                        accent = profileAccent,
                        modifier = Modifier.weight(0.75f)
                    )
                    MetricChip(
                        icon = Icons.Default.Speed,
                        label = "ANIM",
                        value = "${activeProfile?.windowAnimScale ?: 0.5f}x",
                        accent = profileAccent,
                        modifier = Modifier.weight(0.75f)
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenProfiles,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_profiles_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = profileBg,
                            contentColor = profileAccent
                        ),
                        border = BorderStroke(1.dp, profileAccent.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Tune Profile")
                    }

                    OutlinedButton(
                        onClick = onRevert,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_revert_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, JarTheme.extended.hairline)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Restore,
                            contentDescription = "Revert to original settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Revert", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        // Control Center 2x2 Quick Grid
        item {
            SectionHeader(
                title = "Control Center",
                subtitle = "Zero-server local shell switches"
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ControlTile(
                        title = "Data-Kill",
                        subtitle = if (vpnActive) "Sinkhole active" else "Traffic open",
                        icon = Icons.Default.VpnLock,
                        active = vpnActive,
                        accent = JarTheme.extended.killAccent,
                        containerColor = JarTheme.extended.killContainer,
                        onClick = onToggleDataKill,
                        testTag = "tile_data_kill",
                        modifier = Modifier.weight(1f)
                    )
                    ControlTile(
                        title = "NotiVault",
                        subtitle = if (state.holdNotifications) "$heldCount held" else "Hold paused",
                        icon = Icons.Default.NotificationsOff,
                        active = state.holdNotifications,
                        accent = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        onClick = onToggleHoldNoti,
                        testTag = "tile_noti_vault",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ControlTile(
                        title = "Focus Pill",
                        subtitle = if (overlayShowing) "Overlay live" else "Overlay off",
                        icon = Icons.Outlined.PictureInPictureAlt,
                        active = overlayShowing,
                        accent = JarTheme.extended.focusAccent,
                        containerColor = JarTheme.extended.focusContainer,
                        onClick = onToggleOverlay,
                        testTag = "tile_focus_overlay",
                        modifier = Modifier.weight(1f)
                    )
                    ControlTile(
                        title = "Container",
                        subtitle = if (state.containerActive) "Scoped active" else "Standby",
                        icon = if (state.containerActive) Icons.Default.Lock else Icons.Default.LockOpen,
                        active = state.containerActive,
                        accent = JarTheme.extended.gamingAccent,
                        containerColor = JarTheme.extended.gamingContainer,
                        onClick = { onToggleContainer(!state.containerActive) },
                        testTag = "tile_container_state",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Scoped Apps Launcher
        item {
            SectionHeader(
                title = "Scoped Apps (${state.scopedApps.size})",
                subtitle = "Only jar_packages run inside this launcher",
                trailing = {
                    TextButton(
                        onClick = onOpenScope,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("edit_scope_button")
                    ) {
                        Text("Edit Scope")
                    }
                }
            )
        }

        if (state.scopedApps.isEmpty()) {
            item {
                JarCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = JarTheme.extended.textMuted,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "No apps in jar_packages",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Add apps in the Scope tab to launch them here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.scopedApps, key = { it.packageName }) { app ->
                ScopedLauncherRow(
                    app = app,
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = { onLaunchApp(app.packageName) }
                )
            }
        }

        // NotiVault quick link when notifications are queued
        if (heldCount > 0) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenVault)
                        .testTag("held_notifications_banner"),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$heldCount notification${if (heldCount == 1) "" else "s"} held in NotiVault",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "View Vault →",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ControlTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    containerColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bg = if (active) containerColor else MaterialTheme.colorScheme.surface
    val border = if (active) accent.copy(alpha = 0.6f) else JarTheme.extended.hairline
    val iconTint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = modifier
            .heightIn(min = 78.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ScopedLauncherRow(
    app: DeviceAppInfo,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("launch_app_${app.packageName}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, JarTheme.extended.hairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconBadge(
                label = app.label,
                drawable = app.icon,
                accent = if (app.isInstalled) accent else JarTheme.extended.textMuted
            )
            Spacer(Modifier.width(12.dp))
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
            Spacer(Modifier.width(8.dp))
            if (app.isInstalled && app.isLaunchable) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Launch ${app.label}",
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                StatusPill(
                    text = "PINNED",
                    accent = JarTheme.extended.textMuted,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    showDot = false
                )
            }
        }
    }
}
