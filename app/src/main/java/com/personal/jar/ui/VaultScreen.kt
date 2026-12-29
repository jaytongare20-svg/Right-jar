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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.jar.JarUiState
import com.personal.jar.NotiVaultService
import com.personal.jar.ui.theme.JarTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VaultScreen(
    state: JarUiState,
    heldNotifications: List<NotiVaultService.HeldNotification>,
    listenerConnected: Boolean,
    lastFlushSummary: String?,
    vpnActive: Boolean,
    vpnDroppedPackets: Long,
    vpnScopeLabel: String,
    onToggleDataKill: () -> Unit,
    onSetDataKillScoped: (Boolean) -> Unit,
    onMasterUnblock: () -> Unit,
    onToggleHoldNoti: (Boolean) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onFlushSummary: () -> Unit,
    onClearQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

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
                    text = "Vault & Sinkhole",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Local notification quarantine + zero-server VPN drop switch",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Data-Kill Sinkhole VPN Card
        item {
            JarCard(
                containerColor = if (vpnActive) JarTheme.extended.killContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface,
                borderColor = if (vpnActive) JarTheme.extended.killAccent.copy(alpha = 0.65f) else JarTheme.extended.hairline
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.VpnLock,
                            contentDescription = null,
                            tint = if (vpnActive) JarTheme.extended.killAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Data-Kill Sinkhole",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (vpnActive) "Active • $vpnScopeLabel" else "Offline local TUN drop ready",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (vpnActive) JarTheme.extended.killAccent else JarTheme.extended.textMuted
                            )
                        }
                    }
                    Switch(
                        checked = vpnActive,
                        onCheckedChange = { onToggleDataKill() },
                        modifier = Modifier.testTag("data_kill_switch")
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.dataKillScopedOnly,
                        onClick = { onSetDataKillScoped(true) },
                        label = { Text("jar_packages only") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("vpn_scope_jar_only")
                    )
                    FilterChip(
                        selected = !state.dataKillScopedOnly,
                        onClick = { onSetDataKillScoped(false) },
                        label = { Text("All device apps") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("vpn_scope_all_apps")
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricChip(
                        icon = Icons.Default.Shield,
                        label = "DROPPED PKTS",
                        value = vpnDroppedPackets.toString(),
                        accent = if (vpnActive) JarTheme.extended.killAccent else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onMasterUnblock,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("master_unblock_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, JarTheme.extended.hairline)
                    ) {
                        Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Master Unblock", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // NotiVault Service Card
        item {
            JarCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NotiVault Listener",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        val granted = state.permissions.notiListenerGranted
                        StatusPill(
                            text = when {
                                listenerConnected -> "CONNECTED"
                                granted -> "ENABLED (IDLE)"
                                else -> "ACCESS REQUIRED"
                            },
                            accent = if (granted) JarTheme.extended.focusAccent else JarTheme.extended.gamingAccent,
                            containerColor = if (granted) JarTheme.extended.focusContainer else JarTheme.extended.gamingContainer
                        )
                    }
                    Switch(
                        checked = state.holdNotifications,
                        onCheckedChange = onToggleHoldNoti,
                        modifier = Modifier.testTag("notivault_hold_switch")
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Holds notifications ONLY from jar_packages (${state.jarPackages.size} apps). Main-device notifications are never touched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onFlushSummary,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("flush_vault_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Flush (${heldNotifications.size})")
                    }
                    OutlinedButton(
                        onClick = onOpenNotificationSettings,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_listener_settings_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Notification listener settings", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Access")
                    }
                    if (heldNotifications.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearQueue,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("clear_vault_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear vault queue", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (!lastFlushSummary.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Last flush: $lastFlushSummary",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Held Queue Header
        item {
            SectionHeader(
                title = "Held Queue (${heldNotifications.size})",
                subtitle = "Queued while container active • flushed on exit"
            )
        }

        if (heldNotifications.isEmpty()) {
            item {
                JarCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = JarTheme.extended.textMuted,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Vault is clear",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "New alerts from scoped jar_packages will queue here silently.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(heldNotifications, key = { "${it.key}_${it.postTime}" }) { item ->
                JarCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.appLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = timeFmt.format(Date(item.postTime)),
                            style = MaterialTheme.typography.labelSmall,
                            color = JarTheme.extended.textMuted
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
