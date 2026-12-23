package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DifferenceArrayCourseTest {
    private val scenarios = listOf("sample", "boundary", "negative", "overlap", "single", "empty")

    @Test fun everyScenarioRestoresToAnIndependentNaiveApply() {
        scenarios.forEach { id ->
            val trace = differenceTrace(id)
            assertEquals("$id 还原结果应与逐元素更新一致", applyUpdates(trace.start, trace.updates),
                trace.frames.last().values)
        }
    }

    @Test fun differenceAndRestoreRoundTripAllBoundaries() {
        for (size in 0..4) {
            arrays(size).forEach { values ->
                val diff = differences(values)
                assertEquals(values.size + 1, diff.size)
                assertEquals(0, diff.last())
                assertEquals(values, restore(diff, values.size))
                for (left in 0..values.size) {
                    for (right in left..values.size) {
                        for (delta in -2..2) {
                            val updated = diff.toMutableList()
                            updated[left] += delta
                            updated[right] -= delta
                            val naive = applyUpdates(values, listOf(Triple(left, right, delta)))
                            assertEquals("size=$size [$left,$right) $delta", naive, restore(updated, values.size))
                        }
                    }
                }
            }
        }
    }

    @Test fun headFrameAsksForBothBoundaryCellsAndApplyMutatesThem() {
        val trace = differenceTrace("sample")
        val head = trace.frames.first { it.action == DifferenceAction.HEAD }
        val question = checkNotNull(head.question)
        assertTrue(question.prompt.contains("[1, 4)"))
        assertTrue(question.firstIsCorrect)
        assertTrue(question.first.contains("diff[1]") && question.first.contains("diff[4]"))
        assertTrue(question.hint.contains("半开"))
        val apply = trace.frames.first { it.action == DifferenceAction.APPLY }
        val before = differences(trace.start)
        assertEquals(before[1] + 3, apply.diff[1])
        assertEquals(before[4] - 3, apply.diff[4])
        assertEquals(trace.start, apply.values)
        val reveal = trace.frames.first { it.action == DifferenceAction.RESTORE && it.values != trace.start }
        assertEquals(listOf(2, 7, 4, 6, 5), reveal.values)
    }

    @Test fun rightEndpointAtLengthUsesTheSentinelCell() {
        val trace = differenceTrace("boundary")
        val apply = trace.frames.first { it.action == DifferenceAction.APPLY }
        assertEquals(trace.start.size, trace.updates.single().second)
        assertEquals(-2, apply.diff.last())
        assertTrue(apply.text.contains("哨兵"))
        assertEquals(listOf(1, 2, 5, 6), trace.frames.last().values)
    }

    @Test fun overlappingUpdatesComposeInOrder() {
        val trace = differenceTrace("overlap")
        assertEquals(2, trace.updates.size)
        assertEquals(listOf(2, 7, 3, 5, 4), trace.frames.last().values)
        val heads = trace.frames.filter { it.action == DifferenceAction.HEAD }
        assertEquals(2, heads.size)
        assertEquals(2, heads[1].left)
        assertEquals(5, heads[1].right)
    }

    @Test fun singleElementAndEmptyUpdatesStayWellDefined() {
        val single = differenceTrace("single")
        assertEquals(listOf(4, 6, 7, 8), single.frames.last().values)
        val empty = differenceTrace("empty")
        assertEquals(empty.start, empty.frames.last().values)
        assertEquals(differences(empty.start), empty.frames.last().diff)
        val question = checkNotNull(empty.frames.first { it.action == DifferenceAction.HEAD }.question)
        assertTrue(question.first.contains("相互抵消"))
    }

    @Test fun answersAndRequiredOperationsMatchTheLessonPack() {
        assertEquals("6-5", CourseInteraction.DIFFERENCE_ARRAY.correctAnswer())
        assertEquals(listOf("sample", "boundary", "negative", "overlap"),
            CourseInteraction.DIFFERENCE_ARRAY.requiredOperations.map { it.id })
        assertEquals(listOf("sample", "edges", "negative"),
            CourseInteraction.PREFIX_SUM.requiredOperations.map { it.id })
        val lesson = CourseLesson(
            "difference-range-update", 1, "差分数组与区间更新", CourseTopic.RANGE, "", emptyList(), 3, "",
            CourseInteraction.DIFFERENCE_ARRAY,
            CourseCheck("", listOf(TrainingChoice("6-5", ""), TrainingChoice("6-8", "")), ""), "", "", "reviewed",
        )
        val attempt = CourseAttempt(lesson.version)
            .moveThrough(lesson, "sample", 1, 1)
            .moveThrough(lesson, "boundary", 1, 1)
            .moveThrough(lesson, "negative", 1, 1)
            .moveThrough(lesson, "overlap", 1, 1)
        assertTrue(attempt.canAnswer(lesson))
        assertTrue(attempt.answer(lesson, "6-5").completed(lesson))
    }

    private fun arrays(size: Int): List<List<Int>> = when (size) {
        0 -> listOf(emptyList())
        1 -> listOf(listOf(-2), listOf(0), listOf(3))
        else -> listOf(
            List(size) { it - 1 },
            List(size) { -(it % 3) },
            List(size) { if (it % 2 == 0) 2 else -2 },
        )
    }
}
