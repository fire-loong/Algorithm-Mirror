package com.algorithmmirror.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.algorithmmirror.cloud.CloudException
import com.algorithmmirror.cloud.CloudExplanation
import com.algorithmmirror.cloud.CloudGateway
import com.algorithmmirror.cloud.cloudExplainNotice
import com.algorithmmirror.experiment.CourseAttempt
import com.algorithmmirror.experiment.CourseLesson
import com.algorithmmirror.experiment.explanationDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 错答后的可选云端讲解；正确答案与判分仍由本地确定性代码决定。 */
@Composable
internal fun CloudExplainPanel(lesson: CourseLesson, attempt: CourseAttempt) {
    val draft = remember(lesson.id, attempt.answer, attempt.traceStep) { explanationDraft(lesson, attempt) }
    var confirm by remember(draft) { mutableStateOf(false) }
    var busy by remember(draft) { mutableStateOf(false) }
    var result by remember(draft) { mutableStateOf<CloudExplanation?>(null) }
    var error by remember(draft) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun request() {
        confirm = false
        busy = true
        error = null
        scope.launch {
            try {
                result = withContext(Dispatchers.IO) {
                    CloudGateway.explain(
                        lessonId = draft.lessonId, step = draft.step, state = draft.state,
                        chosen = draft.chosen, answer = draft.answer, cause = draft.cause,
                    )
                }
            } catch (failure: CloudException) {
                error = cloudExplainNotice(failure.code)
            } catch (_: Exception) {
                error = "云端讲解暂不可用，可继续按本地提示核对。"
            } finally {
                busy = false
            }
        }
    }

    Column(Modifier.padding(top = 10.dp)) {
        Text("换一种讲法", style = MaterialTheme.typography.titleMedium)
        Text("云端模型只按本题步骤改写解释，不改变正确答案与判分。", color = SecondaryText, style = StudyStyle.caption)
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
            Text("正在请求云端讲解…", color = SecondaryText)
        } else if (result == null) {
            Button(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("请 AI 换一种讲法")
            }
        }
        error?.let { message ->
            Text(message, Modifier.padding(top = 6.dp), color = Amber)
            TextButton(onClick = { confirm = true }) { Text("重试") }
        }
        result?.let { value ->
            Text(value.explanation, Modifier.padding(top = 8.dp))
            Text("提示 · ${value.hint}", Modifier.padding(top = 4.dp), color = Mint)
            Text(
                "AI 生成，仅供参考；正确答案与判分以本地步骤为准。",
                Modifier.padding(top = 4.dp), color = SecondaryText, style = StudyStyle.caption,
            )
            TextButton(onClick = { confirm = true }) { Text("换一条") }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("把本题步骤发送到云端？") },
            text = { Text("将发送课程编号、检查题、所选选项和本地判定，仅用于生成另一种讲解。不发送姓名、设备标识或完整学习记录。") },
            confirmButton = { TextButton(onClick = { request() }) { Text("同意并生成") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("取消") } },
        )
    }
}
