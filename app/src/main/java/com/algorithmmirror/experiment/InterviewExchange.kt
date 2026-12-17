package com.algorithmmirror.experiment

import android.content.res.AssetManager
import org.json.JSONArray
import org.json.JSONObject

internal fun loadInterviewPrompts(assets: AssetManager): Map<InterviewStage, InterviewPrompt> {
    val content = assets.open("interview-questions.json").bufferedReader().use { JSONArray(it.readText()) }
    return List(content.length()) { index ->
        val item = content.getJSONObject(index)
        val id = item.getString("id")
        val followUps = item.getJSONObject("follow_ups")
        InterviewStage.entries.first { it.id == id } to InterviewPrompt(
            item.getString("prompt"),
            followUps.keys().asSequence().associateWith { followUps.getString(it) },
        )
    }.toMap()
}

internal data class FollowUpSuggestion(val questionId: String, val modelStatus: String)

internal fun requestFollowUp(stage: InterviewStage, localQuestion: String): FollowUpSuggestion {
    val payload = JSONObject().put("stage", stage.id).put("local_question", localQuestion)
    val result = postLocalJson("/interview-followup", payload)
    return FollowUpSuggestion(result.getString("question_id"), result.getString("model_status"))
}
