package com.hiddenrecorder.app.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hiddenrecorder.app.MainActivity

/**
 * Secret dialer code: *#*#7376#*#*
 * Dial this in the phone dialer to reopen the app when icon is hidden.
 * Note: On some Android versions secret codes need the app to be
 * installed as a system app or may be blocked by OEM. If it doesn't
 * work, use the disguise icon (Calculator/Notes) instead.
 */
class DialerCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "android.provider.Telephony.SECRET_CODE") {
            StealthHelper.showAgain(context)
            val launch = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            context.startActivity(launch)
        }
    }
}
