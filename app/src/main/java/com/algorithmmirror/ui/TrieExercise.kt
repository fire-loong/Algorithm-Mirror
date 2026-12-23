package com.algorithmmirror.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.TrieAction
import com.algorithmmirror.experiment.trieCase
import com.algorithmmirror.experiment.trieCode
import com.algorithmmirror.experiment.trieFrameVisual
import com.algorithmmirror.experiment.trieTrace

/** Trie 微课：节点 / 边、当前路径与查询结果共用同一条轨迹；所有操作都有按钮。 */
@Composable
internal fun TrieExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val case = trieCase(scenario)
    val frames = remember(scenario) { trieTrace(case.words, case.queries) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val next = frames.getOrNull(step + 1)
    val inserted = case.words.filter { it.isNotEmpty() }
    var feedback by remember(step) { mutableStateOf<String?>(null) }
    ExerciseWithCode(trieCode, frame.action.line) {
        WorkPanel {
            Text(
                "词库 ${inserted.joinToString("、").ifEmpty { "空" }} · " +
                    (frame.queryKind?.let { "${it.label}(\"${frame.word}\")" } ?: "插入 \"${frame.word}\""),
                style = MaterialTheme.typography.titleMedium,
            )
            PracticeVisualView(trieFrameVisual(frame))
            Column(Modifier.padding(top = 4.dp)) {
                Text(frame.note, color = SecondaryText)
            }
            if (next != null) {
                when (next.action) {
                    TrieAction.CREATE -> {
                        LabCommand("新建节点 '${next.nodes.last().char}'") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("直接返回 false") { feedback = "插入会按需创建缺失的边，只有查询才会缺边失败。" }
                    }
                    TrieAction.VISIT -> {
                        LabCommand("复用已有边，沿边前进") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("新建重复节点") { feedback = "共享前缀只保留一个节点，重复建边会破坏前缀树。" }
                    }
                    TrieAction.MARK -> {
                        LabCommand("标记为单词结尾") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("删除当前节点") { feedback = "结束的是单词，不是节点；删除会丢掉整个前缀。" }
                    }
                    TrieAction.STEP -> {
                        LabCommand("继续沿边前进") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("提前返回 true") { feedback = "查询必须走完整条路径才能判断。" }
                    }
                    TrieAction.MISS -> {
                        LabCommand("缺少边，返回 false") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("返回 true") { feedback = "路径不存在时既不是单词也不是前缀。" }
                    }
                    TrieAction.SEARCH_RESULT -> {
                        LabCommand("返回 ${next.result}") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("返回 ${!checkNotNull(next.result)}") {
                            feedback = "search 取决于当前节点是否有终止标记，路径存在不等于完整单词。"
                        }
                    }
                    TrieAction.PREFIX_RESULT -> {
                        LabCommand("返回 ${next.result}") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("返回 ${!checkNotNull(next.result)}") {
                            feedback = "startsWith 只要路径走得通就成立，不要求终止标记。"
                        }
                    }
                    else -> Outcome(if (frame.action == TrieAction.FINISH) "查询结束" else "继续")
                }
            } else {
                Outcome("查询结束")
            }
            feedback?.let { Outcome(it) }
            if (step > 0) {
                TextButton(onClick = { onStep(0, frames.lastIndex) }) { Text("重置场景") }
            }
        }
        LessonPlayback(step, frames.lastIndex) { onStep(it, frames.lastIndex) }
    }
}
