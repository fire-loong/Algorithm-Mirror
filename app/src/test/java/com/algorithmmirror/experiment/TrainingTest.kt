package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingTest {
    @Test
    fun lowerBoundFindsTheFirstDuplicateAndHandlesEndpoints() {
        val values = listOf(2, 5, 5, 8)
        assertEquals(0, lowerBound(emptyList(), 5))
        assertEquals(0, lowerBound(values, Int.MIN_VALUE))
        assertEquals(1, lowerBound(values, 5))
        assertEquals(3, lowerBound(values, 7))
        assertEquals(4, lowerBound(values, Int.MAX_VALUE))
    }

    @Test
    fun validAnswersAreRestoredAndCorrectedAnswersReplaceOldScores() {
        val answered = checkedTrainingAnswers(mapOf("boundary" to "0", "lower_bound" to "1", "removed" to "9"))
        assertEquals(mapOf("boundary" to "0", "lower_bound" to "1"), answered)
        assertEquals(1, trainingScore(answered))
        assertEquals(2, trainingScore(answered + ("boundary" to "-1")))
        assertTrue(checkedTrainingAnswers(mapOf("boundary" to "made-up")).isEmpty())
    }
}
