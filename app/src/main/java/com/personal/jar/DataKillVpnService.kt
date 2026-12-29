package com.personal.jar

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Local-only offline sinkhole VpnService controlled by `data_kill`.
 * Routes IPv4 & IPv6 packets into a local TUN descriptor and drops them in memory —
 * zero external servers, zero INTERNET permission, with an instant master unblock action.
 */
class DataKillVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var sinkholeThread: Thread? = null
    private val running = AtomicBoolean(false)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_MASTER_UNBLOCK, ACTION_STOP -> {
                stopSinkhole()
                ProfileEngine.setDataKillEnabled(this, false)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                startForegroundStatus()
                startSinkhole()
                return START_STICKY
            }
        }
    }

    override fun onRevoke() {
        stopSinkhole()
        ProfileEngine.setDataKillEnabled(this, false)
        super.onRevoke()
    }

    override fun onDestroy() {
        stopSinkhole()
        super.onDestroy()
    }

    private fun startSinkhole() {
        if (running.getAndSet(true)) return

        val scopedOnly = ProfileEngine.isDataKillScopedOnly(this)
        val scopedPackages = ProfileEngine.loadJarPackages(this)

        val builder = Builder()
            .setSession("JAR Data-Kill Sinkhole")
            .setMtu(1500)
            .addAddress("10.214.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addAddress("fd00:214::2", 128)
            .addRoute("::", 0)
            .addDnsServer("10.214.0.1")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        val pm = packageManager
        val appliedPackages = mutableListOf<String>()

        if (scopedOnly) {
            // Only route installed jar_packages into the local blackhole
            scopedPackages.forEach { pkg ->
                if (pkg != packageName && isPackageInstalled(pm, pkg)) {
                    runCatching {
                        builder.addAllowedApplication(pkg)
                        appliedPackages.add(pkg)
                    }
                }
            }
            if (appliedPackages.isEmpty()) {
                // Fallback: if no scoped apps are currently installed, disallow JAR Shell only
                runCatching { builder.addDisallowedApplication(packageName) }
            }
        } else {
            // Global offline sinkhole for all apps except JAR Shell itself
            runCatching { builder.addDisallowedApplication(packageName) }
        }

        val descriptor = runCatching { builder.establish() }.getOrNull()
        if (descriptor == null) {
            running.set(false)
            _isActive.value = false
            ProfileEngine.setDataKillEnabled(this, false)
            stopSelf()
            return
        }

        vpnInterface = descriptor
        _isActive.value = true
        _sessionStartMillis.value = System.currentTimeMillis()
        _droppedPackets.value = 0L
        _blockedScopeLabel.value = when {
            scopedOnly && appliedPackages.isNotEmpty() -> "${appliedPackages.size} scoped app${if (appliedPackages.size == 1) "" else "s"}"
            scopedOnly -> "No scoped apps installed (global fallback)"
            else -> "All device apps"
        }

        // Dedicated sinkhole drain thread — reads & discards packets locally
        sinkholeThread = Thread({
            val buffer = ByteBuffer.allocate(32767)
            runCatching {
                FileInputStream(descriptor.fileDescriptor).use { input ->
                    while (running.get() && !Thread.currentThread().isInterrupted) {
                        val length = input.read(buffer.array())
                        if (length > 0) {
                            _droppedPackets.value = _droppedPackets.value + 1L
                            buffer.clear()
                        } else if (length < 0) {
                            break
                        } else {
                            Thread.sleep(25)
                        }
                    }
                }
            }
        }, "JarDataKillSinkhole").apply {
            isDaemon = true
            start()
        }
    }

    private fun stopSinkhole() {
        running.set(false)
        sinkholeThread?.interrupt()
        sinkholeThread = null
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        _isActive.value = false
        _sessionStartMillis.value = 0L
        _blockedScopeLabel.value = "Inactive"
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun startForegroundStatus() {
        ensureChannel(this)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            this,
            10,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val unblockIntent = Intent(this, DataKillVpnService::class.java).apply {
            action = ACTION_MASTER_UNBLOCK
        }
        val unblockPi = PendingIntent.getService(
            this,
            11,
            unblockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_secure)
            .setContentTitle("JAR Data-Kill Sinkhole Active")
            .setContentText("Dropping traffic locally — no external server")
            .setContentIntent(openPi)
            .setOngoing(true)
            .addAction(0, "Master Unblock", unblockPi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                FOREGROUND_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(FOREGROUND_ID, notification)
        }
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.vpn_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.vpn_channel_desc)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        const val ACTION_START = "com.personal.jar.vpn.START"
        const val ACTION_STOP = "com.personal.jar.vpn.STOP"
        const val ACTION_MASTER_UNBLOCK = "com.personal.jar.vpn.MASTER_UNBLOCK"

        private const val CHANNEL_ID = "jar_data_kill_vpn"
        private const val FOREGROUND_ID = 4201

        private val _isActive = MutableStateFlow(false)
        val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

        private val _droppedPackets = MutableStateFlow(0L)
        val droppedPackets: StateFlow<Long> = _droppedPackets.asStateFlow()

        private val _sessionStartMillis = MutableStateFlow(0L)
        val sessionStartMillis: StateFlow<Long> = _sessionStartMillis.asStateFlow()

        private val _blockedScopeLabel = MutableStateFlow("Inactive")
        val blockedScopeLabel: StateFlow<String> = _blockedScopeLabel.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, DataKillVpnService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun masterUnblock(context: Context) {
            ProfileEngine.setDataKillEnabled(context, false)
            val intent = Intent(context, DataKillVpnService::class.java).apply {
                action = ACTION_MASTER_UNBLOCK
            }
            runCatching { context.startService(intent) }
        }
    }
}
