package com.algorithmmirror.experiment

import org.junit.Assert.*
import org.junit.Test

class PracticeTest {
    private fun lesson(id: String) = CourseLesson(id, 1, id, CourseTopic.ARRAY, "", emptyList(), 2, "",
        CourseInteraction.LOWER_BOUND, CourseCheck("", emptyList(), ""), "", "", "reviewed")

    @Test fun suggestionsAreLocalExplainableAndOptional() {
        val a = lesson("a")
        val b = lesson("b")
        val list = listOf(a,b)
        val blank = CourseProgress()
        val review = ReviewProgress()
        assertEquals(a, recommend(list, blank, review, 30)?.lesson)
        val stats = Evidence().miss(Difficulty.LEFT).miss(Difficulty.LEFT)
        val p = blank.update(b, CourseAttempt(1, evidence = stats))
        assertEquals(b, recommend(list,p,review,30)?.lesson)
        assertTrue(recommend(list,p,review,30)!!.reason.contains("2 次"))
        assertNull(recommend(list,p,review.copy(suggestionsEnabled = false),30))
        assertEquals(1, stats.solved(Difficulty.LEFT).corrections)
        assertEquals(a, recommend(list,p.update(b,CourseAttempt(1,evidence=stats.copy(manual=SkillState.MASTERED))),review,30)?.lesson)
        val wrong = review.rate(a, "wrong", ReviewRating.MASTERED, 29)
        assertEquals(SkillState.REVIEW, skillState(a,p,wrong,30))
        assertTrue(recommend(list,p,wrong,30)!!.due)
        assertEquals(SkillState.MASTERED, skillState(a, blank, review.rate(a,a.answerId,ReviewRating.MASTERED,29),30))
    }

    @Test fun generatedQuestionsHaveOneValidChoice() {
        CourseInteraction.entries.forEach { kind ->
            for (seed in 0..24) practiceVariant(kind, seed)?.let { q ->
                assertEquals(1, q.options.count { it == q.answer })
            }
        }
    }
}
