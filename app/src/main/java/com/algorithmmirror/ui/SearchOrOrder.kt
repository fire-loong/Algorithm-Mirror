package com.algorithmmirror.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SearchOrOrder(lesson: CourseLesson, attempt: CourseAttempt, save: (CourseAttempt) -> Unit) {
    val kind = lesson.interaction
    val id = attempt.operation ?: kind.operations.first().id
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        kind.operations.forEach { op ->
            FilterChip(selected = id == op.id, modifier = Modifier.heightIn(min = StudyStyle.touch),
                onClick = { if (id != op.id) save(attempt.selectScenario(lesson, op.id)) },
                label = { Text(if (op.id in attempt.explored) "✓ ${op.label}" else op.label) })
        }
    }
    key(id) {
        var hint by remember(attempt.traceStep) { mutableStateOf<String?>(null) }
        if (kind == CourseInteraction.LOWER_BOUND) {
            val sample = boundCases.getValue(id)
            val steps = sample.steps
            val step = attempt.traceStep.coerceIn(steps.indices)
            val frame = steps[step]
            val mid = frame.mid
            val line = if (mid == null) 5 else if (frame.moveLeftBoundary) 3 else 4
            ExerciseWithCode(boundCode, line) {
                WorkPanel {
                    Text("目标 ${sample.target} · [${frame.lo}, ${frame.hi})", style = StudyStyle.heading)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        sample.values.forEachIndexed { i, value ->
                            val color = when {
                                i == mid -> Amber
                                mid == null && i == frame.lo -> Mint
                                i in frame.lo until frame.hi -> PrimaryText
                                else -> SecondaryText
                            }
                            Surface(shape = StudyStyle.panel, color = Ink) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("$value", color = color, style = StudyStyle.heading)
                                    Text("[$i]" + when {
                                        i == mid -> " mid"
                                        mid == null && i == frame.lo -> " 首个"
                                        else -> ""
                                    }, color = color)
                                }
                            }
                        }
                    }
                    if (mid != null) {
                        val relation = sample.values[mid].compareTo(sample.target)
                        val sign = if (relation < 0) "<" else if (relation == 0) "=" else ">"
                        Text("mid = $mid，${sample.values[mid]} $sign ${sample.target}。哪边收缩？")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (left in listOf(true, false)) {
                                Button(onClick = {
                                    if (frame.moveLeftBoundary == left) {
                                        save(attempt.moveThrough(lesson, id, step+1, steps.lastIndex).copy(
                                            evidence = attempt.evidence.solved(Difficulty.LEFT, Difficulty.RIGHT)))
                                    } else {
                                        save(attempt.copy(operation = id, evidence = attempt.evidence.miss(
                                            if (left) Difficulty.LEFT else Difficulty.RIGHT)))
                                        hint = if (left) "mid 已满足条件，不能丢掉它。让 hi 收到 mid，继续找更早的位置。"
                                        else "mid 太小，左侧也都太小。lo 应越过 mid。"
                                    }
                                }, modifier = Modifier.heightIn(min = StudyStyle.touch)) {
                                    Text(if (left) "lo = mid + 1" else "hi = mid")
                                }
                            }
                        }
                    } else {
                        Text(if (frame.lo == sample.values.size) "无符合项，返回长度 ${frame.lo}" else
                            "lo 与 hi 相遇，首个符合项在下标 ${frame.lo}", color = Mint)
                    }
                    ChoiceHint(hint)
                    FlowRow {
                        TextButton(enabled = step > 0, onClick = { save(attempt.moveThrough(lesson,id,step-1,steps.lastIndex)) }) { Text("上一步") }
                        TextButton(onClick = { save(attempt.selectScenario(lesson,id)) }) { Text("重置") }
                    }
                }
            }
        } else {
            val graph = dependencyCases.getValue(id)
            val state = graph.replay(attempt.taps)
            ExerciseWithCode(orderCode, state.line) {
                WorkPanel {
                    Text("输出 · " + state.output.joinToString(" → ").ifEmpty { "暂无" }, style = StudyStyle.heading)
                    Text("零入度队列 · ${state.ready}", color = Mint)
                    Text(when {
                        state.cyclic -> "只输出 ${state.output.size}/${graph.n} 个点，剩余节点存在环。"
                        state.done -> "全部输出完成。重置后可试另一种合法顺序。"
                        state.pending != null -> "已输出 ${state.pending}，点选它的出边，预测哪个后继入度会减一。"
                        state.ready.size > 1 -> "多个点都可选，拓扑序不唯一。任选一个零入度点。"
                        else -> "点选下一个零入度节点。"
                    }, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.degree.forEachIndexed { node, degree ->
                            FilterChip(selected = node in state.ready, enabled = !state.done && node !in state.output,
                                modifier = Modifier.heightIn(min = StudyStyle.touch),
                                onClick = {
                                    hint = state.errorFor(node)
                                    save(if (hint == null) attempt.orderTap(node).copy(
                                        evidence = attempt.evidence.solved(Difficulty.DEPENDENCY))
                                    else attempt.copy(operation = id, evidence = attempt.evidence.miss(Difficulty.DEPENDENCY)))
                                }, label = { Text(if (node in state.output) "$node 已出" else "$node · 入度 $degree") })
                        }
                    }
                    Text("有向边 · 前驱 → 后继", color = SecondaryText)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        graph.edges.forEachIndexed { i, edge ->
                            OutlinedButton(enabled = !state.done && edge in state.remaining,
                                modifier = Modifier.heightIn(min = StudyStyle.touch),
                                onClick = {
                                    hint = state.errorFor(edge)
                                    save(if (hint == null) attempt.orderTap(-i-1).copy(
                                        evidence = attempt.evidence.solved(Difficulty.EDGE))
                                    else attempt.copy(operation = id, evidence = attempt.evidence.miss(Difficulty.EDGE)))
                                }) { Text("${edge.first} → ${edge.second}" + if (edge in state.remaining) "" else " 已删") }
                        }
                    }
                    ChoiceHint(hint)
                    FlowRow {
                        TextButton(enabled = attempt.taps.isNotEmpty(), onClick = { save(attempt.backOrder()) }) { Text("上一步") }
                        TextButton(onClick = { save(attempt.selectScenario(lesson,id)) }) { Text("重置") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceHint(hint: String?) {
    if (hint != null) Text(hint, Modifier.semantics { error(hint); liveRegion = LiveRegionMode.Polite }, color = Amber)
}
