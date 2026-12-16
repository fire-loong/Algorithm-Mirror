package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BinarySearchTest {
    @Test
    fun referenceAgreesWithLinearSearchAcrossSmallSortedArrays() {
        val domain = (-3..3).toList()
        for (mask in 0 until (1 shl domain.size)) {
            val array = domain.filterIndexed { index, _ -> (mask and (1 shl index)) != 0 }
            for (target in -4..4) {
                val trace = binarySearch(array, target, LoopCondition.INCLUSIVE)
                assertEquals("数组 $array，目标 $target", array.indexOf(target), trace.result)
            }
        }
    }

    @Test
    fun coversExpectedResultsForEveryBuiltInExample() {
        val results = evaluateExamples(LoopCondition.INCLUSIVE)
        assertEquals(listOf(5, -1, 0, -1, 0, 3, -1), results.map { it.actual })
        assertTrue(results.all { it.passed })
        assertEquals(4, evaluateExamples(LoopCondition.STRICT).count { it.passed })
    }

    @Test
    fun strictConditionSkipsSingleElementAndRepairRunsComparison() {
        val before = BinaryExample.SINGLE_HIT.trace(LoopCondition.STRICT)
        val after = BinaryExample.SINGLE_HIT.trace(LoopCondition.INCLUSIVE)
        assertEquals(-1, before.result)
        assertEquals(0, after.result)
        assertEquals(listOf(Action.INITIALIZE, Action.CHECK_INTERVAL, Action.NOT_FOUND), before.frames.map { it.action })
        assertEquals(0, before.frames[1].left)
        assertEquals(0, before.frames[1].right)
        assertTrue(after.frames.any { it.correctPrediction == Prediction.MATCH })
        assertEquals("    while (left < right) {", binarySearchCode(before.condition)[2])
        assertEquals("    while (left <= right) {", binarySearchCode(after.condition)[2])
    }

    @Test
    fun traceKeepsSourceLineBoundsAndUpdatesCandidates() {
        val trace = BinaryExample.TYPICAL.trace(LoopCondition.INCLUSIVE)
        assertEquals(trace.frames.indices.toList(), trace.frames.map { it.step })
        assertTrue(trace.frames.all { it.action.codeLine in 1..binarySearchCode(trace.condition).size })
        val comparison = trace.frames.first { it.action == Action.COMPARE }
        assertEquals(3, comparison.mid)
        assertEquals(Comparison.SMALLER, comparison.comparison)
        val narrowed = trace.frames[comparison.step + 1]
        assertEquals(Action.SEARCH_RIGHT, narrowed.action)
        assertEquals(6, narrowed.action.codeLine)
        assertEquals(4, narrowed.left)
        assertEquals(6, narrowed.right)
        assertNull(narrowed.mid)
        assertNull(narrowed.comparison)
        assertEquals(5, trace.frames.last().result)
    }

    @Test
    fun replaysSameComparisonAfterJumpAndRecordsReversiblePredictions() {
        val trace = BinaryExample.TYPICAL.trace(LoopCondition.INCLUSIVE)
        val comparison = trace.frames.first { it.action == Action.COMPARE }
        val atComparison = Replay().jump(trace, comparison.step)
        val withWrong = atComparison.predict(trace, Prediction.LEFT)
        val withRight = withWrong.predict(trace, Prediction.RIGHT)
        assertFalse(withWrong.attempts.single().correct)
        assertTrue(withRight.attempts.last().correct)
        assertEquals(withWrong, withRight.undo())
        assertEquals(atComparison, withWrong.undo())
        val atNext = withRight.jump(trace, comparison.step + 1)
        val atPrevious = atNext.jump(trace, atNext.step - 1)
        assertEquals(comparison, trace.frames[atPrevious.step])
        assertEquals(withRight, atPrevious)
        assertEquals(withRight.attempts, withRight.jump(trace, 0).attempts)
        assertEquals(0, withRight.jump(trace, -1).step)
        assertEquals(trace.frames.lastIndex, withRight.jump(trace, Int.MAX_VALUE).step)
        assertEquals(Replay(), Replay().predict(trace, Prediction.MATCH))
    }

    @Test
    fun handlesExtremeElementAndTargetValues() {
        val source = listOf(Int.MIN_VALUE, -1, 0, Int.MAX_VALUE)
        assertEquals(0, binarySearch(source, Int.MIN_VALUE, LoopCondition.INCLUSIVE).result)
        assertEquals(3, binarySearch(source, Int.MAX_VALUE, LoopCondition.INCLUSIVE).result)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDuplicateValues() {
        binarySearch(listOf(5, 5), 5, LoopCondition.INCLUSIVE)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsortedValues() {
        binarySearch(listOf(5, 3), 5, LoopCondition.INCLUSIVE)
    }
}
