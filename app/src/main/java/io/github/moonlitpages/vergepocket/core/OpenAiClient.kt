package io.github.moonlitpages.vergepocket.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class ApiMessage(val role: String, val content: String)

class OpenAiException(message: String, val httpStatus: Int? = null) : Exception(message)

/**
 * Minimal OpenAI-compatible Chat Completions client.
 *
 * Security properties:
 *  - the API key only ever exists in the Authorization header;
 *  - no interceptor/logging framework is installed;
 *  - error messages are bounded and have the key redacted;
 *  - cleartext HTTP is refused for public hosts so keys are not sent in clear.
 */
class OpenAiClient(private val http: OkHttpClient = defaultHttpClient()) {

    suspend fun chat(baseUrl: String, model: String, apiKey: String, messages: List<ApiMessage>): Result<String> =
        runCatching {
            require(apiKey.isNotBlank()) { "API key 未填写" }
            require(model.isNotBlank()) { "模型名未填写" }
            require(messages.isNotEmpty()) { "消息为空" }
            withContext(Dispatchers.IO) {
                try {
                    requestContent(baseUrl, model, apiKey, messages, jsonMode = true)
                } catch (e: OpenAiException) {
                    // response_format is optional on OpenAI-compatible servers.
                    // If a provider rejects it as an unknown/invalid field, keep
                    // compatibility by retrying once with the original payload.
                    if (e.httpStatus == 400 || e.httpStatus == 422) {
                        requestContent(baseUrl, model, apiKey, messages, jsonMode = false)
                    } else {
                        throw e
                    }
                }
            }
        }.recoverCatching { error ->
            throw OpenAiException(redact(error.message ?: "对话接口请求失败", apiKey))
        }

    /**
     * Same endpoint without JSON mode or the JSON fallback. Used for plain-text
     * tasks such as translating/enhancing a prompt before the user sends it.
     */
    suspend fun completeText(
        baseUrl: String,
        model: String,
        apiKey: String,
        messages: List<ApiMessage>,
    ): Result<String> = runCatching {
        require(apiKey.isNotBlank()) { "API key 未填写" }
        require(model.isNotBlank()) { "模型名未填写" }
        require(messages.isNotEmpty()) { "消息为空" }
        withContext(Dispatchers.IO) {
            requestContent(baseUrl, model, apiKey, messages, jsonMode = false)
        }
    }.recoverCatching { error ->
        throw OpenAiException(redact(error.message ?: "对话接口请求失败", apiKey))
    }

    private fun requestContent(
        baseUrl: String,
        model: String,
        apiKey: String,
        messages: List<ApiMessage>,
        jsonMode: Boolean,
    ): String {
        val payload = buildChatPayload(model, messages, jsonMode)
        val request = Request.Builder()
            .url(chatCompletionsUrl(baseUrl))
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .header("Accept", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()
        return extractMessageContent(execute(request, apiKey))
    }

    suspend fun listModels(baseUrl: String, apiKey: String): Result<List<String>> = runCatching {
        require(apiKey.isNotBlank()) { "API key 未填写" }
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(modelsUrl(baseUrl))
                .header("Authorization", "Bearer ${apiKey.trim()}")
                .header("Accept", "application/json")
                .get()
                .build()
            val text = execute(request, apiKey)
            val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
                ?: throw OpenAiException("模型列表响应不是合法 JSON")
            val data = root["data"] as? JsonArray ?: throw OpenAiException("模型列表缺少 data 数组")
            data.mapNotNull { item ->
                (item as? JsonObject)?.get("id")?.let { id ->
                    (id as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                }
            }.distinct().sorted()
        }
    }

    private fun buildChatPayload(model: String, messages: List<ApiMessage>, jsonMode: Boolean): String =
        buildJsonObject {
            put("model", model.trim())
            put("stream", false)
            if (jsonMode) {
                put("response_format", buildJsonObject { put("type", "json_object") })
            }
            put("messages", buildJsonArray {
                for (message in messages) {
                    add(buildJsonObject {
                        put("role", message.role)
                        put("content", message.content)
                    })
                }
            })
        }.toString()

    private fun execute(request: Request, apiKey: String): String {
        try {
            http.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (text.length > MAX_RESPONSE_CHARS) throw OpenAiException("接口响应过大，已拒绝处理")
                if (!response.isSuccessful) {
                    throw OpenAiException(
                        "接口返回 HTTP ${response.code}：${extractApiError(text, apiKey)}",
                        httpStatus = response.code,
                    )
                }
                if (text.isBlank()) throw OpenAiException("接口返回了空响应")
                return text
            }
        } catch (e: OpenAiException) {
            throw e
        } catch (e: java.net.SocketTimeoutException) {
            throw OpenAiException("请求超时，请检查网络、Base URL 或代理设置")
        } catch (e: java.net.UnknownHostException) {
            throw OpenAiException("无法解析接口域名：${e.message?.take(120) ?: "未知主机"}")
        } catch (e: java.io.IOException) {
            throw OpenAiException("无法连接对话接口：${e.message?.take(160) ?: e.javaClass.simpleName}")
        }
    }

