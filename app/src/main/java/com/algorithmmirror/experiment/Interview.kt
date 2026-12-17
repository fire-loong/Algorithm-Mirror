package com.algorithmmirror.experiment

internal const val InterviewAnswerLimit = 600

internal enum class InterviewStage(val id: String, val title: String) {
    UNDERSTAND("understand", "理解题意"),
    APPROACH("approach", "提出方案"),
    BOUNDARY("boundary", "测试边界"),
    COMPLEXITY("complexity", "复杂度说明"),
}

internal data class InterviewPrompt(val prompt: String, val followUps: Map<String, String>)
internal data class FollowUpRecord(val questionId: String, val reply: String?)
internal data class InterviewStageRecord(val answer: String, val followUp: FollowUpRecord? = null)

internal data class InterviewBoundaryRun(
    val condition: LoopCondition,
    val passed: Int,
    val total: Int,
    val expected: Int,
    val actual: Int,
) {
    val summary: String get() = "通过 $passed/$total 项 · [5]，目标 5 · 参考 $expected，实际 $actual"
}

internal fun runInterviewBoundaryTests(condition: LoopCondition): InterviewBoundaryRun {
    val results = evaluateExamples(condition)
    val singleton = results.first { it.example == BinaryExample.SINGLE_HIT }
    return InterviewBoundaryRun(condition, results.count { it.passed }, results.size, singleton.expected, singleton.actual)
}

internal data class InterviewDraft(
    val stages: Map<InterviewStage, InterviewStageRecord> = emptyMap(),
    val boundaryRun: InterviewBoundaryRun? = null,
) {
    val nextStage: InterviewStage? get() = InterviewStage.entries.firstOrNull { stages[it]?.followUp == null }

    fun saveAnswer(stage: InterviewStage, text: String): InterviewDraft {
        val answer = checkedReply(text)
        if (stages[stage]?.answer == answer) return this
        return copy(stages = stages + (stage to InterviewStageRecord(answer)))
    }

    fun saveFollowUp(
        stage: InterviewStage,
        questionId: String,
        reply: String?,
        prompts: Map<InterviewStage, InterviewPrompt>,
    ): InterviewDraft {
        require(questionId in prompts.getValue(stage).followUps)
        val current = requireNotNull(stages[stage])
        val followUp = FollowUpRecord(questionId, reply?.let(::checkedReply))
        return copy(stages = stages + (stage to current.copy(followUp = followUp)))
    }
}

private fun checkedReply(value: String): String = value.trim().also {
    require(it.isNotEmpty() && it.length <= InterviewAnswerLimit) { "回答长度须为 1 至 $InterviewAnswerLimit 字" }
}

internal fun localFollowUp(stage: InterviewStage, answer: String, run: InterviewBoundaryRun?): String = when (stage) {
    InterviewStage.UNDERSTAND ->
        if ("-1" in answer || "−1" in answer) "why_sorted" else "missing_target"
    InterviewStage.APPROACH ->
        if ("闭区间" in answer || "<=" in answer || "≤" in answer) "mid_exclusion" else "singleton_condition"
    InterviewStage.BOUNDARY ->
        if (run != null && run.actual != run.expected) "trace_singleton" else "missing_boundary"
    InterviewStage.COMPLEXITY ->
        if ("log" in answer.lowercase() || "对数" in answer) "explain_halving" else "worst_case"
}

internal data class InterviewFeedback(
    val stage: InterviewStage,
    val answer: String,
    val followUp: String?,
    val review: String,
)

internal fun interviewFeedback(
    draft: InterviewDraft, prompts: Map<InterviewStage, InterviewPrompt>,
): List<InterviewFeedback> = InterviewStage.entries.mapNotNull { stage ->
    val record = draft.stages[stage] ?: return@mapNotNull null
    val options = prompts.getValue(stage).followUps
    val followUp = record.followUp?.let { saved ->
        options[saved.questionId]?.let { question -> "$question\n${saved.reply ?: "已跳过"}" }
    }
    val review = options.getValue(localFollowUp(stage, record.answer, draft.boundaryRun))
    InterviewFeedback(stage, record.answer, followUp, review)
}
