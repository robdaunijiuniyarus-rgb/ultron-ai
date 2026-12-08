package com.ultron.assistant.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ultron.assistant.data.local.SecurePreferencesManager

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = SecurePreferencesManager(context)
            if (prefs.backgroundServiceEnabled && prefs.autoStartOnBoot) {
                AssistantForegroundService.start(context)
            }
        }
    }
}
