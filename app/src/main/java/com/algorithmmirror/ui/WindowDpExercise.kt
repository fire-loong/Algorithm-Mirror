package com.algorithmmirror.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.KnapsackAction
import com.algorithmmirror.experiment.KnapsackFrame
import com.algorithmmirror.experiment.WindowAction
import com.algorithmmirror.experiment.knapsackCode
import com.algorithmmirror.experiment.knapsackTrace
import com.algorithmmirror.experiment.windowCode
import com.algorithmmirror.experiment.windowTrace

@Composable
internal fun WindowExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val input = when (scenario) {
        "repeat" -> "abcabcbb"
        "unique" -> "abcd"
        else -> ""
    }
    val frames = remember(input) { windowTrace(input) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val detail = when (frame.action) {
        WindowAction.START -> if (input.isEmpty()) "空串没有字符，最长长度为 0。" else "从空窗口开始，逐个读入字符。"
        WindowAction.EXTEND -> "读入 ${frame.input[frame.right]}，窗口无重复，更新最长长度 ${frame.best}。"
        WindowAction.DUPLICATE -> "${frame.input[frame.right]} 上次出现在下标 ${frame.previous}，当前窗口含有重复字符。"
        WindowAction.SHRINK -> "left 越过旧位置，窗口恢复无重复，最长长度保持 ${frame.best}。"
        WindowAction.FINISH -> "扫描结束 · 最长无重复子串长度 ${frame.best}"
    }
    ExerciseWithCode(windowCode, frame.action.line) {
        LessonPlayback(
            step, frames.lastIndex,
            choose = if (frame.action == WindowAction.DUPLICATE) { jump ->
                key(step) {
                    SortingChoice(
                        "left = ${checkNotNull(frame.previous) + 1}", "left 保持 ${frame.left}", true,
                        hint = "要保留当前字符，left 必须越过它上一次出现的位置。",
                    ) { jump(step + 1) }
                }
            } else null,
        ) { onStep(it, frames.lastIndex) }
        WorkPanel {
            Text("当前窗口 · ${frame.window.ifEmpty { "空" }}", style = MaterialTheme.typography.titleMedium)
            WindowCells(frame.input, frame.left, frame.right)
            Text(
                "left ${frame.left} · right ${frame.right} · previous ${frame.previous ?: "—"} · best ${frame.best}",
                color = SecondaryText,
            )
            Outcome(detail)
        }
    }
}

@Composable
private fun WindowCells(input: String, left: Int, right: Int) {
    if (input.isEmpty()) {
        Text("空串", Modifier.padding(vertical = 8.dp), color = SecondaryText)
        return
    }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        input.forEachIndexed { index, char ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(index.toString(), color = SecondaryText, style = MaterialTheme.typography.labelSmall)
                WindowCell(char, index, index == right, index in left..right)
            }
        }
    }
}

@Composable
private fun WindowCell(char: Char, index: Int, current: Boolean, inside: Boolean) {
    val fill = motionColor(
        when {
            current -> Amber
            inside -> MintPanel
            else -> Ink
        },
    )
    val foreground = motionColor(
        when {
            current -> Ink
            inside -> Mint
            else -> SecondaryText
        },
    )
    val state = when {
        current -> "窗口右端"
        inside -> "窗口内"
        else -> "窗口外"
    }
    Surface(
        Modifier.widthIn(min = 40.dp).heightIn(min = 40.dp)
            .semantics { contentDescription = "下标 $index，字符 $char，$state" },
        shape = RoundedCornerShape(8.dp), color = fill,
    ) {
        Box(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
            Text(char.toString(), color = foreground, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
internal fun KnapsackExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val frames = remember(scenario) { knapsackTrace(scenario) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val detail = when (frame.action) {
        KnapsackAction.START -> "第 0 行全为 0：不选任何物品时价值为 0。"
        KnapsackAction.CELL -> {
            val item = frame.items[frame.row - 1]
            if (frame.take == null) {
                "物品 ${frame.row} 重 ${item.weight}，超过当前容量 ${frame.capacity}，只能跳过。"
            } else {
                "比较 skip ${frame.skip} 与 take ${frame.take}，选择应保留的较大价值。"
            }
        }
        KnapsackAction.FINISH -> "全部物品处理完成 · 最大价值 ${frame.best}"
    }
    ExerciseWithCode(knapsackCode, frame.codeLine) {
        LessonPlayback(
            step, frames.lastIndex,
            choose = if (frame.action == KnapsackAction.CELL && frame.take != null) { jump ->
                key(step) {
                    SortingChoice(
                        "跳过物品 ${frame.row}", "放入物品 ${frame.row}", frame.chooseTake == false,
                        hint = "比较当前单元格的 skip 与 take，不能因为能放下就一定放入。",
                    ) { jump(step + 1) }
                }
            } else null,
        ) { onStep(it, frames.lastIndex) }
        WorkPanel {
            Text("DP 单元格 · 容量上限 ${frame.limit}", style = MaterialTheme.typography.titleMedium)
            KnapsackTable(frame)
            if (frame.action == KnapsackAction.CELL) {
                val item = frame.items[frame.row - 1]
                Text(
                    "物品 ${frame.row} · 重 ${item.weight} / 值 ${item.value} · 容量 ${frame.capacity}",
                    color = SecondaryText,
                )
                Text("skip ${frame.skip} · take ${frame.take ?: "不可选"} · best ${if (frame.take == null) frame.best else "待选择"}", color = SecondaryText)
            }
            Outcome(detail)
        }
    }
}

@Composable
private fun KnapsackTable(frame: KnapsackFrame) {
    Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
        KnapsackRow("容量", (0..frame.limit).map { "c$it" }, -1)
        frame.table.forEachIndexed { row, values ->
            KnapsackRow(
                "物品$row",
                values.mapIndexed { index, value ->
                    if (frame.action == KnapsackAction.CELL && frame.row == row && frame.capacity == index && frame.take != null) "?"
                    else value?.toString() ?: "—"
                },
                if (frame.action == KnapsackAction.CELL && frame.row == row) frame.capacity else -1,
            )
        }
    }
}

@Composable
private fun KnapsackRow(label: String, values: List<String>, active: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, Modifier.width(64.dp), color = SecondaryText, maxLines = 1)
        values.forEachIndexed { index, value ->
            KnapsackCell(value, index == active)
        }
    }
}

@Composable
private fun KnapsackCell(value: String, active: Boolean) {
    Surface(
        Modifier.width(36.dp), shape = RoundedCornerShape(8.dp),
        color = motionColor(if (active) MintPanel else Ink),
    ) {
        AnimatedContent(
            value,
            transitionSpec = { fadeIn(tween(StudyStyle.quickMs)) togetherWith fadeOut(tween(StudyStyle.quickMs)) },
            label = "dp-cell",
        ) { text ->
            Text(
                text, Modifier.padding(vertical = 8.dp), maxLines = 1,
                textAlign = TextAlign.Center, fontFamily = FontFamily.Monospace,
                color = if (active) Mint else PrimaryText,
            )
        }
    }
}
