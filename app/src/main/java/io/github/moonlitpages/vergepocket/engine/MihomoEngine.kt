package io.github.moonlitpages.vergepocket.engine

import android.content.Context
import android.os.Build
import io.github.oviron.libmihomo.Clash
import io.github.oviron.libmihomo.TunInterface
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File
import kotlin.coroutines.resume

data class TrafficSample(val up: Long = 0L, val down: Long = 0L)

class EngineException(message: String) : Exception(message)

/**
 * Process-wide wrapper around the signed libmihomo-android AAR. The core keeps
 * its own state; callers must serialize config changes through the mutex here.
 */
object MihomoEngine {
    const val CORE_LABEL = "mihomo v1.19.36 · libmihomo-android v0.3.23"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val mutex = Mutex()
    private var initialized = false
    @Volatile
    private var loadError: String? = null
    private var actionCounter = 0L

    /** Bump when the bundled geodata assets or their format changes. */
    private const val GEO_DATA_REVISION = "meta-rules-dat-2027-01-01"
    private const val MIN_GEO_DATA_BYTES = 1_000_000L
    private val BUNDLED_GEO_DATA = listOf("country.mmdb", "geoip.dat", "geosite.dat")

    private fun homeDir(context: Context): File = File(context.filesDir, "mihomo").apply { mkdirs() }

