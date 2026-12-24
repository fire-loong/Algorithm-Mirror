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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.algorithmmirror.BuildConfig
import com.algorithmmirror.experiment.InterviewDraft
import com.algorithmmirror.experiment.trainingChallenges
import com.algorithmmirror.experiment.trainingScore

@Composable
internal fun TrainingMenu(
    answers: Map<String, String>,
    interview: InterviewDraft,
    onBack: () -> Unit,
    onPractice: () -> Unit,
    onInterview: () -> Unit,
    onCodeTest: () -> Unit,
    onClear: () -> Unit,
) {
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var clearMessage by rememberSaveable { mutableStateOf(false) }
    LearningPage("竞赛训练", "‹ 首页", onBack) {
        WorkPanel {
            Text("专项练习", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "边界、算法选择、复杂度和重复元素变式",
                color = SecondaryText, modifier = Modifier.padding(vertical = 6.dp),
            )
            Button(onPractice, modifier = Modifier.heightIn(min = 48.dp)) { Text("进入专项练习") }
        }
        WorkPanel {
            Text("内置代码测试", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "用 [5] 检查循环条件，修正后重跑测试。",
                color = SecondaryText, modifier = Modifier.padding(vertical = 6.dp),
            )
            OutlinedButton(onCodeTest, modifier = Modifier.heightIn(min = 48.dp)) { Text("进入代码测试") }
        }
        WorkPanel {
            Text("模拟面试", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("解释思路、验证边界并复查作答。", color = SecondaryText, modifier = Modifier.padding(vertical = 6.dp))
            val interviewLabel = when {
                interview.nextStage == null -> "查看面试记录"
                interview.stages.isNotEmpty() || interview.boundaryRun != null -> "继续面试"
                else -> "开始面试"
            }
            OutlinedButton(onInterview, modifier = Modifier.heightIn(min = 48.dp)) { Text(interviewLabel) }
        }
        WorkPanel {
            Text("本机学习记录", style = MaterialTheme.typography.titleMedium)
            if (BuildConfig.LOCAL_TRIAL) {
                Text("请勿在试用回答中填写姓名、学校或联系方式。", color = SecondaryText)
            }
            Text(
                "专项练习已答 ${answers.size}/${trainingChallenges.size} · 正确 ${trainingScore(answers)} 题",
                modifier = Modifier.padding(top = 6.dp),
            )
            Text("面试已保存 ${interview.stages.size}/4 条阶段回答", modifier = Modifier.padding(top = 4.dp))
            TextButton(onClick = { confirmClear = true }) { Text("删除学习数据", color = Coral) }
            if (clearMessage) Text("学习数据已删除。", color = Mint)
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("删除本机学习数据？") },
            text = { Text("将清除复习记录、微课进度、专项练习、面试回答与测试、验证记录及二分查找回放进度。") },
            confirmButton = {
                TextButton(onClick = {
                    onClear()
                    confirmClear = false
                    clearMessage = true
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    }
}

@Composable
internal fun TrainingPractice(
    answers: Map<String, String>,
    onAnswer: (String, String) -> Unit,
    onBack: () -> Unit,
) {
    var question by rememberSaveable {
        mutableIntStateOf(trainingChallenges.indexOfFirst { it.id !in answers }.coerceAtLeast(0))
    }
    val challenge = trainingChallenges[question]
    val choice = answers[challenge.id]
    LearningPage("专项练习", "‹ 训练", onBack) {
        WorkPanel {
            Text("第 ${question + 1} / ${trainingChallenges.size} 题", color = SecondaryText)
            Text(challenge.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(challenge.prompt, modifier = Modifier.padding(vertical = 8.dp))
            challenge.choices.forEach { option ->
                val label = if (choice == option.id) "已选 · ${option.label}" else option.label
                OutlinedButton(
                    onClick = { onAnswer(challenge.id, option.id) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(label) }
            }
            if (choice != null) {
                Spacer(Modifier.height(8.dp))
                val correct = choice == challenge.answerId
                Text(
                    if (correct) "作答正确" else "正确选项 · ${challenge.answerLabel}",
                    color = if (correct) Mint else Amber,
                )
                Text(challenge.explanation, color = SecondaryText, modifier = Modifier.padding(top = 4.dp))
            }
        }
        WorkPanel {
            Text("已答 ${answers.size}/${trainingChallenges.size} · 正确 ${trainingScore(answers)} 题")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { question -= 1 }, enabled = question > 0) { Text("上一题") }
                if (question < trainingChallenges.lastIndex) {
                    Button(onClick = { question += 1 }) { Text("下一题") }
                } else {
                    Button(onClick = onBack) { Text("返回训练") }
                }
            }
        }
    }
}

@Composable
internal fun LearningPage(
    title: String,
    backLabel: String,
    onBack: () -> Unit,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 740.dp).fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text(backLabel) }
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Column(
                Modifier.weight(1f).verticalScroll(scrollState).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { content() }
        }
    }
}
