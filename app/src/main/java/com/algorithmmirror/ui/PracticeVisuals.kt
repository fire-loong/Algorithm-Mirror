package com.algorithmmirror.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.ArrayVisual
import com.algorithmmirror.experiment.CompositeVisual
import com.algorithmmirror.experiment.DpTableVisual
import com.algorithmmirror.experiment.GraphVisual
import com.algorithmmirror.experiment.HeapVisual
import com.algorithmmirror.experiment.ListVisual
import com.algorithmmirror.experiment.PracticeVisual
import com.algorithmmirror.experiment.QueueVisual
import com.algorithmmirror.experiment.StackVisual
import com.algorithmmirror.experiment.TextAlignVisual
import com.algorithmmirror.experiment.TreeVisual
import com.algorithmmirror.experiment.UnionFindVisual
import com.algorithmmirror.experiment.describe
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 按结构类型渲染步骤练习的当前状态，全部读取同一条轨迹。 */
@Composable
internal fun PracticeVisualView(visual: PracticeVisual) {
    Column(
        Modifier.fillMaxWidth().semantics { contentDescription = visual.describe() },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when (visual) {
            is ArrayVisual -> Cells(
                visual.values, "空结构", visual.active, visual.sortedFrom, visual.prefixSize,
            )
            is ListVisual -> ListView(visual)
            is StackVisual -> StackView(visual)
            is QueueVisual -> QueueView(visual)
            is HeapVisual -> HeapView(visual)
            is GraphVisual -> GraphView(visual)
            is UnionFindVisual -> UnionView(visual)
            is TreeVisual -> TreeView(visual)
            is DpTableVisual -> DpTableView(visual)
            is TextAlignVisual -> TextAlignView(visual)
            is CompositeVisual -> visual.parts.forEach { PracticeVisualView(it) }
        }
        visual.noteLine()?.let { Text(it, style = StudyStyle.caption, color = SecondaryText) }
    }
}

private fun PracticeVisual.noteLine(): String? = when (this) {
    is ArrayVisual -> note
    is ListVisual -> note
    is StackVisual -> note
    is QueueVisual -> note
    is HeapVisual -> note
    is GraphVisual -> note
    is UnionFindVisual -> note
    is TreeVisual -> note
    is DpTableVisual -> note
    is TextAlignVisual -> note
    is CompositeVisual -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListView(visual: ListVisual) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        visual.nodes.forEachIndexed { index, value ->
            val tone = when {
                index in visual.lost -> Coral
                index == visual.current -> Amber
                index == visual.previous -> Mint
                index == visual.savedNext -> SecondaryText
                else -> PrimaryText
            }
            val next = visual.next.getOrNull(index)
            Surface(
                color = Ink,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, motionColor(tone)),
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = "节点 $index，值 $value，next 指向 ${next ?: "空"}"
                },
            ) {
                Column(
                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(value, color = motionColor(tone))
                    Text("[$index]", style = MaterialTheme.typography.labelSmall, color = SecondaryText)
                }
            }
            Text("→", color = SecondaryText)
        }
        Text("空", color = SecondaryText)
    }
    Text(
        "next：" + visual.next.mapIndexed { index, target -> "$index→${target ?: "空"}" }.joinToString("  "),
        style = StudyStyle.caption, color = SecondaryText,
    )
    Text(
        "previous = ${visual.previous ?: "空"} · current = ${visual.current ?: "空"} · 暂存 next = ${visual.savedNext ?: "空"}",
        style = StudyStyle.caption, color = SecondaryText,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StackView(visual: StackVisual) {
    if (visual.items.isEmpty()) {
        Text("栈为空", color = SecondaryText)
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("栈底", style = StudyStyle.caption, color = SecondaryText)
        visual.items.forEachIndexed { index, item ->
            val top = index == visual.items.lastIndex
            Surface(
                color = if (top) MintPanel else Ink,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, motionColor(if (top) Mint else Divider)),
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = "栈元素 $item，${if (top) "栈顶" else "第 ${index + 1} 层"}"
                },
            ) {
                Text(item, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = motionColor(if (top) Mint else PrimaryText))
            }
        }
        Text("栈顶", style = StudyStyle.caption, color = SecondaryText)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QueueView(visual: QueueVisual) {
    if (visual.items.isEmpty()) {
        Text("队列为空", color = SecondaryText)
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("队头", style = StudyStyle.caption, color = SecondaryText)
            visual.items.forEachIndexed { index, item ->
                val front = index == 0
                Surface(
                    color = if (front) MintPanel else Ink,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, motionColor(if (front) Mint else Divider)),
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "队列元素 $item，${if (front) "队头" else "第 ${index + 1} 位"}"
                    },
                ) {
                    Text(item, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = motionColor(if (front) Mint else PrimaryText))
                }
            }
            Text("队尾", style = StudyStyle.caption, color = SecondaryText)
        }
    }
    if (visual.removed.isNotEmpty()) {
        Text("已出队：${visual.removed.joinToString(", ")}", style = StudyStyle.caption, color = SecondaryText)
    }
}

