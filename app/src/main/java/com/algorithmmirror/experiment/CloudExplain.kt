package com.algorithmmirror.experiment

internal data class ExplainDraft(
    val lessonId: String,
    val step: Int,
    val state: String,
    val chosen: String,
    val answer: String,
    val cause: String,
)

/** 只把课程内已有的确定性事实交给云端改写，不传学习记录或个人数据。 */
internal fun explanationDraft(lesson: CourseLesson, attempt: CourseAttempt): ExplainDraft {
    val chosen = lesson.check.options.firstOrNull { it.id == attempt.answer }?.label ?: attempt.answer.orEmpty()
    val correct = lesson.check.options.firstOrNull { it.id == lesson.answerId }?.label ?: lesson.answerId
    val cause = if (attempt.answer == lesson.answerId) "已答对，仍需巩固" else "所选与参考不一致"
    val state = "课程《${lesson.title}》检查题：${lesson.check.prompt}参考依据：${lesson.check.basis}"
        .replace(Regex("\\s+"), " ").take(400)
    return ExplainDraft(
        lessonId = lesson.id,
        step = (attempt.traceStep + 1).coerceIn(1, 200),
        state = state,
        chosen = chosen.take(120),
        answer = correct.take(120),
        cause = cause,
    )
}
