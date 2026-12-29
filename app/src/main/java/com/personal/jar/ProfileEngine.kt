package com.personal.jar

import android.Manifest
import android.app.WallpaperManager
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Local-only profile, display backup, and jar_packages persistence engine.
 * Backed solely by SharedPreferences + org.json — zero network, zero helper apps.
 */
object ProfileEngine {

    private const val PREFS_NAME = "jar_shell_prefs"
    private const val KEY_PROFILES_JSON = "profiles_json"
    private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
    private const val KEY_BACKUP_JSON = "original_backup_json"
    private const val KEY_JAR_PACKAGES = "jar_packages_json"
    private const val KEY_CONTAINER_ACTIVE = "container_active"
    private const val KEY_DATA_KILL = "data_kill"
    private const val KEY_DATA_KILL_SCOPED = "data_kill_scoped_only"
    private const val KEY_BIOMETRIC_EXIT = "require_biometric_exit"
    private const val KEY_HOLD_NOTIFICATIONS = "hold_notifications"
    private const val KEY_OVERLAY_ENABLED = "focus_overlay_enabled"

    const val REFRESH_RATE_CAVEAT =
        "Applies peak_refresh_rate / min_refresh_rate where supported by hardware & HyperOS. " +
            "Redmi 14C panel supports up to 120Hz; apps or battery saver may clamp to 60Hz/90Hz."

    val PRESET_RESOLUTIONS = listOf(
        ResolutionPreset("360×820", 360, 820, 160),
        ResolutionPreset("395×900", 395, 900, 180),
        ResolutionPreset("505×1150", 505, 1150, 220),
        ResolutionPreset("575×1310", 575, 1310, 260)
    )

    val REFRESH_OPTIONS = listOf(60, 90, 120)

    val ANIMATION_SCALE_OPTIONS = listOf(0.0f, 0.25f, 0.5f, 1.0f, 1.5f)

    val DEFAULT_JAR_PACKAGES = listOf(
        ScopedPackageMeta("com.dts.freefiremax", "Free Fire MAX"),
        ScopedPackageMeta("org.schabi.newpipe", "NewPipe"),
        ScopedPackageMeta("org.telegram.messenger", "Telegram")
    )

    data class ResolutionPreset(
        val label: String,
        val width: Int,
        val height: Int,
        val recommendedDpi: Int
    )

    data class ScopedPackageMeta(
        val packageName: String,
        val fallbackLabel: String
    )

    data class JarProfile(
        val id: String,
        val name: String,
        val width: Int,
        val height: Int,
        val dpi: Int,
        val refreshRateHz: Int,
        val windowAnimScale: Float,
        val transitionAnimScale: Float,
        val animatorDurationScale: Float,
        val wallpaperUri: String? = null,
        val summary: String = ""
    ) {
        val resolutionLabel: String get() = "${width}x${height}"
        val refreshLabel: String get() = "${refreshRateHz}Hz"

        fun toJson(): JSONObject = JSONObject().apply {
            put("id", id)
            put("name", name)
            put("width", width)
            put("height", height)
            put("dpi", dpi)
            put("refreshRateHz", refreshRateHz)
            put("windowAnimScale", windowAnimScale.toDouble())
            put("transitionAnimScale", transitionAnimScale.toDouble())
            put("animatorDurationScale", animatorDurationScale.toDouble())
            put("wallpaperUri", wallpaperUri ?: JSONObject.NULL)
            put("summary", summary)
        }

        companion object {
            fun fromJson(obj: JSONObject): JarProfile = JarProfile(
                id = obj.optString("id", "focus"),
                name = obj.optString("name", "Focus"),
                width = obj.optInt("width", 505).coerceIn(240, 2400),
                height = obj.optInt("height", 1150).coerceIn(320, 4800),
                dpi = obj.optInt("dpi", 220).coerceIn(100, 640),
                refreshRateHz = obj.optInt("refreshRateHz", 90).let {
                    if (it in REFRESH_OPTIONS) it else 90
                },
                windowAnimScale = obj.optDouble("windowAnimScale", 0.5).toFloat().coerceIn(0f, 3f),
                transitionAnimScale = obj.optDouble("transitionAnimScale", 0.5).toFloat().coerceIn(0f, 3f),
                animatorDurationScale = obj.optDouble("animatorDurationScale", 0.5).toFloat().coerceIn(0f, 3f),
                wallpaperUri = if (obj.isNull("wallpaperUri")) null else obj.optString("wallpaperUri").ifBlank { null },
                summary = obj.optString("summary", "")
            )
        }
    }

