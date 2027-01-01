package com.gorevkilidi.app

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class UnlockMonitorService : Service() {

    private var receiverRegistered = false

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action ?: return
            if (action != Intent.ACTION_USER_PRESENT && action != Intent.ACTION_SCREEN_ON) {
                return
            }

            if (!TaskStorage.isMonitorEnabled(context)) return

            if (action == Intent.ACTION_SCREEN_ON) {
                val km = context.getSystemService(KeyguardManager::class.java)
                if (km != null && km.isKeyguardLocked) {
                    return
                }
            }

            if (isPhoneCallActive(context)) return

            if (TaskStorage.isTodayCompleted(context)) {
                if (TaskStorage.isVpnActive(context)) {
                    InternetBlockerVpn.stop(context)
                }
                return
            }

            if (PromptActivity.isVisible || TaskStorage.wasRecentlyDismissed(context)) {
                return
            }

            if (TaskStorage.wasVpnRequested(context) &&
                !TaskStorage.isVpnActive(context) &&
                VpnService.prepare(context) == null
            ) {
                InternetBlockerVpn.start(context)
            }

            showPrompt(context)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannels()
        startAsForeground()
        registerUnlockReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!TaskStorage.isMonitorEnabled(this)) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        createChannels()
        startAsForeground()
        registerUnlockReceiver()
        return START_STICKY
    }

    private fun registerUnlockReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(unlockReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(unlockReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)

        val monitorChannel = NotificationChannel(
            MONITOR_CHANNEL_ID,
            "Günlük Görev Takibi",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Telefon kilidi açıldığında günlük görev hatırlatmasını çalıştırır."
        }
        nm.createNotificationChannel(monitorChannel)

        val alertChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "Görev Hatırlatma Uyarısı",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Görevler tamamlanmadığında kilit açılış uyarısını gösterir."
            enableVibration(false)
        }
        nm.createNotificationChannel(alertChannel)
    }

    private fun startAsForeground() {
        val openMain = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            100,
            openMain,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = if (TaskStorage.isTodayCompleted(this)) {
            "Bugünün görevleri tamamlandı."
        } else {
            "Kilit açılışlarında görevler soruluyor."
        }

        val notification: Notification = NotificationCompat.Builder(this, MONITOR_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Günlük Görev Kilidi Aktif")
            .setContentText(statusText)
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

    private fun showPrompt(context: Context) {
        val promptIntent = Intent(context, PromptActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }

        val canOverlay = Settings.canDrawOverlays(context)
        if (canOverlay) {
            try {
                context.startActivity(promptIntent)
            } catch (_: Exception) {
                postReminderNotification(context, promptIntent)
            }
        } else {
            postReminderNotification(context, promptIntent)
        }
    }

    private fun postReminderNotification(context: Context, promptIntent: Intent) {
        val pi = PendingIntent.getActivity(
            context,
            300,
            promptIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nm = context.getSystemService(NotificationManager::class.java)
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Günlük görevlerini yaptın mı?")
            .setContentText("Cevap vermek için dokun.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setFullScreenIntent(pi, true)
            .build()

        nm.notify(ALERT_NOTIFICATION_ID, notification)
    }

    private fun isPhoneCallActive(context: Context): Boolean {
        val audio = context.getSystemService(AudioManager::class.java) ?: return false
        return audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_RINGTONE
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            try {
                unregisterReceiver(unlockReceiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val MONITOR_CHANNEL_ID = "gorev_monitor_channel"
        private const val ALERT_CHANNEL_ID = "gorev_alert_channel"
        private const val NOTIFICATION_ID = 1001
        private const val ALERT_NOTIFICATION_ID = 1003

        fun start(context: Context) {
            if (!TaskStorage.isMonitorEnabled(context)) return
            val intent = Intent(context, UnlockMonitorService::class.java)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, UnlockMonitorService::class.java))
            } catch (_: Exception) {
            }
        }

        fun clearAlertNotification(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.cancel(ALERT_NOTIFICATION_ID)
        }
    }
}
