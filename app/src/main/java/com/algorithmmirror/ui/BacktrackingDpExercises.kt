package com.algorithmmirror.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.LcsAction
import com.algorithmmirror.experiment.SubsetAction
import com.algorithmmirror.experiment.SubsetFrame
import com.algorithmmirror.experiment.lcsCode
import com.algorithmmirror.experiment.lcsScenario
import com.algorithmmirror.experiment.lcsTrace
import com.algorithmmirror.experiment.subsetCode
import com.algorithmmirror.experiment.subsetExample
import com.algorithmmirror.experiment.subsetPairExample
import com.algorithmmirror.experiment.subsetTrace

@Composable
internal fun SubsetExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val input = when (scenario) {
        "empty" -> emptyList()
        "single" -> listOf(7)
        "pair" -> subsetPairExample
        else -> subsetExample
    }
    val frames = remember(scenario) { subsetTrace(input) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val next = frames.getOrNull(step + 1)
    var feedback by remember(step) { mutableStateOf<String?>(null) }
    ExerciseWithCode(subsetCode, frame.action.line) {
        WorkPanel {
            Text("输入 ${input.joinToString(", ", "[", "]")} · 深度 ${frame.depth}",
                style = MaterialTheme.typography.titleMedium)
            Cells(frame.chosen.map(Int::toString), "chosen 为空（空集）", active = setOf(frame.chosen.lastIndex))
            Text("已输出 ${frame.emitted.size} 个子集 · 含空集", color = SecondaryText)
            when (next?.action) {
                SubsetAction.TAKE -> {
                    LabCommand("选 ${next.input[next.depth]}") { onStep(step + 1, frames.lastIndex) }
                    LabCommand("不选 ${next.input[next.depth]}") {
                        feedback = "先走选分支；递归返回并撤销后，才走不选分支。"
                    }
                }
                SubsetAction.SKIP -> {
                    LabCommand("不选，进入下一层") { onStep(step + 1, frames.lastIndex) }
                    LabCommand("再选一次") { feedback = "刚刚已经撤销选择，现在只能走不选分支。" }
                }
                else -> Unit
            }
            Outcome(subsetText(frame))
            feedback?.let { Outcome(it) }
            if (step > 0) {
                androidx.compose.material3.TextButton(onClick = { onStep(0, frames.lastIndex) }) { Text("重置场景") }
            }
        }
        LessonPlayback(step, frames.lastIndex) { onStep(it, frames.lastIndex) }
    }
}

private fun subsetText(frame: SubsetFrame) = when (frame.action) {
    SubsetAction.START -> "从深度 0 开始，chosen 为空。"
    SubsetAction.DECIDE -> "对 input[${frame.depth}] 做选 / 不选两条分支。"
    SubsetAction.TAKE -> "选入当前元素，进入下一层。"
    SubsetAction.BACKTRACK -> "递归返回，撤销刚才的选择，恢复 chosen。"
    SubsetAction.SKIP -> "走不选分支。"
    SubsetAction.EMIT -> "到达叶子，输出子集 ${frame.chosen.joinToString(", ", "[", "]")}。"
    SubsetAction.FINISH -> "共 ${frame.emitted.size} 个子集，等于 2^${frame.input.size}。"
}

@Composable
internal fun LcsExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val (a, b) = lcsScenario(scenario)
    val frames = remember(scenario) { lcsTrace(a, b) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val next = frames.getOrNull(step + 1)
    var feedback by remember(step) { mutableStateOf<String?>(null) }
    ExerciseWithCode(lcsCode, frame.codeLine) {
        WorkPanel {
            Text("a = ${a.ifEmpty { "空串" }} · b = ${b.ifEmpty { "空串" }}", style = MaterialTheme.typography.titleMedium)
            frame.table.forEachIndexed { row, values ->
                Text("行 $row · " + values.joinToString(" ") { it?.toString() ?: "·" }, color = SecondaryText)
            }
            Text("当前 dp[${frame.row}][${frame.col}] · 已回溯序列 ${frame.collected.ifEmpty { "无" }}", color = SecondaryText)
            if (next?.action == LcsAction.CELL) {
                LabCommand("字符相等：对角 +1") {
                    if (next.match) onStep(step + 1, frames.lastIndex)
                    else feedback = "a[${next.row - 1}] 与 b[${next.col - 1}] 不相等，不能走对角。"
                }
                LabCommand("字符不等：取上方或左方较大值") {
                    if (!next.match) onStep(step + 1, frames.lastIndex)
                    else feedback = "两个字符相等，应当走对角并 +1。"
                }
            }
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(when (frame.action) {
                    LcsAction.START -> "第 0 行与第 0 列都是 0，表示空串。"
                    LcsAction.CELL -> if (frame.match) "字符相等，dp = 对角 +1 = ${frame.value}。"
                    else "字符不等，dp = 上 / 左较大值 = ${frame.value}。"
                    LcsAction.BACKTRACK -> if (frame.match) "回溯走对角，记录一个公共字符。"
                    else "回溯走向较大邻居，并列时向上。"
                    LcsAction.FINISH -> "长度 ${frame.value} · 一个最长公共子序列 ${frame.collected.ifEmpty { "为空" }}"
                }, color = Mint, modifier = Modifier.padding(top = 6.dp))
            }
            feedback?.let { Outcome(it) }
        }
        LessonPlayback(step, frames.lastIndex) { onStep(it, frames.lastIndex) }
    }
}
