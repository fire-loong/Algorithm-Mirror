package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Test

class SharedProblemTest {
    @Test fun explicitTextPreservesCodeIndentationAndSymbols() {
        val text = "检查边界\n\n    if (left <= right)\n        return α\n"
        assertEquals(SharedProblem.Preview(text), sharedProblem("text/plain", StringBuilder(text), "unused", null, 1))
    }

    @Test fun blankExtrasFallBackToPlainClipTextAndWebLinksRemainInert() {
        assertEquals(SharedProblem.Preview("说明\nhttps://example.org/q?x=2#case"),
            sharedProblem("text/plain", " \n", "说明\nhttps://example.org/q?x=2#case", null, 1))
        assertEquals(SharedProblem.Preview("https://example.org/q"),
            sharedProblem("text/uri-list", null, null, "https://example.org/q", 1))
    }

    @Test fun rejectsImagesMultipleItemsAndLocalUriFallback() {
        val unsupported = SharedProblem.Rejected(ProblemInputError.UNSUPPORTED)
        assertEquals(unsupported, sharedProblem("image/png", "caption", null, "content://example/image", 1))
        assertEquals(unsupported, sharedProblem("text/plain", "first", null, null, 2))
        val empty = SharedProblem.Rejected(ProblemInputError.EMPTY)
        assertEquals(empty, sharedProblem("text/plain", null, null, "content://example/document", 1))
        assertEquals(empty, sharedProblem("text/uri-list", null, null, "file:///sdcard/sample.txt", 1))
        assertEquals(empty, sharedProblem("text/plain", " \t\n", null, null))
    }

    @Test fun lengthCapDoesNotSilentlyShortenIncomingContent() {
        val full = "字".repeat(ProblemTextLimit)
        assertEquals(SharedProblem.Preview(full), sharedProblem("text/plain", full, null, null))
        assertEquals(SharedProblem.Rejected(ProblemInputError.TOO_LONG),
            sharedProblem("text/plain", full + "字", "short fallback", null, 1))
    }
}
