package io.github.moonlitpages.vergepocket.region

import android.content.Context
import android.util.Base64
import io.github.moonlitpages.vergepocket.region.carrier.PrivilegedShell

/**
 * Changes the whole-device language/region through the embedded privileged
 * shell (UID 2000). Android's `cmd locale` only exposes per-app locales, so a
 * tiny dex bundled in assets mirrors LocaleManager.setSystemLocales():
 * getConfiguration() -> setLocales() -> updatePersistentConfiguration().
 *
 * This is opt-in (AppSettings.syncSystemLocale) because it changes the UI
 * language of every app. The helper runs via app_process with a shell-writable
 * ANDROID_DATA so no root access or reboot is required.
 */
object SystemLocaleSync {
    private const val DEX_PATH = "/data/local/tmp/vergepocket-system-locale.dex"
    private const val OUT_PATH = "/data/local/tmp/vergepocket-locale.out"
    private val VALID_TAGS = Regex("^[A-Za-z0-9-]+(,[A-Za-z0-9-]+)*$")

    fun apply(context: Context, tags: String): SystemLocaleResult {
        val normalized = tags.trim()
        require(VALID_TAGS.matches(normalized)) { "系统语言标签无效：$tags" }
        val bytes = context.assets.open("system-locale.dex").use { it.readBytes() }
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        PrivilegedShell.run(
            "mkdir -p /data/local/tmp/dalvik-cache; " +
                "printf '%s' '$encoded' | base64 -d > $DEX_PATH"
        )
        PrivilegedShell.runBestEffort("rm -f $OUT_PATH")
        PrivilegedShell.run(
            "ANDROID_DATA=/data/local/tmp app_process " +
                "-Djava.class.path=$DEX_PATH /system/bin VergePocketLocale '$normalized'"
        )
        val output = PrivilegedShell.run("cat $OUT_PATH")
        val result = SystemLocaleResult.parse(output)
        if (!result.ok) {
            throw IllegalStateException(result.error.ifBlank { "未读取到系统语言切换结果" })
        }
        if (!result.applied(normalized)) {
            throw IllegalStateException("系统语言切换未生效：当前 ${result.after}，目标 $normalized")
        }
        return result
    }
}
