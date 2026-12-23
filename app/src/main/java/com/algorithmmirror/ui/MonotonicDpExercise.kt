package com.algorithmmirror.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.algorithmmirror.experiment.MonotonicAction
import com.algorithmmirror.experiment.MonotonicFrame
import com.algorithmmirror.experiment.coinChangeTrace
import com.algorithmmirror.experiment.coinCode
import com.algorithmmirror.experiment.monotonicCode
import com.algorithmmirror.experiment.monotonicTrace

@Composable
internal fun MonotonicStackExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val frames = remember(scenario) { monotonicTrace(scenario).frames }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    ExerciseWithCode(monotonicCode, frame.codeLine) {
        LessonPlayback(step, frames.lastIndex) { onStep(it, frames.lastIndex) }
        WorkPanel {
            Text("数组 a · 原值", style = MaterialTheme.typography.titleMedium)
            Cells(frame.values.map(Int::toString), "空数组", active = arrayActive(frame))
            Text("栈 · 存下标，值从底到顶不增", Modifier.padding(top = StudyStyle.gap), color = SecondaryText)
            Cells(frame.stack.map { "下标 $it" }, "栈为空", active = setOf(frame.stack.lastIndex))
            Text("answer · 下一个更大元素", Modifier.padding(top = StudyStyle.gap), color = SecondaryText)
            Cells(frame.answers.map { it?.toString() ?: "?" }, "空数组", active = answerActive(frame))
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

private fun arrayActive(frame: MonotonicFrame): Set<Int> = when (frame.action) {
    MonotonicAction.ENTER, MonotonicAction.POP, MonotonicAction.PUSH -> setOf(frame.current)
    else -> emptySet()
}

private fun answerActive(frame: MonotonicFrame): Set<Int> =
    if (frame.popped >= 0) setOf(frame.popped) else emptySet()

@Composable
internal fun CoinChangeExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val frames = remember(scenario) { coinChangeTrace(scenario).frames }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    ExerciseWithCode(coinCode, frame.codeLine) {
        LessonPlayback(step, frames.lastIndex) { onStep(it, frames.lastIndex) }
        WorkPanel {
            Text("硬币 ${frame.coins.joinToString("、")} · 目标 ${frame.amount} 元",
                style = MaterialTheme.typography.titleMedium)
            Text("dp · 下标是金额，? 表示未计算，∞ 表示凑不出",
                Modifier.padding(top = StudyStyle.gap), color = SecondaryText)
            Cells(frame.table.map(::cellLabel), "只有 dp[0] = 0", active = setOf(frame.cell), prefixSize = 1)
            if (frame.from > 0) Text("当前格子选用 ${frame.from} 元硬币", color = SecondaryText)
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

private fun cellLabel(value: Int?): String {
    if (value == null) return "?"
    return if (value < 0) "∞" else value.toString()
}
