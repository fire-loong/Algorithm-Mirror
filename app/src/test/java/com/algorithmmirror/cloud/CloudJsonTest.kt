package com.algorithmmirror.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudJsonTest {
    @Test
    fun parsesNestedObjectsArraysAndEscapes() {
        val value = CloudJson.parse(
            """{"status":"ok","n":1.5,"flag":true,"none":null,
               "items":["a","b"],
               "text":"换行\n引号\"反斜杠\\\u4e2d"}""",
        )
        assertEquals("ok", value.string("status"))
        assertEquals(1.5, value.number("n")!!, 0.0)
        assertEquals(listOf("a", "b"), value.array("items")!!.map { (it as JsonValue.Str).value })
        assertEquals("换行\n引号\"反斜杠\\中", value.string("text"))
    }

    @Test
    fun rejectsMalformedDocuments() {
        for (text in listOf("", "{", "{\"a\":}", "[1,]", "{\"a\" 1}", "\"unterminated", "{} extra")) {
            assertThrows(JsonFormatException::class.java) { CloudJson.parse(text) }
        }
    }

    @Test
    fun encodesValuesWithEscapesAndRoundTrips() {
        val text = CloudJson.encode(
            linkedMapOf(
                "image" to "aGVsbG8=",
                "note" to "第一行\n第二行 \"引号\"",
                "count" to 3,
                "ok" to true,
                "items" to listOf("甲", "乙"),
            ),
        )
        val parsed = CloudJson.parse(text)
        assertEquals("aGVsbG8=", parsed.string("image"))
        assertEquals("第一行\n第二行 \"引号\"", parsed.string("note"))
        assertEquals(3.0, parsed.number("count")!!, 0.0)
        assertEquals(listOf("甲", "乙"), parsed.array("items")!!.map { (it as JsonValue.Str).value })
        assertTrue(text.startsWith("{\"image\":"))
    }
}
