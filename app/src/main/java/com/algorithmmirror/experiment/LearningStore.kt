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

    fun clear() {
        preferences.edit().clear().apply()
    }

    private fun readObject(key: String): JSONObject? = try {
        preferences.getString(key, null)?.let(::JSONObject)
    } catch (_: JSONException) {
        null
    }
}
