package io.github.moonlitpages.vergepocket.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

data class ExitProbeResult(
    val ip: String,
    val country: String,
    val countryName: String? = null,
    val source: String,
)

/**
 * User-initiated, read-only check of the real exit IP/country. Requests go
 * through the local Mihomo mixed port (the active VPN egress) to two public
 * IP-echo services; no subscription URL/account data is sent and nothing is
 * logged by the app.
 */
object ExitCountryProbe {
    private const val CLOUDFLARE_TRACE = "https://www.cloudflare.com/cdn-cgi/trace"
    private const val IPINFO_JSON = "https://ipinfo.io/json"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val ipPattern = Regex("""^[0-9a-fA-F:.]{4,45}$""")
    private val countryPattern = Regex("""^[A-Za-z]{2}$""")

    fun parseCloudflareTrace(text: String): ExitProbeResult? {
        val values = text.lineSequence().mapNotNull { line ->
            val index = line.indexOf('=')
            if (index <= 0) null else line.substring(0, index).trim() to line.substring(index + 1).trim()
        }.toMap()
        val ip = values["ip"].orEmpty()
        val loc = values["loc"].orEmpty().uppercase()
        if (!ipPattern.matches(ip) || !countryPattern.matches(loc)) return null
        return ExitProbeResult(ip = ip, country = loc, source = "cloudflare")
    }

    fun parseIpinfoJson(text: String): ExitProbeResult? {
        val obj = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        val ip = obj["ip"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        val country = obj["country"]?.jsonPrimitive?.contentOrNull.orEmpty().trim().uppercase()
        if (!ipPattern.matches(ip) || !countryPattern.matches(country)) return null
        val name = obj["country_name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        return ExitProbeResult(ip = ip, country = country, countryName = name, source = "ipinfo")
    }

    fun fetch(port: Int, timeoutSeconds: Long = 20): ExitProbeResult {
        require(port in 1..65535) { "本机混合端口无效：$port" }
        val client = OkHttpClient.Builder()
            .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", port)))
            .connectTimeout(minOf(timeoutSeconds, 10), TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(timeoutSeconds + 5, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
        val attempts = listOf(
            Triple("cloudflare", CLOUDFLARE_TRACE, ::parseCloudflareTrace),
            Triple("ipinfo", IPINFO_JSON, ::parseIpinfoJson),
        )
        val errors = mutableListOf<String>()
        try {
            for ((name, url, parser) in attempts) {
                try {
                    val request = Request.Builder()
                        .url(url)
                        .header("Accept", "application/json, text/plain")
                        .header("User-Agent", "Clash-Vergepocket-exit-check")
                        .build()
                    client.newCall(request).execute().use { response ->
                        val text = response.body?.string().orEmpty()
                        if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
                        val result = parser(text) ?: throw IllegalStateException("响应中没有可识别的 IP/国家")
                        return result
                    }
                } catch (e: Exception) {
                    errors += "$name: ${e.message?.take(80) ?: e.javaClass.simpleName}"
                }
            }
        } finally {
            client.connectionPool.evictAll()
        }
        throw IllegalStateException("出口国家查询失败（请确认 VPN 已连接）：${errors.joinToString("；").take(180)}")
    }
}
