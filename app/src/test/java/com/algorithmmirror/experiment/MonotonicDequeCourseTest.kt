package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonotonicDequeCourseTest {
    /** 独立暴力参考：直接对每个窗口取最大值，不复用双端队列实现。 */
    private fun brute(values: List<Int>, k: Int): List<Int> =
        if (values.isEmpty() || k < 1 || k > values.size) emptyList()
        else (0..values.size - k).map { start -> (start until start + k).maxOf { values[it] } }

    @Test fun everyScenarioMatchesBruteForce() {
        listOf("sample", "boundary", "duplicate", "negative", "empty").forEach { scenario ->
            val (values, k) = dequeCase(scenario)
            val result = dequeTrace(values, k).last().result
            assertEquals(scenario, brute(values, k), result)
            assertEquals(scenario, dequeBruteForce(values, k), result)
        }
        assertEquals(listOf(3, 3, 5, 5, 6, 7), dequeTrace(listOf(1, 3, -1, -3, 5, 3, 6, 7), 3).last().result)
        assertEquals("3,3,5,5,6,7", CourseInteraction.MONOTONIC_DEQUE.correctAnswer())
    }

    @Test fun exhaustiveSmallInputsAgreeWithBruteForce() {
        val pool = listOf(-2, -1, 0, 1, 2)
        for (length in 0..4) {
            val sequences = sequences(pool, length)
            sequences.forEach { values ->
                for (k in 1..maxOf(1, length)) {
                    assertEquals("$values k=$k", brute(values, k), dequeTrace(values, k).last().result)
                }
            }
        }
    }

    private fun sequences(pool: List<Int>, length: Int): List<List<Int>> =
        if (length == 0) listOf(emptyList())
        else sequences(pool, length - 1).flatMap { prefix -> pool.map { prefix + it } }

    @Test fun dequeStaysDecreasingAndEmitsWindowMaximum() {
        listOf("sample", "boundary", "duplicate", "negative").forEach { scenario ->
            val (values, k) = dequeCase(scenario)
            val frames = dequeTrace(values, k)
            assertEquals(DequeAction.START, frames.first().action)
            assertEquals(DequeAction.FINISH, frames.last().action)
            frames.forEach { frame ->
                assertTrue("$scenario 代码行越界", frame.action.line in 1..dequeCode.size)
                assertEquals(frame.deque.distinct(), frame.deque)
                assertEquals(frame.deque.sorted(), frame.deque)
                val dequeValues = frame.deque.map { values[it] }
                assertEquals(dequeValues.sortedDescending(), dequeValues)
                assertEquals(dequeValues.distinct(), dequeValues)
                if (frame.action == DequeAction.EMIT) {
                    val front = frame.deque.first()
                    assertTrue("$scenario 队头已过期", front > frame.right - k)
                    assertEquals(brute(values, k)[frame.result.lastIndex], values[front])
                    assertEquals(frame.result, brute(values, k).take(frame.result.size))
                }
            }
            assertEquals(frames.count { it.action == DequeAction.EMIT }, frames.last().result.size)
        }
    }

    @Test fun boundaryCasesStayExplicit() {
        val empty = dequeTrace(emptyList(), 1)
        assertEquals(listOf(DequeAction.START, DequeAction.FINISH), empty.map { it.action })
        assertTrue(empty.last().result.isEmpty())

        val single = dequeTrace(listOf(7), 1)
        assertEquals(listOf(7), single.last().result)

        val equalWindow = dequeTrace(listOf(4, 2), 2)
        assertEquals(listOf(4), equalWindow.last().result)
        assertEquals(emptyList<Int>(), dequeTrace(listOf(4, 2), 3).last().result)
    }

    @Test fun interactivityCoversRequiredScenarios() {
        val ids = CourseInteraction.MONOTONIC_DEQUE.operations.map { it.id }
        assertTrue(ids.containsAll(listOf("sample", "boundary", "duplicate", "negative", "empty")))
        assertEquals(listOf("sample", "boundary", "negative"),
            CourseInteraction.MONOTONIC_DEQUE.requiredOperations.map { it.id })
        assertEquals(Difficulty.DEQUE, CourseInteraction.MONOTONIC_DEQUE.practiceIssue)
        assertEquals("单调队列 · 窗口最大值", CourseInteraction.MONOTONIC_DEQUE.skill)
    }

    @Test fun stepPracticeHasTwoStableVariants() {
        val sample = stepPractice(CourseInteraction.MONOTONIC_DEQUE, 0)
        val duplicate = stepPractice(CourseInteraction.MONOTONIC_DEQUE, 1)
        assertTrue(sample != duplicate)
        listOf(sample, duplicate).forEach { practice ->
            assertEquals(practice, stepPractice(CourseInteraction.MONOTONIC_DEQUE, practice.seed))
            assertTrue(practice.steps.any { it.question?.prompt?.contains("最大值") == true })
            assertTrue(practice.steps.any { it.question?.prompt?.contains("哪一端") == true })
            practice.steps.forEach { step ->
                assertTrue(step.codeLine in 1..practice.code.size)
                step.question?.let { question ->
                    assertEquals(question.options.distinct(), question.options)
                    assertTrue(question.answer in question.options.indices)
                }
            }
        }
        assertTrue(sample.steps.last().text.contains("3, 3, 5, 5, 6, 7"))
        assertTrue(duplicate.steps.last().text.contains("已输出") || duplicate.steps.last().text.contains("扫描结束"))
    }

    @Test fun practiceVisualSharesTheTraceState() {
        for (seed in 0..3) {
            val practice = stepPractice(CourseInteraction.MONOTONIC_DEQUE, seed)
            val visuals = practice.steps.indices.map { checkNotNull(practiceVisual(CourseInteraction.MONOTONIC_DEQUE, seed, it)) }
            assertEquals(practice.steps.size, visuals.size)
            visuals.forEach { visual ->
                assertNotNull(visual)
                assertTrue(visual.describe().isNotBlank())
            }
            assertTrue(visuals.any { it.containsQueue() })
            assertNull(practiceVisual(CourseInteraction.MONOTONIC_DEQUE, seed, practice.steps.size))
        }
    }

    private fun PracticeVisual.containsQueue(): Boolean = when (this) {
        is QueueVisual -> true
        is CompositeVisual -> parts.any { it.containsQueue() }
        else -> false
    }
}
