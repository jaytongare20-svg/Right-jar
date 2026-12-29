package com.personal.jar

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.personal.jar.ui.ProfilesScreen
import com.personal.jar.ui.ScopeScreen
import com.personal.jar.ui.ShellHomeScreen
import com.personal.jar.ui.VaultScreen
import com.personal.jar.ui.theme.JarShellTheme

enum class JarTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    SHELL(R.string.nav_shell, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_shell"),
    PROFILES(R.string.nav_profiles, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_profiles"),
    VAULT(R.string.nav_vault, Icons.Filled.Shield, Icons.Outlined.Shield, "nav_vault"),
    SCOPE(R.string.nav_scope, Icons.Filled.Apps, Icons.Outlined.Apps, "nav_scope")
}

/**
 * Lightweight custom launcher & control-center entry for JAR Shell.
 * Extends FragmentActivity so BiometricPrompt works cleanly across API 26–37.
 */
class MainActivity : FragmentActivity() {

    private val viewModel: JarShellViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            JarShellTheme {
                JarShellApp(
                    activity = this,
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissionsOnly()
    }
}

@Composable
private fun JarShellApp(
    activity: FragmentActivity,
    viewModel: JarShellViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val heldNotifications by viewModel.heldNotifications.collectAsStateWithLifecycle()
    val listenerConnected by viewModel.notiListenerConnected.collectAsStateWithLifecycle()
    val lastFlushSummary by viewModel.lastFlushSummary.collectAsStateWithLifecycle()
    val vpnActive by viewModel.vpnActive.collectAsStateWithLifecycle()
    val vpnDroppedPackets by viewModel.vpnDroppedPackets.collectAsStateWithLifecycle()
    val vpnScopeLabel by viewModel.vpnScopeLabel.collectAsStateWithLifecycle()
    val overlayShowing by viewModel.overlayShowing.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(JarTab.SHELL) }
    var pendingWallpaperProfileId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Back gesture returns to Shell home tab; pressing Back on Shell stays inside the container
    BackHandler(enabled = currentTab != JarTab.SHELL) {
        currentTab = JarTab.SHELL
    }

    // Activity result launcher for local VpnService consent
    val vpnPrepareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            viewModel.onVpnPermissionGrantedAndStart()
        } else {
            viewModel.setStatusBanner("VPN permission declined — sinkhole stays off")
        }
    }

    // Zero-permission Photo Picker for profile wallpaper URI
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val targetId = pendingWallpaperProfileId
        pendingWallpaperProfileId = null
        if (uri != null && targetId != null) {
            runCatching {
                activity.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val targetProfile = state.profiles.firstOrNull { it.id == targetId }
            if (targetProfile != null) {
                viewModel.updateProfile(targetProfile.copy(wallpaperUri = uri.toString()))
                viewModel.setStatusBanner("Saved wallpaper URI for ${targetProfile.name}")
            }
        }
    }

    // Runtime notification permission for Android 13+ batch flush summary
    val postNotiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.flushVaultSummary()
    }

    // Surface ViewModel status messages cleanly via Snackbar
    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.setStatusBanner(null)
        }
    }

    val toggleDataKill: () -> Unit = {
        if (vpnActive) {
            viewModel.masterUnblockDataKill()
        } else {
            val prepareIntent = VpnService.prepare(activity)
            if (prepareIntent != null) {
                vpnPrepareLauncher.launch(prepareIntent)
            } else {
                viewModel.onVpnPermissionGrantedAndStart()
            }
        }
    }

    val toggleOverlay: () -> Unit = {
        if (overlayShowing) {
            viewModel.toggleOverlay(false)
        } else if (!Settings.canDrawOverlays(activity)) {
            openOverlaySettings(activity)
            viewModel.setStatusBanner("Enable Display over other apps to show Focus Pill")
        } else {
            viewModel.toggleOverlay(true)
        }
    }

    val triggerFlush: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            postNotiLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.flushVaultSummary()
        }
    }

    val triggerBiometricExit: () -> Unit = {
        BiometricExit.promptAndExit(
            activity = activity,
            onSuccess = {
                // Flush queued jar_packages batch summary on container exit
                if (heldNotifications.isNotEmpty()) {
                    NotiVaultService.flushBatchSummary(activity)
                }
                viewModel.setContainerActive(false)
                val exited = BiometricExit.openMainSystemHome(activity)
                if (!exited) {
                    viewModel.setStatusBanner("Verified — no alternate system launcher found")
                }
            },
            onError = { err ->
                viewModel.setStatusBanner("Exit locked: $err")
            },
            onBypass = { info ->
                viewModel.setStatusBanner(info)
            }
        )
    }

    val copyToClipboard: (String, String) -> Unit = { label, text ->
        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        viewModel.setStatusBanner("Copied $label to clipboard")
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        JarTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab == JarTab.VAULT && heldNotifications.isNotEmpty()) {
                                                Badge { Text(heldNotifications.size.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        JarTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab == JarTab.VAULT && heldNotifications.isNotEmpty()) {
                                                Badge { Text(heldNotifications.size.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier.widthIn(max = 680.dp)
                    when (currentTab) {
                        JarTab.SHELL -> ShellHomeScreen(
                            state = state,
                            heldCount = heldNotifications.size,
                            vpnActive = vpnActive,
                            overlayShowing = overlayShowing,
                            onToggleContainer = viewModel::setContainerActive,
                            onToggleDataKill = toggleDataKill,
                            onToggleHoldNoti = { viewModel.setHoldNotifications(!state.holdNotifications) },
                            onToggleOverlay = toggleOverlay,
                            onRevert = viewModel::revertToOriginal,
                            onLaunchApp = { viewModel.launchScopedApp(it) },
                            onOpenProfiles = { currentTab = JarTab.PROFILES },
                            onOpenScope = { currentTab = JarTab.SCOPE },
                            onOpenVault = { currentTab = JarTab.VAULT },
                            onBiometricExit = triggerBiometricExit,
                            modifier = contentModifier
                        )

                        JarTab.PROFILES -> ProfilesScreen(
                            state = state,
                            onSelectAndApply = viewModel::applyProfile,
                            onUpdateProfile = viewModel::updateProfile,
                            onPickWallpaper = { profileId ->
                                pendingWallpaperProfileId = profileId
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onCaptureBackup = viewModel::captureBackupNow,
                            onRevert = viewModel::revertToOriginal,
                            onCopyText = copyToClipboard,
                            modifier = contentModifier
                        )

                        JarTab.VAULT -> VaultScreen(
                            state = state,
                            heldNotifications = heldNotifications,
                            listenerConnected = listenerConnected,
                            lastFlushSummary = lastFlushSummary,
                            vpnActive = vpnActive,
                            vpnDroppedPackets = vpnDroppedPackets,
                            vpnScopeLabel = vpnScopeLabel,
                            onToggleDataKill = toggleDataKill,
                            onSetDataKillScoped = viewModel::setDataKillScopedOnly,
                            onMasterUnblock = viewModel::masterUnblockDataKill,
                            onToggleHoldNoti = viewModel::setHoldNotifications,
                            onOpenNotificationSettings = { openNotificationListenerSettings(activity) },
                            onFlushSummary = triggerFlush,
                            onClearQueue = viewModel::clearVaultQueue,
                            modifier = contentModifier
                        )

                        JarTab.SCOPE -> ScopeScreen(
                            state = state,
                            onAddPackage = viewModel::addScopedPackage,
                            onRemovePackage = viewModel::removeScopedPackage,
                            onResetDefaults = viewModel::resetDefaultPackages,
                            onToggleBiometricExit = viewModel::setBiometricExitRequired,
                            onOpenOverlaySettings = { openOverlaySettings(activity) },
                            onOpenWriteSystemSettings = { openWriteSystemSettings(activity) },
                            onOpenListenerSettings = { openNotificationListenerSettings(activity) },
                            onCopyAdbGrant = {
                                copyToClipboard(
                                    "ADB Grant Command",
                                    ProfileEngine.buildOneTimeAdbGrantCommand()
                                )
                            },
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }
}

private fun openOverlaySettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private fun openWriteSystemSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private fun openNotificationListenerSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
