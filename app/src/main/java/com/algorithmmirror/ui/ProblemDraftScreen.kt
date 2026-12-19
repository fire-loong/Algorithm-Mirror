package com.algorithmmirror.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.algorithmmirror.PaperSession
import com.algorithmmirror.experiment.CourseInteraction
import com.algorithmmirror.experiment.loadCourseLessons
import com.algorithmmirror.experiment.paperSuggestion
import androidx.compose.ui.platform.LocalContext
import com.algorithmmirror.ProblemPage
import com.algorithmmirror.experiment.ProblemTextLimit
import com.algorithmmirror.experiment.problemTextError

private enum class Confirmation { REPLACE, CLEAR }

@Composable
internal fun ProblemDraftScreen(
    page: ProblemPage,
    paper: PaperSession,
    onLesson: (CourseInteraction) -> Unit,
    currentSaved: () -> String?,
    onPage: (ProblemPage) -> Unit,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    val editor = page as? ProblemPage.Editing
    var confirm by remember { mutableStateOf<Confirmation?>(null) }
    val back = {
        when {
            paper.page != null || paper.busy || paper.text != null -> paper.discard()
            editor != null && !editor.shared -> onPage(ProblemPage.Saved(currentSaved()))
            else -> onClose()
        }
    }
    BackHandler(enabled = editor != null, onBack = back)
    LearningPage(if (editor?.shared == true || page is ProblemPage.Rejected) "分享导入" else "本机题面", "‹ 返回", back) {
        WorkPanel {
            when (page) {
                is ProblemPage.Rejected -> Text(page.error.message)
                is ProblemPage.Saved -> {
                    PaperImport(paper, page.text, onSave)
                    if (paper.page != null || paper.busy || paper.text != null) return@WorkPanel
                    if (page.text == null) {
                        Text("还没有本机题面。可在浏览器或笔记应用通过系统分享发送文字或链接。")
                    } else {
                        val assets = LocalContext.current.assets
                        val choices = remember(assets) { loadCourseLessons(assets) }
                        val suggested = remember(page.text) { paperSuggestion(page.text) }
                        val candidate = choices.firstOrNull { it.interaction == suggested }
                        if (candidate != null) {
                            Text("题面关键词可能对应下列课程。课程使用自带示例，请先确认。")
                            Button(onClick = { onLesson(candidate.interaction) }) { Text("学习 · ${candidate.title}") }
                        } else Text("未找到唯一匹配，已仅保留文字。", color = SecondaryText)
                        var choose by remember { mutableStateOf(false) }
                        TextButton(onClick = { choose = !choose }) { Text(if (choose) "收起课程" else "自行选择分步课程") }
                        if (choose) choices.forEach { lesson ->
                            TextButton(onClick = { onLesson(lesson.interaction) }) { Text(lesson.title) }
                        }
                        SelectionContainer { Text(page.text, fontFamily = FontFamily.Monospace) }
                        TextButton(onClick = { onPage(ProblemPage.Editing(page.text, page.text, shared = false)) },
                            modifier = Modifier.heightIn(min = 48.dp)) { Text("编辑题面") }
                        TextButton(onClick = { confirm = Confirmation.CLEAR }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("清除题面")
                        }
                    }
                }
                is ProblemPage.Editing -> {
                    var pasteTooLong by remember { mutableStateOf(false) }
                    val valid = problemTextError(page.text) == null && !pasteTooLong
                    if (page.shared) Text("核对并编辑分享内容。链接按文字保留。", color = SecondaryText)
                    OutlinedTextField(
                        value = page.text,
                        onValueChange = {
                            pasteTooLong = it.length > ProblemTextLimit
                            if (!pasteTooLong) onPage(page.copy(text = it))
                        },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        label = { Text("题面或来源链接") }, minLines = 4, maxLines = 12,
                        isError = pasteTooLong,
                        supportingText = if (pasteTooLong) ({ Text("本次编辑超出 $ProblemTextLimit 字，请缩短后重试。") }) else null,
                    )
                    Button(
                        onClick = {
                            val saved = currentSaved()
                            if (saved != null && saved != page.text && (page.shared || saved != page.original)) {
                                confirm = Confirmation.REPLACE
                            } else onSave(page.text)
                        },
                        enabled = valid,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(if (page.shared) "确认保存题面" else "保存修改") }
                    TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) { Text("取消") }
                }
            }
        }
    }
    confirm?.let { action ->
        val replacing = action == Confirmation.REPLACE
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (replacing) "替换本机题面？" else "清除本机题面？") },
            text = { Text(if (replacing) "确认后，本机只保留当前编辑的题面。" else "确认后，此设备上的这份题面将被删除。") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    if (replacing && editor != null) onSave(editor.text) else onClear()
                }) { Text(if (replacing) "替换" else "清除") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("取消") } },
        )
    }
}
