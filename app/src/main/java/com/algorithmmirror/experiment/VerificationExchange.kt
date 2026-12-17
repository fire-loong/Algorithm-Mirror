package com.algorithmmirror.experiment

import android.content.res.AssetManager
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

internal data class DiagnosisEvidence(val id: String, val text: String)

internal data class DiagnosisCause(val label: String, val verification: String, val refs: List<String>)

internal data class ModelDiagnosis(
    val status: String,
    val facts: List<DiagnosisEvidence>,
    val causes: List<DiagnosisCause>,
    val nextQuestionId: String?,
)

internal fun loadVerificationTasks(assets: AssetManager): List<VerificationTask> {
    val data = assets.open("binary-verification-tasks.json").bufferedReader().use { JSONArray(it.readText()) }
    return List(data.length()) { index ->
        val item = data.getJSONObject(index)
        val values = item.getJSONArray("values")
        VerificationTask(
            id = item.getString("id"),
            title = item.getString("title"),
            prompt = item.getString("prompt"),
            kind = VerificationKind.valueOf(item.getString("kind").uppercase()),
            values = List(values.length()) { values.getInt(it) },
            target = item.getInt("target"),
            options = item.getJSONObject("options").stringMap(),
            hypotheses = item.getJSONObject("hypotheses").stringMap(),
        )
    }
}

internal fun verificationRequest(
    trace: BinaryTrace,
    attempts: List<PredictionAttempt>,
    testedCondition: LoopCondition?,
    answers: Map<String, String>,
): JSONObject = JSONObject()
    .put("values", JSONArray(trace.values))
    .put("target", trace.target)
    .put("condition", trace.condition.name.lowercase())
    .put("operations", JSONArray(attempts.takeLast(RecentOperationLimit).map { attempt ->
        JSONObject().put("step", attempt.step).put("choice", attempt.selection.name.lowercase())
    }))
    .put("tested_condition", testedCondition?.name?.lowercase() ?: JSONObject.NULL)
    .put("answers", JSONObject(answers))
    .put("use_model", true)

internal fun requestDiagnosis(payload: JSONObject): ModelDiagnosis {
    val result = postLocalJson("/diagnosis", payload)
    return ModelDiagnosis(
        status = result.getString("model_status"),
        facts = result.getJSONArray("observed_facts").objects {
            DiagnosisEvidence(it.getString("id"), it.getString("text"))
        },
        causes = result.getJSONArray("candidate_causes").objects { item ->
            val refs = item.getJSONArray("evidence_refs")
            DiagnosisCause(
                item.getString("label"),
                item.getString("verification"),
                List(refs.length()) { refs.getString(it) },
            )
        },
        nextQuestionId = result.optJSONObject("next_question")?.getString("id"),
    )
}

internal fun postLocalJson(path: String, payload: JSONObject): JSONObject {
    val connection = URL("http://127.0.0.1:8000$path").openConnection() as HttpURLConnection
    try {
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 2_500
        connection.readTimeout = 12_000
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        val request = payload.toString().toByteArray(Charsets.UTF_8)
        connection.setFixedLengthStreamingMode(request.size)
        connection.outputStream.use { it.write(request) }
        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
            throw IOException("诊断服务响应异常")
        }
        val text = connection.inputStream.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                if (output.size() + count > 65_536) throw IOException("诊断结果过大")
                output.write(buffer, 0, count)
            }
            output.toString(Charsets.UTF_8.name())
        }
        return JSONObject(text)
    } finally {
        connection.disconnect()
    }
}

private fun JSONObject.stringMap(): Map<String, String> = keys().asSequence().associateWith(::getString)

private fun <T> JSONArray.objects(read: (JSONObject) -> T): List<T> =
    List(length()) { read(getJSONObject(it)) }
