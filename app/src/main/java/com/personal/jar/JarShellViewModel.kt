package com.personal.jar

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DeviceAppInfo(
    val packageName: String,
    val label: String,
    val isInstalled: Boolean,
    val isLaunchable: Boolean,
    val icon: Drawable? = null
)

data class PermissionSnapshot(
    val writeSecureSettings: Boolean = false,
    val writeSystemSettings: Boolean = false,
    val overlayAllowed: Boolean = false,
    val notiListenerGranted: Boolean = false,
    val biometricReadiness: BiometricExit.Readiness = BiometricExit.Readiness.Unavailable
)

data class JarUiState(
    val containerActive: Boolean = true,
    val holdNotifications: Boolean = true,
    val dataKillEnabled: Boolean = false,
    val dataKillScopedOnly: Boolean = true,
    val biometricExitRequired: Boolean = true,
    val overlayEnabled: Boolean = false,
    val profiles: List<ProfileEngine.JarProfile> = emptyList(),
    val activeProfileId: String = "focus",
    val originalBackup: ProfileEngine.OriginalDisplayBackup? = null,
    val currentDisplaySize: String = "—",
    val currentDisplayDpi: Int = 0,
    val jarPackages: Set<String> = emptySet(),
    val scopedApps: List<DeviceAppInfo> = emptyList(),
    val installedApps: List<DeviceAppInfo> = emptyList(),
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val lastApplyResult: ProfileEngine.ApplyResult? = null,
    val statusBanner: String? = null
) {
    val activeProfile: ProfileEngine.JarProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()
}

class JarShellViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(JarUiState())
    val uiState: StateFlow<JarUiState> = _uiState.asStateFlow()

    val heldNotifications: StateFlow<List<NotiVaultService.HeldNotification>> =
        NotiVaultService.heldQueue
    val notiListenerConnected: StateFlow<Boolean> = NotiVaultService.isConnected
    val lastFlushSummary: StateFlow<String?> = NotiVaultService.lastFlushSummary
    val vpnActive: StateFlow<Boolean> = DataKillVpnService.isActive
    val vpnDroppedPackets: StateFlow<Long> = DataKillVpnService.droppedPackets
    val vpnSessionStart: StateFlow<Long> = DataKillVpnService.sessionStartMillis
    val vpnScopeLabel: StateFlow<String> = DataKillVpnService.blockedScopeLabel
    val overlayShowing: StateFlow<Boolean> = FocusOverlayService.isShowing

    init {
        refreshAll()
    }

    fun refreshAll() {
        val ctx = getApplication<Application>()
        val backup = ProfileEngine.captureOriginalBackup(ctx, overwrite = false)
        val dm = ProfileEngine.readRealDisplayMetrics(ctx)
        val profiles = ProfileEngine.loadProfiles(ctx)
        val activeId = ProfileEngine.getActiveProfileId(ctx)
        val jarPackages = ProfileEngine.loadJarPackages(ctx)
        NotiVaultService.loadQueueFromDisk(ctx)

        val perms = PermissionSnapshot(
            writeSecureSettings = ProfileEngine.hasWriteSecureSettings(ctx),
            writeSystemSettings = ProfileEngine.canWriteSystemSettings(ctx),
            overlayAllowed = Settings.canDrawOverlays(ctx),
            notiListenerGranted = NotiVaultService.isPermissionGranted(ctx),
            biometricReadiness = BiometricExit.checkReadiness(ctx)
        )

        _uiState.update {
            it.copy(
                containerActive = ProfileEngine.isContainerActive(ctx),
                holdNotifications = ProfileEngine.isHoldNotificationsEnabled(ctx),
                dataKillEnabled = ProfileEngine.isDataKillEnabled(ctx),
                dataKillScopedOnly = ProfileEngine.isDataKillScopedOnly(ctx),
                biometricExitRequired = ProfileEngine.isBiometricExitRequired(ctx),
                overlayEnabled = ProfileEngine.isOverlayEnabled(ctx),
                profiles = profiles,
                activeProfileId = activeId,
                originalBackup = backup,
                currentDisplaySize = "${dm.widthPixels}x${dm.heightPixels}",
                currentDisplayDpi = dm.densityDpi,
                jarPackages = jarPackages,
                permissions = perms
            )
        }

        loadAppsAsync(jarPackages)
    }

    fun refreshPermissionsOnly() {
        val ctx = getApplication<Application>()
        val perms = PermissionSnapshot(
            writeSecureSettings = ProfileEngine.hasWriteSecureSettings(ctx),
            writeSystemSettings = ProfileEngine.canWriteSystemSettings(ctx),
            overlayAllowed = Settings.canDrawOverlays(ctx),
            notiListenerGranted = NotiVaultService.isPermissionGranted(ctx),
            biometricReadiness = BiometricExit.checkReadiness(ctx)
        )
        _uiState.update {
            it.copy(
                permissions = perms,
                dataKillEnabled = DataKillVpnService.isActive.value || ProfileEngine.isDataKillEnabled(ctx)
            )
        }
    }

    private fun loadAppsAsync(scopedSet: Set<String>) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val (scoped, installed) = withContext(Dispatchers.IO) {
                val pm = ctx.packageManager
                val defaultsMap = ProfileEngine.DEFAULT_JAR_PACKAGES.associateBy { it.packageName }

                val allInstalled = runCatching {
                    val launchIntent = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_LAUNCHER)
                    }
                    val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.queryIntentActivities(launchIntent, PackageManager.ResolveInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.queryIntentActivities(launchIntent, 0)
                    }
                    resolved
                        .map { it.activityInfo.packageName }
                        .distinct()
                        .filter { it != ctx.packageName }
                        .map { pkg ->
                            val label = runCatching {
                                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                            }.getOrDefault(pkg.substringAfterLast('.'))
                            val icon = runCatching { pm.getApplicationIcon(pkg) }.getOrNull()
                            DeviceAppInfo(
                                packageName = pkg,
                                label = label,
                                isInstalled = true,
                                isLaunchable = true,
                                icon = icon
                            )
                        }
                        .sortedBy { it.label.lowercase() }
                }.getOrDefault(emptyList())

                val installedMap = allInstalled.associateBy { it.packageName }

                val scopedList = scopedSet.sorted().map { pkg ->
                    installedMap[pkg] ?: run {
                        val isPresent = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
                        if (isPresent != null) {
                            DeviceAppInfo(
                                packageName = pkg,
                                label = pm.getApplicationLabel(isPresent).toString(),
                                isInstalled = true,
                                isLaunchable = pm.getLaunchIntentForPackage(pkg) != null,
                                icon = runCatching { pm.getApplicationIcon(isPresent) }.getOrNull()
                            )
                        } else {
                            DeviceAppInfo(
                                packageName = pkg,
                                label = defaultsMap[pkg]?.fallbackLabel ?: pkg.substringAfterLast('.'),
                                isInstalled = false,
                                isLaunchable = false,
                                icon = null
                            )
                        }
                    }
                }

                scopedList to allInstalled
            }

            _uiState.update { it.copy(scopedApps = scoped, installedApps = installed) }
        }
    }

    fun setContainerActive(active: Boolean) {
        val ctx = getApplication<Application>()
        ProfileEngine.setContainerActive(ctx, active)
        _uiState.update {
            it.copy(
                containerActive = active,
                statusBanner = if (active) "JAR container active" else "JAR container on standby"
            )
        }
    }

    fun setHoldNotifications(enabled: Boolean) {
        val ctx = getApplication<Application>()
        ProfileEngine.setHoldNotificationsEnabled(ctx, enabled)
        _uiState.update {
            it.copy(
                holdNotifications = enabled,
                statusBanner = if (enabled) "NotiVault holding jar_packages" else "NotiVault hold paused"
            )
        }
    }

    fun setBiometricExitRequired(required: Boolean) {
        val ctx = getApplication<Application>()
        ProfileEngine.setBiometricExitRequired(ctx, required)
        _uiState.update {
            it.copy(
                biometricExitRequired = required,
                statusBanner = if (required) "Biometric exit gate enabled" else "Biometric exit gate disabled"
            )
        }
    }

    fun setDataKillScopedOnly(scopedOnly: Boolean) {
        val ctx = getApplication<Application>()
        ProfileEngine.setDataKillScopedOnly(ctx, scopedOnly)
        _uiState.update {
            it.copy(
                dataKillScopedOnly = scopedOnly,
                statusBanner = if (scopedOnly) "Sinkhole targets jar_packages only" else "Sinkhole targets all apps"
            )
        }
        if (DataKillVpnService.isActive.value) {
            DataKillVpnService.masterUnblock(ctx)
            ProfileEngine.setDataKillEnabled(ctx, true)
            DataKillVpnService.start(ctx)
        }
    }

    fun onVpnPermissionGrantedAndStart() {
        val ctx = getApplication<Application>()
        ProfileEngine.setDataKillEnabled(ctx, true)
        DataKillVpnService.start(ctx)
        _uiState.update {
            it.copy(
                dataKillEnabled = true,
                statusBanner = "Data-Kill local sinkhole active"
            )
        }
    }

    fun masterUnblockDataKill() {
        val ctx = getApplication<Application>()
        DataKillVpnService.masterUnblock(ctx)
        _uiState.update {
            it.copy(
                dataKillEnabled = false,
                statusBanner = "Master unblock complete — sinkhole stopped"
            )
        }
    }

    fun toggleOverlay(enable: Boolean) {
        val ctx = getApplication<Application>()
        if (enable && !Settings.canDrawOverlays(ctx)) {
            _uiState.update { it.copy(statusBanner = "Grant Display over other apps to enable the Focus Pill") }
            return
        }
        ProfileEngine.setOverlayEnabled(ctx, enable)
        if (enable) FocusOverlayService.start(ctx) else FocusOverlayService.stop(ctx)
        _uiState.update {
            it.copy(
                overlayEnabled = enable,
                statusBanner = if (enable) "Floating Focus Pill enabled" else "Floating Focus Pill hidden"
            )
        }
    }

    fun updateProfile(profile: ProfileEngine.JarProfile) {
        val ctx = getApplication<Application>()
        val updated = ProfileEngine.updateProfile(ctx, profile)
        _uiState.update { it.copy(profiles = updated) }
    }

    fun applyProfile(profile: ProfileEngine.JarProfile) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ProfileEngine.applyProfile(ctx, profile)
            }
            _uiState.update {
                it.copy(
                    activeProfileId = profile.id,
                    containerActive = true,
                    lastApplyResult = result,
                    statusBanner = "${profile.name} profile active (${profile.resolutionLabel} @ ${profile.refreshLabel})"
                )
            }
        }
    }

    fun captureBackupNow() {
        val ctx = getApplication<Application>()
        val backup = ProfileEngine.captureOriginalBackup(ctx, overwrite = true)
        _uiState.update {
            it.copy(
                originalBackup = backup,
                statusBanner = "Baseline captured: ${backup.sizeLabel} @ ${backup.densityDpi} DPI"
            )
        }
    }

    fun revertToOriginal() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ProfileEngine.revertToOriginal(ctx)
            }
            _uiState.update {
                it.copy(
                    lastApplyResult = result,
                    statusBanner = "Reverted writable settings to original backup"
                )
            }
        }
    }

    fun flushVaultSummary(): String {
        val ctx = getApplication<Application>()
        val report = NotiVaultService.flushBatchSummary(ctx)
        _uiState.update { it.copy(statusBanner = report) }
        return report
    }

    fun clearVaultQueue() {
        val ctx = getApplication<Application>()
        NotiVaultService.clearQueue(ctx)
        _uiState.update { it.copy(statusBanner = "NotiVault queue cleared") }
    }

    fun addScopedPackage(pkg: String) {
        val cleaned = pkg.trim()
        if (cleaned.isEmpty()) return
        val ctx = getApplication<Application>()
        val updated = ProfileEngine.addJarPackage(ctx, cleaned)
        _uiState.update {
            it.copy(
                jarPackages = updated,
                statusBanner = "Added $cleaned to jar_packages"
            )
        }
        loadAppsAsync(updated)
    }

    fun removeScopedPackage(pkg: String) {
        val ctx = getApplication<Application>()
        val updated = ProfileEngine.removeJarPackage(ctx, pkg)
        _uiState.update {
            it.copy(
                jarPackages = updated,
                statusBanner = "Removed $pkg from jar_packages"
            )
        }
        loadAppsAsync(updated)
    }

    fun resetDefaultPackages() {
        val ctx = getApplication<Application>()
        val defaults = ProfileEngine.DEFAULT_JAR_PACKAGES.map { it.packageName }.toSet()
        ProfileEngine.saveJarPackages(ctx, defaults)
        _uiState.update {
            it.copy(
                jarPackages = defaults,
                statusBanner = "Restored default jar_packages scope"
            )
        }
        loadAppsAsync(defaults)
    }

    fun launchScopedApp(pkg: String): Boolean {
        val ctx = getApplication<Application>()
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: run {
            _uiState.update { it.copy(statusBanner = "$pkg is not installed on this device") }
            return false
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            ctx.startActivity(intent)
            true
        }.getOrElse {
            _uiState.update { it.copy(statusBanner = "Could not launch $pkg") }
            false
        }
    }

    fun setStatusBanner(message: String?) {
        _uiState.update { it.copy(statusBanner = message) }
    }
}
