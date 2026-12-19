package com.algorithmmirror.cloud

/** 只服务云端网关的小型 JSON 读写器，保持纯 Kotlin 以便 JVM 单测。 */
internal sealed interface JsonValue {
    data class Obj(val fields: Map<String, JsonValue>) : JsonValue
    data class Arr(val items: List<JsonValue>) : JsonValue
    data class Str(val value: String) : JsonValue
    data class Num(val value: Double) : JsonValue
    data class Bool(val value: Boolean) : JsonValue
    data object Null : JsonValue

    fun string(name: String): String? = ((this as? Obj)?.fields?.get(name) as? Str)?.value
    fun number(name: String): Double? = ((this as? Obj)?.fields?.get(name) as? Num)?.value
    fun array(name: String): List<JsonValue>? = ((this as? Obj)?.fields?.get(name) as? Arr)?.items
}

internal class JsonFormatException(message: String) : Exception(message)

internal object CloudJson {
    private const val MAX_DEPTH = 24

    fun parse(text: String): JsonValue = Reader(text).document()

    fun encode(value: Any?): String = StringBuilder().also { write(it, value) }.toString()

    private fun write(out: StringBuilder, value: Any?) {
        when (value) {
            null -> out.append("null")
            is String -> quote(out, value)
            is Boolean, is Int, is Long -> out.append(value)
            is Double -> out.append(if (value.isFinite()) value.toString() else "0")
            is Map<*, *> -> {
                out.append('{')
                var first = true
                for ((key, item) in value) {
                    require(key is String)
                    if (!first) out.append(',')
                    first = false
                    quote(out, key)
                    out.append(':')
                    write(out, item)
                }
                out.append('}')
            }
            is Iterable<*> -> {
                out.append('[')
                var first = true
                for (item in value) {
                    if (!first) out.append(',')
                    first = false
                    write(out, item)
                }
                out.append(']')
            }
            else -> throw IllegalArgumentException("不支持的 JSON 值")
        }
    }

    private fun quote(out: StringBuilder, value: String) {
        out.append('"')
        for (char in value) {
            when (char) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                else -> if (char < ' ') out.append("\\u%04x".format(char.code)) else out.append(char)
            }
        }
        out.append('"')
    }

    private class Reader(private val text: String) {
        private var index = 0

        fun document(): JsonValue {
            val value = value(0)
            skip()
            if (index != text.length) throw JsonFormatException("多余字符")
            return value
        }

        private fun value(depth: Int): JsonValue {
            if (depth > MAX_DEPTH) throw JsonFormatException("嵌套过深")
            skip()
            if (index >= text.length) throw JsonFormatException("缺少值")
            return when (text[index]) {
                '{' -> obj(depth)
                '[' -> array(depth)
                '"' -> JsonValue.Str(string())
                't' -> literal("true", JsonValue.Bool(true))
                'f' -> literal("false", JsonValue.Bool(false))
                'n' -> literal("null", JsonValue.Null)
                else -> if (text[index] == '-' || text[index].isDigit()) number() else throw JsonFormatException("值无效")
            }
        }

        private fun obj(depth: Int): JsonValue {
            index++
            val fields = LinkedHashMap<String, JsonValue>()
            skip()
            if (peek('}')) {
                index++
                return JsonValue.Obj(fields)
            }
            while (true) {
                skip()
                if (!peek('"')) throw JsonFormatException("键应为字符串")
                val key = string()
                skip()
                if (!peek(':')) throw JsonFormatException("缺少冒号")
                index++
                fields[key] = value(depth + 1)
                skip()
                when {
                    peek(',') -> index++
                    peek('}') -> {
                        index++
                        return JsonValue.Obj(fields)
                    }
                    else -> throw JsonFormatException("对象未结束")
                }
            }
        }

        private fun array(depth: Int): JsonValue {
            index++
            val items = ArrayList<JsonValue>()
            skip()
            if (peek(']')) {
                index++
                return JsonValue.Arr(items)
            }
            while (true) {
                items += value(depth + 1)
                skip()
                when {
                    peek(',') -> index++
                    peek(']') -> {
                        index++
                        return JsonValue.Arr(items)
                    }
                    else -> throw JsonFormatException("数组未结束")
                }
            }
        }

        private fun string(): String {
            index++
            val out = StringBuilder()
            while (index < text.length) {
                val char = text[index++]
                when {
                    char == '"' -> return out.toString()
                    char == '\\' -> {
                        if (index >= text.length) throw JsonFormatException("转义未结束")
                        when (val escape = text[index++]) {
                            '"', '\\', '/' -> out.append(escape)
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000C')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'u' -> {
                                if (index + 4 > text.length) throw JsonFormatException("转义未结束")
                                out.append(text.substring(index, index + 4).toIntOrNull(16)?.toChar()
                                    ?: throw JsonFormatException("转义无效"))
                                index += 4
                            }
                            else -> throw JsonFormatException("转义无效")
                        }
                    }
                    char < ' ' -> throw JsonFormatException("字符串含控制字符")
                    else -> out.append(char)
                }
            }
            throw JsonFormatException("字符串未结束")
        }

        private fun number(): JsonValue {
            val start = index
            if (peek('-')) index++
            while (index < text.length && text[index].isDigit()) index++
            if (peek('.')) {
                index++
                while (index < text.length && text[index].isDigit()) index++
            }
            if (index < text.length && (text[index] == 'e' || text[index] == 'E')) {
                index++
                if (index < text.length && (text[index] == '+' || text[index] == '-')) index++
                while (index < text.length && text[index].isDigit()) index++
            }
            return JsonValue.Num(text.substring(start, index).toDoubleOrNull() ?: throw JsonFormatException("数字无效"))
        }

        private fun literal(word: String, value: JsonValue): JsonValue {
            if (!text.startsWith(word, index)) throw JsonFormatException("字面量无效")
            index += word.length
            return value
        }

        private fun skip() {
            while (index < text.length && text[index] in " \n\r\t") index++
        }

        private fun peek(char: Char) = index < text.length && text[index] == char
    }
}
