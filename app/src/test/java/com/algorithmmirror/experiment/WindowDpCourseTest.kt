package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowDpCourseTest {
    @Test fun windowAnswerMatchesBruteForce() {
        for (input in listOf("abcabcbb", "bbbbb", "pwwkew", "abba", "abcdef", "")) {
            val expected = input.indices.flatMap { start ->
                (start until input.length).map { end -> input.substring(start..end) }
            }.filter { it.toSet().size == it.length }.maxOfOrNull(String::length) ?: 0
            assertEquals(input, expected, windowTrace(input).last().best)
        }
        assertEquals("3", CourseInteraction.SLIDING_WINDOW.correctAnswer())
    }

    @Test fun duplicateFrameMovesLeftPastPreviousOccurrence() {
        val frames = windowTrace("abcabcbb")
        val duplicates = frames.withIndex().filter { it.value.action == WindowAction.DUPLICATE }
        assertTrue(duplicates.isNotEmpty())
        for ((index, frame) in duplicates) {
            val next = frames[index + 1]
            assertEquals(WindowAction.SHRINK, next.action)
            assertEquals(checkNotNull(frame.previous) + 1, next.left)
            assertEquals(next.window.toSet().size, next.window.length)
        }
        assertEquals(3, frames.last().best)
        assertEquals(0, windowTrace("").last().best)
        assertEquals(setOf("repeat", "unique"), CourseInteraction.SLIDING_WINDOW.requiredOperations.map { it.id }.toSet())
    }

    @Test fun knapsackAnswerMatchesSubsetEnumeration() {
        for (limit in 0..8) {
            val expected = (0 until (1 shl knapsackItems.size)).filter { mask ->
                knapsackItems.withIndex().filter { mask and (1 shl it.index) != 0 }.sumOf { it.value.weight } <= limit
            }.maxOf { mask ->
                knapsackItems.withIndex().filter { mask and (1 shl it.index) != 0 }.sumOf { it.value.value }
            }
            assertEquals(expected, knapsackBest(knapsackItems, limit))
        }
        assertEquals(7, knapsackTrace("sample").last().best)
        assertEquals(0, knapsackTrace("tight").last().best)
        assertEquals(0, knapsackTrace("empty").last().best)
        assertEquals("7", CourseInteraction.ZERO_ONE_KNAPSACK.correctAnswer())
    }

    @Test fun everyKnapsackCellUsesLocalRecurrence() {
        val frames = knapsackTrace("sample")
        for (frame in frames.filter { it.action == KnapsackAction.CELL }) {
            val item = frame.items[frame.row - 1]
            assertEquals(frame.best, maxOf(frame.skip, frame.take ?: frame.skip))
            assertEquals(frame.best, frame.table[frame.row][frame.capacity])
            if (frame.take != null) assertEquals(frame.take!! > frame.skip, frame.chooseTake)
            assertTrue(item.weight > 0)
        }
        assertEquals(setOf("sample", "tight"), CourseInteraction.ZERO_ONE_KNAPSACK.requiredOperations.map { it.id }.toSet())
    }
}
