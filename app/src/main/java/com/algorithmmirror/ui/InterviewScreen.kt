package com.algorithmmirror.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.algorithmmirror.BuildConfig
import com.algorithmmirror.experiment.InterviewAnswerLimit
import com.algorithmmirror.experiment.InterviewBoundaryRun
import com.algorithmmirror.experiment.InterviewDraft
import com.algorithmmirror.experiment.InterviewPrompt
import com.algorithmmirror.experiment.InterviewStage
import com.algorithmmirror.experiment.InterviewStageRecord
import com.algorithmmirror.experiment.LoopCondition
import com.algorithmmirror.experiment.interviewFeedback
import com.algorithmmirror.experiment.loadInterviewPrompts
import com.algorithmmirror.experiment.localFollowUp
import com.algorithmmirror.experiment.requestFollowUp
import com.algorithmmirror.experiment.runInterviewBoundaryTests
import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException

@Composable
internal fun InterviewScreen(draft: InterviewDraft, onDraft: (InterviewDraft) -> Unit, onBack: () -> Unit) {
    val assets = LocalContext.current.assets
    val prompts = remember(assets) { loadInterviewPrompts(assets) }
    val stages = InterviewStage.entries
    var position by rememberSaveable { mutableIntStateOf(draft.nextStage?.ordinal ?: stages.size) }
    val stage = stages.getOrNull(position)
    key(position) {
        LearningPage("模拟面试", "‹ 训练", onBack) {
            if (stage == null) {
                InterviewReview(draft, prompts) { position = it.ordinal }
            } else {
                val current = draft.stages[stage]
                InterviewStageCard(
                    stage = stage,
                    prompt = prompts.getValue(stage),
                    current = current,
                    boundaryRun = draft.boundaryRun,
                    onAnswer = { onDraft(draft.saveAnswer(stage, it)) },
                    onFollowUp = { id, reply -> onDraft(draft.saveFollowUp(stage, id, reply, prompts)) },
                    onTest = { onDraft(draft.copy(boundaryRun = runInterviewBoundaryTests(it))) },
                )
                WorkPanel {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { position -= 1 }, enabled = position > 0) { Text("上一阶段") }
                        Button(onClick = { position += 1 }, enabled = current?.followUp != null) {
                            Text(if (position == stages.lastIndex) "查看面试反馈" else "下一阶段")
                        }
                    }
                    if (draft.nextStage == null && position != stages.lastIndex) {
                        TextButton(onClick = { position = stages.size }) { Text("返回反馈") }
                    }
                }
            }
        }
    }
}

@Composable
private fun InterviewStageCard(
    stage: InterviewStage,
    prompt: InterviewPrompt,
    current: InterviewStageRecord?,
    boundaryRun: InterviewBoundaryRun?,
    onAnswer: (String) -> Unit,
    onFollowUp: (String, String?) -> Unit,
    onTest: (LoopCondition) -> Unit,
) {
    var editing by rememberSaveable(current?.answer) { mutableStateOf(current == null) }
    var answer by rememberSaveable(current?.answer) { mutableStateOf(current?.answer.orEmpty()) }
    WorkPanel {
        Text("第 ${stage.ordinal + 1} / 4 阶段", color = SecondaryText)
        Text(stage.title, style = MaterialTheme.typography.titleLarge)
        Text(prompt.prompt, modifier = Modifier.padding(vertical = 8.dp))
        if (editing) {
            ReplyField(answer, "文字作答") { answer = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onAnswer(answer)
                        editing = false
                    },
                    enabled = answer.isNotBlank(),
                ) { Text("保存回答") }
                if (current != null) {
                    TextButton(onClick = {
                        answer = current.answer
                        editing = false
                    }) { Text("取消修改") }
                }
            }
        } else if (current != null) {
            Text(current.answer, color = SecondaryText)
            TextButton(onClick = { editing = true }) { Text("修改本阶段回答") }
        }
    }
    if (stage == InterviewStage.BOUNDARY) {
        BoundaryRunCard(boundaryRun, onTest)
    }
    if (!editing && current != null) {
        InterviewFollowUp(stage, prompt, current, boundaryRun, onFollowUp)
    }
}

@Composable
private fun BoundaryRunCard(run: InterviewBoundaryRun?, onTest: (LoopCondition) -> Unit) {
    var condition by rememberSaveable { mutableStateOf(run?.condition ?: LoopCondition.STRICT) }
    WorkPanel {
        Text("边界测试证据", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LoopCondition.entries.forEach { option ->
                FilterChip(
                    selected = condition == option,
                    onClick = { condition = option },
                    label = { Text("left ${option.operator} right") },
                )
            }
        }
        Button(onClick = { onTest(condition) }) { Text("运行内置边界测试") }
        if (run != null) {
            Text("上次运行 · left ${run.condition.operator} right", modifier = Modifier.padding(top = 6.dp))
            Text(run.summary, color = if (run.passed == run.total) Mint else Amber)
        }
    }
}

