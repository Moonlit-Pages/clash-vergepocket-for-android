package io.github.moonlitpages.vergepocket.core

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.BufferedInputStream
import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class OpenAiClientTest {
    private lateinit var server: MiniHttpServer
    private var port: Int = 0
    private val client = OpenAiClient()
    private val capturedAuthorization = AtomicReference<String?>()
    private val capturedPath = AtomicReference<String?>()
    private val capturedBody = AtomicReference<String?>()
    private val fallbackRequests = AtomicInteger(0)
    private val badRequests = AtomicInteger(0)

    @Before
    fun setUp() {
        server = MiniHttpServer { request ->
            when (request.path) {
                "/v1/chat/completions" -> {
                    capturedAuthorization.set(request.headers["authorization"])
                    capturedPath.set(request.path)
                    capturedBody.set(request.body)
                    MiniResponse(200, """{"choices":[{"message":{"role":"assistant","content":"{\"reply\":\"ok\",\"yaml\":null}"}}]}""")
                }
                "/v1/models" -> {
                    capturedAuthorization.set(request.headers["authorization"])
                    capturedPath.set(request.path)
                    MiniResponse(200, """{"object":"list","data":[{"id":"model-b"},{"id":"model-a"}]}""")
                }
                "/fallback/chat/completions" -> {
                    fallbackRequests.incrementAndGet()
                    capturedBody.set(request.body)
                    if (request.body.contains("\"response_format\"")) {
                        MiniResponse(
                            400,
                            """{"error":{"message":"response_format is not supported for this model","type":"invalid_request_error"}}""",
                        )
                    } else {
                        MiniResponse(
                            200,
                            """{"choices":[{"message":{"role":"assistant","content":"{\"reply\":\"fallback ok\",\"yaml\":null}"}}]}""",
                        )
                    }
                }
                "/bad/chat/completions" -> {
                    badRequests.incrementAndGet()
                    MiniResponse(
                        401,
                        """{"error":{"message":"invalid credential unit-test-key-123456","type":"authentication_error"}}""",
                    )
                }
                "/plain/chat/completions" -> {
                    capturedAuthorization.set(request.headers["authorization"])
                    capturedPath.set(request.path)
                    capturedBody.set(request.body)
                    MiniResponse(
                        200,
                        """{"choices":[{"message":{"role":"assistant","content":"Please add a rule for example.com via PROXY."}}]}""",
                    )
                }
                "/empty/chat/completions" -> MiniResponse(
                    200,
                    """{"choices":[{"message":{"role":"assistant","content":""}}]}""",
                )
                "/fail/chat/completions" -> MiniResponse(
                    503,
                    """{"error":{"message":"upstream unavailable"}}""",
                )
                "/slow/chat/completions" -> MiniResponse(
                    200,
                    """{"choices":[{"message":{"role":"assistant","content":"slow but ok"}}]}""",
                    delayMs = 1_200,
                )
                else -> MiniResponse(404, """{"error":{"message":"not found"}}""")
            }
        }
        server.start()
        port = server.port
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun base() = "http://127.0.0.1:$port/v1"

    @Test
    fun chatSendsOpenAiCompatibleRequestAndReturnsContent() = runBlocking {
        val result = client.chat(
            baseUrl = base(),
            model = "unit-test-model",
            apiKey = "unit-test-key-123456",
            messages = listOf(ApiMessage("user", "hello")),
        )
        assertTrue(result.exceptionOrNull()?.message, result.isSuccess)
        assertEquals("""{"reply":"ok","yaml":null}""", result.getOrThrow())
        assertEquals("/v1/chat/completions", capturedPath.get())
        assertEquals("Bearer unit-test-key-123456", capturedAuthorization.get())
        val body = capturedBody.get()!!
        assertTrue(body.contains("\"model\":\"unit-test-model\""))
        assertTrue(body.contains("\"stream\":false"))
        assertTrue(body.contains("\"response_format\":{\"type\":\"json_object\"}"))
        assertTrue(body.contains("\"role\":\"user\""))
        assertTrue(body.contains("\"content\":\"hello\""))
    }

    @Test
    fun completeTextOmitsJsonModeAndReturnsPlainContent() = runBlocking {
        val result = client.completeText(
            baseUrl = "http://127.0.0.1:$port/plain",
            model = "unit-test-model",
            apiKey = "unit-test-key-123456",
            messages = ChatPromptEnhancer.buildMessages("给 example.com 添加走 PROXY 的规则"),
        )
        assertTrue(result.exceptionOrNull()?.message, result.isSuccess)
        assertEquals("Please add a rule for example.com via PROXY.", result.getOrThrow())
        assertEquals("/plain/chat/completions", capturedPath.get())
        assertEquals("Bearer unit-test-key-123456", capturedAuthorization.get())
        val body = capturedBody.get()!!
        assertTrue(body.contains("\"model\":\"unit-test-model\""))
        assertFalse(body.contains("response_format"))
        assertTrue(body.contains("\"role\":\"system\""))
        assertTrue(body.contains("plain ASCII"))
        assertTrue(body.contains("给 example.com 添加走 PROXY 的规则"))
    }

    @Test
    fun completeTextFailureAndEmptyOutputFeedTheEnhancementFallback() = runBlocking {
        val empty = client.completeText(
            baseUrl = "http://127.0.0.1:$port/empty",
            model = "unit-test-model",
            apiKey = "unit-test-key-123456",
            messages = ChatPromptEnhancer.buildMessages("给 example.com 添加规则"),
        )
        assertTrue(empty.isFailure)
        assertTrue((empty.exceptionOrNull()?.message ?: "").contains("空内容"))

        val failed = client.completeText(
            baseUrl = "http://127.0.0.1:$port/fail",
            model = "unit-test-model",
            apiKey = "unit-test-key-123456",
            messages = ChatPromptEnhancer.buildMessages("给 example.com 添加规则"),
        )
        assertTrue(failed.isFailure)
        val message = failed.exceptionOrNull()?.message ?: ""
        assertTrue(message.contains("HTTP 503"))
        assertTrue(message.contains("upstream unavailable"))
        assertFalse(message.contains("unit-test-key-123456"))
    }

    @Test
    fun completeTextTimeoutMapsToReadableFailure() = runBlocking {
        val key = "unit-test-key-123456"
        val shortClient = OpenAiClient(
            OkHttpClient.Builder()
                .connectTimeout(2, TimeUnit.SECONDS)
                .writeTimeout(2, TimeUnit.SECONDS)
                .readTimeout(200, TimeUnit.MILLISECONDS)
                .callTimeout(3, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build(),
        )
        val started = System.nanoTime()
        val result = shortClient.completeText(
            baseUrl = "http://127.0.0.1:$port/slow",
            model = "unit-test-model",
            apiKey = key,
            messages = ChatPromptEnhancer.buildMessages("给 example.com 添加规则"),
        )
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertTrue(result.isFailure)
        val message = result.exceptionOrNull()?.message ?: ""
        assertTrue("expected timeout message, was: $message", message.contains("超时"))
        assertFalse(message.contains(key))
        assertTrue("timeout should fire before the slow response: ${elapsedMs}ms", elapsedMs < 1_000)
    }

    @Test
    fun acceptsFullCompletionsUrlWithoutDuplicatingPath() = runBlocking {
        val result = client.chat(
            baseUrl = "${base()}/chat/completions",
            model = "m",
            apiKey = "unit-test-key-123456",
            messages = listOf(ApiMessage("user", "hi")),
        )
        assertTrue(result.exceptionOrNull()?.message, result.isSuccess)
        assertEquals("/v1/chat/completions", capturedPath.get())
    }

    @Test
    fun httpErrorIsBoundedAndRedactsTheApiKey() = runBlocking {
        val key = "unit-test-key-123456"
        val result = client.chat(
            baseUrl = "http://127.0.0.1:$port/bad",
            model = "m",
            apiKey = key,
            messages = listOf(ApiMessage("user", "hi")),
        )
        assertTrue(result.isFailure)
        val message = result.exceptionOrNull()!!.message ?: ""
        assertTrue(message.contains("HTTP 401"))
        assertTrue(message.contains("invalid credential"))
        assertTrue(message.contains("***"))
        assertFalse(message.contains(key))
        assertTrue(message.length < 500)
        assertEquals(1, badRequests.get())
    }

    @Test
    fun chatRetriesWithoutJsonResponseFormatWhenProviderRejectsIt() = runBlocking {
        val result = client.chat(
            baseUrl = "http://127.0.0.1:$port/fallback",
            model = "m",
            apiKey = "unit-test-key-123456",
            messages = listOf(ApiMessage("user", "hello")),
        )
        assertTrue(result.exceptionOrNull()?.message, result.isSuccess)
        assertEquals("""{"reply":"fallback ok","yaml":null}""", result.getOrThrow())
        assertEquals(2, fallbackRequests.get())
        val body = capturedBody.get()!!
        assertFalse(body.contains("response_format"))
    }

    @Test
    fun listModelsReturnsSortedIds() = runBlocking {
        val result = client.listModels(base(), "unit-test-key-123456")
        assertTrue(result.exceptionOrNull()?.message, result.isSuccess)
        assertEquals(listOf("model-a", "model-b"), result.getOrThrow())
        assertEquals("/v1/models", capturedPath.get())
        assertEquals("Bearer unit-test-key-123456", capturedAuthorization.get())
    }

    @Test
    fun baseUrlPolicyAllowsHttpsAndLocalHttpOnly() {
        assertEquals("https://api.example.com/v1", OpenAiClient.normalizeBaseUrl("https://api.example.com/v1/"))
        assertEquals("http://127.0.0.1:11434/v1", OpenAiClient.normalizeBaseUrl("http://127.0.0.1:11434/v1"))
        assertEquals("http://10.0.2.2:11434/v1", OpenAiClient.normalizeBaseUrl("http://10.0.2.2:11434/v1"))
        assertEquals("http://192.168.1.8:11434/v1", OpenAiClient.normalizeBaseUrl("http://192.168.1.8:11434/v1"))
        assertEquals("https://api.example.com/v1/chat/completions", OpenAiClient.chatCompletionsUrl("https://api.example.com/v1"))
        assertEquals("https://api.example.com/v1/models", OpenAiClient.modelsUrl("https://api.example.com/v1"))
    }

    @Test
    fun publicCleartextAndCredentialBearingUrlsAreRejected() {
        for (bad in listOf(
            "http://api.example.com/v1",
            "https://user:pass@api.example.com/v1",
            "https://api.example.com/v1?token=x",
            "ftp://api.example.com/v1",
            "",
        )) {
            try {
                OpenAiClient.normalizeBaseUrl(bad)
                throw AssertionError("expected rejection for $bad")
            } catch (e: OpenAiException) {
                assertTrue(e.message!!.isNotBlank())
            }
        }
    }

    @Test
    fun blankKeyOrModelIsRejectedBeforeNetwork() = runBlocking {
        assertTrue(client.chat(base(), "m", "", listOf(ApiMessage("user", "x"))).isFailure)
        assertTrue(client.chat(base(), "", "unit-test-key", listOf(ApiMessage("user", "x"))).isFailure)
        assertTrue(client.chat(base(), "m", "unit-test-key", emptyList()).isFailure)
    }
}

private data class MiniRequest(
    val method: String,
    val path: String,
    val headers: Map<String, String>,
    val body: String,
)

private data class MiniResponse(val code: Int, val body: String, val delayMs: Int = 0)

/** Tiny HTTP/1.1 server so tests do not depend on the jdk.httpserver module. */
private class MiniHttpServer(private val handler: (MiniRequest) -> MiniResponse) : Closeable {
    private val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val port: Int get() = socket.localPort
    @Volatile
    private var closed = false
    private var worker: Thread? = null

    fun start() {
        worker = thread(isDaemon = true, name = "mini-http-server") {
            while (!closed) {
                try {
                    socket.accept().use { handle(it) }
                } catch (_: Exception) {
                    if (closed) break
                }
            }
        }
    }

    private fun handle(client: Socket) {
        val input = BufferedInputStream(client.getInputStream())
        val requestLine = readLine(input) ?: return
        val parts = requestLine.split(' ')
        if (parts.size < 2) return
        val headers = LinkedHashMap<String, String>()
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            val index = line.indexOf(':')
            if (index > 0) headers[line.substring(0, index).trim().lowercase()] = line.substring(index + 1).trim()
        }
        val length = headers["content-length"]?.toIntOrNull() ?: 0
        val bodyBytes = ByteArray(length)
        var read = 0
        while (read < length) {
            val count = input.read(bodyBytes, read, length - read)
            if (count < 0) break
            read += count
        }
        val response = handler(MiniRequest(parts[0], parts[1], headers, bodyBytes.toString(Charsets.UTF_8)))
        if (response.delayMs > 0) Thread.sleep(response.delayMs.toLong())
        val responseBytes = response.body.toByteArray(Charsets.UTF_8)
        val reason = when (response.code) {
            200 -> "OK"
            401 -> "Unauthorized"
            404 -> "Not Found"
            else -> "Error"
        }
        val head = "HTTP/1.1 ${response.code} $reason\r\n" +
            "Content-Type: application/json\r\n" +
            "Content-Length: ${responseBytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        val output = client.getOutputStream()
        output.write(head.toByteArray(Charsets.US_ASCII))
        output.write(responseBytes)
        output.flush()
    }

    private fun readLine(input: BufferedInputStream): String? {
        val out = java.io.ByteArrayOutputStream()
        var previous = -1
        while (true) {
            val value = input.read()
            if (value < 0) return if (out.size() == 0) null else out.toString(Charsets.UTF_8.name())
            if (value == '\n'.code) {
                val bytes = out.toByteArray()
                return if (bytes.isNotEmpty() && bytes.last() == '\r'.code.toByte()) {
                    String(bytes, 0, bytes.size - 1, Charsets.UTF_8)
                } else {
                    String(bytes, Charsets.UTF_8)
                }
            }
            out.write(value)
            previous = value
        }
    }

    override fun close() {
        closed = true
        runCatching { socket.close() }
        worker?.join(500)
    }
}
