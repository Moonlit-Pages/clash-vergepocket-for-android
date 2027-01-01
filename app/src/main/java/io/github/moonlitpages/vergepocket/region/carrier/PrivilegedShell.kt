package io.github.moonlitpages.vergepocket.region.carrier

import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.util.concurrent.TimeUnit

/**
 * Runs a small shell command with the embedded backend's identity (UID 2000 or
 * 0). The binder/permission must already have been set up by ShizukuHelper or
 * RegionViewModel; this object intentionally does not acquire new privileges.
 */
internal object PrivilegedShell {
    fun run(command: String, timeoutSeconds: Long = 20): String {
        val newProcess = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java,
        )
        newProcess.isAccessible = true
        // Shizuku's Process implementation can throw "process hasn't exited"
        // from exitValue() even after waitFor(timeout) reports completion.
        // Capture the exit status inside the shell itself instead.
        val marker = "__PRIV_SHELL_EXIT__"
        val script = command + "\n__priv_rc=\$?\necho \"" + marker + ":\$__priv_rc\""
        val process = newProcess.invoke(null, arrayOf("sh", "-c", script), null, null) as Process
        val stdout = StringBuilder()
        val stderr = StringBuilder()
        val outThread = Thread { process.inputStream.bufferedReader().use { stdout.append(it.readText()) } }.apply { start() }
        val errThread = Thread { process.errorStream.bufferedReader().use { stderr.append(it.readText()) } }.apply { start() }
        // Do NOT call java.lang.Process.waitFor(timeout)/exitValue() on
        // ShizukuRemoteProcess: they probe remote exitValue() before exit and
        // the Binder exception type is not the one Process.waitFor catches.
        val finished = if (process is ShizukuRemoteProcess) {
            process.waitForTimeout(timeoutSeconds, TimeUnit.SECONDS)
        } else {
            process.waitFor()
            true
        }
        if (!finished) {
            process.destroy()
            throw IllegalStateException("shell 命令超时：$command")
        }
        outThread.join(1_000)
        errThread.join(1_000)
        val rawOut = stdout.toString()
        val rc = Regex("$marker:(\\d+)\\s*$").find(rawOut.trimEnd())?.groupValues?.get(1)?.toIntOrNull()
            ?: -1
        val cleanOut = rawOut.replace(Regex("\\n?" + marker + ":\\d+\\s*$"), "")
        if (rc != 0) {
            val detail = listOf(stdout.toString(), stderr.toString())
                .filter { it.isNotBlank() }
                .joinToString("\n")
                .trim()
                .take(240)
            throw IllegalStateException(detail.ifBlank { "shell 命令失败（退出码 $rc）：$command" })
        }
        return cleanOut
    }

    fun runBestEffort(command: String): Boolean = runCatching { run(command) }.isSuccess
}
