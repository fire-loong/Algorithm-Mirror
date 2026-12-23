package com.algorithmmirror.experiment

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal class LearningStore(context: Context) {
    private val preferences = context.getSharedPreferences("learning_records", Context.MODE_PRIVATE)
    private val verificationTasks by lazy { loadVerificationTasks(context.assets) }

    fun problemDraft(): String? = preferences.getString("confirmed_problem", null)
        ?.takeIf { problemTextError(it) == null }

    fun saveProblemDraft(text: String) {
        require(problemTextError(text) == null)
        preferences.edit().putString("confirmed_problem", text).apply()
    }

    fun clearProblemDraft() {
        preferences.edit().remove("confirmed_problem").apply()
    }

    fun trainingAnswers(): Map<String, String> {
        val answers = readObject("training") ?: return emptyMap()
        return checkedTrainingAnswers(answers.keys().asSequence().mapNotNull { id ->
            (answers.opt(id) as? String)?.let { id to it }
        }.toMap())
    }

    fun saveTraining(answers: Map<String, String>) {
        preferences.edit().putString("training", JSONObject(answers).toString()).apply()
    }

    fun course(lessons: List<CourseLesson>): CourseProgress {
        val saved = readObject("courses") ?: return CourseProgress()
        val records = saved.optJSONObject("attempts") ?: return CourseProgress()
        val attempts = lessons.mapNotNull { lesson ->
            val record = records.optJSONObject(lesson.id) ?: return@mapNotNull null
            if (record.opt("version") != lesson.version) return@mapNotNull null
            val explored = record.optJSONArray("explored") ?: JSONArray()
            lesson.id to CourseAttempt(
                lesson.version,
                (0 until explored.length()).mapNotNull { explored.opt(it) as? String }.toSet(),
                record.opt("operation") as? String,
                record.opt("answer") as? String,
                record.optInt("trace_step"),
                record.optInt("heap_input", -1),
                record.opt("prediction") as? Int,
                record.opt("variant") as? Int,
                record.optInt("first_node", 3),
                record.optInt("second_node", 4),
                record.optJSONArray("taps")?.let { items ->
                    if (items.length() > 32) emptyList() else List(items.length()) { items.optInt(it, Int.MAX_VALUE) }
                }.orEmpty(),
                record.optJSONObject("evidence")?.let { data ->
                    val wrong = Difficulty.entries.mapNotNull { kind ->
                        data.optInt(kind.name).takeIf { it in 1..9999 }?.let { kind to it }
                    }.toMap()
                    Evidence(wrong, data.optInt("hints").coerceIn(0,9999), data.optInt("corrections").coerceIn(0,9999),
                        SkillState.entries.firstOrNull { it.name == data.opt("manual") && it != SkillState.NEW },
                        wrong.keys.firstOrNull { it.name == data.opt("unresolved") })
                } ?: Evidence(),
                record.optInt("practice_seed", 0),
                record.optInt("practice_solved", 0),
                record.optInt("practice_step", 0),
            ).checked(lesson)
        }.toMap()
        return CourseProgress((saved.opt("last") as? String)?.takeIf { it in attempts }, attempts)
    }

    fun saveCourse(progress: CourseProgress) {
        preferences.edit().putString("courses", encodeCourse(progress)).apply()
    }

    private fun encodeCourse(progress: CourseProgress): String {
        val records = JSONObject()
        progress.attempts.forEach { (id, attempt) ->
            records.put(id, JSONObject()
                .put("version", attempt.version)
                .put("explored", JSONArray(attempt.explored))
                .put("operation", attempt.operation)
                .put("answer", attempt.answer)
                .put("heap_input", attempt.heapInput.takeUnless { it == -1 })
                .put("prediction", attempt.prediction)
                .put("variant", attempt.variant)
                .put("first_node", attempt.firstNode.takeUnless { it == 3 })
                .put("second_node", attempt.secondNode.takeUnless { it == 4 })
                .put("evidence", attempt.evidence.takeUnless { it == Evidence() }?.let { stats ->
                    JSONObject().apply {
                        stats.wrong.forEach { (kind, count) -> put(kind.name, count) }
                        put("hints", stats.hints)
                        put("corrections", stats.corrections)
                        put("manual", stats.manual?.name)
                        put("unresolved", stats.unresolved?.name)
                    }
                })
                .put("taps", attempt.taps.takeIf { it.isNotEmpty() }?.let { JSONArray(it) })
                .put("practice_seed", attempt.practiceSeed.takeUnless { it == 0 })
                .put("practice_solved", attempt.practiceSolved.takeUnless { it == 0 })
                .put("practice_step", attempt.practiceStep.takeUnless { it == 0 })
                .put("trace_step", attempt.traceStep))
        }
        return JSONObject().put("last", progress.lastLessonId).put("attempts", records).toString()
    }

    fun pathState(): PathState? {
        val saved = readObject("today_path") ?: return null
        val day = saved.opt("day") as? Int ?: return null
        val ids = saved.optJSONArray("ids") ?: return null
        val lessons = List(ids.length()) { ids.optString(it) }.filter { it.isNotBlank() }
        if (lessons.isEmpty() || lessons.size > 8) return null
        val skipped = saved.optJSONArray("skipped")?.let { items ->
            List(items.length()) { items.optString(it) }
        }.orEmpty().toSet()
        return PathState(day, lessons, saved.optInt("current", 0), saved.optBoolean("paused"), skipped)
    }

    fun savePath(state: PathState) {
        preferences.edit().putString("today_path", JSONObject()
            .put("day", state.day)
            .put("ids", JSONArray(state.ids))
            .put("current", state.current)
            .put("paused", state.paused)
            .put("skipped", JSONArray(state.skipped.toList()))
            .toString()).apply()
    }

    fun clearPath() {
        preferences.edit().remove("today_path").apply()
    }

    fun clearCourse() {
        preferences.edit().remove("courses").apply()
    }

    fun review(lessons: List<CourseLesson>): ReviewProgress? {
        if (!preferences.contains("review")) return null
        val saved = readObject("review") ?: return ReviewProgress()
        val records = saved.optJSONObject("records")
        val valid = lessons.mapNotNull { lesson ->
            val record = records?.optJSONObject(lesson.id) ?: return@mapNotNull null
            if (record.opt("version") != lesson.version) return@mapNotNull null
            val dueDay = record.opt("due_day") as? Int ?: return@mapNotNull null
            val rating = ReviewRating.entries.firstOrNull { it.name == record.opt("rating") }
            lesson.id to ReviewRecord(lesson.version, dueDay, rating, record.opt("correct") as? Boolean)
        }.toMap()
        return ReviewProgress(saved.optBoolean("suggestions", true), valid)
    }

    fun saveReview(progress: ReviewProgress) {
        preferences.edit().putString("review", encodeReview(progress)).apply()
    }

    fun reminder(): ReviewReminder = ReviewReminder(
        preferences.getBoolean("review_reminder_enabled", false),
        preferences.getInt("review_reminder_pause", Int.MIN_VALUE).takeUnless { it == Int.MIN_VALUE },
    )

    fun saveReminder(reminder: ReviewReminder) {
        val edit = preferences.edit().putBoolean("review_reminder_enabled", reminder.enabled)
        val resume = reminder.pausedUntilDay
        if (resume == null) edit.remove("review_reminder_pause") else edit.putInt("review_reminder_pause", resume)
        edit.apply()
    }

    fun lastReviewNotification(): Int? =
        preferences.getInt("review_reminder_last", Int.MIN_VALUE).takeUnless { it == Int.MIN_VALUE }

    fun markReviewNotification(day: Int) {
        preferences.edit().putInt("review_reminder_last", day).apply()
    }

    fun saveCourseAnswer(course: CourseProgress, review: ReviewProgress) {
        preferences.edit().putString("courses", encodeCourse(course)).putString("review", encodeReview(review)).apply()
    }

    private fun encodeReview(progress: ReviewProgress): String {
        val records = JSONObject()
        progress.records.forEach { (id, record) ->
            records.put(id, JSONObject().put("version", record.version)
                .put("due_day", record.dueDay).put("rating", record.rating?.name).put("correct", record.correct))
        }
        return JSONObject().put("suggestions", progress.suggestionsEnabled).put("records", records).toString()
    }

    fun binary(): BinaryProgress {
        val saved = readObject("binary") ?: return BinaryProgress()
        val example = BinaryExample.entries.firstOrNull { it.name == saved.opt("example") } ?: return BinaryProgress()
        val condition = saved.loopCondition("condition") ?: return BinaryProgress()
        val attempts = saved.optJSONArray("attempts") ?: JSONArray()
        val selections = (0 until attempts.length()).mapNotNull { index ->
            val attempt = attempts.optJSONObject(index) ?: return@mapNotNull null
            val step = attempt.opt("step") as? Int ?: return@mapNotNull null
            val choice = Prediction.entries.firstOrNull { it.name == attempt.opt("choice") } ?: return@mapNotNull null
            step to choice
        }
        val answers = saved.optJSONObject("answers")
        return BinaryProgress(
            inTraining = saved.optBoolean("in_training"),
            example = example,
            condition = condition,
            replay = restoreBinaryReplay(example.trace(condition), saved.optInt("step"), selections),
            testedCondition = saved.loopCondition("tested_condition"),
            answers = if (answers == null || answers.length() == 0) emptyMap() else verificationTasks.mapNotNull { task ->
                val choice = answers.opt(task.id) as? String ?: return@mapNotNull null
                if (choice in task.options) task.id to choice else null
            }.toMap(),
        )
    }

    fun saveBinary(progress: BinaryProgress) {
        val attempts = JSONArray()
        progress.replay.attempts.forEach { attempt ->
            attempts.put(JSONObject().put("step", attempt.step).put("choice", attempt.selection.name))
        }
        val saved = JSONObject()
            .put("in_training", progress.inTraining)
            .put("example", progress.example.name)
            .put("condition", progress.condition.name)
            .put("step", progress.replay.step)
            .put("attempts", attempts)
            .put("tested_condition", progress.testedCondition?.name ?: JSONObject.NULL)
            .put("answers", JSONObject(progress.answers))
        preferences.edit().putString("binary", saved.toString()).apply()
    }

    fun interview(): InterviewDraft {
        val saved = readObject("interview") ?: return InterviewDraft()
        val stages = saved.optJSONObject("stages")
        val records = InterviewStage.entries.mapNotNull { stage ->
            val record = stages?.optJSONObject(stage.id) ?: return@mapNotNull null
            val answer = record.reply("answer") ?: return@mapNotNull null
            val detail = record.optJSONObject("follow_up")
            val id = detail?.opt("question_id") as? String
            val followUp = if (id.isNullOrBlank() || !detail.has("reply")) {
                null
            } else if (detail.isNull("reply")) {
                FollowUpRecord(id, null)
            } else {
                detail.reply("reply")?.let { FollowUpRecord(id, it) }
            }
            stage to InterviewStageRecord(answer, followUp)
        }.toMap()
        return InterviewDraft(records, saved.optJSONObject("boundary_run")?.boundaryRun())
    }

    fun saveInterview(draft: InterviewDraft) {
        val stages = JSONObject()
        draft.stages.forEach { (stage, record) ->
            val saved = JSONObject().put("answer", record.answer)
            record.followUp?.let { followUp ->
                saved.put("follow_up", JSONObject()
                    .put("question_id", followUp.questionId)
                    .put("reply", followUp.reply ?: JSONObject.NULL),
                )
            }
            stages.put(stage.id, saved)
        }
        val data = JSONObject().put("stages", stages)
        draft.boundaryRun?.let { run ->
            data.put("boundary_run", JSONObject()
                .put("condition", run.condition.name)
                .put("passed", run.passed)
                .put("total", run.total)
                .put("expected", run.expected)
                .put("actual", run.actual),
            )
        }
        preferences.edit().putString("interview", data.toString()).apply()
    }

    fun clear() {
        preferences.edit().clear().apply()
    }

    private fun readObject(key: String): JSONObject? = try {
        preferences.getString(key, null)?.let(::JSONObject)
    } catch (_: JSONException) {
        null
    }

    private fun JSONObject.reply(key: String): String? =
        (opt(key) as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= InterviewAnswerLimit }

    private fun JSONObject.loopCondition(key: String): LoopCondition? =
        LoopCondition.entries.firstOrNull { it.name == opt(key) }

    private fun JSONObject.boundaryRun(): InterviewBoundaryRun? {
        val mode = loopCondition("condition") ?: return null
        val passed = opt("passed") as? Int ?: return null
        val total = opt("total") as? Int ?: return null
        val expected = opt("expected") as? Int ?: return null
        val actual = opt("actual") as? Int ?: return null
        return InterviewBoundaryRun(mode, passed, total, expected, actual).takeIf {
            total > 0 && passed in 0..total
        }
    }
}
