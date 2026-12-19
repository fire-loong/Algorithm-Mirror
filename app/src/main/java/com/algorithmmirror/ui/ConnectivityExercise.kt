package com.algorithmmirror.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ConnectivityExercise(lesson: CourseLesson, attempt: CourseAttempt, save: (CourseAttempt) -> Unit) {
    val kind = lesson.interaction
    val graph = kind == CourseInteraction.KRUSKAL
    val scenario = attempt.operation ?: kind.operations.first().id
    val trace = remember(kind, scenario, attempt.firstNode, attempt.secondNode) { attempt.links(lesson) }
    val step = attempt.traceStep
    val frame = trace.frames[step]
    val last = trace.frames.lastIndex
    fun move(index: Int) = save(attempt.moveThrough(lesson, scenario, index, last))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        kind.operations.forEach { op ->
            FilterChip(selected = scenario == op.id, modifier = Modifier.heightIn(min = StudyStyle.touch),
                onClick = { if (scenario != op.id) save(attempt.selectScenario(lesson, op.id)) },
                label = { Text(if (op.id in attempt.explored) "✓ ${op.label}" else op.label) })
        }
    }
    if (scenario == "basic" && step == 0) {
        Column {
            Text("先合并 0–1、2–3、0–2，再试你选的一对", style = StudyStyle.caption)
            NodePicker("起点", attempt.firstNode) {
                save(attempt.selectScenario(lesson, scenario).copy(firstNode = it))
            }
            NodePicker("终点", attempt.secondNode) {
                save(attempt.selectScenario(lesson, scenario).copy(secondNode = it))
            }
        }
    }
    ExerciseWithCode(if (graph) kruskalCode else unionCode, frame.line) {
        WorkPanel {
            Text("第 ${step+1}/${last+1} 步 · ${frame.text}",
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = StudyStyle.heading)
            Text(if (graph) "原图 · 黄为候选，绿为已选，虚线为跳过" else "并查集父指针 · 箭头指向父节点",
                style = StudyStyle.caption, color = SecondaryText)
            ConnectivityDiagram(frame, trace.edges)
            if (graph) {
                Text("已选 ${frame.accepted.size}/${frame.forest.parent.size-1} · 总权重 ${frame.total}", color = Mint)
                Text(frame.accepted.joinToString("  ") { it.label }.ifEmpty { "尚未选边" })
            } else {
                Text("parent = ${frame.forest.parent}", color = Mint)
                if (frame.paths.isNotEmpty()) {
                    val label = if (frame.line == 3) "压缩前" else "find"
                    Text("$label · " + frame.paths.joinToString("  /  ") { it.joinToString(" → ") })
                }
            }
            Text("${frame.forest.count} 个分量 · ${frame.forest.components}", style = StudyStyle.caption)
            if (frame.question != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(StudyStyle.gap)) {
                    for (yes in listOf(true, false)) {
                        val picked = attempt.prediction == (if (yes) 1 else 0)
                        Button(onClick = { save(attempt.decide(lesson, yes)) },
                            modifier = Modifier.heightIn(min = StudyStyle.touch).semantics { selected = picked }) {
                            Text(if (graph) (if (yes) "接受" else "跳过") else (if (yes) "会减少" else "不变"))
                        }
                    }
                }
                attempt.prediction?.let {
                    val hint = frame.feedback(it == 1)
                    Text(hint, Modifier.semantics { error(hint); liveRegion = LiveRegionMode.Polite }, color = Amber)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (frame.question == null && step < last) {
                    Button(onClick = { move(step + 1) }, modifier = Modifier.heightIn(min = StudyStyle.touch)) {
                        Text(if (step == 0) "开始判断" else "下一步")
                    }
                }
                if (step == last) {
                    val missing = kind.requiredOperations.firstOrNull { it.id !in attempt.explored }
                    if (missing != null) {
                        Button(onClick = { save(attempt.selectScenario(lesson, missing.id)) },
                            modifier = Modifier.heightIn(min = StudyStyle.touch)) { Text("进入${missing.label}") }
                    } else Text("演练完成 · 向下做理解检查", color = Mint)
                }
                TextButton(onClick = { move(step - 1) }, enabled = step > 0) { Text("上一步") }
                TextButton(onClick = { move(0) }, enabled = step > 0) { Text("重置") }
            }
            if (graph) {
                var open by rememberSaveable { mutableStateOf(false) }
                TextButton(onClick = { open = !open }) { Text(if (open) "收起边序" else "查看排序后的边") }
                if (open) trace.edges.forEach { edge ->
                    val status = when {
                        edge in frame.accepted -> "已选"
                        edge in frame.skipped -> "跳过"
                        edge == frame.current -> "当前"
                        else -> "待选"
                    }
                    Text("${edge.label} · 权重 ${edge.weight} · $status")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NodePicker(name: String, value: Int, choose: (Int) -> Unit) {
    Text("$name · $value", color = SecondaryText, style = StudyStyle.caption)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (i in 0..4) {
            FilterChip(selected = value == i, onClick = { choose(i) }, label = { Text("$i") },
                modifier = Modifier.sizeIn(minWidth = StudyStyle.touch, minHeight = StudyStyle.touch)
                    .semantics { contentDescription = "$name $i" })
        }
    }
}
