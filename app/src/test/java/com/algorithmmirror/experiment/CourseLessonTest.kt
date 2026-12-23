package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone
import java.util.concurrent.TimeUnit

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

    @Test fun catalogProgressCountsRunsAndTheFinishedCheck() {
        val lesson = lesson(CourseInteraction.BINARY_BOUNDARY)
        val fresh = CourseAttempt(lesson.version)
        assertEquals(0f, fresh.progress(lesson), 0.001f)
        val half = fresh.run(lesson, "strict")
        assertEquals(1f / 3f, half.progress(lesson), 0.001f)
        val ready = half.run(lesson, "inclusive")
        assertEquals(2f / 3f, ready.progress(lesson), 0.001f)
        assertEquals(2f / 3f, ready.answer(lesson, "wrong").progress(lesson), 0.001f)
        assertEquals(1f, ready.answer(lesson, lesson.answerId).progress(lesson), 0.001f)
        assertEquals(0f, CourseAttempt(lesson.version + 1).progress(lesson), 0.001f)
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
        assertEquals(array, started.nextPractice(lessons))

        val oneDone = started.update(array, completed(array))
        assertEquals(list, oneDone.continueWith(lessons))
        assertEquals(list, oneDone.nextPractice(lessons))
        val allDone = oneDone.update(list, completed(list))
        assertNull(allDone.nextPractice(lessons))
    }

    @Test fun migrationQueuesOnlyLessonsWithExistingAnswers() {
        val array = lesson(CourseInteraction.BINARY_BOUNDARY)
        val list = lesson(CourseInteraction.LINKED_SUCCESSOR)
        val course = CourseProgress().update(array, completed(array)).update(list)
        val review = ReviewProgress.fromCourses(listOf(array, list), course, today = 40)
        assertEquals(listOf(array), review.due(listOf(array, list), today = 40))
        assertTrue(review.due(listOf(array, list), today = 39).isEmpty())
    }

    @Test fun courseAnswersQueueByCorrectnessAndKeepExistingRatedInterval() {
        val lesson = lesson(CourseInteraction.BINARY_BOUNDARY)
        val wrong = ReviewProgress().queueAnswer(lesson, "wrong", today = 40)
        assertEquals(listOf(lesson), wrong.due(listOf(lesson), today = 40))
        val corrected = wrong.queueAnswer(lesson, lesson.answerId, today = 40)
        assertTrue(corrected.due(listOf(lesson), today = 40).isEmpty())
        assertEquals(listOf(lesson), corrected.due(listOf(lesson), today = 41))
        val rated = corrected.rate(lesson, lesson.answerId, ReviewRating.MASTERED, today = 41)
        assertEquals(rated, rated.queueAnswer(lesson, "wrong", today = 42))
    }

    @Test fun selfRatingsUseOneThreeAndSevenDaysAndErrorsUseOneDay() {
        val lesson = lesson(CourseInteraction.BINARY_BOUNDARY)
        val offsets = listOf(1, 3, 7)
        ReviewRating.entries.zip(offsets).forEach { (rating, days) ->
            val reviewed = ReviewProgress().rate(lesson, lesson.answerId, rating, today = 40)
            assertEquals(ReviewRecord(lesson.version, 40 + days, rating, true), reviewed.records[lesson.id])
            assertEquals(listOf(lesson), reviewed.due(listOf(lesson), today = 40 + days))
            val wrong = reviewed.rate(lesson, "wrong", rating, today = 48)
            assertEquals(ReviewRecord(lesson.version, 49, rating, false), wrong.records[lesson.id])
        }
    }

    @Test fun dueQueueOrdersOldestAndFiltersChangedContentEvenWhenSuggestionsAreOff() {
        val array = lesson(CourseInteraction.BINARY_BOUNDARY)
        val list = lesson(CourseInteraction.LINKED_SUCCESSOR)
        val graph = lesson(CourseInteraction.GRAPH_OBJECTIVE)
        val review = ReviewProgress(suggestionsEnabled = false, records = mapOf(
            array.id to ReviewRecord(array.version, 40),
            list.id to ReviewRecord(list.version, 39),
            graph.id to ReviewRecord(graph.version + 1, 38),
        ))
        assertEquals(listOf(list, array), review.due(listOf(array, list, graph), today = 40))
        assertTrue(review.copy(records = emptyMap()).due(listOf(array, list, graph), today = 40).isEmpty())
    }

    @Test fun reviewDayChangesAtTheDevicesLocalMidnight() {
        val atSixteenUtc = TimeUnit.HOURS.toMillis(16)
        val east = TimeZone.getTimeZone("GMT+08:00")
        assertEquals(0, localReviewDay(atSixteenUtc - 1, east))
        assertEquals(1, localReviewDay(atSixteenUtc, east))
        assertEquals(0, localReviewDay(atSixteenUtc, TimeZone.getTimeZone("UTC")))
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
