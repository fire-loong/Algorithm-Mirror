package com.algorithmmirror.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.algorithmmirror.experiment.GraphAction
import com.algorithmmirror.experiment.GraphCase
import com.algorithmmirror.experiment.GraphEdge
import com.algorithmmirror.experiment.GraphFrame
import com.algorithmmirror.experiment.GraphMethod
import com.algorithmmirror.experiment.graphCode
import com.algorithmmirror.experiment.graphTrace
import com.algorithmmirror.experiment.pathComparisonGraph

@Composable
internal fun GraphLab(onBack: () -> Unit, backLabel: String, initialMethod: GraphMethod) {
    var method by rememberSaveable { mutableStateOf(initialMethod) }
    var ab by rememberSaveable { mutableIntStateOf(9) }
    var ac by rememberSaveable { mutableIntStateOf(1) }
    var cb by rememberSaveable { mutableIntStateOf(1) }
    var activeEdge by rememberSaveable { mutableIntStateOf(0) }
    var zoom by rememberSaveable { mutableIntStateOf(100) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    val graph = remember(ab, ac, cb) { pathComparisonGraph(ab, ac, cb) }
    val frames = remember(graph, method) { graphTrace(graph, method) }
    val frame = frames[step]
    val edge = graph.edges[activeEdge]

    fun adjustWeight(by: Int) {
        val weight = (edge.weight + by).coerceIn(0, 99)
        if (weight == edge.weight) return
        step = 0
        when (activeEdge) {
            0 -> ab = weight
            1 -> ac = weight
            2 -> cb = weight
        }
    }

    TraceLesson(
        "图最短路径",
        onBack,
        backLabel,
        experiment = {
            WorkPanel {
                Text("起点 A · 终点 B", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GraphMethod.entries.forEach { option ->
                        FilterChip(
                            method == option,
                            onClick = {
                                if (method != option) {
                                    step = 0
                                    method = option
                                }
                            },
                            label = { Text(option.label) },
                        )
                    }
                }
                Text(method.objective, color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                GraphDrawing(graph, frame, activeEdge, zoom) { activeEdge = it }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { zoom -= 20 }, enabled = zoom > 80) { Text("缩小") }
                    Text("${zoom}%", style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { zoom += 20 }, enabled = zoom < 140) { Text("放大") }
                }
                Text("边权 · 点击图中边可选择", style = MaterialTheme.typography.labelLarge, color = SecondaryText)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    graph.edges.forEachIndexed { index, item ->
                        FilterChip(index == activeEdge, onClick = { activeEdge = index }, label = { Text(edgeLabel(item)) })
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { adjustWeight(-1) }, enabled = edge.weight > 0) { Text("减权重") }
                    Text("${edgeLabel(edge)} · ${edge.weight}", color = Amber)
                    TextButton(onClick = { adjustWeight(1) }, enabled = edge.weight < 99) { Text("加权重") }
                }
            }
            WorkPanel {
                val queueLabel = if (method == GraphMethod.BFS) "队列" else "优先队列"
                val queue = frame.queue.joinToString("、") {
                    if (method == GraphMethod.BFS) vertexName(it.node) else "${vertexName(it.node)}(${it.distance})"
                }
                Text("$queueLabel · ${queue.ifEmpty { "空" }}", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(frame.distances.mapIndexed { index, value -> "${vertexName(index)} ${value ?: "∞"}" }.joinToString("  ·  "))
                Text(graphExplanation(frame), color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
                if (frame.action == GraphAction.FINISH && frame.path.isNotEmpty()) {
                    Text("路径 · ${frame.path.joinToString(" → ", transform = ::vertexName)}", color = Mint)
                    Text("边数 ${frame.path.size - 1} · 权重和 ${graph.pathWeight(frame.path)}", color = Mint)
                }
            }
            key(graph, method) { LessonPlayback(step, frames.lastIndex) { step = it } }
        },
        code = { WorkPanel { CodePanel(graphCode(method), frame.action.line, "${method.label} 伪代码") } },
    )
}

@Composable
private fun GraphDrawing(
    graph: GraphCase,
    frame: GraphFrame,
    selected: Int,
    zoom: Int,
    onSelect: (Int) -> Unit,
) {
    val text = rememberTextMeasurer()
    val zoomScale = zoom / 100f
    val pathEdges = frame.path.zipWithNext()
    val edgeColors = graph.edges.mapIndexed { index, edge ->
        val onPath = pathEdges.any { (a, b) -> (a == edge.from && b == edge.to) || (a == edge.to && b == edge.from) }
        animateColorAsState(
            when {
                onPath -> Mint
                frame.edge == edge || index == selected -> Amber
                else -> SecondaryText
            },
            tween(StudyStyle.quickMs), label = "graph-edge",
        ).value
    }
    val vertexCount = frame.distances.size
    val nodeColors = List(vertexCount) { node ->
        animateColorAsState(
            when {
                node == frame.current -> Amber
                node in frame.path || node in frame.settled -> Mint
                else -> SecondaryText
            },
            tween(StudyStyle.quickMs), label = "graph-node",
        ).value
    }
    val nodeFocus = List(vertexCount) { node ->
        animateFloatAsState(if (node == frame.current) 1f else 0f, tween(StudyStyle.quickMs), label = "graph-focus").value
    }
    Canvas(
        Modifier.fillMaxWidth().height(196.dp).clip(RoundedCornerShape(10.dp)).background(Ink)
            .semantics {
                contentDescription = graph.edges.joinToString("，") { "${edgeLabel(it)} 权重 ${it.weight}" } +
                    "；当前距离 " + frame.distances.mapIndexed { index, value -> "${vertexName(index)} ${value ?: "无限"}" }.joinToString("，")
            }
            .pointerInput(graph.edges, zoom) {
                detectTapGestures { point ->
                    val dimension = Size(size.width.toFloat(), size.height.toFloat())
                    val center = Offset(dimension.width / 2, dimension.height / 2)
                    val unscaled = center + (point - center) / zoomScale
                    val positions = graphPositions(dimension)
                    val weights = graph.edges.map { labelPosition(positions, it) }
                    val nearest = weights.indices.minByOrNull { (weights[it] - unscaled).getDistance() }
                    if (nearest != null && (weights[nearest] - unscaled).getDistance() < 33.dp.toPx()) {
                        onSelect(nearest)
                    }
                }
            },
    ) {
        val positions = graphPositions(size)
        scale(zoomScale, zoomScale) {
            graph.edges.forEachIndexed { index, edge ->
                val onPath = pathEdges.any { (a, b) -> (a == edge.from && b == edge.to) || (a == edge.to && b == edge.from) }
                drawLine(edgeColors[index], positions[edge.from], positions[edge.to], strokeWidth = if (onPath) 3.dp.toPx() else 2.dp.toPx())
                val center = labelPosition(positions, edge)
                drawRoundRect(
                    Panel, center - Offset(13.dp.toPx(), 10.dp.toPx()), Size(26.dp.toPx(), 20.dp.toPx()),
                    CornerRadius(6.dp.toPx()),
                )
                centeredLabel(text, edge.weight.toString(), center, edgeColors[index])
            }
            positions.forEachIndexed { node, point ->
                val focus = nodeFocus[node]
                if (focus > 0f) drawCircle(Amber.copy(alpha = .28f * focus), (19.dp + 5.dp * focus).toPx(), point)
                drawCircle(nodeColors[node], 19.dp.toPx(), point)
                drawCircle(Panel, 16.dp.toPx(), point)
                centeredLabel(text, vertexName(node), point, nodeColors[node])
                val distance = frame.distances.getOrNull(node)
                smallLabel(text, "d=${distance ?: "∞"}", point + Offset(0f, 27.dp.toPx()), if (distance != null) Mint else SecondaryText)
            }
        }
    }
}

private fun DrawScope.centeredLabel(measurer: TextMeasurer, label: String, point: Offset, color: Color) {
    val measured = measurer.measure(AnnotatedString(label), style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold))
    val start = point - Offset(measured.size.width / 2f, measured.size.height / 2f)
    drawText(measured, color = color, topLeft = start)
}

