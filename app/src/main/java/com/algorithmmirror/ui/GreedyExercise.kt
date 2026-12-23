package com.algorithmmirror.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.algorithmmirror.experiment.GreedyAction
import com.algorithmmirror.experiment.GreedyFrame
import com.algorithmmirror.experiment.greedyCode
import com.algorithmmirror.experiment.greedyTrace

@Composable
internal fun GreedyExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val frames = remember(scenario) { greedyTrace(scenario).frames }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    ExerciseWithCode(greedyCode, frame.codeLine) {
        LessonPlayback(step, frames.lastIndex) { onStep(it, frames.lastIndex) }
        WorkPanel {
            Text("区间 · 按结束时间排序", style = MaterialTheme.typography.titleMedium)
            Cells(frame.ordered.map { it.label }, "空列表", active = currentCell(frame))
            Text("已选 ${frame.chosen.size} 个 · lastEnd = ${
                if (frame.lastEnd == Int.MIN_VALUE) "尚未选择" else frame.lastEnd
            }", Modifier.padding(top = StudyStyle.gap), color = SecondaryText)
            Cells(frame.chosen.map { it.label }, "还没选区间",
                active = if (frame.action == GreedyAction.CHOOSE) setOf(frame.chosen.lastIndex) else emptySet())
            frame.question?.let { question ->
                Text(question.prompt, Modifier.padding(top = StudyStyle.gap))
                SortingChoice(question.first, question.second, question.firstIsCorrect, question.hint) {
                    onStep(step + 1, frames.lastIndex)
                }
            }
            Outcome(frame.text)
        }
    }
}

private fun currentCell(frame: GreedyFrame): Set<Int> =
    if (frame.index in frame.ordered.indices) setOf(frame.index) else emptySet()
