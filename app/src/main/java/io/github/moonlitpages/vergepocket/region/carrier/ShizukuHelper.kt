package io.github.moonlitpages.vergepocket.region.carrier

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/**
 * Bridge from the carrier-config code to the embedded Shizuku backend.
 *
 * The host application is also the Shizuku manager package. Its binder arrives
 * through EmbeddedShizuku and is injected into the standard Shizuku client
 * before any carrier operation. The vendored server grants this same manager
 * UID API-client access, so the bridge only needs a live binder here.
 */
object ShizukuHelper {
    fun isBinderAvailable(): Boolean {
        return runCatching { Shizuku.getBinder() != null && Shizuku.pingBinder() }.getOrDefault(false)
    }

    fun hasPermission(): Boolean {
        return runCatching {
            isBinderAvailable() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }
}
