package com.personal.jar

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * NotificationListenerService that holds/queues notifications ONLY for packages in
 * `jar_packages` while the JAR container is active. Main-device notifications outside
 * `jar_packages` are never cancelled or modified. Flushes a single batch summary on exit.
 */
class NotiVaultService : NotificationListenerService() {

    data class HeldNotification(
        val key: String,
        val packageName: String,
        val appLabel: String,
        val title: String,
        val text: String,
        val postTime: Long
    ) {
        fun toJson(): JSONObject = JSONObject().apply {
            put("key", key)
            put("packageName", packageName)
            put("appLabel", appLabel)
            put("title", title)
            put("text", text)
            put("postTime", postTime)
        }

        companion object {
            fun fromJson(obj: JSONObject): HeldNotification = HeldNotification(
                key = obj.optString("key"),
                packageName = obj.optString("packageName"),
                appLabel = obj.optString("appLabel", obj.optString("packageName")),
                title = obj.optString("title"),
                text = obj.optString("text"),
                postTime = obj.optLong("postTime", 0L)
            )
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        loadQueueFromDisk(this)
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return

        // Never touch our own summary notifications or ongoing system foreground services
        if (pkg == packageName || sbn.isOngoing) return

        // Hold ONLY when container is active AND hold_notifications toggle is ON
        if (!ProfileEngine.isContainerActive(this) || !ProfileEngine.isHoldNotificationsEnabled(this)) {
            return
        }

        // Strict scope check: ONLY jar_packages are intercepted; main-device notifications remain untouched
        val scopedPackages = ProfileEngine.loadJarPackages(this)
        if (pkg !in scopedPackages) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()

        val appLabel = resolveAppLabel(this, pkg)
        val entry = HeldNotification(
            key = sbn.key,
            packageName = pkg,
            appLabel = appLabel,
            title = title.ifBlank { appLabel },
            text = text.ifBlank { "Notification held in vault" },
            postTime = sbn.postTime
        )

        enqueue(this, entry)

        // Suppress only the scoped notification from the main shade while container is active
        runCatching { cancelNotification(sbn.key) }
    }

    companion object {
        private const val PREFS_NAME = "jar_noti_vault_prefs"
        private const val KEY_QUEUE_JSON = "held_queue_json"
        private const val MAX_QUEUE_SIZE = 100
        private const val CHANNEL_ID = "jar_notivault_summary"
        private const val SUMMARY_NOTIFICATION_ID = 4102

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _heldQueue = MutableStateFlow<List<HeldNotification>>(emptyList())
        val heldQueue: StateFlow<List<HeldNotification>> = _heldQueue.asStateFlow()

        private val _lastFlushSummary = MutableStateFlow<String?>(null)
        val lastFlushSummary: StateFlow<String?> = _lastFlushSummary.asStateFlow()

        fun isPermissionGranted(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            val expected = ComponentName(context, NotiVaultService::class.java).flattenToString()
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) || it.contains(context.packageName) }
        }

        fun loadQueueFromDisk(context: Context) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_QUEUE_JSON, null) ?: run {
                _heldQueue.value = emptyList()
                return
            }
            val parsed = runCatching {
                val arr = JSONArray(raw)
                List(arr.length()) { i -> HeldNotification.fromJson(arr.getJSONObject(i)) }
            }.getOrDefault(emptyList())
            _heldQueue.value = parsed
        }

        private fun persistQueue(context: Context, list: List<HeldNotification>) {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_QUEUE_JSON, arr.toString())
                .apply()
        }

        @Synchronized
        private fun enqueue(context: Context, item: HeldNotification) {
            loadQueueFromDisk(context)
            val updated = (listOf(item) + _heldQueue.value.filterNot { it.key == item.key && it.postTime == item.postTime })
                .take(MAX_QUEUE_SIZE)
            _heldQueue.value = updated
            persistQueue(context, updated)
        }

        fun clearQueue(context: Context) {
            _heldQueue.value = emptyList()
            persistQueue(context, emptyList())
        }

        /**
         * Flushes all held jar_packages notifications into a single local batch summary
         * notification and clears the vault queue.
         */
        fun flushBatchSummary(context: Context): String {
            loadQueueFromDisk(context)
            val items = _heldQueue.value
            if (items.isEmpty()) {
                val msg = "NotiVault clear — 0 held notifications."
                _lastFlushSummary.value = msg
                return msg
            }

            val grouped = items.groupBy { it.appLabel }
            val summaryHeader = "${items.size} held notification${if (items.size == 1) "" else "s"} from ${grouped.size} scoped app${if (grouped.size == 1) "" else "s"}"
            val summaryLines = grouped.entries.map { (app, list) ->
                val latest = list.firstOrNull()?.title.orEmpty()
                "$app (${list.size}): ${latest.take(48)}"
            }

            val canPost = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true

            if (canPost) {
                ensureChannel(context)
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pi = PendingIntent.getActivity(
                    context,
                    0,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val inbox = NotificationCompat.InboxStyle()
                    .setBigContentTitle("JAR NotiVault Batch")
                    .setSummaryText(summaryHeader)
                summaryLines.take(6).forEach { inbox.addLine(it) }

                val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                    .setContentTitle("JAR NotiVault Batch ($summaryHeader)")
                    .setContentText(summaryLines.firstOrNull() ?: summaryHeader)
                    .setStyle(inbox)
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .build()

                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(SUMMARY_NOTIFICATION_ID, notification)
            }

            val report = buildString {
                append(summaryHeader)
                if (!canPost) append(" (posted in-app; grant POST_NOTIFICATIONS for shade alert)")
                append(" — ")
                append(summaryLines.joinToString(" • "))
            }
            _lastFlushSummary.value = report
            clearQueue(context)
            return report
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val existing = nm.getNotificationChannel(CHANNEL_ID)
                if (existing == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.noti_vault_channel_name),
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = context.getString(R.string.noti_vault_channel_desc)
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }

        private fun resolveAppLabel(context: Context, packageName: String): String {
            ProfileEngine.DEFAULT_JAR_PACKAGES.firstOrNull { it.packageName == packageName }
                ?.let { defaultMeta ->
                    return runCatching {
                        val pm = context.packageManager
                        val info = pm.getApplicationInfo(packageName, 0)
                        pm.getApplicationLabel(info).toString()
                    }.getOrDefault(defaultMeta.fallbackLabel)
                }
            return runCatching {
                val pm = context.packageManager
                val info = pm.getApplicationInfo(packageName, 0)
                pm.getApplicationLabel(info).toString()
            }.getOrDefault(packageName.substringAfterLast('.'))
        }
    }
}
