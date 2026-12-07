package com.example.tabkiosk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * After a reboot the system already starts the default launcher; this receiver re-applies
 * the policies and nudges the kiosk screen to the front as a safety net.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        runCatching { KioskPolicy.apply(context) }
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
