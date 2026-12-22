package com.hiddenrecorder.app.recorder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hiddenrecorder.app.data.AppSettings

/** Auto-start recorder after reboot if user enabled it. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val settings = AppSettings(context)
            if (settings.bootStart && settings.autoRecord) {
                RecorderService.start(context)
            }
        }
    }
}
