package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidedCourseTest {
    @Test fun bracketTraceUsesLastInFirstOutAndKeepsSnapshots() {
        val frames = bracketTrace(bracketExample)
        assertEquals(listOf('(', '['), frames[2].stack)
        assertEquals(listOf('('), frames[3].stack)
        assertEquals(BracketAction.POP, frames[3].action)
        assertEquals(BracketResult.BALANCED, frames.last().result)
        assertEquals("[", CourseInteraction.BRACKET_STACK.correctAnswer())
    }

    @Test fun bracketEdgeCasesDistinguishUnderflowWrongTypeAndUnclosed() {
        assertEquals(BracketResult.BALANCED, bracketTrace("").single().result)
        assertEquals(BracketResult.EMPTY_STACK, bracketTrace("]").last().result)
        assertEquals(BracketResult.UNCLOSED, bracketTrace("[").last().result)
        val mismatch = bracketTrace("([)]").last()
        assertEquals(BracketResult.MISMATCH, mismatch.result)
        assertEquals(3, mismatch.consumed)
        assertEquals(listOf('(', '['), mismatch.stack)
    }

    @Test fun fifoMovesNewItemsBehindWaitingItemsAndProcessesInOrder() {
        val frames = fifoTrace(fifoBfsExample)
        assertEquals(listOf("B", "C"), frames[4].queue)
        assertEquals(listOf("C", "D"), frames[6].queue)
        assertEquals(listOf("A", "B", "C", "D"), frames.last().removed)
        assertTrue(frames.last().queue.isEmpty())
        assertEquals("C,D", CourseInteraction.FIFO_QUEUE.correctAnswer())
    }

    @Test fun fifoUnderflowLeavesStateIntactAndAllowsSubsequentCommands() {
        val commands = listOf(QueueOperation.Dequeue, QueueOperation.Enqueue("X"), QueueOperation.Dequeue, QueueOperation.Dequeue)
        val frames = fifoTrace(commands)
        assertEquals(FifoAction.EMPTY, frames[1].action)
        assertEquals(emptyList<String>(), frames[1].removed)
        assertEquals(listOf("X"), frames.last().removed)
        assertEquals(FifoAction.EMPTY, frames.last().action)
        assertEquals(null, frames.last().value)
    }

    @Test fun bubbleFirstPassPlacesTheMaximumAndLeavesEqualNeighborsUnswapped() {
        val frames = bubbleTrace(bubbleExample)
        val first = frames.first { it.action == BubbleAction.PASS_COMPLETE }
        assertEquals(listOf(2, 2, 1, 4), first.values)
        assertEquals(3, first.sortedFrom)
        for (index in 0 until frames.lastIndex) {
            val frame = frames[index]
            val left = frame.leftIndex ?: continue
            if (frame.action == BubbleAction.COMPARE && frame.values[left] == frame.values[left + 1]) {
                assertFalse(frames[index + 1].action == BubbleAction.SWAP)
            }
        }
        assertEquals("3", CourseInteraction.BUBBLE_SORT.correctAnswer())
    }

    @Test fun bubbleBoundaryInputsSkipComparisonsAndOtherSmallInputsMatchReference() {
        for (input in listOf(emptyList(), listOf(7))) {
            assertEquals(listOf(BubbleAction.START, BubbleAction.FINISH), bubbleTrace(input).map { it.action })
        }
        val domain = listOf(Int.MIN_VALUE, -1, 0, 0, 5, Int.MAX_VALUE)
        for (first in domain) for (middle in domain) for (last in domain) {
            val values = listOf(first, middle, last)
            val frames = bubbleTrace(values)
            assertEquals(values, frames.first().values)
            assertEquals(values.sorted(), frames.last().values)
            for (frame in frames.filter { it.action == BubbleAction.PASS_COMPLETE }) {
                assertEquals(values.sorted().drop(frame.sortedFrom), frame.values.drop(frame.sortedFrom))
            }
        }
    }

    @Test fun partialGuidedProgressRestoresAndOnlyFinishingRequiredScenariosUnlocksCheck() {
        val lesson = CourseLesson("bubble-pass", 1, "Test", CourseTopic.SORT, "Test", emptyList(), 3, "Test",
            CourseInteraction.BUBBLE_SORT, CourseCheck("Test", emptyList(), "Test"), "Test", "Test", "reviewed")
        val initial = CourseAttempt(lesson.version)
        val partial = initial.moveThrough(lesson, "small", 2, 5).checked(lesson)
        assertEquals("small", partial.operation)
        assertEquals(2, partial.traceStep)
        assertFalse(partial.canAnswer(lesson))
        val core = partial.moveThrough(lesson, "small", 5, 5).moveThrough(lesson, "single", 1, 1)
        assertFalse(core.canAnswer(lesson))
        val complete = core.moveThrough(lesson, "empty", 1, 1).checked(lesson)
        assertTrue(complete.canAnswer(lesson))
        assertEquals(0, complete.selectScenario(lesson, "small").traceStep)
    }
}
