package com.islandone.boot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.islandone.overlay.IslandService
import com.islandone.settingsRepo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        val repo = context.settingsRepo
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val s = repo.settings.first()
                if (s.enabled) {
                    if (s.autoStartOnBoot && Settings.canDrawOverlays(context)) {
                        if (!IslandService.start(context)) repo.setEnabled(false)
                    } else {
                        // После перезагрузки сервис не работает, поэтому состояние должно быть «выключено».
                        repo.setEnabled(false)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
