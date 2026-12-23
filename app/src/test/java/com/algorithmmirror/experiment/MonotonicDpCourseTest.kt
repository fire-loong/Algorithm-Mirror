package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonotonicDpCourseTest {
    private val scenarios = listOf("sample", "decreasing", "increasing", "duplicates")

    @Test fun monotonicTraceMatchesNaiveScan() {
        scenarios.forEach { id ->
            val trace = monotonicTrace(id)
            assertEquals("$id 朴素对照", nextGreater(trace.values), trace.answers)
            assertEquals("$id 单调栈实现", nextGreater(trace.values), monotonicStackAnswers(trace.values))
            assertEquals(nextGreater(trace.values), trace.frames.last().answers.map { it ?: Int.MIN_VALUE })
        }
    }

    @Test fun monotonicAnswersHoldForSmallArrays() {
        val alphabet = listOf(-1, 0, 1, 2)
        for (size in 0..5) {
            arrays(alphabet, size).forEach { values ->
                assertEquals("$values", nextGreater(values), monotonicStackAnswers(values))
            }
        }
    }

    @Test fun popQuestionOffersTheActualGreaterValue() {
        val trace = monotonicTrace("sample")
        val pop = trace.frames.first { it.action == MonotonicAction.POP }
        val question = checkNotNull(pop.question)
        val correct = if (question.firstIsCorrect) question.first else question.second
        assertEquals(trace.values[pop.current].toString(), correct)
        assertEquals(0, pop.popped)
        assertTrue(pop.text.contains("出栈"))
        assertEquals(-1, trace.answers.last())
        assertTrue(trace.frames.last().text.contains("没有更大的值"))
    }

    @Test fun duplicatesUseStrictComparison() {
        val trace = monotonicTrace("duplicates")
        assertEquals(listOf(-1, 3, -1), trace.answers)
        assertEquals(1, trace.frames.single { it.action == MonotonicAction.POP }.popped)
    }

    @Test fun coinTraceMatchesBreadthFirstSearch() {
        listOf("sample", "greedy", "impossible", "zero").forEach { id ->
            val trace = coinChangeTrace(id)
            assertEquals(trace.amount + 1, trace.dp.size)
            assertEquals("$id 逐金额对照", (0..trace.amount).map { minCoins(trace.coins, it) }, trace.dp)
            assertEquals(trace.dp.last(), trace.frames.last().best)
        }
    }

    @Test fun greedyCounterexampleNeedsDynamicProgramming() {
        val trace = coinChangeTrace("greedy")
        assertEquals(listOf(0, 1, 2, 1, 1, 2, 2), trace.dp)
        assertEquals(3, greedyCoins(trace.coins, trace.amount))
        assertTrue(trace.frames.last().text.contains("2 枚"))
    }

    @Test fun impossibleAmountStaysUnreachable() {
        val trace = coinChangeTrace("impossible")
        assertEquals(-1, trace.dp.last())
        val question = checkNotNull(trace.frames.first { it.action == CoinAction.IMPOSSIBLE }.question)
        assertEquals("不能，保留不可达", question.first)
        assertTrue(question.firstIsCorrect)
    }

    @Test fun zeroAmountNeedsNoCoin() {
        val trace = coinChangeTrace("zero")
        assertEquals(listOf(0), trace.dp)
        assertEquals(0, trace.frames.last().best)
        assertNull(trace.frames.firstOrNull { it.action == CoinAction.CELL })
    }

    @Test fun practiceVariantsMatchNaiveAlgorithms() {
        for (seed in 0..9) {
            val x = 2 + seed % 6
            val values = if (seed % 2 == 0) listOf(x, x + 2, x + 1) else listOf(x, x)
            assertEquals(nextGreater(values).first().toString(),
                checkNotNull(practiceVariant(CourseInteraction.MONOTONIC_STACK, seed)).answer)
            val coins = if (seed % 2 == 0) listOf(1, 2, 5) else listOf(2, 4)
            val amount = if (seed % 2 == 0) 3 + seed % 4 else 5 + seed % 3
            assertEquals(minCoins(coins, amount).toString(),
                checkNotNull(practiceVariant(CourseInteraction.COIN_CHANGE, seed)).answer)
        }
    }

    @Test fun answersAndRequiredOperationsMatchTheLessonPack() {
        assertEquals("5,-1,4,-1,-1", CourseInteraction.MONOTONIC_STACK.correctAnswer())
        assertEquals("2", CourseInteraction.COIN_CHANGE.correctAnswer())
        assertEquals(listOf("sample", "decreasing", "duplicates"),
            CourseInteraction.MONOTONIC_STACK.requiredOperations.map { it.id })
        assertEquals(listOf("sample", "greedy", "impossible"),
            CourseInteraction.COIN_CHANGE.requiredOperations.map { it.id })
        val lesson = CourseLesson(
            "coin-change-dp", 1, "零钱兑换的最少硬币", CourseTopic.DP, "", emptyList(), 3, "",
            CourseInteraction.COIN_CHANGE,
            CourseCheck("", listOf(TrainingChoice("2", ""), TrainingChoice("3", "")), ""), "", "", "reviewed",
        )
        val attempt = CourseAttempt(lesson.version)
            .moveThrough(lesson, "sample", 1, 1)
            .moveThrough(lesson, "greedy", 1, 1)
        assertFalse(attempt.canAnswer(lesson))
        val done = attempt.moveThrough(lesson, "impossible", 1, 1)
        assertTrue(done.canAnswer(lesson))
        assertTrue(done.answer(lesson, "2").completed(lesson))
    }

    private fun greedyCoins(coins: List<Int>, amount: Int): Int {
        var remaining = amount
        var used = 0
        coins.sortedDescending().forEach { coin ->
            while (remaining >= coin) {
                remaining -= coin
                used++
            }
        }
        return if (remaining == 0) used else -1
    }

    private fun arrays(alphabet: List<Int>, size: Int): List<List<Int>> {
        if (size == 0) return listOf(emptyList())
        return arrays(alphabet, size - 1).flatMap { prefix -> alphabet.map { prefix + it } }
    }
}
