package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrefixSumCourseTest {
    private val scenarios = listOf("sample", "edges", "negative", "repeat")

    @Test fun prefixArrayMatchesAnIndependentRunningTotal() {
        scenarios.forEach { id ->
            val trace = prefixTrace(id)
            val naive = mutableListOf(0)
            var running = 0
            trace.values.forEach { value ->
                running += value
                naive += running
            }
            assertEquals("$id 的前缀和应与逐个累加一致", naive, trace.prefix)
        }
    }

    @Test fun everyQueryEqualsAnIndependentSliceSum() {
        scenarios.forEach { id ->
            val trace = prefixTrace(id)
            trace.queries.forEach { (left, right) ->
                val expected = trace.values.subList(left, right).sum()
                assertEquals("$id 查询 [$left, $right)", expected, rangeSum(trace.prefix, left, right))
            }
        }
    }

    @Test fun buildStepsAskForTheNextPrefixValue() {
        scenarios.forEach { id ->
            val trace = prefixTrace(id)
            val builds = trace.frames.filter { it.action == PrefixAction.BUILD }
            assertEquals(trace.values.size, builds.size)
            builds.forEach { frame ->
                val question = checkNotNull(frame.question)
                val wanted = if (question.firstIsCorrect) question.first else question.second
                assertEquals(trace.prefix[frame.cell].toString(), wanted)
                assertEquals("prefix[${frame.cell}]", question.prompt.removeSuffix(" = ?"))
                assertTrue(question.hint.contains(trace.prefix[frame.cell].toString()))
            }
        }
    }

    @Test fun queryFramesKeepHalfOpenBoundariesAndAnswers() {
        scenarios.forEach { id ->
            val trace = prefixTrace(id)
            var seen = 0
            trace.frames.forEachIndexed { index, frame ->
                if (frame.action != PrefixAction.QUERY) return@forEachIndexed
                val (left, right) = trace.queries[seen]
                seen++
                assertEquals(left, frame.left)
                assertEquals(right, frame.right)
                val answer = trace.frames[index + 1]
                assertEquals(PrefixAction.ANSWER, answer.action)
                val sum = trace.values.subList(left, right).sum()
                assertTrue(answer.text.contains("sum($left, $right) = prefix[$right] − prefix[$left]"))
                assertTrue(answer.text.endsWith("= $sum。"))
            }
            assertEquals(trace.queries.size, seen)
        }
    }

    @Test fun edgeScenarioCoversEmptyEndpointAndFullRange() {
        val trace = prefixTrace("edges")
        assertEquals(listOf(0 to 0, 0 to 3, 2 to 3), trace.queries)
        assertEquals(0, rangeSum(trace.prefix, 0, 0))
        assertEquals(trace.values.sum(), rangeSum(trace.prefix, 0, trace.values.size))
        assertEquals(6, rangeSum(trace.prefix, 2, 3))
        val emptyQuery = trace.frames.first { it.action == PrefixAction.QUERY }
        assertTrue(emptyQuery.question!!.hint.contains("不包含任何元素"))
    }

    @Test fun sampleAnswerMatchesTheLessonCheck() {
        assertEquals("6", CourseInteraction.PREFIX_SUM.correctAnswer())
        val lesson = CourseLesson(
            "prefix-range-sum", 1, "前缀和与区间查询", CourseTopic.RANGE, "", emptyList(), 2, "",
            CourseInteraction.PREFIX_SUM,
            CourseCheck("", listOf(TrainingChoice("6", "6"), TrainingChoice("9", "9")), ""), "", "", "reviewed",
        )
        val attempt = CourseAttempt(lesson.version)
            .moveThrough(lesson, "sample", 1, 1)
            .moveThrough(lesson, "edges", 1, 1)
            .moveThrough(lesson, "negative", 1, 1)
        assertTrue(attempt.canAnswer(lesson))
        assertTrue(attempt.answer(lesson, "6").completed(lesson))
    }

    @Test fun exhaustiveSmallArraysMatchNaiveSums() {
        for (size in 0..4) {
            val arrays = when (size) {
                0 -> listOf(emptyList())
                1 -> listOf(listOf(-2), listOf(0), listOf(3))
                else -> listOf(
                    List(size) { it - 1 },
                    List(size) { -(it % 3) },
                    List(size) { if (it % 2 == 0) 2 else -2 },
                )
            }
            arrays.forEach { values ->
                val prefix = prefixSums(values)
                assertEquals(values.size + 1, prefix.size)
                assertEquals(0, prefix[0])
                for (left in 0..values.size) {
                    for (right in left..values.size) {
                        assertEquals(values.subList(left, right).sum(), rangeSum(prefix, left, right))
                    }
                }
            }
        }
    }

    @Test fun prefixValuesDoNotDependOnCallOrder() {
        val first = prefixTrace("sample")
        val second = prefixTrace("sample")
        assertEquals(first.prefix, second.prefix)
        assertEquals(first.frames.size, second.frames.size)
        first.frames.forEachIndexed { index, frame ->
            assertEquals(frame.text, second.frames[index].text)
            assertEquals(frame.question?.prompt, second.frames[index].question?.prompt)
        }
        assertNotEquals(prefixTrace("negative").values, first.values)
    }
}
