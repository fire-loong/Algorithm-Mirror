package com.algorithmmirror.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HeapExercise(lesson: CourseLesson, attempt: CourseAttempt, save: (CourseAttempt) -> Unit) {
    val scenario = attempt.operation ?: "insert"
    val input = attempt.heapInput
    val frames = remember(scenario, input) { heapScenario(scenario, input) }
    val step = attempt.traceStep.coerceIn(frames.indices)
    val frame = frames[step]
    FlowRow(horizontalArrangement = Arrangement.spacedBy(StudyStyle.gap)) {
        lesson.interaction.operations.forEach { op ->
            FilterChip(selected = op.id == scenario,
                onClick = { save(attempt.selectScenario(lesson, op.id)) },
                label = { Text(if (op.id in attempt.explored) "✓ ${op.label}" else op.label) })
        }
    }
    if (scenario == "insert") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(StudyStyle.gap)) {
            heapInputs.forEach { n ->
                FilterChip(selected = n == input,
                    onClick = { save(attempt.selectScenario(lesson, scenario).copy(heapInput = n)) },
                    label = { Text("插入 $n") })
            }
        }
    }
    ExerciseWithCode(heapCode, frame.line) {
        WorkPanel {
            Text(frame.action, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = StudyStyle.heading)
            if (frame.values.isNotEmpty()) {
                key(scenario, input) { HeapDiagram(frame, step) }
                val bad = frame.violations
                Text(if (bad.isEmpty()) "符合堆序 · 父值 ≤ 子值" else
                    "调整中 · " + bad.joinToString("、") { "${frame.values[heapParent(it)]} > ${frame.values[it]}" },
                    color = if (bad.isEmpty()) StudyStyle.active else StudyStyle.warning, style = StudyStyle.caption)
            }
        }
        key(scenario, input) {
            LessonPlayback(step, frames.lastIndex, pauseHere = frame.predictChild != null, choose = {
                frame.predictChild?.let { answer ->
                    ChildChoices(frame.values, answer, attempt.prediction) {
                        save(attempt.copy(prediction = it, evidence = if (it == answer)
                            attempt.evidence.solved(Difficulty.CHILD) else attempt.evidence.miss(Difficulty.CHILD)))
                    }
                }
            }) { save(attempt.moveThrough(lesson, scenario, it, frames.lastIndex)) }
        }
        Text("每个场景独立开始。孩子同值选左，父子同值不交换。", style = StudyStyle.caption, color = SecondaryText)
    }
}

@Composable
private fun HeapDiagram(frame: HeapFrame, step: Int) {
    val values = frame.values
    val active = frame.focus
    val previous = remember { mutableIntStateOf(step) }
    val slide = remember(step, frame) {
        Animatable(if (step == previous.intValue + 1 && frame.line in listOf(4, 13)) 0f else 1f)
    }
    LaunchedEffect(slide) {
        previous.intValue = step
        if (slide.value == 0f) slide.animateTo(1f, tween(360))
    }
    val unit = 40.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val levels = if (values.size > 3) 3 else if (values.size > 1) 2 else 1
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Allow four leaf circles and seven narrower array cells at 320 dp / 1.5x.
        val width = maxOf(maxWidth, unit * minOf(values.size, 4) * 1.04f)
        fun level(i: Int) = if (i == 0) 0 else if (i < 3) 1 else 2
        fun x(i: Int): Float {
            val count = 1 shl level(i)
            return (i - count + 1.5f) / count
        }
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            Box(Modifier.width(width).height(unit * levels * 1.24f).clearAndSetSemantics {
                contentDescription = "完全二叉树，层序 $values，当前下标 $active"
            }) {
                Canvas(Modifier.fillMaxSize()) {
                    fun center(i: Int) = Offset(size.width * x(i), size.height * (level(i) + .5f) / levels)
                    for (i in 1 until values.size) {
                        drawLine(if (i in frame.violations) Coral else SecondaryText,
                            center(heapParent(i)), center(i), 2.dp.toPx())
                    }
                }
                values.forEachIndexed { i, value ->
                    val from = if (slide.value < 1f && i in active) active.first { it != i } else i
                    val t = slide.value
                    Box(Modifier.offset(width * (x(from) * (1-t) + x(i) * t) - unit / 2,
                        unit * ((level(from) * (1-t) + level(i) * t + .5f) * 1.24f - .5f))
                        .size(unit).background(if (i in active) Amber else MintPanel, CircleShape),
                        contentAlignment = Alignment.Center) {
                        Text(value.toString(), color = if (i in active) Ink else Mint, style = StudyStyle.heading)
                    }
                }
            }
            Row(Modifier.width(width).padding(vertical = StudyStyle.gap)) {
                values.forEachIndexed { i, v ->
                    Column(Modifier.weight(1f).background(if (i in active) MintPanel else Ink)
                        .clearAndSetSemantics { contentDescription = "下标 $i，值 $v"; selected = i in active },
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(v.toString(), color = if (i in active) Amber else PrimaryText)
                        Text("[$i]", style = MaterialTheme.typography.labelSmall, color = SecondaryText)
                    }
                }
            }
        }
    }
}

@Composable
internal fun HeapVariant(attempt: CourseAttempt, save: (CourseAttempt) -> Unit) {
    Text("变式 · [2, 3, 3, 8] 取出 2，8 移顶后先选哪个孩子？", style = StudyStyle.heading)
    ChildChoices(heapVariant.values, heapVariantAnswer, attempt.variant) { save(attempt.copy(variant = it)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChildChoices(values: List<Int>, answer: Int, choice: Int?, select: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(StudyStyle.gap)) {
        for (i in 1..2) {
            FilterChip(selected = choice == i, onClick = { select(i) },
                label = { Text("${if (i == 1) "左" else "右"} · ${values[i]} [$i]") })
        }
    }
    if (choice != null) {
        val correct = choice == answer
        val reason = if (values[1] == values[2]) "同值时约定选左。" else "先选值较小的孩子，避免换完还违反堆序。"
        Text((if (correct) "正确。" else "再试一次。") + reason, Modifier.semantics {
            liveRegion = LiveRegionMode.Polite
            if (!correct) error(reason)
        }, color = if (correct) StudyStyle.active else StudyStyle.warning)
    }
}
