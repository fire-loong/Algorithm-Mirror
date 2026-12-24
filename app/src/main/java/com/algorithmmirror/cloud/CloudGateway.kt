package com.algorithmmirror.cloud

import com.algorithmmirror.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** 携带稳定的错误码，界面据此给出可操作的中文提示。 */
internal class CloudException(val code: String, cause: Throwable? = null) : Exception(code, cause)

internal data class CloudOcr(val text: String, val model: String)

internal data class CloudExplanation(val explanation: String, val hint: String)

internal object CloudGateway {
    private const val MAX_RESPONSE_BYTES = 64 * 1024
    private const val OCR_TEXT_CHARS = 20_000
    private const val EXPLAIN_TEXT_CHARS = 160

    /** 仅由构建配置或测试设置，运行时不接受用户输入。 */
    var baseUrl: String = BuildConfig.CLOUD_BASE_URL

    /** 低权限共享令牌，由 -PcloudClientToken 注入；为空时不发送（本机开发）。 */
    var clientToken: String = BuildConfig.CLOUD_CLIENT_TOKEN

    fun ocr(imageBase64: String, timeoutMs: Int = 30_000): CloudOcr {
        val body = CloudJson.encode(mapOf("image" to imageBase64))
        val reply = post("/ai/ocr", body, timeoutMs)
        val text = reply.string("text") ?: throw CloudException("invalid_response")
        if (text.isBlank() || text.length > OCR_TEXT_CHARS) throw CloudException("invalid_response")
        return CloudOcr(text, reply.string("model") ?: "")
    }

    fun explain(
        lessonId: String,
        step: Int,
        state: String,
        chosen: String,
        answer: String,
        cause: String,
        timeoutMs: Int = 12_000,
    ): CloudExplanation {
        val body = CloudJson.encode(
            linkedMapOf(
                "lesson_id" to lessonId,
                "step" to step,
                "state" to state.take(400),
                "chosen" to chosen.take(120),
                "answer" to answer.take(120),
                "cause" to cause.take(120),
            ),
        )
        val reply = post("/ai/explain", body, timeoutMs)
        val explanation = reply.string("explanation")?.trim() ?: throw CloudException("invalid_response")
        val hint = reply.string("hint")?.trim() ?: throw CloudException("invalid_response")
        if (explanation.isEmpty() || hint.isEmpty() ||
            explanation.length > EXPLAIN_TEXT_CHARS || hint.length > EXPLAIN_TEXT_CHARS ||
            explanation.contains("```") || hint.contains("```")
        ) {
            throw CloudException("invalid_response")
        }
        return CloudExplanation(explanation, hint)
    }

    private fun post(path: String, body: String, timeoutMs: Int): JsonValue.Obj {
        val connection = URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 4_000
            connection.readTimeout = timeoutMs
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            if (clientToken.isNotBlank()) {
                connection.setRequestProperty("X-Client-Token", clientToken)
            }
            val request = body.toByteArray(Charsets.UTF_8)
            connection.setFixedLengthStreamingMode(request.size)
            connection.outputStream.use { it.write(request) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.use(::readLimited).orEmpty()
            if (status !in 200..299) {
                val parsedErrorCode = runCatching {
                    (CloudJson.parse(text) as? JsonValue.Obj)?.string("error")
                }.getOrNull()?.takeIf { it.matches(Regex("[a-z_]{1,40}")) }
                // 桌面 JDK 与部分 Android 实现会丢弃 401 的错误响应体，
                // 因此鉴权失败必须直接由状态码定型，不能依赖 JSON 解析。
                val code = when (status) {
                    401 -> "unauthorized"
                    429 -> parsedErrorCode ?: "rate_limited"
                    else -> parsedErrorCode ?: "http_$status"
                }
                throw CloudException(code)
            }
            val reply = try {
                CloudJson.parse(text) as? JsonValue.Obj
            } catch (_: JsonFormatException) {
                null
            } ?: throw CloudException("invalid_response")
            if (reply.string("status") != "ok") throw CloudException("invalid_response")
            return reply
        } catch (error: CloudException) {
            throw error
        } catch (_: IOException) {
            throw CloudException("network")
        } finally {
            connection.disconnect()
        }
    }

    private fun readLimited(stream: InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            if (output.size() + count > MAX_RESPONSE_BYTES) throw CloudException("response_too_large")
            output.write(buffer, 0, count)
        }
        return output.toString(Charsets.UTF_8.name())
    }
}

/** 把网关错误码转成学生能执行下一步的中文提示。 */
internal fun cloudNotice(code: String): String = when (code) {
    "model_unconfigured", "image_unconfigured" -> "服务端尚未配置云端模型，可手动录入。"
    "unauthorized" -> "当前版本未获云端授权，请使用现场发放的试用版或联系工作人员。"
    "quota_exceeded" -> "今日云端识别体验次数已用完，可改用手动录入。"
    "rate_limited", "busy" -> "云端请求较多，请稍后重试或手动录入。"
    "provider_timeout", "network" -> "无法连接云端识别，可检查网络后重试或手动录入。"
    "provider_unavailable", "provider_rejected" -> "云端识别暂不可用，可稍后重试或手动录入。"
    "request_too_large", "invalid_image", "image_too_large" -> "选区过大，请缩小裁剪范围后重试。"
    "provider_result_too_long" -> "识别内容过长，请缩小选区后重试。"
    else -> "云端识别失败，可调整裁剪或手动录入。"
}

internal fun cloudExplainNotice(code: String): String = when (code) {
    "model_unconfigured" -> "服务端尚未配置云端模型，可继续按本地提示核对。"
    "unauthorized" -> "当前版本未获云端授权，请使用现场发放的试用版。"
    "quota_exceeded" -> "今日云端讲解次数已用完，可继续按本地提示核对。"
    "rate_limited", "busy" -> "云端请求较多，请稍后重试。"
    "provider_timeout", "network" -> "无法连接云端讲解，请检查网络后重试。"
    else -> "云端讲解暂不可用，可继续按本地提示核对。"
}
