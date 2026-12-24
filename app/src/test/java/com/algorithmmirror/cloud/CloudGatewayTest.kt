package com.algorithmmirror.cloud

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CloudGatewayTest {
    private lateinit var server: StubServer

    @Before
    fun setUp() {
        server = StubServer().also { it.start() }
        CloudGateway.baseUrl = "http://127.0.0.1:${server.port}"
        CloudGateway.clientToken = "test-client-token"
    }

    @After
    fun tearDown() {
        server.close()
        CloudGateway.baseUrl = "http://127.0.0.1:8000"
        CloudGateway.clientToken = ""
    }

    @Test
    fun ocrSendsOnlyImageAndParsesReply() {
        server.reply("""{"status":"ok","text":"拓扑排序\nif (left <= right)","model":"xopdeepseekocr"}""")
        val result = CloudGateway.ocr("aGVsbG8=")
        assertEquals("xopdeepseekocr", result.model)
        assertTrue(result.text.contains("left"))
        assertEquals("""{"image":"aGVsbG8="}""", server.lastBody)
        assertEquals("application/json", server.lastContentType)
        assertEquals("test-client-token", server.lastClientToken)
    }

    @Test
    fun blankClientTokenIsNotSent() {
        CloudGateway.clientToken = ""
        server.reply("""{"status":"ok","text":"拓扑","model":"x"}""")
        CloudGateway.ocr("aGVsbG8=")
        assertEquals("", server.lastClientToken)
    }

    @Test
    fun authAndQuotaCodesMapToActionableNotices() {
        server.reply("""{"status":"error","error":"unauthorized"}""", status = 401)
        val unauthorized = assertThrows(CloudException::class.java) { CloudGateway.ocr("aGVsbG8=") }
        assertEquals("unauthorized", unauthorized.code)
        assertTrue(cloudNotice(unauthorized.code).contains("授权"))
        assertTrue(cloudExplainNotice(unauthorized.code).contains("授权"))

        server.reply("""{"status":"error","error":"quota_exceeded"}""", status = 429)
        val quota = assertThrows(CloudException::class.java) {
            CloudGateway.explain("binary-boundary", 1, "s", "a", "b", "c")
        }
        assertEquals("quota_exceeded", quota.code)
        assertTrue(cloudNotice(quota.code).contains("次数"))
        assertTrue(cloudExplainNotice(quota.code).contains("次数"))
    }

    @Test
    fun gatewayErrorCodesArePassedThrough() {
        server.reply("""{"status":"error","error":"rate_limited"}""", status = 429)
        val failure = assertThrows(CloudException::class.java) { CloudGateway.ocr("aGVsbG8=") }
        assertEquals("rate_limited", failure.code)
        assertEquals("云端请求较多，请稍后重试或手动录入。", cloudNotice(failure.code))
        assertEquals("云端请求较多，请稍后重试。", cloudExplainNotice(failure.code))
        assertEquals("无法连接云端讲解，请检查网络后重试。", cloudExplainNotice("network"))
    }

    @Test
    fun nonJsonErrorFallsBackToHttpStatus() {
        server.reply("<html>bad gateway</html>", status = 503)
        val failure = assertThrows(CloudException::class.java) { CloudGateway.ocr("aGVsbG8=") }
        assertEquals("http_503", failure.code)
    }

    @Test
    fun successRequiresOkStatusAndText() {
        for (reply in listOf("""{"text":"x"}""", """{"status":"ok"}""", """{"status":"ok","text":""}""", "{")) {
            server.reply(reply)
            val failure = assertThrows(CloudException::class.java) { CloudGateway.ocr("aGVsbG8=") }
            assertEquals("invalid_response", failure.code)
        }
    }

    @Test
    fun oversizedReplyIsRejected() {
        server.reply("""{"status":"ok","text":"${"x".repeat(70_000)}","model":"m"}""")
        val failure = assertThrows(CloudException::class.java) { CloudGateway.ocr("aGVsbG8=") }
        assertEquals("response_too_large", failure.code)
    }

    @Test
    fun explainSendsDeterministicFieldsAndParsesResult() {
        server.reply(
            """{"status":"ok","explanation":"闭区间只剩一个位置仍要比较。","hint":"检查 left 与 right。","model":"spark-x2.6"}""",
        )
        val result = CloudGateway.explain(
            lessonId = "binary-boundary", step = 3, state = "left=0 right=0",
            chosen = "跳过循环", answer = "再比较一次", cause = "把闭区间当成半开区间",
        )
        assertEquals("检查 left 与 right。", result.hint)
        val sent = CloudJson.parse(server.lastBody)
        assertEquals("binary-boundary", sent.string("lesson_id"))
        assertEquals(3.0, sent.number("step")!!, 0.0)
        assertEquals("再比较一次", sent.string("answer"))
    }

    @Test
    fun explainRejectsMarkdownOrEmptyFields() {
        for (reply in listOf(
            """{"status":"ok","explanation":"```x```","hint":"b"}""",
            """{"status":"ok","explanation":"a","hint":""}""",
            """{"status":"ok","explanation":"a"}""",
        )) {
            server.reply(reply)
            val failure = assertThrows(CloudException::class.java) {
                CloudGateway.explain("binary-boundary", 1, "s", "a", "b", "c")
            }
            assertEquals("invalid_response", failure.code)
        }
    }

    /** 只接受一次请求的本地 HTTP 桩，避免依赖 Android 测试框架。 */
    private class StubServer : Closeable {
        private val socket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        private val thread = Thread(::serve, "cloud-stub").apply { isDaemon = true }
        @Volatile private var response = ""
        @Volatile private var status = 200
        @Volatile var lastBody = ""
        @Volatile var lastContentType = ""
        @Volatile var lastClientToken = ""
        val port: Int get() = socket.localPort

        fun start() = thread.start()

        fun reply(body: String, status: Int = 200) {
            response = body
            this.status = status
        }

        private fun serve() {
            while (!socket.isClosed) {
                runCatching {
                    socket.accept().use { client ->
                        val input = BufferedInputStream(client.getInputStream())
                        readLine(input)
                        var length = 0
                        while (true) {
                            val line = readLine(input)
                            if (line.isEmpty()) break
                            if (line.startsWith("Content-Length:", ignoreCase = true)) {
                                length = line.substringAfter(':').trim().toInt()
                            }
                            if (line.startsWith("Content-Type:", ignoreCase = true)) {
                                lastContentType = line.substringAfter(':').trim()
                            }
                            if (line.startsWith("X-Client-Token:", ignoreCase = true)) {
                                lastClientToken = line.substringAfter(':').trim()
                            }
                        }
                        val body = ByteArray(length)
                        var read = 0
                        while (read < length) {
                            val count = input.read(body, read, length - read)
                            if (count < 0) break
                            read += count
                        }
                        lastBody = ByteArrayOutputStream().also { it.write(body, 0, read) }.toString("UTF-8")
                        val reply = response.toByteArray(Charsets.UTF_8)
                        val head = "HTTP/1.1 $status OK\r\nContent-Type: application/json\r\n" +
                            "Content-Length: ${reply.size}\r\nConnection: close\r\n\r\n"
                        client.getOutputStream().apply {
                            write(head.toByteArray(Charsets.UTF_8))
                            write(reply)
                            flush()
                        }
                    }
                }
            }
        }

        private fun readLine(input: BufferedInputStream): String {
            val line = ByteArrayOutputStream()
            while (true) {
                val value = input.read()
                if (value < 0 || value == '\n'.code) break
                if (value != '\r'.code) line.write(value)
            }
            return line.toString("UTF-8")
        }

        override fun close() {
            runCatching { socket.close() }
            thread.join(2_000)
        }
    }
}