    data class OriginalDisplayBackup(
        val widthPx: Int,
        val heightPx: Int,
        val densityDpi: Int,
        val windowAnimScale: Float,
        val transitionAnimScale: Float,
        val animatorDurationScale: Float,
        val peakRefreshRateHz: Float,
        val minRefreshRateHz: Float,
        val capturedAtMillis: Long
    ) {
        val sizeLabel: String get() = "${widthPx}x${heightPx}"

        fun toJson(): JSONObject = JSONObject().apply {
            put("widthPx", widthPx)
            put("heightPx", heightPx)
            put("densityDpi", densityDpi)
            put("windowAnimScale", windowAnimScale.toDouble())
            put("transitionAnimScale", transitionAnimScale.toDouble())
            put("animatorDurationScale", animatorDurationScale.toDouble())
            put("peakRefreshRateHz", peakRefreshRateHz.toDouble())
            put("minRefreshRateHz", minRefreshRateHz.toDouble())
            put("capturedAtMillis", capturedAtMillis)
        }

        companion object {
            fun fromJson(obj: JSONObject): OriginalDisplayBackup = OriginalDisplayBackup(
                widthPx = obj.optInt("widthPx", 720),
                heightPx = obj.optInt("heightPx", 1640),
                densityDpi = obj.optInt("densityDpi", 320),
                windowAnimScale = obj.optDouble("windowAnimScale", 1.0).toFloat(),
                transitionAnimScale = obj.optDouble("transitionAnimScale", 1.0).toFloat(),
                animatorDurationScale = obj.optDouble("animatorDurationScale", 1.0).toFloat(),
                peakRefreshRateHz = obj.optDouble("peakRefreshRateHz", 90.0).toFloat(),
                minRefreshRateHz = obj.optDouble("minRefreshRateHz", 60.0).toFloat(),
                capturedAtMillis = obj.optLong("capturedAtMillis", 0L)
            )
        }
    }

    data class ApplyResult(
        val profileName: String,
        val appliedDirectly: List<String>,
        val requiresShellOrGrant: List<String>,
        val shellCommands: String,
        val wallpaperApplied: Boolean? = null
    )

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun defaultProfiles(): List<JarProfile> = listOf(
        JarProfile(
            id = "gaming",
            name = "Gaming",
            width = 395,
            height = 900,
            dpi = 180,
            refreshRateHz = 120,
            windowAnimScale = 0.0f,
            transitionAnimScale = 0.0f,
            animatorDurationScale = 0.25f,
            summary = "Lower render target, zero window lag, 120Hz preference"
        ),
        JarProfile(
            id = "focus",
            name = "Focus",
            width = 505,
            height = 1150,
            dpi = 220,
            refreshRateHz = 60,
            windowAnimScale = 0.5f,
            transitionAnimScale = 0.5f,
            animatorDurationScale = 0.5f,
            summary = "Balanced clarity, battery-friendly 60Hz preference"
        ),
        JarProfile(
            id = "multimedia",
            name = "Multimedia",
            width = 575,
            height = 1310,
            dpi = 260,
            refreshRateHz = 90,
            windowAnimScale = 1.0f,
            transitionAnimScale = 1.0f,
            animatorDurationScale = 1.0f,
            summary = "Sharper text & playback scale, smooth 90Hz preference"
        )
    )

