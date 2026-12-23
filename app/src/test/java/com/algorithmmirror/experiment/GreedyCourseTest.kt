package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GreedyCourseTest {
    @Test fun sampleSelectsEarliestEndingIntervals() {
        val trace = greedyTrace("sample")
        assertEquals(listOf("1–4", "5–7", "8–9"), trace.chosen.map { it.label })
        assertTrue(trace.frames.last().text.contains("3 个"))
        assertEquals(Int.MIN_VALUE, trace.frames.first().lastEnd)
    }

    @Test fun boundariesAndEmptyInputsAreHandled() {
        assertEquals(3, greedyTrace("boundary").chosen.size)
        assertEquals(1, greedyTrace("single").chosen.size)
        assertEquals(1, greedyTrace("overlap").chosen.size)
        assertEquals(0, greedyTrace("empty").chosen.size)
        assertTrue(greedyTrace("empty").frames.last().text.contains("0 个"))
    }

    @Test fun considerQuestionsMatchTheGreedyDecision() {
        val trace = greedyTrace("sample")
        val questions = trace.frames.filter { it.action == GreedyAction.CONSIDER }
        assertEquals(5, questions.size)
        assertEquals(3, questions.count { checkNotNull(it.question).firstIsCorrect })
        trace.frames.filter { it.action == GreedyAction.CONSIDER }.forEach { frame ->
            val question = checkNotNull(frame.question)
            val interval = trace.ordered[frame.index]
            assertEquals(interval.start >= frame.lastEnd, question.firstIsCorrect)
            assertTrue(question.hint.isNotBlank())
        }
    }

    @Test fun scheduleMatchesBruteForceForSmallInputs() {
        val pool = buildList {
            for (start in 0..3) for (end in start + 1..4) add(Interval(start, end))
        }
        for (mask in 0 until (1 shl pool.size)) {
            val chosen = pool.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
            if (chosen.size > 5) continue
            assertEquals("$chosen", maxCompatible(chosen), scheduleIntervals(chosen).size)
        }
    }

    @Test fun practiceVariantsUseTheSameGreedyRule() {
        for (seed in 0..9) {
            val x = 1 + seed % 4
            val family0 = if (seed % 2 == 0) listOf(
                Interval(x, x + 3), Interval(x + 2, x + 5),
                Interval(x + 5, x + 7), Interval(x + 7, x + 9),
            ) else listOf(Interval(x, x + 2), Interval(x + 2, x + 4), Interval(x + 4, x + 6))
            val question = checkNotNull(practiceVariant(CourseInteraction.GREEDY_INTERVALS, seed))
            assertEquals(scheduleIntervals(family0).size.toString(), question.answer)
        }
    }

    @Test fun stepPracticeFollowsTheTraceAndCoversTwoVariants() {
        val sample = checkNotNull(stepPractice(CourseInteraction.GREEDY_INTERVALS, 0))
        val overlap = checkNotNull(stepPractice(CourseInteraction.GREEDY_INTERVALS, 1))
        assertTrue(sample.steps.any { it.question?.prompt?.contains("能选吗") == true })
        assertTrue(sample.steps.last().lines.any { it.contains("已选") })
        assertFalse(sample.steps == overlap.steps)
        sample.steps.forEach { step -> assertTrue(step.codeLine in 1..greedyCode.size) }
    }

    @Test fun lessonGatesAnswerUntilRequiredScenariosAreExplored() {
        val lesson = CourseLesson(
            "greedy-interval-scheduling", 1, "区间调度的贪心选择", CourseTopic.GREEDY, "", emptyList(), 2, "",
            CourseInteraction.GREEDY_INTERVALS,
            CourseCheck("", listOf(TrainingChoice("3", ""), TrainingChoice("2", "")), ""),
            "", "", "reviewed",
        )
        val attempt = CourseAttempt(lesson.version)
            .moveThrough(lesson, "sample", 1, 1)
            .moveThrough(lesson, "boundary", 1, 1)
        assertFalse(attempt.canAnswer(lesson))
        val done = attempt.moveThrough(lesson, "single", 1, 1)
        assertTrue(done.canAnswer(lesson))
        assertTrue(done.answer(lesson, "3").completed(lesson))
        assertEquals("3", lesson.answerId)
    }

    private fun maxCompatible(intervals: List<Interval>): Int {
        var best = 0
        for (mask in 0 until (1 shl intervals.size)) {
            val chosen = intervals.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
                .sortedBy { it.start }
            val ok = (1 until chosen.size).all { chosen[it].start >= chosen[it - 1].end }
            if (ok) best = maxOf(best, chosen.size)
        }
        return best
    }
}
