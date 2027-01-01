package com.gorevkilidi.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.io.FileInputStream
import java.io.IOException

class InternetBlockerVpn : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    @Volatile
    private var running = false
    private var drainThread: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            TaskStorage.setVpnRequested(this, false)
            stopTunnel()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureForeground()
        TaskStorage.setVpnRequested(this, true)
        startTunnel()
        return START_STICKY
    }

    private fun ensureForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "İnternet Engeli Bildirimi",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Görevler tamamlanana kadar yerel VPN internet engelini aktif tutar."
        }
        nm.createNotificationChannel(channel)

        val openIntent = Intent(this, PromptActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            200,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("İnternet erişimi geçici olarak kapalı")
            .setContentText("Açmak için dokun ve günlük görevlerini onayla.")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startTunnel() {
        if (vpnInterface != null && running) {
            TaskStorage.setVpnActive(this, true)
            return
        }

        stopTunnel()

        val builder = Builder()
            .setSession("Gunluk Gorev Kilidi")
            .addAddress("10.0.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addAddress("fd00:1:fd00:1:fd00:1:fd00:1", 128)
            .addRoute("::", 0)
            .addDnsServer("10.0.0.1")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        try {
            builder.addDisallowedApplication(packageName)
        } catch (_: Exception) {
        }

        val pfd = try {
            builder.establish()
        } catch (_: Exception) {
            null
        }

        if (pfd == null) {
            TaskStorage.setVpnActive(this, false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        vpnInterface = pfd
        running = true
        TaskStorage.setVpnActive(this, true)

        drainThread = Thread {
            val buffer = ByteArray(32767)
            try {
                FileInputStream(pfd.fileDescriptor).use { input ->
                    while (running && !Thread.currentThread().isInterrupted) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read == 0) {
                            Thread.sleep(20)
                        }
                    }
                }
            } catch (_: IOException) {
            } catch (_: InterruptedException) {
            }
        }.apply {
            name = "VpnDrainThread"
            isDaemon = true
            start()
        }
    }

    private fun stopTunnel() {
        running = false
        drainThread?.interrupt()
        drainThread = null
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
        TaskStorage.setVpnActive(this, false)
    }

    override fun onRevoke() {
        stopTunnel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.gorevkilidi.app.ACTION_START_VPN"
        const val ACTION_STOP = "com.gorevkilidi.app.ACTION_STOP_VPN"
        private const val CHANNEL_ID = "gorev_vpn_channel"
        private const val NOTIFICATION_ID = 1002

        fun start(context: Context) {
            val intent = Intent(context, InternetBlockerVpn::class.java).apply {
                action = ACTION_START
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            TaskStorage.setVpnRequested(context, false)
            TaskStorage.setVpnActive(context, false)
            try {
                context.stopService(Intent(context, InternetBlockerVpn::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
