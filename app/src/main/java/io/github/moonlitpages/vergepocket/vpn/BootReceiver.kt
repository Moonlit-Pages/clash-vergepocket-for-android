package io.github.moonlitpages.vergepocket.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.core.content.ContextCompat
import io.github.moonlitpages.vergepocket.VergePocketApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Best-effort start after boot when the user explicitly enabled the setting. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as VergePocketApp
                val settings = app.container.settingsStore.settings.first()
                if (settings.startOnBoot && VpnRuntime.phase.value !is VpnPhase.Running &&
                    VpnService.prepare(context) == null
                ) {
                    val service = Intent(context, VergeVpnService::class.java).setAction(VergeVpnService.ACTION_START)
                    ContextCompat.startForegroundService(context, service)
                }
            } catch (_: Exception) {
                // BOOT_COMPLETED background-start rules vary by OEM; the in-app
                // switch remains the primary path and no crash should escape.
            } finally {
                pending.finish()
            }
        }
    }
}
