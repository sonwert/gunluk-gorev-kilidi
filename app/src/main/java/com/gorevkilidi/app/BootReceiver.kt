package com.gorevkilidi.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            if (TaskStorage.isMonitorEnabled(context)) {
                UnlockMonitorService.start(context)
            }
            if (!TaskStorage.isTodayCompleted(context) &&
                TaskStorage.wasVpnRequested(context) &&
                VpnService.prepare(context) == null
            ) {
                InternetBlockerVpn.start(context)
            }
        }
    }
}