@Composable
private fun InterviewFollowUp(
    stage: InterviewStage,
    prompt: InterviewPrompt,
    record: InterviewStageRecord,
    run: InterviewBoundaryRun?,
    onSave: (String, String?) -> Unit,
) {
    val local = localFollowUp(stage, record.answer, run)
    val existing = record.followUp?.takeIf { it.questionId in prompt.followUps }
    var suggestion by remember(record.answer, local) { mutableStateOf<String?>(null) }
    var message by remember(record.answer, local) { mutableStateOf<String?>(null) }
    var pending by remember(record.answer, local) { mutableStateOf(false) }
    val questionId = existing?.questionId ?: suggestion ?: local
    var editing by rememberSaveable(existing) { mutableStateOf(existing == null) }
    var reply by rememberSaveable(questionId, existing) { mutableStateOf(existing?.reply.orEmpty()) }
    val scope = rememberCoroutineScope()
    WorkPanel {
        Text("追问", style = MaterialTheme.typography.titleMedium)
        Text(prompt.followUps.getValue(questionId), modifier = Modifier.padding(vertical = 6.dp))
        if (existing == null && BuildConfig.DEBUG) {
            TextButton(
                enabled = !pending && reply.isBlank(),
                onClick = {
                    pending = true
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.IO) { requestFollowUp(stage, local) }
                            if (result.modelStatus == "used" && result.questionId in prompt.followUps && reply.isBlank()) {
                                suggestion = result.questionId
                                message = "已采用 AI 选出的预置追问。"
                            } else if (result.modelStatus == "timeout") {
                                message = "模型响应超时，已保留本地追问。"
                            } else {
                                message = "已保留本地追问。"
                            }
                        } catch (_: SocketTimeoutException) {
                            message = "本地服务响应超时，已保留本地追问。"
                        } catch (_: IOException) {
                            message = "本地服务暂不可用，已保留本地追问。"
                        } catch (_: JSONException) {
                            message = "已保留本地追问。"
                        } finally {
                            pending = false
                        }
                    }
                },
            ) { Text(if (pending) "正在选题" else "请求 AI 选择追问") }
            Text("仅向本地服务发送阶段和建议题号。", color = SecondaryText, style = MaterialTheme.typography.bodySmall)
            message?.let { Text(it, color = SecondaryText, style = MaterialTheme.typography.bodySmall) }
        }
        if (editing) {
            ReplyField(reply, "追问回答") { reply = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = reply.isNotBlank(), onClick = {
                    onSave(questionId, reply)
                    editing = false
                }) { Text("保存追问") }
                TextButton(onClick = {
                    onSave(questionId, null)
                    editing = false
                }) { Text("跳过追问") }
            }
        } else {
            Text(existing?.reply ?: "已跳过追问", color = SecondaryText)
            TextButton(onClick = { editing = true }) { Text("修改追问记录") }
        }
    }
}

@Composable
private fun ReplyField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= InterviewAnswerLimit) onChange(it) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
        label = { Text(label) },
        supportingText = { Text("${value.length}/$InterviewAnswerLimit") },
        minLines = 3,
        maxLines = 6,
    )
}

@Composable
private fun InterviewReview(
    draft: InterviewDraft,
    prompts: Map<InterviewStage, InterviewPrompt>,
    onEdit: (InterviewStage) -> Unit,
) {
    WorkPanel {
        Text("面试反馈", style = MaterialTheme.typography.titleLarge)
        Text("根据保存的作答和实际运行记录列出复核点。", color = SecondaryText)
    }
    interviewFeedback(draft, prompts).forEach { item ->
        WorkPanel {
            Text(item.stage.title, style = MaterialTheme.typography.titleMedium)
            Text("回答 · 第 ${item.stage.ordinal + 1} 步", color = Mint)
            Text(item.answer, color = SecondaryText)
            item.followUp?.let {
                Text("追问记录", color = Mint, modifier = Modifier.padding(top = 6.dp))
                Text(it, color = SecondaryText)
            }
            Text("建议复核 · ${item.review}", color = Amber, modifier = Modifier.padding(top = 6.dp))
            TextButton(onClick = { onEdit(item.stage) }) { Text("修改第 ${item.stage.ordinal + 1} 步记录") }
        }
    }
    WorkPanel {
        Text("执行证据 · 第 3 步", style = MaterialTheme.typography.titleMedium)
        val run = draft.boundaryRun
        if (run != null) {
            Text("left ${run.condition.operator} right · ${run.summary}", color = SecondaryText)
        } else {
            Text("尚无边界测试运行记录。", color = SecondaryText)
        }
        TextButton(onClick = { onEdit(InterviewStage.BOUNDARY) }) { Text("返回边界测试") }
    }
}
