package com.algorithmmirror.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.InsertionAction
import com.algorithmmirror.experiment.MergeAction
import com.algorithmmirror.experiment.MergeSide
import com.algorithmmirror.experiment.PartitionAction
import com.algorithmmirror.experiment.insertionCode
import com.algorithmmirror.experiment.insertionExample
import com.algorithmmirror.experiment.insertionTrace
import com.algorithmmirror.experiment.mergeCode
import com.algorithmmirror.experiment.mergeExample
import com.algorithmmirror.experiment.mergeTrace
import com.algorithmmirror.experiment.partitionCode
import com.algorithmmirror.experiment.partitionExample
import com.algorithmmirror.experiment.partitionTrace

@Composable
internal fun InsertionExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val frames = remember(scenario) { insertionTrace(sortInput(scenario, insertionExample)) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val detail = when (frame.action) {
        InsertionAction.START -> if (frame.values.isEmpty()) "空数组没有元素可以插入。" else "从第一个元素开始建立有序前缀。"
        InsertionAction.PICK -> "暂存 ${frame.key}，原位置留下空位。"
        InsertionAction.COMPARE -> "比较左侧元素 ${frame.values[checkNotNull(frame.neighbor)]} 与 key ${frame.key}。"
        InsertionAction.SHIFT -> "较大元素右移，空位向左移动。"
        InsertionAction.INSERT -> "把 key 放回空位，有序前缀扩展到 ${frame.prefixSize} 个元素。"
        InsertionAction.FINISH -> if (frame.values.size < 2) "排序结束 · 无需插入" else "排序结束 · 全部元素已就位"
    }
    ExerciseWithCode(insertionCode, frame.action.line) {
        LessonPlayback(
            step, frames.lastIndex,
            choose = if (frame.action == InsertionAction.COMPARE) { jump ->
                key(step) {
                    SortingChoice("右移左侧元素", "插入 key", frames[step + 1].action == InsertionAction.SHIFT) { jump(step + 1) }
                }
            } else null,
        ) { onStep(it, frames.lastIndex) }
        WorkPanel {
            Text("有序前缀与待插入元素", style = MaterialTheme.typography.titleMedium)
            SortBars(frame.values, active = listOfNotNull(frame.hole, frame.neighbor).toSet(),
                sortedRange = 0 until if (frame.key == null) frame.prefixSize else 0, empty = "空数组")
            Text("前缀长度 ${frame.prefixSize} · key ${frame.key ?: "—"} · 空位 ${frame.hole ?: "—"}", color = SecondaryText)
            Outcome(detail)
        }
    }
}

@Composable
internal fun MergeExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val frames = remember(scenario) { mergeTrace(sortInput(scenario, mergeExample)) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val run = frame.run
    val writeIndex = frame.start + frame.leftUsed + frame.rightUsed
    val active = when (frame.action) {
        MergeAction.WRITE, MergeAction.REMAINING -> setOf(writeIndex - 1)
        else -> emptySet()
    }
    val detail = when (frame.action) {
        MergeAction.START -> "从整个半开区间开始。"
        MergeAction.BASE -> "区间长度小于 2 · 无需合并"
        MergeAction.SPLIT -> "按中点 ${frame.middle} 划分为左右两半。"
        MergeAction.COMPARE -> {
            val halves = checkNotNull(run)
            "比较左首 ${halves.left[frame.leftUsed]} 和右首 ${halves.right[frame.rightUsed]}。"
        }
        MergeAction.WRITE -> if (frame.side == MergeSide.LEFT) "从左侧写入，左指针前移。" else "从右侧写入，右指针前移。"
        MergeAction.REMAINING -> "一侧已经读完，复制另一侧剩余元素。"
        MergeAction.MERGED -> if (frame.end - frame.start == frame.values.size) "归并排序结束" else "当前区间合并完成"
    }
    ExerciseWithCode(mergeCode, frame.codeLine) {
        LessonPlayback(
            step, frames.lastIndex,
            choose = if (frame.action == MergeAction.COMPARE) { jump ->
                key(step) {
                    SortingChoice("取左侧", "取右侧", frames[step + 1].side == MergeSide.LEFT) { jump(step + 1) }
                }
            } else null,
        ) { onStep(it, frames.lastIndex) }
        WorkPanel {
            Text("当前区间 [${frame.start}, ${frame.end})", style = MaterialTheme.typography.titleMedium)
            SortBars(frame.values, active, sortedRange = 0 until writeIndex, empty = "空数组")
            if (run != null) {
                Text("左侧 · i = ${frame.leftUsed}", color = SecondaryText)
                SortBars(run.left, setOf(frame.leftUsed), sortedRange = 0 until frame.leftUsed, empty = "左侧已读完")
                Text("右侧 · j = ${frame.rightUsed}", color = SecondaryText)
                SortBars(run.right, setOf(frame.rightUsed), sortedRange = 0 until frame.rightUsed, empty = "右侧已读完")
                Text(if (writeIndex < frame.end) "下一写入位置 $writeIndex" else "区间写入完成", color = SecondaryText)
            }
            Outcome(detail)
        }
    }
}

