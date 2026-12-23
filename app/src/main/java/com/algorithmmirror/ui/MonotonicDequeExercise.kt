package com.algorithmmirror.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.DequeAction
import com.algorithmmirror.experiment.DequeFrame
import com.algorithmmirror.experiment.dequeCase
import com.algorithmmirror.experiment.dequeCode
import com.algorithmmirror.experiment.dequeTrace

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun MonotonicDequeExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val (values, windowSize) = dequeCase(scenario)
    val frames = remember(scenario) { dequeTrace(values, windowSize) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val next = frames.getOrNull(step + 1)
    var feedback by remember(step) { mutableStateOf<String?>(null) }
    ExerciseWithCode(dequeCode, frame.action.line) {
        WorkPanel {
            Text("数组 · 窗口长度 $windowSize", style = MaterialTheme.typography.titleMedium)
            Cells(values.map(Int::toString), "空数组", frame.window.toSet())
            Text(
                "窗口 [" + (frame.window.firstOrNull() ?: "—") + ", " + frame.right + "] · 结果 " +
                    frame.result.joinToString(", ").ifEmpty { "尚无" },
                color = SecondaryText,
            )
            DequeChips(frame)
            if (next != null) {
                when (next.action) {
                    DequeAction.POP_BACK -> {
                        LabCommand("弹出队尾，保持值递减") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("保留队尾") { feedback = "队尾值不大于当前值，留着它以后也当不了最大值。" }
                    }
                    DequeAction.PUSH -> {
                        LabCommand("下标 ${next.right} 加入队尾") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("加入队头") { feedback = "队列按时间顺序排列，新下标只能从队尾进入。" }
                    }
                    DequeAction.POP_FRONT -> {
                        LabCommand("弹出过期队头") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("保留队头") { feedback = "队头已滑出窗口，保留会让答案过期。" }
                    }
                    DequeAction.EMIT -> {
                        LabCommand("读取队头，写入当前最大值") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("读取队尾") { feedback = "队头值最大，队尾是最小候选。" }
                    }
                    else -> Outcome(if (frame.action == DequeAction.FINISH) "全部窗口处理完成" else "继续扫描")
                }
            } else {
                Outcome("扫描结束 · ${frame.result.joinToString(", ").ifEmpty { "无窗口" }}")
            }
            feedback?.let { Outcome(it) }
            if (step > 0) {
                TextButton(onClick = { onStep(0, frames.lastIndex) }) { Text("重置场景") }
            }
        }
        LessonPlayback(step, frames.lastIndex) { onStep(it, frames.lastIndex) }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun DequeChips(frame: DequeFrame) {
    Column(Modifier.padding(top = 6.dp)) {
        Text("双端队列（下标:值，队头 → 队尾）", style = StudyStyle.caption, color = SecondaryText)
        if (frame.deque.isEmpty()) {
            Text("队列为空", color = SecondaryText)
            return@Column
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            frame.deque.forEachIndexed { index, item ->
                val front = index == 0
                Surface(
                    color = if (front) MintPanel else Ink,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (front) Mint else Divider),
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "下标 $item，值 ${frame.values[item]}" +
                            if (front) "，队头，当前窗口最大值" else ""
                    },
                ) {
                    Text(
                        "$item:${frame.values[item]}",
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        color = if (front) Mint else PrimaryText,
                    )
                }
            }
        }
    }
}
