package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayPathTest {
    private fun lesson(id: String, deps: List<String> = emptyList(), minutes: Int = 2) = CourseLesson(
        id, 1, "课程 $id", CourseTopic.ARRAY, "", emptyList(), minutes, "",
        CourseInteraction.LOWER_BOUND,
        CourseCheck("", listOf(TrainingChoice("2", ""), TrainingChoice("1", "")), ""),
        "", "", "reviewed", deps,
    )

    private fun done(lesson: CourseLesson) = CourseAttempt(
        lesson.version,
        explored = lesson.interaction.requiredOperations.map { it.id }.toSet(),
        answer = lesson.answerId,
    )

    private val lessons = listOf(
        lesson("a"),
        lesson("b"),
        lesson("c"),
        lesson("d", deps = listOf("a")),
        lesson("e", deps = listOf("b")),
    )

    @Test fun dependencyGraphIsCheckedForDanglingSelfAndCycles() {
        assertTrue(dependencyProblems(lessons).isEmpty())
        assertEquals(listOf("x 引用了不存在的先修 nope"), dependencyProblems(listOf(lesson("x", listOf("nope")))))
        assertTrue(dependencyProblems(listOf(lesson("x", listOf("x")))).any { it.contains("自身") })
        val loop = listOf(lesson("x", listOf("y")), lesson("y", listOf("x")))
        assertTrue(dependencyProblems(loop).any { it.contains("循环") })
    }

    @Test fun noHistoryStartsWithReadyCoursesInCatalogOrder() {
        val path = checkNotNull(buildTodayPath(lessons, CourseProgress(), ReviewProgress(), 5))
        assertEquals(listOf("a", "b", "c"), path.tasks.map { it.lesson.id })
        assertTrue(path.tasks.all { it.kind == PathKind.READY })
        assertEquals(6, path.minutes)
        assertTrue(checkNotNull(path.blockedNote).contains("d"))
    }

    @Test fun dueReviewComesBeforeNewLessons() {
        val review = ReviewProgress(records = mapOf("b" to ReviewRecord(1, 3)))
        val path = checkNotNull(buildTodayPath(lessons, CourseProgress(), review, 4))
        assertEquals("b", path.tasks.first().lesson.id)
        assertEquals(PathKind.REVIEW, path.tasks.first().kind)
        assertTrue(path.tasks.first().reason.contains("到期复习"))
    }

    @Test fun unresolvedErrorIsExplainedAndNotDuplicated() {
        val evidence = Evidence(wrong = mapOf(Difficulty.LEFT to 2), unresolved = Difficulty.LEFT)
        val progress = CourseProgress().update(lessons[2], CourseAttempt(1, evidence = evidence))
        val path = checkNotNull(buildTodayPath(lessons, progress, ReviewProgress(), 5))
        val fix = path.tasks.first { it.lesson.id == "c" }
        assertEquals(PathKind.FIX, fix.kind)
        assertTrue(fix.reason.contains("2 次"))
        assertEquals(1, path.tasks.count { it.lesson.id == "c" })
    }

    @Test fun masteredAndCompletedCoursesAreNotScheduled() {
        val progress = CourseProgress()
            .update(lessons[0], done(lessons[0]))
            .update(lessons[1], CourseAttempt(1, evidence = Evidence(manual = SkillState.MASTERED)))
        val path = checkNotNull(buildTodayPath(lessons, progress, ReviewProgress(), 5))
        assertTrue(path.tasks.none { it.lesson.id == "a" })
        assertTrue(path.tasks.none { it.lesson.id == "b" })
        assertEquals(listOf("c", "d"), path.tasks.map { it.lesson.id })
        assertEquals(PathKind.READY, path.tasks.last().kind)
    }

    @Test fun blockedCourseIsNotScheduledButExplained() {
        val path = checkNotNull(buildTodayPath(lessons, CourseProgress(), ReviewProgress(), 5))
        assertTrue(path.tasks.none { it.lesson.id == "d" })
        assertTrue(path.tasks.none { it.lesson.id == "e" })
        val note = checkNotNull(path.blockedNote)
        assertTrue(note.contains("课程 d") && note.contains("课程 a"))
    }

    @Test fun skipPauseAndRestoreAreStable() {
        val base = checkNotNull(buildTodayPath(lessons, CourseProgress(), ReviewProgress(), 5))
        val skipped = base.skip(emptySet())
        assertEquals(setOf("a"), skipped.skipped)
        val paused = skipped.togglePause()
        val restored = restoreTodayPath(base, paused.state())
        assertEquals(paused.skipped, restored.skipped)
        assertTrue(restored.paused)
        assertEquals(base, restoreTodayPath(base, PathState(6, base.state().ids, 0, false, emptySet())))
        assertEquals(base, restoreTodayPath(base, PathState(5, listOf("b"), 0, false, emptySet())))
    }

    @Test fun sameInputGivesSamePath() {
        val review = ReviewProgress(records = mapOf("b" to ReviewRecord(1, 3)))
        val progress = CourseProgress().update(lessons[3], done(lessons[0]))
        assertEquals(
            buildTodayPath(lessons, progress, review, 9),
            buildTodayPath(lessons, progress, review, 9),
        )
    }

    @Test fun disabledSuggestionsReturnNoPath() {
        val review = ReviewProgress(suggestionsEnabled = false)
        assertNull(buildTodayPath(lessons, CourseProgress(), review, 5))
    }

    @Test fun limitedPathNeverRepeatsACourse() {
        val path = checkNotNull(buildTodayPath(lessons, CourseProgress(), ReviewProgress(), 5, limit = 2))
        assertEquals(2, path.tasks.size)
        assertEquals(path.tasks.map { it.lesson.id }.distinct(), path.tasks.map { it.lesson.id })
    }

    @Test fun manualStatesHaveExplicitOrderAndReasons() {
        val list = listOf(lesson("r"), lesson("m"), lesson("f"), lesson("p"), lesson("n"))
        val progress = CourseProgress()
            .update(list[1], CourseAttempt(1, evidence = Evidence(manual = SkillState.REVIEW)))
            .update(list[2], CourseAttempt(1, evidence = Evidence(wrong = mapOf(Difficulty.LEFT to 2), unresolved = Difficulty.LEFT)))
            .update(list[3], CourseAttempt(1, evidence = Evidence(manual = SkillState.LEARNING)))
        val review = ReviewProgress(records = mapOf("r" to ReviewRecord(1, 3)))
        val path = checkNotNull(buildTodayPath(list, progress, review, 4, limit = 5))
        assertEquals(listOf("r", "m", "f", "p", "n"), path.tasks.map { it.id })
        assertEquals(listOf(PathKind.REVIEW, PathKind.RETRY, PathKind.FIX, PathKind.PRACTICE, PathKind.READY),
            path.tasks.map { it.kind })
        assertTrue(path.tasks[1].reason.contains("没掌握"))
        assertTrue(path.tasks[3].reason.contains("继续练习"))
    }

    @Test fun manualStateDoesNotBypassPrerequisites() {
        val list = listOf(lesson("a"), lesson("p", deps = listOf("a")))
        val progress = CourseProgress()
            .update(list[1], CourseAttempt(1, evidence = Evidence(manual = SkillState.LEARNING)))
        val path = checkNotNull(buildTodayPath(list, progress, ReviewProgress(), 5))
        assertTrue(path.tasks.none { it.id == "p" })
        assertEquals(listOf("a"), path.tasks.map { it.id })
        assertTrue(checkNotNull(path.blockedNote).contains("课程 a"))
        val unlocked = buildTodayPath(list, progress.update(list[0], done(list[0])), ReviewProgress(), 5)
        assertEquals(PathKind.PRACTICE, checkNotNull(unlocked).tasks.first { it.id == "p" }.kind)
    }

    @Test fun pausedPathCannotAdvanceOrSkip() {
        val base = checkNotNull(buildTodayPath(lessons, CourseProgress(), ReviewProgress(), 5))
        assertEquals("a", base.next(emptySet())?.id)
        val paused = base.togglePause()
        assertNull(paused.next(emptySet()))
        assertEquals(paused, paused.skip(emptySet()))
        assertEquals(paused.pending(emptySet()).size, base.pending(emptySet()).size)
        val resumed = paused.togglePause()
        assertEquals("a", resumed.next(emptySet())?.id)
        val restored = restoreTodayPath(base, paused.state())
        assertTrue(restored.paused)
        assertNull(restored.next(emptySet()))
    }

    @Test fun skippedCountsTowardProgressAndCompletion() {
        val base = checkNotNull(buildTodayPath(lessons, CourseProgress(), ReviewProgress(), 5))
        assertEquals(0, base.finishedCount(emptySet()))
        val once = base.skip(emptySet())
        assertEquals(setOf("a"), once.skipped)
        assertEquals(1, once.finishedCount(emptySet()))
        assertEquals("b", once.next(emptySet())?.id)
        val twice = once.skip(emptySet())
        assertEquals(2, twice.finishedCount(emptySet()))
        assertEquals("c", twice.next(emptySet())?.id)
        val doneAll = twice.skip(emptySet())
        assertEquals(3, doneAll.finishedCount(emptySet()))
        assertNull(doneAll.next(emptySet()))
        assertTrue(doneAll.pending(emptySet()).isEmpty())
        assertEquals(2, base.copy(skipped = setOf("b")).finishedCount(setOf("a")))
    }

    @Test fun pathEntriesRouteReviewFixAndPractice() {
        val list = listOf(lesson("r"), lesson("f"), lesson("p"), lesson("n"))
        val progress = CourseProgress()
            .update(list[1], CourseAttempt(1, evidence = Evidence(unresolved = Difficulty.LEFT)))
            .update(list[2], CourseAttempt(1, evidence = Evidence(manual = SkillState.LEARNING)))
        val review = ReviewProgress(records = mapOf("r" to ReviewRecord(1, 3)))
        val path = checkNotNull(buildTodayPath(list, progress, review, 4, limit = 4))
        val byId = path.tasks.associateBy { it.id }
        assertEquals(PathEntry.REVIEW, pathEntry(checkNotNull(byId["r"]), due = true))
        assertEquals(PathEntry.LESSON, pathEntry(checkNotNull(byId["r"]), due = false))
        assertEquals(PathEntry.PRACTICE, pathEntry(checkNotNull(byId["f"]), due = false))
        assertEquals(PathEntry.PRACTICE, pathEntry(checkNotNull(byId["p"]), due = false))
        assertEquals(PathEntry.LESSON, pathEntry(checkNotNull(byId["n"]), due = false))
    }

    @Test fun newDayRebuildDropsPauseAndSkip() {
        val base = checkNotNull(buildTodayPath(lessons, CourseProgress(), ReviewProgress(), 5))
        val stored = base.skip(emptySet()).togglePause().state()
        val nextDay = checkNotNull(buildTodayPath(lessons, CourseProgress(), ReviewProgress(), 6))
        val restored = restoreTodayPath(nextDay, stored)
        assertEquals(nextDay, restored)
        assertTrue(!restored.paused && restored.skipped.isEmpty())
        assertEquals("a", restored.next(emptySet())?.id)
    }
}