@Composable
internal fun PartitionExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val frames = remember(scenario) { partitionTrace(sortInput(scenario, partitionExample)) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val detail = when (frame.action) {
        PartitionAction.START -> if (frame.pivot == null) "检查数组是否为空。" else "从左到右扫描，基准取最后一个元素。"
        PartitionAction.EMPTY -> "空数组 · 没有基准"
        PartitionAction.COMPARE -> "比较 ${frame.values[checkNotNull(frame.scan)]} 与基准 ${frame.pivot}。"
        PartitionAction.MOVE_LEFT -> "更小的元素移入左区，左区边界右移。"
        PartitionAction.KEEP_RIGHT -> "大于等于基准的元素留在右区，边界保持。"
        PartitionAction.PLACE -> "分区结束 · 基准位于下标 ${frame.pivotIndex}"
    }
    ExerciseWithCode(partitionCode, frame.action.line) {
        LessonPlayback(
            step, frames.lastIndex,
            choose = if (frame.action == PartitionAction.COMPARE) { jump ->
                key(step) {
                    SortingChoice("移入左区", "留在右区", frames[step + 1].action == PartitionAction.MOVE_LEFT) { jump(step + 1) }
                }
            } else null,
        ) { onStep(it, frames.lastIndex) }
        WorkPanel {
            Text("小于基准的左区", style = MaterialTheme.typography.titleMedium)
            SortBars(frame.values, active = listOfNotNull(frame.scan, frame.pivotIndex).toSet(),
                sortedRange = 0 until frame.boundary, empty = "空数组")
            Text("基准 ${frame.pivot ?: "—"} · 扫描 ${frame.scan ?: "—"} · 左区边界 ${frame.boundary}", color = SecondaryText)
            Outcome(detail)
        }
    }
}

private fun sortInput(scenario: String, sample: List<Int>): List<Int> = when (scenario) {
    "empty" -> emptyList()
    "single" -> listOf(7)
    else -> sample
}

@Composable
private fun SortBars(values: List<Int?>, active: Set<Int>, sortedRange: IntRange, empty: String) {
    if (values.isEmpty()) {
        Text(empty, Modifier.padding(vertical = 8.dp), color = SecondaryText)
        return
    }
    val peak = values.filterNotNull().maxOrNull()?.coerceAtLeast(1) ?: 1
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        values.forEachIndexed { index, value ->
            val isActive = index in active
            val sorted = index in sortedRange
            val state = when {
                isActive -> "当前比较或移动"
                sorted -> "已就位"
                else -> "待处理"
            }
            val fill = motionColor(
                when {
                    isActive -> Amber
                    sorted -> MintPanel
                    else -> Ink
                },
            )
            val barHeight by animateDpAsState(
                (14 + 82f * (value ?: 0) / peak).dp,
                tween(StudyStyle.quickMs), label = "bar-height",
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.semantics {
                    contentDescription = "下标 $index，值 ${value ?: "空位"}，$state"
                },
            ) {
                Text(
                    value?.toString() ?: "空",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) Amber else SecondaryText,
                )
                Box(
                    Modifier.width(30.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(fill),
                )
                Text(index.toString(), style = MaterialTheme.typography.labelSmall, color = SecondaryText)
            }
        }
    }
}

@Composable
internal fun SortingChoice(first: String, second: String, firstIsCorrect: Boolean, hint: String = "再比较当前元素。", onCorrect: () -> Unit) {
    var wrong by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
            onClick = { if (firstIsCorrect) onCorrect() else wrong = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) { Text(first) }
        OutlinedButton(
            onClick = { if (firstIsCorrect) wrong = true else onCorrect() }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) { Text(second) }
    }
    if (wrong) Text(hint, Modifier.padding(bottom = 6.dp), color = Amber)
}
