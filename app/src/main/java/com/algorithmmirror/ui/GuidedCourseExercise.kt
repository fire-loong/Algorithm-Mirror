package com.algorithmmirror.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.BracketAction
import com.algorithmmirror.experiment.BubbleAction
import com.algorithmmirror.experiment.CourseAttempt
import com.algorithmmirror.experiment.CourseInteraction
import com.algorithmmirror.experiment.CourseLesson
import com.algorithmmirror.experiment.FifoAction
import com.algorithmmirror.experiment.bracketCode
import com.algorithmmirror.experiment.bracketEmptyStackExample
import com.algorithmmirror.experiment.bracketExample
import com.algorithmmirror.experiment.bracketTrace
import com.algorithmmirror.experiment.bubbleCode
import com.algorithmmirror.experiment.bubbleExample
import com.algorithmmirror.experiment.bubbleSingleExample
import com.algorithmmirror.experiment.bubbleTrace
import com.algorithmmirror.experiment.fifoBfsExample
import com.algorithmmirror.experiment.fifoCode
import com.algorithmmirror.experiment.fifoEmptyExample
import com.algorithmmirror.experiment.fifoTrace

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun GuidedCourseExercise(lesson: CourseLesson, attempt: CourseAttempt, onAttempt: (CourseAttempt) -> Unit) {
    val interaction = lesson.interaction
    val scenario = attempt.operation ?: interaction.operations.first().id
    val completed = interaction.requiredOperations.count { it.id in attempt.explored }
    WorkPanel {
        Text("动手演练 · $completed/${interaction.requiredOperations.size}", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            interaction.operations.forEach { option ->
                FilterChip(
                    selected = scenario == option.id,
                    onClick = { if (scenario != option.id) onAttempt(attempt.selectScenario(lesson, option.id)) },
                    label = { Text(option.label) }, modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
    val move: (Int, Int) -> Unit = { step, last -> onAttempt(attempt.moveThrough(lesson, scenario, step, last)) }
    key(scenario) {
        when (interaction) {
            CourseInteraction.BRACKET_STACK -> BracketExercise(scenario == "empty", attempt.traceStep, move)
            CourseInteraction.FIFO_QUEUE -> QueueExercise(scenario == "empty", attempt.traceStep, move)
            CourseInteraction.BUBBLE_SORT -> BubbleExercise(scenario, attempt.traceStep, move)
            CourseInteraction.INSERTION_SORT -> InsertionExercise(scenario, attempt.traceStep, move)
            CourseInteraction.MERGE_SORT -> MergeExercise(scenario, attempt.traceStep, move)
            CourseInteraction.QUICK_PARTITION -> PartitionExercise(scenario, attempt.traceStep, move)
            CourseInteraction.GRAPH_DFS -> DfsExercise(scenario, attempt.traceStep, move)
            CourseInteraction.TREE_TRAVERSALS -> TreeExercise(scenario, attempt.traceStep, move)
            CourseInteraction.SLIDING_WINDOW -> WindowExercise(scenario, attempt.traceStep, move)
            CourseInteraction.ZERO_ONE_KNAPSACK -> KnapsackExercise(scenario, attempt.traceStep, move)
            CourseInteraction.PREFIX_SUM -> PrefixSumExercise(scenario, attempt.traceStep, move)
            CourseInteraction.DIFFERENCE_ARRAY -> DifferenceArrayExercise(scenario, attempt.traceStep, move)
            CourseInteraction.MONOTONIC_STACK -> MonotonicStackExercise(scenario, attempt.traceStep, move)
            CourseInteraction.COIN_CHANGE -> CoinChangeExercise(scenario, attempt.traceStep, move)
            CourseInteraction.GREEDY_INTERVALS -> GreedyExercise(scenario, attempt.traceStep, move)
            CourseInteraction.BACKTRACK_SUBSETS -> SubsetExercise(scenario, attempt.traceStep, move)
            CourseInteraction.LCS_TABLE -> LcsExercise(scenario, attempt.traceStep, move)
            CourseInteraction.MONOTONIC_DEQUE -> MonotonicDequeExercise(scenario, attempt.traceStep, move)
            CourseInteraction.KMP_MATCH -> KmpExercise(scenario, attempt.traceStep, move)
            CourseInteraction.TRIE_LOOKUP -> TrieExercise(scenario, attempt.traceStep, move)
            else -> error("本课使用运行对照")
        }
    }
}

@Composable
private fun BracketExercise(emptyStack: Boolean, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val input = if (emptyStack) bracketEmptyStackExample else bracketExample
    val frames = remember(input) { bracketTrace(input) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val next = frames.getOrNull(step + 1)
    var feedback by remember(step) { mutableStateOf<String?>(null) }
    val actions = listOf("压栈" to BracketAction.PUSH, "匹配并弹栈" to BracketAction.POP, "拒绝匹配" to BracketAction.EMPTY_STACK)
    ExerciseWithCode(bracketCode, frame.action.line) {
        WorkPanel {
            Text("输入 $input · 已处理 ${frame.consumed}/${input.length}", style = MaterialTheme.typography.titleMedium)
            Text(input.getOrNull(frame.consumed)?.let { "待处理括号 · $it" } ?: "输入已读完", color = SecondaryText)
            Cells(frame.stack.map(Char::toString), "栈为空", active = setOf(frame.stack.lastIndex))
            Text("栈底 → 栈顶 · 栈顶 ${frame.stack.lastOrNull() ?: "空"}", color = SecondaryText)
            if (next != null) {
                actions.forEach { (label, action) ->
                    LabCommand(label) {
                        if (next.action == action || action == BracketAction.EMPTY_STACK && next.action == BracketAction.MISMATCH) {
                            onStep(step + 1, frames.lastIndex)
                        } else {
                            feedback = "再看当前括号和栈顶。"
                        }
                    }
                }
            }
            frame.result?.let { Outcome(it.label) }
            feedback?.let { Outcome(it) }
            if (step > 0) TextButton(onClick = { onStep(0, frames.lastIndex) }) { Text("重置场景") }
        }
    }
}

@Composable
private fun QueueExercise(emptyQueue: Boolean, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val frames = remember(emptyQueue) { fifoTrace(if (emptyQueue) fifoEmptyExample else fifoBfsExample) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val next = frames.getOrNull(step + 1)
    var feedback by remember(step) { mutableStateOf<String?>(null) }
    val dequeue: ((Int) -> Unit)? = if (next?.action == FifoAction.DEQUEUE) { index ->
        if (index == 0) onStep(step + 1, frames.lastIndex) else feedback = "只能从队头出队。"
    } else null
    ExerciseWithCode(fifoCode, frame.action.line) {
        WorkPanel {
            Text("队头 → 队尾", style = MaterialTheme.typography.titleMedium)
            Cells(frame.queue, "队列为空", active = setOf(0), onTap = dequeue)
            Text("队头 ${frame.queue.firstOrNull() ?: "空"} · 队尾 ${frame.queue.lastOrNull() ?: "空"}", color = SecondaryText)
            Text("出队顺序 · ${frame.removed.joinToString(" → ").ifEmpty { "尚无" }}", color = SecondaryText)
            when (next?.action) {
                FifoAction.ENQUEUE -> LabCommand("将 ${next.value} 加入队尾") { onStep(step + 1, frames.lastIndex) }
                FifoAction.DEQUEUE -> LabCommand("取出队头") { dequeue?.invoke(0) }
                FifoAction.EMPTY -> LabCommand("尝试从空队列出队") { onStep(step + 1, frames.lastIndex) }
                else -> Outcome(if (frame.action == FifoAction.EMPTY) "空队列 · 无元素可出队" else "队列操作完成")
            }
            feedback?.let { Outcome(it) }
            if (step > 0) TextButton(onClick = { onStep(0, frames.lastIndex) }) { Text("重置场景") }
        }
    }
}

@Composable
private fun BubbleExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val frames = remember(scenario) { bubbleTrace(when (scenario) {
        "empty" -> emptyList()
        "single" -> bubbleSingleExample
        else -> bubbleExample
    }) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val active = frame.leftIndex?.let { setOf(it, it + 1) }.orEmpty()
    val detail = when (frame.action) {
        BubbleAction.START -> "点击下一步，查看比较和交换。"
        BubbleAction.COMPARE -> {
            val left = checkNotNull(frame.leftIndex)
            "比较 a[$left] 与 a[${left + 1}]。"
        }
        BubbleAction.SWAP -> "相邻元素已交换。"
        BubbleAction.PASS_COMPLETE -> "第 ${frame.pass} 轮结束 · 下标 ${frame.sortedFrom} 起已就位"
        BubbleAction.FINISH -> if (frame.values.size < 2) "排序结束 · 无需比较" else "排序结束 · 所有元素已就位"
    }
    ExerciseWithCode(bubbleCode, frame.action.line) {
        WorkPanel {
            Text("数组 · 从左到右", style = MaterialTheme.typography.titleMedium)
            Cells(frame.values.map(Int::toString), "空数组", active, frame.sortedFrom)
            Text("轮次 ${frame.pass} · 左侧下标 ${frame.leftIndex ?: "—"} · 已就位 ${frame.values.size - frame.sortedFrom}", color = SecondaryText)
            Outcome(detail)
        }
        LessonPlayback(step, frames.lastIndex) { onStep(it, frames.lastIndex) }
    }
}

@Composable
internal fun ExerciseWithCode(lines: List<String>, line: Int, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        var expanded by key(wide) { rememberSaveable { mutableStateOf(wide) } }
        val reference: @Composable () -> Unit = {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "收起伪代码" else "展开伪代码 · 第 $line 行")
            }
            if (expanded) WorkPanel { CodePanel(lines, line, "伪代码") }
        }
        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
                Column(Modifier.weight(1f)) { reference() }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                content()
                reference()
            }
        }
    }
}

@Composable
internal fun Cells(
    values: List<String>, empty: String, active: Set<Int>, sortedFrom: Int = values.size,
    prefixSize: Int = 0, onTap: ((Int) -> Unit)? = null,
) {
    if (values.isEmpty()) {
        Text(empty, Modifier.padding(vertical = 8.dp), color = SecondaryText)
    } else {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            values.forEachIndexed { index, value ->
                if (onTap != null) {
                    OutlinedButton(onClick = { onTap(index) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(value, color = if (index in active) Mint else PrimaryText)
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = motionColor(if (index >= sortedFrom || index < prefixSize) MintPanel else Ink),
                        modifier = Modifier.clearAndSetSemantics { contentDescription = "下标 $index，值 $value" },
                    ) {
                        Text(value, Modifier.padding(horizontal = 13.dp, vertical = 9.dp), color = motionColor(if (index in active) Amber else PrimaryText))
                    }
                }
            }
        }
    }
}

@Composable
internal fun LabCommand(label: String, onClick: () -> Unit) {
    Button(onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(label) }
}

@Composable
internal fun Outcome(message: String) {
    Text(message, Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = Mint)
}