private fun DrawScope.smallLabel(measurer: TextMeasurer, label: String, point: Offset, color: Color) {
    val measured = measurer.measure(AnnotatedString(label), style = TextStyle(fontSize = 11.sp))
    drawText(measured, color = color, topLeft = point - Offset(measured.size.width / 2f, measured.size.height / 2f))
}

private fun graphPositions(size: Size): List<Offset> = listOf(
    Offset(size.width * .20f, size.height * .28f),
    Offset(size.width * .80f, size.height * .28f),
    Offset(size.width * .50f, size.height * .75f),
)

private fun labelPosition(positions: List<Offset>, edge: GraphEdge): Offset =
    (positions[edge.from] + positions[edge.to]) / 2f

private fun vertexName(node: Int): String = ('A' + node).toString()

private fun edgeLabel(edge: GraphEdge): String = "${vertexName(edge.from)}—${vertexName(edge.to)}"

private fun graphExplanation(frame: GraphFrame): String = when (frame.action) {
    GraphAction.INITIALIZE -> "将起点加入队列，距离为 0。"
    GraphAction.TAKE -> "取出 ${vertexName(checkNotNull(frame.current))}。"
    GraphAction.SKIP_OUTDATED -> "略过已经失效的距离记录。"
    GraphAction.INSPECT -> "检查边 ${edgeLabel(checkNotNull(frame.edge))}。"
    GraphAction.IMPROVE -> "发现更短的候选，更新距离和前驱。"
    GraphAction.FINISH -> if (frame.path.isEmpty()) "终点不可达。" else "从终点沿前驱回溯得到路径。"
}
