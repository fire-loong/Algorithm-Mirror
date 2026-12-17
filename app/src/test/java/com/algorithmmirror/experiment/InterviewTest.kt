package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class InterviewTest {
    private val prompts = mapOf(
        InterviewStage.UNDERSTAND to InterviewPrompt("", mapOf(
            "missing_target" to "目标缺失时返回什么？", "why_sorted" to "为何要排序？",
        )),
        InterviewStage.APPROACH to InterviewPrompt("", mapOf(
            "singleton_condition" to "单元素需要比较吗？", "mid_exclusion" to "为何排除中点？",
        )),
        InterviewStage.BOUNDARY to InterviewPrompt("", mapOf(
            "trace_singleton" to "检查失败轨迹", "missing_boundary" to "补充未命中用例",
        )),
        InterviewStage.COMPLEXITY to InterviewPrompt("", mapOf(
            "explain_halving" to "解释减半", "worst_case" to "解释最坏情况",
        )),
    )

    @Test
    fun skipAdvancesAndEditingInvalidatesOnlyTheRelevantFollowUp() {
        val step = InterviewStage.UNDERSTAND
        val answer = InterviewDraft().saveAnswer(step, "目标缺失时返回 -1")
        assertEquals(step, answer.nextStage)
        val skipped = answer.saveFollowUp(step, "why_sorted", null, prompts)
        assertNotNull(skipped.stages.getValue(step).followUp)
        assertEquals(InterviewStage.APPROACH, skipped.nextStage)
        assertEquals(skipped, skipped.saveAnswer(step, "  目标缺失时返回 -1 "))
        val changed = skipped.saveAnswer(step, "目标缺失时返回 -1，命中返回下标")
        assertNull(changed.stages.getValue(step).followUp)
        assertEquals(step, changed.nextStage)
    }

    @Test
    fun evidenceReflectsRealTestsAndKeepsWrittenAnswers() {
        val faulty = runInterviewBoundaryTests(LoopCondition.STRICT)
        val fixed = runInterviewBoundaryTests(LoopCondition.INCLUSIVE)
        assertEquals(4, faulty.passed)
        assertEquals(-1, faulty.actual)
        assertEquals(7, fixed.passed)
        assertEquals(0, fixed.actual)
        val step = InterviewStage.BOUNDARY
        val recorded = InterviewDraft(boundaryRun = faulty).saveAnswer(step, "空数组应返回 -1")
            .saveFollowUp(step, "trace_singleton", "闭区间应比较最后一个元素", prompts)
        val reviewed = interviewFeedback(recorded, prompts).single()
        assertEquals(step, reviewed.stage)
        assertEquals("空数组应返回 -1", reviewed.answer)
        assertEquals("检查失败轨迹\n闭区间应比较最后一个元素", reviewed.followUp)
        assertEquals("检查失败轨迹", reviewed.review)
        assertEquals("missing_boundary", localFollowUp(step, "", fixed))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOutOfStageFollowUp() {
        InterviewDraft().saveAnswer(InterviewStage.UNDERSTAND, "示例")
            .saveFollowUp(InterviewStage.UNDERSTAND, "trace_singleton", null, prompts)
    }
}