@Composable
private fun HeapView(visual: HeapVisual) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        visual.values.forEachIndexed { index, value ->
            val tone = when {
                index in visual.violations -> Coral
                index in visual.active -> Amber
                else -> PrimaryText
            }
            Surface(
                color = if (index in visual.active) MintPanel else Ink,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, motionColor(tone)),
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = "堆下标 $index，值 $value" +
                        if (index in visual.violations) "，违反父值不大于子值" else ""
                },
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$value", color = motionColor(tone))
                    Text("[$index]", style = MaterialTheme.typography.labelSmall, color = SecondaryText)
                }
            }
        }
    }
    if (visual.values.isNotEmpty()) {
        Text("层序数组 · a[0] 是堆顶", style = StudyStyle.caption, color = SecondaryText)
    }
}

@Composable
private fun GraphView(visual: GraphVisual) {
    val count = visual.nodeLabels.size
    if (count == 0) return
    val nodes = visual.nodeLabels.mapIndexed { id, label ->
        val angle = -PI / 2 + 2 * PI * id / count
        val x = if (count == 1) 0.5f else (0.5 + 0.40 * cos(angle)).toFloat()
        val y = if (count == 1) 0.5f else (0.5 + 0.36 * sin(angle)).toFloat()
        NodeSpec(id, label, "", Offset(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f)))
    }
    val edges = visual.edges.map { edge ->
        EdgeSpec(edge.first, edge.second,
            touched = edge in visual.activeEdges || (edge.second to edge.first) in visual.activeEdges)
    }
    NodeGraph(nodes, edges, current = visual.activeNodes.firstOrNull(), visited = visual.visited, onNode = {})
    Text(
        "已访问：${visual.visited.joinToString(" → ") { visual.nodeLabels.getOrElse(it) { "$it" } }.ifEmpty { "无" }}",
        style = StudyStyle.caption, color = SecondaryText,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnionView(visual: UnionFindVisual) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        visual.parent.forEachIndexed { index, parent ->
            val active = index in visual.active
            Surface(
                color = if (active) MintPanel else Ink,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, motionColor(if (active) Amber else Divider)),
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = "下标 $index 的父节点是 $parent" + if (index == parent) "，它是根" else ""
                },
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$index → $parent", color = motionColor(if (active) Amber else PrimaryText))
                    Text(
                        if (index == parent) "根" else "指向 $parent",
                        style = MaterialTheme.typography.labelSmall, color = SecondaryText,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TreeView(visual: TreeVisual) {
    val maxDepth = visual.nodes.maxOfOrNull { it.depth } ?: 0
    for (depth in 0..maxDepth) {
        val level = visual.nodes.filter { it.depth == depth }
        if (level.isEmpty()) continue
        Text("第 $depth 层", style = MaterialTheme.typography.labelSmall, color = SecondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            level.forEach { node ->
                val tone = when {
                    node.id == visual.active -> Amber
                    node.id in visual.visited -> Mint
                    else -> PrimaryText
                }
                Surface(
                    color = if (node.id in visual.visited) MintPanel else Ink,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, motionColor(tone)),
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "第 $depth 层节点 ${node.label}" +
                            (node.value.takeIf { it.isNotEmpty() }?.let { "，值 $it" } ?: "") +
                            if (node.id == visual.active) "，当前" else if (node.id in visual.visited) "，已访问" else ""
                    },
                ) {
                    Column(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(node.label, color = motionColor(tone), style = MaterialTheme.typography.labelLarge)
                        if (node.value.isNotEmpty()) {
                            Text(node.value, style = MaterialTheme.typography.labelSmall, color = SecondaryText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextAlignView(visual: TextAlignVisual) {
    val searching = visual.phase == "SEARCH"
    val offset = if (searching) (visual.textIndex - visual.patternIndex).coerceAtLeast(0) else 0
    Column(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("i", Modifier.width(44.dp), style = MaterialTheme.typography.labelSmall, color = SecondaryText)
            visual.text.indices.forEach { index ->
                Text("$index", Modifier.width(30.dp), style = MaterialTheme.typography.labelSmall, color = SecondaryText)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("文本", Modifier.width(44.dp), style = MaterialTheme.typography.labelSmall, color = SecondaryText)
            visual.text.forEachIndexed { index, char ->
                val matched = visual.matches.any { index >= it && index < it + visual.pattern.length }
                AlignCell(char.toString(), active = searching && index == visual.textIndex, matched = matched,
                    role = "文本第 $index 位")
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("模式", Modifier.width(44.dp), style = MaterialTheme.typography.labelSmall, color = SecondaryText)
            if (offset > 0) Spacer(Modifier.width((30 * offset).dp))
            visual.pattern.forEachIndexed { index, char ->
                AlignCell(char.toString(), active = index == visual.patternIndex, matched = false,
                    role = "模式第 $index 位")
            }
        }
        Text(
            if (searching) "搜索阶段 · 模式对齐起点 ${(visual.textIndex - visual.patternIndex).coerceAtLeast(0)}"
            else "前缀函数阶段 · 比较模式串内部前后缀",
            style = StudyStyle.caption, color = SecondaryText,
        )
    }
}

@Composable
private fun AlignCell(value: String, active: Boolean, matched: Boolean, role: String) {
    Surface(
        color = if (active || matched) MintPanel else Ink,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, motionColor(if (active) Amber else Divider)),
        modifier = Modifier.width(30.dp).padding(1.dp).clearAndSetSemantics {
            contentDescription = "$role，字符 $value" + if (active) "，当前比较" else if (matched) "，已命中" else ""
        },
    ) {
        Text(
            value,
            Modifier.padding(vertical = 5.dp),
            color = motionColor(if (active) Amber else PrimaryText),
            style = MaterialTheme.typography.labelLarge,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DpTableView(visual: DpTableVisual) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("dp", Modifier.width(36.dp), style = MaterialTheme.typography.labelSmall, color = SecondaryText)
                visual.colLabels.forEach { label ->
                    Text(label, Modifier.width(44.dp).padding(2.dp),
                        style = MaterialTheme.typography.labelSmall, color = SecondaryText)
                }
            }
            visual.rows.forEachIndexed { rowIndex, row ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        visual.rowLabels.getOrElse(rowIndex) { "$rowIndex" },
                        Modifier.width(36.dp), style = MaterialTheme.typography.labelSmall, color = SecondaryText,
                    )
                    row.forEachIndexed { colIndex, cell ->
                        val current = rowIndex == visual.row && colIndex == visual.col
                        Surface(
                            color = if (current) MintPanel else Ink,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, motionColor(if (current) Amber else Divider)),
                            modifier = Modifier.width(44.dp).padding(2.dp).clearAndSetSemantics {
                                contentDescription = "第 $rowIndex 行第 $colIndex 列，值 ${cell.ifEmpty { "未填写" }}"
                            },
                        ) {
                            Text(
                                cell.ifEmpty { "·" },
                                Modifier.padding(vertical = 4.dp),
                                color = motionColor(if (current) Amber else PrimaryText),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}