    private fun extractMessageContent(text: String): String {
        val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: throw OpenAiException("接口响应不是合法 JSON")
        val choices = root["choices"] as? JsonArray
        if (choices.isNullOrEmpty()) {
            val apiError = root["error"]?.let { bounded(it.toString()) }
            throw OpenAiException("响应缺少 choices${apiError?.let { "：$it" } ?: ""}")
        }
        val message = (choices.firstOrNull() as? JsonObject)?.get("message") as? JsonObject
        val content = message?.get("content")
        val textContent = contentElementToText(content)
        if (textContent.isBlank()) throw OpenAiException("模型返回了空内容（可能被截断或拒绝）")
        if (textContent.length > MAX_RESPONSE_CHARS) throw OpenAiException("模型响应过大，已拒绝处理")
        return textContent
    }

    private fun contentElementToText(element: JsonElement?): String = when (element) {
        null, is JsonNull -> ""
        is JsonPrimitive -> element.contentOrNull.orEmpty()
        is JsonArray -> element.joinToString("") { part ->
            when (part) {
                is JsonPrimitive -> part.contentOrNull.orEmpty()
                is JsonObject -> (part["text"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                else -> ""
            }
        }
        else -> ""
    }

    private fun extractApiError(text: String, apiKey: String): String {
        val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
        val errorObj = root?.get("error")
        val raw = when (errorObj) {
            is JsonObject -> listOfNotNull(
                (errorObj["message"] as? JsonPrimitive)?.contentOrNull,
                (errorObj["type"] as? JsonPrimitive)?.contentOrNull,
            ).joinToString(" / ").takeIf { it.isNotBlank() } ?: errorObj.toString()
            is JsonPrimitive -> errorObj.contentOrNull.orEmpty()
            else -> text
        }
        return redact(bounded(raw), apiKey)
    }

    private fun bounded(text: String): String = text.replace(Regex("\\s+"), " ").trim().take(300)

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private const val MAX_RESPONSE_CHARS = 4_000_000

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .readTimeout(150, TimeUnit.SECONDS)
            .callTimeout(180, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun normalizeBaseUrl(input: String): String {
            val trimmed = input.trim().trimEnd('/')
            if (trimmed.isEmpty()) throw OpenAiException("Base URL 未填写")
            if (trimmed.length > 500) throw OpenAiException("Base URL 过长")
            val parsed = trimmed.toHttpUrlOrNull() ?: throw OpenAiException("Base URL 格式无效")
            if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
                throw OpenAiException("Base URL 不能包含用户名或密码")
            }
            if (parsed.query != null || parsed.fragment != null) {
                throw OpenAiException("Base URL 不能包含查询参数或片段")
            }
            if (parsed.scheme != "https" && !(parsed.scheme == "http" && isLocalOrPrivateHost(parsed.host))) {
                throw OpenAiException("出于密钥安全，只有本机/局域网地址可以使用 HTTP；公网地址请使用 HTTPS")
            }
            return trimmed
        }

        fun chatCompletionsUrl(baseUrl: String): String {
            val base = normalizeBaseUrl(baseUrl)
            return if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        }

        fun modelsUrl(baseUrl: String): String {
            val base = normalizeBaseUrl(baseUrl)
            return when {
                base.endsWith("/chat/completions") -> base.removeSuffix("/chat/completions") + "/models"
                base.endsWith("/models") -> base
                else -> "$base/models"
            }
        }

        /** Shared URL policy for AI endpoints and token-bearing subscription URLs. */
        fun isLocalOrPrivateHost(host: String): Boolean {
            val h = host.lowercase().trimEnd('.')
            if (h == "localhost" || h == "::1" || h == "10.0.2.2" || h.endsWith(".local")) return true
            if (!h.contains('.') && !h.contains(':')) return true // single-label LAN hostname
            val parts = h.split('.')
            if (parts.size == 4) {
                val octets = parts.map { it.toIntOrNull() ?: return false }
                if (octets.any { it !in 0..255 }) return false
                return octets[0] == 10 ||
                    (octets[0] == 192 && octets[1] == 168) ||
                    (octets[0] == 172 && octets[1] in 16..31) ||
                    octets[0] == 127
            }
            return false
        }

        fun redact(text: String, apiKey: String): String {
            val key = apiKey.trim()
            if (key.isEmpty()) return text
            return text.replace(key, "***")
        }
    }
}
