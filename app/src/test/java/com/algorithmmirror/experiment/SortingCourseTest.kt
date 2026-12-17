package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SortingCourseTest {
    @Test fun insertionKeepsTheHeldKeySeparateAndShiftsOnlyLargerElements() {
        val frames = insertionTrace(insertionExample)
        val firstShift = frames.first { it.action == InsertionAction.SHIFT }
        assertEquals(listOf(2, null, 4, 3), firstShift.values)
        assertEquals(3, firstShift.key)
        assertEquals(1, firstShift.hole)
        val equal = frames.indexOfFirst { frame ->
            frame.action == InsertionAction.COMPARE && frame.values[checkNotNull(frame.neighbor)] == frame.key
        }
        assertEquals(InsertionAction.INSERT, frames[equal + 1].action)
        assertEquals("4", CourseInteraction.INSERTION_SORT.correctAnswer())
    }

    @Test fun mergeWritesEqualHeadsFromTheLeftAndCompletesEachSubrange() {
        val frames = mergeTrace(mergeExample)
        val compare = frames.indexOfFirst { it.action == MergeAction.COMPARE && it.end - it.start == 4 }
        val run = checkNotNull(frames[compare].run)
        assertEquals(listOf(1, 4), run.left)
        assertEquals(listOf(1, 3), run.right)
        assertEquals(MergeSide.LEFT, frames[compare + 1].side)
        assertEquals(6, frames[compare + 1].codeLine)
        assertEquals(listOf(1, 1, 3, 4), frames.last().values)
        assertEquals(3, frames.count { it.action == MergeAction.MERGED })
        assertEquals("left", CourseInteraction.MERGE_SORT.correctAnswer())
    }

    @Test fun partitionKeepsEqualValuesOutOfTheLeftRegion() {
        val frames = partitionTrace(partitionExample)
        val equal = frames.indexOfFirst { frame ->
            frame.action == PartitionAction.COMPARE && frame.values[checkNotNull(frame.scan)] == frame.pivot
        }
        assertEquals(PartitionAction.KEEP_RIGHT, frames[equal + 1].action)
        assertEquals(frames[equal].boundary, frames[equal + 1].boundary)
        assertEquals(2, frames.last().pivotIndex)
        assertEquals(listOf(2, 1, 4, 5, 4), frames.last().values)
        assertEquals("right", CourseInteraction.QUICK_PARTITION.correctAnswer())
    }

    @Test fun emptyAndSingletonScenariosHaveNoElementComparisons() {
        for (input in listOf(emptyList(), listOf(7))) {
            assertEquals(listOf(InsertionAction.START, InsertionAction.FINISH), insertionTrace(input).map { it.action })
            assertEquals(listOf(MergeAction.START, MergeAction.BASE), mergeTrace(input).map { it.action })
            assertFalse(partitionTrace(input).any { it.action == PartitionAction.COMPARE })
        }
        assertNull(partitionTrace(emptyList()).last().pivotIndex)
        assertEquals(0, partitionTrace(listOf(7)).last().pivotIndex)
    }

    @Test fun insertionAndMergeMatchTheReferenceOnSmallArrays() {
        for (input in smallArrays()) {
            val insertion = insertionTrace(input)
            val merge = mergeTrace(input)
            assertEquals(input, insertion.first().values)
            assertEquals(input.sorted(), insertion.last().values)
            assertEquals(input, merge.first().values)
            assertEquals(input.sorted(), merge.last().values)
            for (frame in insertion) {
                val held = listOfNotNull(frame.key)
                assertEquals(input.sorted(), (frame.values.filterNotNull() + held).sorted())
                if (frame.key == null) {
                    val prefix = frame.values.take(frame.prefixSize).filterNotNull()
                    assertEquals(prefix.sorted(), prefix)
                }
            }
            for (frame in merge.filter { it.action == MergeAction.MERGED }) {
                val range = frame.values.subList(frame.start, frame.end)
                assertEquals(range.sorted(), range)
            }
        }
    }

    @Test fun partitionPreservesTheInputAndSeparatesBothRegions() {
        for (input in smallArrays().filter { it.isNotEmpty() }) {
            val frame = partitionTrace(input).last()
            val pivotIndex = checkNotNull(frame.pivotIndex)
            assertEquals(input.last(), frame.pivot)
            assertEquals(input.sorted(), frame.values.sorted())
            assertTrue(frame.values.take(pivotIndex).all { it < input.last() })
            assertTrue(frame.values.drop(pivotIndex + 1).all { it >= input.last() })
        }
    }

    @Test fun maximumSizeLessonArraysRemainWithinTrackableRanges() {
        val input = listOf(7, 3, 1, 6, 2, 5, 0, 4)
        assertEquals((0..7).toList(), insertionTrace(input).last().values)
        assertEquals((0..7).toList(), mergeTrace(input).last().values)
        val partition = partitionTrace(input).last()
        assertEquals(4, partition.pivotIndex)
        assertEquals(setOf(0, 1, 2, 3), partition.values.take(4).toSet())
    }

    private fun smallArrays(): List<List<Int>> {
        val domain = listOf(Int.MIN_VALUE, -1, 0, 1, Int.MAX_VALUE)
        val cases = mutableListOf(emptyList<Int>())
        var level = cases.toList()
        repeat(4) {
            level = level.flatMap { prefix -> domain.map { value -> prefix + value } }
            cases.addAll(level)
        }
        return cases
    }
}
