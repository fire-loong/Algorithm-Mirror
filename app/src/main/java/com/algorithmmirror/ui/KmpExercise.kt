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
import com.algorithmmirror.experiment.ArrayVisual
import com.algorithmmirror.experiment.KmpAction
import com.algorithmmirror.experiment.KmpPhase
import com.algorithmmirror.experiment.TextAlignVisual
import com.algorithmmirror.experiment.kmpCase
import com.algorithmmirror.experiment.kmpCode
import com.algorithmmirror.experiment.kmpTrace

/** KMP 微课：文本 / 模式对齐、pi 表与逐步预测共用同一条轨迹。 */
@Composable
internal fun KmpExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val (text, pattern) = kmpCase(scenario)
    val frames = remember(scenario) { kmpTrace(text, pattern) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val next = frames.getOrNull(step + 1)
    var feedback by remember(step) { mutableStateOf<String?>(null) }
    ExerciseWithCode(kmpCode, frame.action.line) {
        WorkPanel {
            Text(
                "文本 ${text.ifEmpty { "空串" }} · 模式 ${pattern.ifEmpty { "空串" }}",
                style = MaterialTheme.typography.titleMedium,
            )
            PracticeVisualView(
                TextAlignVisual(
                    text = text,
                    pattern = pattern,
                    phase = frame.phase.name,
                    textIndex = frame.i,
                    patternIndex = frame.j,
                    matches = frame.matches,
                ),
            )
            PracticeVisualView(
                ArrayVisual(
                    frame.pi.map { it?.toString() ?: "?" },
                    active = if (frame.phase == KmpPhase.PREFIX) {
                        setOf(frame.i).filter { it in frame.pi.indices }.toSet()
                    } else emptySet(),
                    note = "pi 表 · ? 表示尚未计算",
                ),
            )
            Column(Modifier.padding(top = 4.dp)) {
                Text(
                    "命中起点：" + frame.matches.joinToString(", ").ifEmpty { "无" },
                    color = SecondaryText,
                )
            }
            if (next != null) {
                when (next.action) {
                    KmpAction.PI_SET -> {
                        LabCommand("pi[${next.i}] = ${next.j}") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("pi[${next.i}] = ${if (next.j == 0) 1 else 0}") {
                            feedback = if (next.j == 0) "没有可复用的相等前后缀，pi 应写 0，写 1 会凭空多出一段前缀。"
                            else "前后缀已经匹配了 ${next.j} 个字符，直接写 0 会丢掉可复用的前缀。"
                        }
                    }
                    KmpAction.PI_FALLBACK -> {
                        LabCommand("j 回退到 ${next.j}") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("把 j 清零") { feedback = "回退到 pi[j-1] 才能保留已经匹配的前缀。" }
                    }
                    KmpAction.MATCH -> {
                        LabCommand("j 加一，继续匹配") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("j 直接归零") { feedback = "匹配成功后只前进一位，归零会漏掉重叠匹配。" }
                    }
                    KmpAction.FALLBACK -> {
                        LabCommand("只回退 j，i 不动") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("把文本 i 后退一位") { feedback = "KMP 的文本下标从不后退，只回退模式下标 j。" }
                    }
                    KmpAction.EMIT -> {
                        LabCommand("记录起点，并回退 j 找重叠") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("结束搜索") { feedback = "命中后把 j 设为 pi[j-1]，可以继续发现重叠匹配。" }
                    }
                    KmpAction.COMPARE -> {
                        LabCommand("i 前进，j 保持 0") { onStep(step + 1, frames.lastIndex) }
                        LabCommand("j 回退到 -1") { feedback = "j 已经是 0，没有更短的前缀可退。" }
                    }
                    else -> Outcome(if (frame.action == KmpAction.FINISH) "搜索结束" else "继续")
                }
            } else {
                Outcome("命中 ${frame.matches.joinToString(", ").ifEmpty { "无" }}")
            }
            feedback?.let { Outcome(it) }
            if (step > 0) {
                TextButton(onClick = { onStep(0, frames.lastIndex) }) { Text("重置场景") }
            }
        }
        LessonPlayback(step, frames.lastIndex) { onStep(it, frames.lastIndex) }
    }
}
