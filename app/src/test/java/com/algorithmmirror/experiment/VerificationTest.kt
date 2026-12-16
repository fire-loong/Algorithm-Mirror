package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VerificationTest {
    private val boundary = VerificationTask(
        "boundary_single", "单元素边界", "", VerificationKind.ENTER_LOOP, listOf(5), 5,
        mapOf("compare" to "继续比较", "stop" to "结束查找"),
        mapOf("boundary_condition" to "stop", "comparison_direction" to "compare", "possible_slip" to "compare"),
    )
    private val direction = VerificationTask(
        "direction_right", "目标在右", "", VerificationKind.COMPARISON, listOf(2, 5, 8, 11), 8,
        mapOf("left" to "保留左侧", "match" to "命中中点", "right" to "保留右侧"),
        mapOf("boundary_condition" to "right", "comparison_direction" to "left", "possible_slip" to "right"),
    )
    private val recheck = direction.copy(
        id = "recheck_left", values = listOf(2, 6, 9), target = 2,
        hypotheses = mapOf("boundary_condition" to "left", "comparison_direction" to "right", "possible_slip" to "left"),
    )
    private val tasks = listOf(boundary, direction, recheck)

    @Test
    fun calculatesExpectedChoicesFromTheAlgorithmTrace() {
        assertEquals("compare", boundary.answer)
        assertEquals("right", direction.answer)
        assertEquals("left", recheck.answer)
    }

    @Test
    fun picksDirectionAndThenRecheckForWrongOperation() {
        val attempts = listOf(PredictionAttempt(3, Prediction.LEFT, Prediction.RIGHT))
        val clues = verificationClues(tasks, attempts, false, emptyMap())
        assertEquals(listOf(VerificationCause.DIRECTION, VerificationCause.SLIP), clues)
        assertEquals(direction, nextVerificationTask(tasks, emptyMap(), clues))
        assertEquals(recheck, nextVerificationTask(tasks, mapOf(direction.id to "right"), clues))
    }

    @Test
    fun replacesEvidenceDerivedFromAnEditedAnswer() {
        val wrong = mapOf(boundary.id to "stop")
        assertEquals(listOf(VerificationCause.BOUNDARY), verificationClues(tasks, emptyList(), false, wrong))
        val repaired = mapOf(boundary.id to "compare")
        assertEquals(emptyList<VerificationCause>(), verificationClues(tasks, emptyList(), false, repaired))
        assertNull(nextVerificationTask(tasks, tasks.associate { it.id to it.answer }, emptyList()))
    }
}
