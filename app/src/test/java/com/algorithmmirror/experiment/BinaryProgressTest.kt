package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BinaryProgressTest {
    @Test fun restoresOnlyValidComparisonsAndRecomputesPrediction() {
        val trace = BinaryExample.TYPICAL.trace(LoopCondition.INCLUSIVE)
        val firstComparison = trace.frames.first { it.action == Action.COMPARE }.step
        val restored = restoreBinaryReplay(trace, 999, listOf(
            0 to Prediction.MATCH,
            firstComparison to Prediction.LEFT,
            -1 to Prediction.RIGHT,
        ))

        assertEquals(trace.frames.lastIndex, restored.step)
        val attempt = restored.attempts.single()
        assertEquals(firstComparison, attempt.step)
        assertEquals(Prediction.RIGHT, attempt.expected)
        assertFalse(attempt.correct)
    }
}
