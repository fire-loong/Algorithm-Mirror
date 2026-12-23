package com.algorithmmirror.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.algorithmmirror.experiment.DifferenceAction
import com.algorithmmirror.experiment.DifferenceFrame
import com.algorithmmirror.experiment.PrefixAction
import com.algorithmmirror.experiment.PrefixFrame
import com.algorithmmirror.experiment.differenceCode
import com.algorithmmirror.experiment.differenceTrace
import com.algorithmmirror.experiment.prefixCode
import com.algorithmmirror.experiment.prefixTrace

@Composable
internal fun PrefixSumExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val frames = remember(scenario) { prefixTrace(scenario).frames }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    ExerciseWithCode(prefixCode, frame.codeLine) {
        LessonPlayback(step, frames.lastIndex) { onStep(it, frames.lastIndex) }
        WorkPanel {
            Text("数组 a · 原值", style = MaterialTheme.typography.titleMedium)
            Cells(frame.values.map(Int::toString), "空数组", active = valueActive(frame))
            Text("prefix · 下标就是前缀长度", Modifier.padding(top = StudyStyle.gap), color = SecondaryText)
            Cells(prefixLabels(frame), "prefix[0] = 0", active = prefixActive(frame))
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

private fun valueActive(frame: PrefixFrame): Set<Int> = when (frame.action) {
    PrefixAction.BUILD -> setOf(frame.left)
    PrefixAction.QUERY, PrefixAction.ANSWER -> (frame.left until frame.right).toSet()
    else -> emptySet()
}

private fun prefixLabels(frame: PrefixFrame): List<String> =
    frame.prefix.map(Int::toString) + if (frame.action == PrefixAction.BUILD) listOf("?") else emptyList()

private fun prefixActive(frame: PrefixFrame): Set<Int> = when (frame.action) {
    PrefixAction.BUILD -> setOf(frame.cell)
    PrefixAction.QUERY, PrefixAction.ANSWER -> setOf(frame.left, frame.right)
    else -> emptySet()
}

@Composable
internal fun DifferenceArrayExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val frames = remember(scenario) { differenceTrace(scenario).frames }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    ExerciseWithCode(differenceCode, frame.codeLine) {
        LessonPlayback(step, frames.lastIndex) { onStep(it, frames.lastIndex) }
        WorkPanel {
            Text("数组 a · 当前值", style = MaterialTheme.typography.titleMedium)
            Cells(frame.values.map(Int::toString), "空数组", active = arrayActive(frame))
            Text("diff · 末尾多一个哨兵", Modifier.padding(top = StudyStyle.gap), color = SecondaryText)
            Cells(frame.diff.map(Int::toString), "diff[0] = 0", active = diffActive(frame))
            if (frame.action != DifferenceAction.START) {
                Text("区间 [${frame.left}, ${frame.right}) · 增量 ${signed(frame.delta)}", color = SecondaryText)
            }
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

private fun arrayActive(frame: DifferenceFrame): Set<Int> = when (frame.action) {
    DifferenceAction.HEAD, DifferenceAction.APPLY, DifferenceAction.RESTORE -> (frame.left until frame.right).toSet()
    else -> emptySet()
}

private fun diffActive(frame: DifferenceFrame): Set<Int> = when (frame.action) {
    DifferenceAction.HEAD, DifferenceAction.APPLY, DifferenceAction.RESTORE -> setOf(frame.left, frame.right)
    else -> emptySet()
}

private fun signed(delta: Int): String = if (delta > 0) "+$delta" else delta.toString()
