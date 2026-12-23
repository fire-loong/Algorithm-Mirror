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

    @Test fun everyCourseHasAtLeastTwoDeterministicPractices() {
        CourseInteraction.entries.forEach { kind ->
            val variants = (0..15).map { seed -> checkNotNull(practiceVariant(kind, seed)) { "$kind 缺少微练习" } }
            assertTrue("$kind 至少需要两种变式", variants.map { it.prompt }.distinct().size >= 2)
            variants.forEach { q ->
                assertEquals("$kind 选项重复", q.options.size, q.options.distinct().size)
                assertEquals("$kind 答案不唯一", 1, q.options.count { it == q.answer })
                assertTrue("$kind 缺少讲解依据", q.basis.isNotBlank())
            }
            for (seed in 0..15) {
                assertEquals(practiceVariant(kind, seed), practiceVariant(kind, seed))
            }
        }
    }

    @Test fun prefixPracticeMatchesIndependentRangeSum() {
        for (seed in 0..19) {
            val case = prefixPracticeCase(seed)
            assertTrue(case.left in 0..case.right && case.right <= case.values.size)
            val expected = case.values.subList(case.left, case.right).sum()
            val question = checkNotNull(practiceVariant(CourseInteraction.PREFIX_SUM, seed))
            val answer = if (seed % 2 == 0) expected.toString() else (case.right - case.left).toString()
            assertEquals(answer, question.answer)
            assertTrue(question.options.contains(answer))
        }
    }

    @Test fun differencePracticeMatchesIndependentUpdate() {
        for (seed in 0..19) {
            val case = differencePracticeCase(seed)
            assertTrue(case.left in 0..case.right && case.right <= case.values.size)
            val updated = case.values.mapIndexed { index, value ->
                if (index in case.left until case.right) value + case.delta else value
            }
            val restored = restore(differences(case.values).let { diff ->
                diff.toMutableList().also {
                    it[case.left] += case.delta
                    it[case.right] -= case.delta
                }
            }, case.values.size)
            assertEquals(updated, restored)
            val question = checkNotNull(practiceVariant(CourseInteraction.DIFFERENCE_ARRAY, seed))
            val answer = if (seed % 2 == 0) updated[case.right - 1].toString()
            else "diff[${case.left}] 与 diff[${case.right}]"
            assertEquals(answer, question.answer)
            assertTrue(question.options.contains(answer))
        }
    }

    @Test fun practiceStateIsClampedWhenRestored() {
        val course = lesson("practice")
        val stored = CourseAttempt(1, practiceSeed = 12, practiceSolved = 3)
        assertEquals(stored, stored.checked(course))
        val invalid = CourseAttempt(1, practiceSeed = -1, practiceSolved = 100_000).checked(course)
        assertEquals(0, invalid.practiceSeed)
        assertEquals(9999, invalid.practiceSolved)
        val stepped = CourseAttempt(1, practiceSeed = 2, practiceStep = 5)
        assertEquals(stepped, stepped.checked(course))
        assertEquals(0, CourseAttempt(1, practiceStep = -2).checked(course).practiceStep)
        assertEquals(9999, CourseAttempt(1, practiceStep = 100_000).checked(course).practiceStep)
    }
}