    /**
     * Makes first-run and upgraded installs usable without reaching GitHub for
     * geodata. The marker makes repeated starts cheap; a new app build with a
     * different revision refreshes all bundled files together.
     */
    private fun ensureBundledGeoData(context: Context) {
        val dir = homeDir(context)
        val marker = File(dir, ".geo-data-revision")
        val complete = BUNDLED_GEO_DATA.all { name ->
            val file = File(dir, name)
            file.isFile && file.length() >= MIN_GEO_DATA_BYTES
        }
        if (complete && runCatching { marker.readText().trim() }.getOrNull() == GEO_DATA_REVISION) return
        var allCopied = true
        for (name in BUNDLED_GEO_DATA) {
            val target = File(dir, name)
            val temp = File(dir, "$name.tmp")
            try {
                context.assets.open("geodata/$name").use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                }
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
            } catch (_: Exception) {
                temp.delete()
                allCopied = false
            }
        }
        if (allCopied) runCatching { marker.writeText(GEO_DATA_REVISION) }
    }

    @Synchronized
    private fun ensureLoaded(context: Context): String? {
        if (Clash.isLoaded()) return null
        loadError?.let { return it }
        return try {
            Clash.load(context.applicationInfo.nativeLibraryDir)
            if (Clash.bridgeABI() != Clash.EXPECTED_BRIDGE_ABI) {
                "内核桥接版本不匹配".also { loadError = it }
            } else {
                null
            }
        } catch (t: Throwable) {
            "无法加载 Mihomo 内核（当前设备可能是不受支持的 CPU 架构）：${t.message?.take(120) ?: t.javaClass.simpleName}"
                .also { loadError = it }
        }
    }

    fun isInitialized(): Boolean = initialized

    private fun writeRuntimeConfig(context: Context, yaml: String) {
        val file = File(homeDir(context), "config.yaml")
        val temp = File(homeDir(context), "config.yaml.tmp")
        temp.writeText(yaml, Charsets.UTF_8)
        if (!temp.renameTo(file)) {
            file.writeText(yaml, Charsets.UTF_8)
            temp.delete()
        }
    }

    suspend fun startSession(context: Context, runtimeYaml: String): String? = mutex.withLock {
        withContextIo {
            ensureLoaded(context)?.let { return@withContextIo it }
            ensureBundledGeoData(context)
            writeRuntimeConfig(context, runtimeYaml)
            val initJson = buildJsonObject {
                put("home-dir", homeDir(context).absolutePath)
                put("version", Build.VERSION.SDK_INT)
                put("memory-limit-mb", 0)
            }.toString()
            val setupJson = buildJsonObject {
                put("selected-map", buildJsonObject { })
            }.toString()
            val error = suspendCancellableCoroutine<String?> { continuation ->
                try {
                    Clash.quickSetup(initJson, setupJson) { result ->
                        if (continuation.isActive) continuation.resume(result?.takeIf { it.isNotBlank() })
                    }
                } catch (t: Throwable) {
                    if (continuation.isActive) continuation.resume("内核调用失败：${t.message?.take(160) ?: t.javaClass.simpleName}")
                }
            }
            if (error == null) initialized = true
            error
        }
    }

    /** Re-applies an edited profile without restarting the existing TUN. */
    suspend fun reloadSession(context: Context, runtimeYaml: String, selectedMap: Map<String, String> = emptyMap()): String? =
        mutex.withLock {
            withContextIo {
                if (!initialized || !Clash.isLoaded()) return@withContextIo "内核尚未初始化"
                ensureLoaded(context)?.let { return@withContextIo it }
                ensureBundledGeoData(context)
                writeRuntimeConfig(context, runtimeYaml)
                val setup = buildJsonObject {
                    put("selected-map", buildJsonObject { selectedMap.forEach { (k, v) -> put(k, v) } })
                }.toString()
                runCatching { action("setupConfig", setup) }.fold(
                    onSuccess = { null },
                    onFailure = { "配置未应用：${it.message?.take(200) ?: "内核拒绝"}" },
                )
            }
        }

    suspend fun updateMode(mode: String): String? = withContextIo {
        if (!initialized || !Clash.isLoaded()) return@withContextIo "内核未运行"
        runCatching {
            action("updateConfig", buildJsonObject { put("mode", mode) }.toString())
        }.fold(onSuccess = { null }, onFailure = { it.message?.take(200) ?: "模式切换失败" })
    }

    suspend fun changeProxy(group: String, proxy: String): String? = withContextIo {
        if (!initialized || !Clash.isLoaded()) return@withContextIo "内核未运行"
        val payload = buildJsonObject {
            put("group-name", group)
            put("proxy-name", proxy)
        }.toString()
        runCatching { action("changeProxy", payload) }.fold(
            onSuccess = { null },
            onFailure = { it.message?.take(200) ?: "策略组切换失败" },
        )
    }

    /** Tests one node through the core; returns null when the core reports no usable delay. */
    suspend fun testDelay(
        proxyName: String,
        testUrl: String = "https://www.gstatic.com/generate_204",
        timeoutMs: Long = 5_000L,
    ): Int? = withContextIo {
        if (!initialized || !Clash.isLoaded()) return@withContextIo null
        val payload = buildJsonObject {
            put("proxy-name", proxyName)
            put("test-url", testUrl)
            put("timeout", timeoutMs)
        }.toString()
        runCatching {
            val data = action("testDelay", payload)
            (data as? JsonPrimitive)?.contentOrNull?.toIntOrNull()?.takeIf { it > 0 }
        }.getOrNull()
    }

    /** Returns the core's view of proxies and groups, keyed by name. */
    fun queryProxies(): Map<String, JsonObject> {
        if (!initialized || !Clash.isLoaded()) return emptyMap()
        return try {
            val data = actionBlocking("getProxies", null)
            val obj = when (data) {
                is JsonPrimitive -> json.parseToJsonElement(data.content).jsonObject
                is JsonObject -> data
                else -> return emptyMap()
            }
            val proxies = obj["proxies"] as? JsonObject ?: return emptyMap()
            proxies.mapNotNull { (name, value) -> (value as? JsonObject)?.let { name to it } }.toMap()
        } catch (t: Throwable) {
            emptyMap()
        }
    }

    /** Current connections as reported by the core (in-memory; no history is persisted). */
    fun queryConnections(): List<JsonObject> {
        if (!initialized || !Clash.isLoaded()) return emptyList()
        return try {
            val data = actionBlocking("getConnections", null)
            val obj = when (data) {
                is JsonPrimitive -> json.parseToJsonElement(data.content).jsonObject
                is JsonObject -> data
                else -> return emptyList()
            }
            val connections = obj["connections"] as? JsonArray ?: return emptyList()
            connections.mapNotNull { it as? JsonObject }
        } catch (t: Throwable) {
            emptyList()
        }
    }

    /** External rule/proxy providers known to the running core (no URLs are persisted here). */
    fun queryProviders(): List<JsonObject> {
        if (!initialized || !Clash.isLoaded()) return emptyList()
        return try {
            val data = actionBlocking("queryExternalProviders", null)
            val array = when (data) {
                is JsonPrimitive -> json.parseToJsonElement(data.content)
                else -> data
            } as? JsonArray ?: return emptyList()
            array.mapNotNull { it as? JsonObject }
        } catch (t: Throwable) {
            emptyList()
        }
    }

    suspend fun updateExternalProvider(type: String, name: String): String? = withContextIo {
        if (!initialized || !Clash.isLoaded()) return@withContextIo "内核未运行"
        val payload = buildJsonObject {
            put("type", type)
            put("name", name)
        }.toString()
        runCatching { action("updateExternalProvider", payload); null }
            .getOrElse { it.message?.take(160) ?: "刷新失败" }
    }

    fun traffic(): TrafficSample {
        if (!Clash.isLoaded()) return TrafficSample()
        return try {
            val obj = json.parseToJsonElement(Clash.getTraffic()).jsonObject
            TrafficSample(
                up = (obj["up"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0L,
                down = (obj["down"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0L,
            )
        } catch (t: Throwable) {
            TrafficSample()
        }
    }

    fun startTun(fd: Int, callback: TunInterface): String? {
        return try {
            // Android supplies the TUN fd and the library forces AutoRoute=false.
            // In that setup the system stack only carries DNS/UDP; its TCP path
            // relies on transparent-proxy routing that is unavailable here.
            // gVisor handles both TCP and UDP in user space.
            Clash.startTUN(
                fd = fd,
                cb = callback,
                device = "VergePocket",
                stack = "gvisor",
                address = "172.19.0.1/30,fd00:1:2:3::1/64",
                dns = "1.1.1.1,1.0.0.1",
                mtu = 1500,
            )
        } catch (t: Throwable) {
            "TUN 启动失败：${t.message?.take(160) ?: t.javaClass.simpleName}"
        }
    }

    fun stopTun() {
        val loaded = runCatching { Clash.isLoaded() }.getOrDefault(false)
        if (!loaded) return
        // libmihomo's stopListener only closes the TUN listener; mihomo's
        // mixed/http inbound listener is owned by listener.mixedListener and
        // is closed by ReCreateMixed(0). updateListeners() runs only while
        // isRunning=true, so ensure that state, then patch mixed-port to 0.
        // (Clash.stopTun's stopListener alone cannot release 127.0.0.1:7890.)
        runCatching { actionBlocking("startListener", null, 2_500L) }
        runCatching { actionBlocking("updateConfig", "{\"mixed-port\":0}", 2_500L) }
        runCatching { actionBlocking("stopListener", null, 2_500L) }
        runCatching { Clash.stopTun() }
    }

    private suspend fun action(method: String, dataString: String?): JsonElement {
        val request = buildAction(method, dataString)
        val response = suspendCancellableCoroutine<String?> { continuation ->
            try {
                Clash.invokeAction(request) { result ->
                    if (continuation.isActive) continuation.resume(result)
                }
            } catch (t: Throwable) {
                if (continuation.isActive) continuation.resume("{\"code\":-1,\"data\":\"${escape(t.message ?: "invoke failed")}\"}")
            }
        } ?: throw EngineException("内核无响应")
        return parseActionResult(response)
    }

    private fun actionBlocking(method: String, dataString: String?, timeoutMs: Long = 8_000L): JsonElement {
        val request = buildAction(method, dataString)
        val latch = java.util.concurrent.CountDownLatch(1)
        var response: String? = null
        Clash.invokeAction(request) {
            response = it
            latch.countDown()
        }
        if (!latch.await(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)) throw EngineException("内核查询超时")
        return parseActionResult(response ?: throw EngineException("内核无响应"))
    }

    private fun buildAction(method: String, dataString: String?): String {
        val id = synchronized(this) { "vp-${++actionCounter}" }
        return buildJsonObject {
            put("id", id)
            put("method", method)
            if (dataString != null) put("data", dataString)
        }.toString()
    }

    private fun parseActionResult(response: String): JsonElement {
        val obj = try {
            json.parseToJsonElement(response).jsonObject
        } catch (t: Throwable) {
            throw EngineException(response.take(200))
        }
        val code = (obj["code"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0
        val data = obj["data"] ?: JsonNull
        if (code != 0) {
            val message = when (data) {
                is JsonPrimitive -> data.content
                else -> data.toString()
            }.take(300)
            throw EngineException(message.ifBlank { "内核返回错误" })
        }
        return data
    }

    private fun escape(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")

    private suspend fun <T> withContextIo(block: suspend () -> T): T =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { block() }
}
