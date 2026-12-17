package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseLessonTest {
    @Test fun binaryBoundaryComparesTheOnlyElementUnderInclusiveCondition() {
        val activity = CourseInteraction.BINARY_BOUNDARY
        assertEquals("比较 0 次，返回 -1", activity.run("strict").summary)
        assertEquals("比较 1 次，返回 0", activity.run("inclusive").summary)
        assertEquals("-1", activity.correctAnswer())
    }

    @Test fun linkedSuccessorReportsUnreachableNodesAfterRewire() {
        val activity = CourseInteraction.LINKED_SUCCESSOR
        assertEquals("所有节点仍可访问", activity.run("save").summary)
        assertEquals("失去可达性 · 5、8、11", activity.run("omit").summary)
        assertEquals("3", activity.correctAnswer())
    }

    @Test fun graphObjectiveUsesTheExistingTraceAndBothMeasures() {
        val activity = CourseInteraction.GRAPH_OBJECTIVE
        assertEquals("A-B", activity.run("bfs").answerValue)
        assertTrue(activity.run("bfs").detail.contains("边数 1，权重和 9"))
        assertEquals("A-C-B", activity.correctAnswer())
        assertTrue(activity.run("dijkstra").detail.contains("边数 2，权重和 2"))
    }

    @Test fun completingBothRunsEnablesTheCheckAndAnAnswerCanBeCorrected() {
        val lesson = lesson(CourseInteraction.BINARY_BOUNDARY)
        val strict = CourseAttempt(lesson.version).run(lesson, "strict")
        assertFalse(strict.canAnswer(lesson))
        val compared = strict.run(lesson, "inclusive")
        assertTrue(compared.canAnswer(lesson))
        val wrong = compared.answer(lesson, "wrong")
        assertFalse(wrong.completed(lesson))
        assertTrue(wrong.answer(lesson, lesson.answerId).completed(lesson))
        assertFalse(CourseAttempt(lesson.version).completed(lesson))
    }

    @Test fun restoringFiltersInvalidRecordsAndHonorsContentVersion() {
        val lesson = lesson(CourseInteraction.BINARY_BOUNDARY)
        val stored = CourseAttempt(lesson.version, setOf("strict", "unknown"), "unknown", lesson.answerId)
        val restored = stored.checked(lesson)
        assertEquals(setOf("strict"), restored.explored)
        assertNull(restored.operation)
        assertNull(restored.answer)
        assertEquals(CourseAttempt(2), stored.checked(lesson.copy(version = 2)))
    }

    @Test fun continuingResumesTheOpenLessonAndDailyPracticePrefersUnfinishedWork() {
        val array = lesson(CourseInteraction.BINARY_BOUNDARY)
        val list = lesson(CourseInteraction.LINKED_SUCCESSOR)
        val lessons = listOf(array, list)
        val started = CourseProgress().update(list)
        assertEquals(list, started.continueWith(lessons))
        assertEquals(array, started.today(lessons, localDay = 1))

        val oneDone = started.update(array, completed(array))
        assertEquals(list, oneDone.continueWith(lessons))
        assertEquals(list, oneDone.today(lessons, localDay = 0))
        val allDone = oneDone.update(list, completed(list))
        assertEquals(array, allDone.today(lessons, localDay = 0))
        assertEquals(list, allDone.today(lessons, localDay = 1))
    }

    private fun completed(lesson: CourseLesson): CourseAttempt = lesson.interaction.operations
        .fold(CourseAttempt(lesson.version)) { attempt, option -> attempt.run(lesson, option.id) }
        .answer(lesson, lesson.answerId)

    private fun lesson(interaction: CourseInteraction): CourseLesson = CourseLesson(
        id = interaction.name, version = 1, title = "Test", topic = CourseTopic.ARRAY, objective = "Test",
        prerequisites = emptyList(), estimatedMinutes = 1, explanation = "Test", interaction = interaction,
        check = CourseCheck("Test", listOf(TrainingChoice(interaction.correctAnswer(), "Correct"), TrainingChoice("wrong", "Wrong")), "Test"),
        source = "Test", license = "Test", reviewStatus = "reviewed",
    )
}
