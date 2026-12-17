package com.algorithmmirror.experiment

import android.content.Context
import org.json.JSONException
import org.json.JSONObject

internal class LearningStore(context: Context) {
    private val preferences = context.getSharedPreferences("learning_records", Context.MODE_PRIVATE)

    fun trainingAnswers(): Map<String, String> {
        val answers = readObject("training") ?: return emptyMap()
        return checkedTrainingAnswers(answers.keys().asSequence().mapNotNull { id ->
            (answers.opt(id) as? String)?.let { id to it }
        }.toMap())
    }

    fun saveTraining(answers: Map<String, String>) {
        preferences.edit().putString("training", JSONObject(answers).toString()).apply()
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

    private fun JSONObject.boundaryRun(): InterviewBoundaryRun? {
        val mode = LoopCondition.entries.firstOrNull { it.name == opt("condition") } ?: return null
        val passed = opt("passed") as? Int ?: return null
        val total = opt("total") as? Int ?: return null
        val expected = opt("expected") as? Int ?: return null
        val actual = opt("actual") as? Int ?: return null
        return InterviewBoundaryRun(mode, passed, total, expected, actual).takeIf {
            total > 0 && passed in 0..total
        }
    }
}
