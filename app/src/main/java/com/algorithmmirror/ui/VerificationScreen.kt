package com.algorithmmirror.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.algorithmmirror.BuildConfig
import com.algorithmmirror.experiment.BinaryExample
import com.algorithmmirror.experiment.BinaryTrace
import com.algorithmmirror.experiment.ExampleRun
import com.algorithmmirror.experiment.ModelDiagnosis
import com.algorithmmirror.experiment.PredictionAttempt
import com.algorithmmirror.experiment.RecentOperationLimit
import com.algorithmmirror.experiment.VerificationTask
import com.algorithmmirror.experiment.loadVerificationTasks
import com.algorithmmirror.experiment.nextVerificationTask
import com.algorithmmirror.experiment.requestDiagnosis
import com.algorithmmirror.experiment.verificationClues
import com.algorithmmirror.experiment.verificationRequest
import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException

@Composable
internal fun VerificationScreen(
    trace: BinaryTrace,
    attempts: List<PredictionAttempt>,
    testRun: ExampleRun?,
    answers: Map<String, String>,
    onAnswers: (Map<String, String>) -> Unit,
    onBack: () -> Unit,
) {
    val assets = LocalContext.current.assets
    val tasks = remember(assets) { loadVerificationTasks(assets) }
    val recent = attempts.takeLast(RecentOperationLimit)
    val singleton = testRun?.results?.firstOrNull { it.example == BinaryExample.SINGLE_HIT }
    val clues = verificationClues(tasks, recent, singleton?.passed == false, answers)
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var diagnosis by remember(trace, recent, testRun, answers) { mutableStateOf<ModelDiagnosis?>(null) }
    var onlineMessage by remember(trace, recent, testRun, answers) { mutableStateOf<String?>(null) }
    var loading by remember(trace, recent, testRun, answers) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val current = tasks.firstOrNull { it.id == editing }
        ?: tasks.firstOrNull { it.id == diagnosis?.nextQuestionId && it.id !in answers }
        ?: nextVerificationTask(tasks, answers, clues)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 740.dp).fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("‹ 实验") }
                Text("理解核对", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Column(
                Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WorkPanel {
                    Text("核对任务 · 已答 ${answers.size}/${tasks.size}", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    if (current == null) {
                        Text("已完成本组核对。仍可修改作答，理解结论待确认。", color = SecondaryText)
                    } else {
                        Question(current) { option ->
                            onAnswers(answers + (current.id to option))
                            editing = null
                            scope.launch { scroll.animateScrollTo(0) }
                        }
                    }
                }
                if (answers.isNotEmpty()) {
                    WorkPanel {
                        Text("已作答", style = MaterialTheme.typography.titleMedium)
                        tasks.forEach { task ->
                            val choice = answers[task.id] ?: return@forEach
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(task.title)
                                    val passed = choice == task.answer
                                    val message = if (passed) "作答正确 · ${task.options.getValue(choice)}"
                                    else "你的选择 · ${task.options.getValue(choice)}，参考 · ${task.options.getValue(task.answer)}"
                                    Text(
                                        message, color = if (passed) Mint else Amber,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                TextButton(onClick = {
                                    editing = task.id
                                    scope.launch { scroll.animateScrollTo(0) }
                                }) { Text("修改") }
                            }
                        }
                    }
                }
                WorkPanel {
                    Text("观察证据", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    if (singleton != null) {
                        Text(
                            "单元素测试 · 参考 ${singleton.expected}，实际 ${singleton.actual}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryText,
                        )
                    }
                    recent.forEach { attempt ->
                        Text(
                            "第 ${attempt.step + 1} 步 · ${predictionFeedback(attempt)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryText,
                        )
                    }
                    if (singleton == null && recent.isEmpty() && answers.isEmpty()) {
                        Text("当前没有操作或测试记录，可先做上方的基础题。", color = SecondaryText)
                    }
                    clues.forEach { clue ->
                        Text("待确认 · ${clue.label}", color = Amber, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (BuildConfig.DEBUG) {
                    WorkPanel {
                        Text("AI 核对建议", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "请求时向电脑上的本地服务发送当前记录。配置了模型时，服务只转发必要证据。",
                            color = SecondaryText, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                        Button(
                            enabled = !loading,
                            modifier = Modifier.heightIn(min = 48.dp),
                            onClick = {
                                loading = true
                                onlineMessage = null
                                val payload = verificationRequest(trace, recent, testRun?.condition, answers)
                                scope.launch {
                                    try {
                                        diagnosis = withContext(Dispatchers.IO) { requestDiagnosis(payload) }
                                    } catch (_: SocketTimeoutException) {
                                        onlineMessage = "本地诊断服务响应超时，可继续做内置题目。"
                                    } catch (_: IOException) {
                                        onlineMessage = "本地诊断服务暂不可用，可继续做内置题目。"
                                    } catch (_: JSONException) {
                                        onlineMessage = "暂时无法读取诊断结果，可继续做内置题目。"
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                        ) { Text(if (loading) "请求中" else "请求 AI 建议") }
                        onlineMessage?.let { Text(it, color = Amber, modifier = Modifier.padding(top = 6.dp)) }
                        diagnosis?.let { OnlineEvidence(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Question(task: VerificationTask, answer: (String) -> Unit) {
    Text(task.title, color = Mint, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Text(task.prompt, modifier = Modifier.padding(vertical = 6.dp))
    task.options.forEach { (key, label) ->
        OutlinedButton(
            onClick = { answer(key) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(label) }
    }
}

@Composable
private fun OnlineEvidence(diagnosis: ModelDiagnosis) {
    val summary = when (diagnosis.status) {
        "used" -> "AI 已排序，候选仍待确认。"
        "unconfigured" -> "服务端未配置模型，已使用本地规则。"
        "insufficient_evidence" -> "当前证据不足，可先作答或完成例题。"
        "timeout" -> "模型响应超时，已使用本地规则。"
        "refused" -> "模型未给出建议，已使用本地规则。"
        else -> "模型暂不可用，已使用本地规则。"
    }
    Text(summary, color = SecondaryText, modifier = Modifier.padding(vertical = 6.dp))
    val facts = diagnosis.facts.associateBy { it.id }
    diagnosis.causes.forEach { cause ->
        Text(cause.label, color = Amber, style = MaterialTheme.typography.titleSmall)
        Text(cause.verification, style = MaterialTheme.typography.bodySmall)
        cause.refs.mapNotNull(facts::get).forEach { fact ->
            Text(fact.text, color = SecondaryText, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(6.dp))
    }
}
