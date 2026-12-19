package com.algorithmmirror.experiment

import java.net.URI
import java.net.URISyntaxException

internal const val ProblemTextLimit = 16_000

internal enum class ProblemInputError(val message: String) {
    EMPTY("没有可导入的文字或链接。"),
    TOO_LONG("题面最多 $ProblemTextLimit 个字符。请在来源应用中缩短后再分享。"),
    UNSUPPORTED("请一次分享一段纯文本或一组以文本提供的链接。"),
}

internal sealed interface SharedProblem {
    data class Preview(val text: String) : SharedProblem
    data class Rejected(val error: ProblemInputError) : SharedProblem
}

internal fun acceptsProblemMimeType(mimeType: String?): Boolean = mimeType == "text/plain" || mimeType == "text/uri-list"

internal fun problemTextError(text: CharSequence): ProblemInputError? = when {
    text.length > ProblemTextLimit -> ProblemInputError.TOO_LONG
    text.isBlank() -> ProblemInputError.EMPTY
    else -> null
}

internal fun sharedProblem(
    mimeType: String?,
    extraText: CharSequence?,
    clipText: CharSequence?,
    clipUri: String?,
    clipCount: Int = 0,
): SharedProblem {
    if (!acceptsProblemMimeType(mimeType) || clipCount > 1) return SharedProblem.Rejected(ProblemInputError.UNSUPPORTED)
    val text = extraText?.takeIf(::hasShareText) ?: clipText?.takeIf(::hasShareText)
        ?: clipUri?.takeIf { it.length > ProblemTextLimit || isWebLink(it) }.orEmpty()
    val error = problemTextError(text)
    return if (error == null) SharedProblem.Preview(text.toString()) else SharedProblem.Rejected(error)
}

private fun hasShareText(value: CharSequence): Boolean = value.length > ProblemTextLimit || value.isNotBlank()

private fun isWebLink(value: String): Boolean = try {
    val url = URI(value)
    url.host != null && (url.scheme.equals("https", ignoreCase = true) || url.scheme.equals("http", ignoreCase = true))
} catch (_: URISyntaxException) {
    false
}
