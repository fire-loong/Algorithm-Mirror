package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudExplainTest {
    @Test
    fun draftUsesOnlyLessonFactsAndTheChosenOption() {
        val lesson = CourseLesson(
            id = "binary-boundary", version = 1, title = "二分边界", topic = CourseTopic.ARRAY,
            objective = "判断单元素", prerequisites = emptyList(), estimatedMinutes = 2,
            explanation = "说明", interaction = CourseInteraction.BINARY_BOUNDARY,
            check = CourseCheck(
                "在 [5] 中查找 5 会返回什么？",
                listOf(TrainingChoice("0", "返回 0"), TrainingChoice("-1", "返回 -1")),
                "闭区间会比较唯一位置。",
            ),
            source = "测试", license = "测试", reviewStatus = "reviewed",
        )
        val attempt = CourseAttempt(lesson.version, answer = "0", traceStep = 4)
        val draft = explanationDraft(lesson, attempt)
        assertEquals("binary-boundary", draft.lessonId)
        assertEquals(5, draft.step)
        assertEquals("返回 0", draft.chosen)
        assertEquals("返回 -1", draft.answer)
        assertEquals("所选与参考不一致", draft.cause)
        assertTrue(draft.state.contains("闭区间会比较唯一位置"))
        assertTrue(draft.state.length <= 400 && draft.chosen.length <= 120)
    }

    @Test
    fun draftCapsLongFieldsAndKeepsStepInServerRange() {
        val lesson = CourseLesson(
            id = "long", version = 1, title = "长题", topic = CourseTopic.ARRAY,
            objective = "", prerequisites = emptyList(), estimatedMinutes = 1,
            explanation = "", interaction = CourseInteraction.BINARY_BOUNDARY,
            check = CourseCheck("问".repeat(500), listOf(TrainingChoice("a", "选".repeat(200))), "依据"),
            source = "", license = "", reviewStatus = "reviewed",
        )
        val draft = explanationDraft(lesson, CourseAttempt(1, answer = lesson.answerId, traceStep = 999))
        assertEquals(200, draft.step)
        assertTrue(draft.state.length <= 400)
        assertTrue(draft.chosen.length <= 120)
        assertTrue(draft.answer.length <= 120)
        assertEquals("已答对，仍需巩固", draft.cause)
    }
}
