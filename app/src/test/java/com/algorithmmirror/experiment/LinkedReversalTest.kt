package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkedReversalTest {
    @Test
    fun reversalPreservesAllNodesAndReconstructsLinks() {
        val frames = reversalTrace(4, preserveNext = true)
        assertTrue(frames.all { it.lost.isEmpty() })
        assertEquals(listOf(3, 2, 1, 0), frames.last().resultOrder)
        assertEquals(listOf(null, 0, 1, 2), frames.last().links)
        assertEquals(frames, reversalTrace(4, preserveNext = true))
        assertEquals(listOf(1, 2, 3, null), frames.first().links)
    }

    @Test
    fun omittingSavedSuccessorMakesTheTailUnreachable() {
        val frames = reversalTrace(4, preserveNext = false)
        val rewired = frames.first { it.action == LinkAction.REWIRE }
        assertEquals(setOf(1, 2, 3), rewired.lost)
        assertEquals(listOf(0), frames.last().resultOrder)
        assertEquals(setOf(1, 2, 3), frames.last().lost)
    }

    @Test
    fun onlyThePreviousPointerIsAnAcceptedConnection() {
        val steps = reversalTrace(3, preserveNext = true).filter { it.action == LinkAction.SAVE_NEXT }
        assertTrue(steps[0].acceptsLink(null))
        assertFalse(steps[0].acceptsLink(1))
        assertTrue(steps[1].acceptsLink(0))
        assertFalse(steps[1].acceptsLink(null))
    }

    @Test
    fun handlesEmptyAndSingleNodesWithoutLosingReachability() {
        assertEquals(emptyList<Int>(), reversalTrace(0, preserveNext = true).last().resultOrder)
        assertEquals(listOf(0), reversalTrace(1, preserveNext = true).last().resultOrder)
    }
}
