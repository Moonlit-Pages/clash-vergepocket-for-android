package io.github.moonlitpages.vergepocket

import android.app.Application
import android.content.Context
import io.github.moonlitpages.vergepocket.core.ConfigRepository
import io.github.moonlitpages.vergepocket.core.OpenAiClient
import io.github.moonlitpages.vergepocket.data.SecretStore
import io.github.moonlitpages.vergepocket.data.SettingsStore
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val configRepository = ConfigRepository(File(appContext.filesDir, "workspace"))
    val settingsStore = SettingsStore(appContext)
    val secretStore = SecretStore(appContext)
    val openAiClient = OpenAiClient()
}

class VergePocketApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // The carrier-config feature uses platform telephony internals that
        // Android 9+ hides from normal apps. The actual privileged access is
        // still performed by the embedded shell-identity backend; this only
        // exempts this process from the client-side hidden-API linkage check.
        runCatching {
            org.lsposed.hiddenapibypass.HiddenApiBypass.addHiddenApiExemptions("L", "I")
        }
    }
}
