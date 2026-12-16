package com.algorithmmirror.experiment

internal const val RecentOperationLimit = 6

internal enum class VerificationKind { ENTER_LOOP, COMPARISON }

internal data class VerificationTask(
    val id: String,
    val title: String,
    val prompt: String,
    val kind: VerificationKind,
    val values: List<Int>,
    val target: Int,
    val options: Map<String, String>,
    val hypotheses: Map<String, String>,
) {
    val answer: String
        get() {
            val trace = binarySearch(values, target, LoopCondition.INCLUSIVE)
            return when (kind) {
                VerificationKind.ENTER_LOOP -> {
                    val interval = trace.frames.first { it.action == Action.CHECK_INTERVAL }
                    if (trace.condition.keepsSearching(interval.left, interval.right)) "compare" else "stop"
                }
                VerificationKind.COMPARISON -> checkNotNull(
                    trace.frames.first { it.action == Action.COMPARE }.correctPrediction,
                ).name.lowercase()
            }
        }
}

internal enum class VerificationCause(val code: String, val label: String) {
    BOUNDARY("boundary_condition", "闭区间边界条件需要核对"),
    DIRECTION("comparison_direction", "比较后的区间方向需要核对"),
    SLIP("possible_slip", "这次选择可能是偶发操作"),
}

internal fun verificationClues(
    tasks: List<VerificationTask>,
    attempts: List<PredictionAttempt>,
    failedSingletonTest: Boolean,
    answers: Map<String, String>,
): List<VerificationCause> {
    val incorrectAnswers = tasks.filter { task -> answers[task.id]?.let { it != task.answer } == true }
    val incorrectOperation = attempts.takeLast(RecentOperationLimit).any { !it.correct }
    return buildList {
        if (failedSingletonTest || incorrectAnswers.any { it.kind == VerificationKind.ENTER_LOOP }) {
            add(VerificationCause.BOUNDARY)
        }
        if (incorrectOperation || incorrectAnswers.any { it.kind == VerificationKind.COMPARISON }) {
            add(VerificationCause.DIRECTION)
        }
        if (incorrectOperation) add(VerificationCause.SLIP)
    }
}

internal fun nextVerificationTask(
    tasks: List<VerificationTask>,
    answers: Map<String, String>,
    clues: List<VerificationCause>,
): VerificationTask? = tasks.filter { it.id !in answers }.maxByOrNull { task ->
    clues.map { task.hypotheses.getValue(it.code) }.toSet().size
}