    fun loadProfiles(context: Context): List<JarProfile> {
        val raw = prefs(context).getString(KEY_PROFILES_JSON, null) ?: return defaultProfiles().also {
            saveProfiles(context, it)
        }
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) defaultProfiles()
            else List(arr.length()) { i -> JarProfile.fromJson(arr.getJSONObject(i)) }
        }.getOrElse { defaultProfiles() }
    }

    fun saveProfiles(context: Context, profiles: List<JarProfile>) {
        val arr = JSONArray()
        profiles.forEach { arr.put(it.toJson()) }
        prefs(context).edit().putString(KEY_PROFILES_JSON, arr.toString()).apply()
    }

    fun updateProfile(context: Context, updated: JarProfile): List<JarProfile> {
        val current = loadProfiles(context).map { if (it.id == updated.id) updated else it }
        saveProfiles(context, current)
        return current
    }

    fun getActiveProfileId(context: Context): String =
        prefs(context).getString(KEY_ACTIVE_PROFILE_ID, "focus") ?: "focus"

    fun setActiveProfileId(context: Context, id: String) {
        prefs(context).edit().putString(KEY_ACTIVE_PROFILE_ID, id).apply()
    }

    fun getActiveProfile(context: Context): JarProfile {
        val profiles = loadProfiles(context)
        val activeId = getActiveProfileId(context)
        return profiles.firstOrNull { it.id == activeId } ?: profiles.first()
    }

    // ---- Container & feature flags ----

    fun isContainerActive(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CONTAINER_ACTIVE, true)

    fun setContainerActive(context: Context, active: Boolean) {
        prefs(context).edit().putBoolean(KEY_CONTAINER_ACTIVE, active).apply()
    }

    fun isDataKillEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DATA_KILL, false)

    fun setDataKillEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DATA_KILL, enabled).apply()
    }

    fun isDataKillScopedOnly(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DATA_KILL_SCOPED, true)

    fun setDataKillScopedOnly(context: Context, scopedOnly: Boolean) {
        prefs(context).edit().putBoolean(KEY_DATA_KILL_SCOPED, scopedOnly).apply()
    }

    fun isBiometricExitRequired(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BIOMETRIC_EXIT, true)

    fun setBiometricExitRequired(context: Context, required: Boolean) {
        prefs(context).edit().putBoolean(KEY_BIOMETRIC_EXIT, required).apply()
    }

    fun isHoldNotificationsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HOLD_NOTIFICATIONS, true)

    fun setHoldNotificationsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_HOLD_NOTIFICATIONS, enabled).apply()
    }

    fun isOverlayEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_OVERLAY_ENABLED, false)

    fun setOverlayEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_OVERLAY_ENABLED, enabled).apply()
    }

    // ---- jar_packages scope ----

    fun loadJarPackages(context: Context): Set<String> {
        val raw = prefs(context).getString(KEY_JAR_PACKAGES, null)
        if (raw == null) {
            val defaults = DEFAULT_JAR_PACKAGES.map { it.packageName }.toSet()
            saveJarPackages(context, defaults)
            return defaults
        }
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val pkg = arr.optString(i).trim()
                    if (pkg.isNotEmpty()) add(pkg)
                }
            }
        }.getOrElse { DEFAULT_JAR_PACKAGES.map { it.packageName }.toSet() }
    }

    fun saveJarPackages(context: Context, packages: Set<String>) {
        val arr = JSONArray()
        packages.sorted().forEach { arr.put(it) }
        prefs(context).edit().putString(KEY_JAR_PACKAGES, arr.toString()).apply()
    }

    fun addJarPackage(context: Context, packageName: String): Set<String> {
        val cleaned = packageName.trim()
        if (cleaned.isEmpty()) return loadJarPackages(context)
        val updated = loadJarPackages(context) + cleaned
        saveJarPackages(context, updated)
        return updated
    }

    fun removeJarPackage(context: Context, packageName: String): Set<String> {
        val updated = loadJarPackages(context) - packageName.trim()
        saveJarPackages(context, updated)
        return updated
    }

    // ---- Backup & Revert ----

    fun hasWriteSecureSettings(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED

    fun canWriteSystemSettings(context: Context): Boolean =
        Settings.System.canWrite(context)

    fun captureOriginalBackup(context: Context, overwrite: Boolean = false): OriginalDisplayBackup {
        if (!overwrite) {
            loadOriginalBackup(context)?.let { return it }
        }
        val metrics = readRealDisplayMetrics(context)
        val cr = context.contentResolver
        val backup = OriginalDisplayBackup(
            widthPx = metrics.widthPixels,
            heightPx = metrics.heightPixels,
            densityDpi = metrics.densityDpi,
            windowAnimScale = runCatching {
                Settings.Global.getFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f)
            }.getOrDefault(1.0f),
            transitionAnimScale = runCatching {
                Settings.Global.getFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f)
            }.getOrDefault(1.0f),
            animatorDurationScale = runCatching {
                Settings.Global.getFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
            }.getOrDefault(1.0f),
            peakRefreshRateHz = runCatching {
                Settings.System.getFloat(cr, "peak_refresh_rate", 90.0f)
            }.getOrDefault(90.0f),
            minRefreshRateHz = runCatching {
                Settings.System.getFloat(cr, "min_refresh_rate", 60.0f)
            }.getOrDefault(60.0f),
            capturedAtMillis = System.currentTimeMillis()
        )
        prefs(context).edit().putString(KEY_BACKUP_JSON, backup.toJson().toString()).apply()
        return backup
    }

    fun loadOriginalBackup(context: Context): OriginalDisplayBackup? {
        val raw = prefs(context).getString(KEY_BACKUP_JSON, null) ?: return null
        return runCatching { OriginalDisplayBackup.fromJson(JSONObject(raw)) }.getOrNull()
    }

    @Suppress("DEPRECATION")
    fun readRealDisplayMetrics(context: Context): DisplayMetrics {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            dm.widthPixels = bounds.width()
            dm.heightPixels = bounds.height()
            dm.densityDpi = context.resources.configuration.densityDpi
        } else {
            wm.defaultDisplay?.getRealMetrics(dm)
        }
        return dm
    }

    fun buildApplyShellCommands(profile: JarProfile): String = buildString {
        appendLine("wm size ${profile.width}x${profile.height}")
        appendLine("wm density ${profile.dpi}")
        appendLine("settings put global window_animation_scale ${profile.windowAnimScale}")
        appendLine("settings put global transition_animation_scale ${profile.transitionAnimScale}")
        appendLine("settings put global animator_duration_scale ${profile.animatorDurationScale}")
        appendLine("settings put system peak_refresh_rate ${profile.refreshRateHz}.0")
        append("settings put system min_refresh_rate ${profile.refreshRateHz}.0")
    }

    fun buildRevertShellCommands(backup: OriginalDisplayBackup?): String = buildString {
        appendLine("wm size reset")
        appendLine("wm density reset")
        val w = backup?.windowAnimScale ?: 1.0f
        val t = backup?.transitionAnimScale ?: 1.0f
        val a = backup?.animatorDurationScale ?: 1.0f
        val p = backup?.peakRefreshRateHz ?: 90.0f
        val m = backup?.minRefreshRateHz ?: 60.0f
        appendLine("settings put global window_animation_scale $w")
        appendLine("settings put global transition_animation_scale $t")
        appendLine("settings put global animator_duration_scale $a")
        appendLine("settings put system peak_refresh_rate $p")
        append("settings put system min_refresh_rate $m")
    }

    fun buildOneTimeAdbGrantCommand(): String =
        "pm grant com.personal.jar android.permission.WRITE_SECURE_SETTINGS"

    /**
     * Applies a profile locally. Writes Settings.Global/System directly when granted,
     * applies wallpaper URI if set, and transparently reports wm size/density commands
     * that require shell-level permission on stock non-root HyperOS.
     */
    fun applyProfile(context: Context, profile: JarProfile): ApplyResult {
        // Ensure baseline backup exists before first modification
        captureOriginalBackup(context, overwrite = false)
        setActiveProfileId(context, profile.id)
        setContainerActive(context, true)

        val applied = mutableListOf<String>()
        val pending = mutableListOf<String>()
        val cr = context.contentResolver

        // Animation scales via WRITE_SECURE_SETTINGS
        if (hasWriteSecureSettings(context)) {
            val animOk = runCatching {
                Settings.Global.putFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, profile.windowAnimScale)
                Settings.Global.putFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, profile.transitionAnimScale)
                Settings.Global.putFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, profile.animatorDurationScale)
                true
            }.getOrDefault(false)
            if (animOk) {
                applied.add("Animation scales (${profile.windowAnimScale}/${profile.transitionAnimScale}/${profile.animatorDurationScale}x)")
            } else {
                pending.add("Animation scales (system rejected write)")
            }
        } else {
            pending.add("Animation scales (grant WRITE_SECURE_SETTINGS once)")
        }

        // Refresh-rate preference via Settings.System (WRITE_SETTINGS)
        if (canWriteSystemSettings(context)) {
            val hzOk = runCatching {
                Settings.System.putFloat(cr, "peak_refresh_rate", profile.refreshRateHz.toFloat())
                Settings.System.putFloat(cr, "min_refresh_rate", profile.refreshRateHz.toFloat())
                true
            }.getOrDefault(false)
            if (hzOk) {
                applied.add("Refresh preference (${profile.refreshLabel}; HW capped)")
            } else {
                pending.add("Refresh rate (${profile.refreshLabel} rejected by HyperOS)")
            }
        } else {
            pending.add("Refresh rate ${profile.refreshLabel} (enable Modify system settings)")
        }

        // wm size & wm density cannot be invoked directly by non-root Android apps without shell IPC
        pending.add("wm size ${profile.resolutionLabel} & wm density ${profile.dpi} (manual shell command)")

        // Wallpaper URI (optional local image picked via zero-permission Photo Picker)
        var wallpaperOk: Boolean? = null
        if (!profile.wallpaperUri.isNullOrBlank()) {
            wallpaperOk = applyWallpaperUri(context, profile.wallpaperUri)
            if (wallpaperOk) applied.add("Container wallpaper updated")
            else pending.add("Wallpaper URI could not be decoded")
        }

        return ApplyResult(
            profileName = profile.name,
            appliedDirectly = applied,
            requiresShellOrGrant = pending,
            shellCommands = buildApplyShellCommands(profile),
            wallpaperApplied = wallpaperOk
        )
    }

    /**
     * 1-tap Revert restoring the captured original backup settings.
     */
    fun revertToOriginal(context: Context): ApplyResult {
        val backup = loadOriginalBackup(context)
        val applied = mutableListOf<String>()
        val pending = mutableListOf<String>()
        val cr = context.contentResolver

        val w = backup?.windowAnimScale ?: 1.0f
        val t = backup?.transitionAnimScale ?: 1.0f
        val a = backup?.animatorDurationScale ?: 1.0f
        val p = backup?.peakRefreshRateHz ?: 90.0f
        val m = backup?.minRefreshRateHz ?: 60.0f

        if (hasWriteSecureSettings(context)) {
            val animOk = runCatching {
                Settings.Global.putFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, w)
                Settings.Global.putFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, t)
                Settings.Global.putFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, a)
                true
            }.getOrDefault(false)
            if (animOk) applied.add("Animation scales restored ($w/${t}/${a}x)")
            else pending.add("Animation scales revert blocked")
        } else {
            pending.add("Animation scales revert (grant WRITE_SECURE_SETTINGS)")
        }

        if (canWriteSystemSettings(context)) {
            val hzOk = runCatching {
                Settings.System.putFloat(cr, "peak_refresh_rate", p)
                Settings.System.putFloat(cr, "min_refresh_rate", m)
                true
            }.getOrDefault(false)
            if (hzOk) applied.add("Refresh preference restored (${p.roundToInt()}Hz max)")
            else pending.add("Refresh rate revert blocked")
        } else {
            pending.add("Refresh rate revert (enable Modify system settings)")
        }

        pending.add("wm size reset & wm density reset (manual shell command)")

        return ApplyResult(
            profileName = "Original Backup",
            appliedDirectly = applied,
            requiresShellOrGrant = pending,
            shellCommands = buildRevertShellCommands(backup),
            wallpaperApplied = null
        )
    }

    fun applyWallpaperUri(context: Context, uriString: String): Boolean {
        return runCatching {
            val uri = Uri.parse(uriString)
            val wm = WallpaperManager.getInstance(context)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream) ?: return false
                wm.setBitmap(bmp)
                bmp.recycle()
                true
            } ?: false
        }.getOrDefault(false)
    }

    fun formatScale(scale: Float): String =
        if (scale == scale.toInt().toFloat()) "${scale.toInt()}.0x" else "${scale}x"
}
