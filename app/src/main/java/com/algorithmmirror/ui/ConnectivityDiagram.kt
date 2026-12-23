package com.algorithmmirror.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.ConnectivityFrame
import com.algorithmmirror.experiment.Forest
import com.algorithmmirror.experiment.WeightedEdge

// Give each leaf a slot, then center its parent over the occupied interval.
private fun columns(forest: Forest): List<Float> {
    val positions = FloatArray(forest.parent.size)
    var slots = 0
    fun visit(i: Int) {
        val start = slots
        forest.parent.forEachIndexed { child, p -> if (child != i && p == i) visit(child) }
        if (slots == start) slots++
        positions[i] = (start + slots) / 2f
    }
    forest.groups.keys.forEach(::visit)
    return positions.map { it / slots }
}

@Composable
internal fun ConnectivityDiagram(frame: ConnectivityFrame, edges: List<WeightedEdge>) {
    val forest = frame.forest
    val graph = edges.isNotEmpty()
    val indexes = forest.parent.indices
    val diameter = 34.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val description = if (graph) "无向原图，" + edges.joinToString { "${it.label} 权重 ${it.weight}" }
        else "并查集父指针，" + indexes.joinToString { "节点 $it 指向 ${forest.parent[it]}" }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        val width = maxOf(maxWidth, diameter * indexes.count() * 1.12f)
        val step = diameter * 1.5f
        val col = if (graph) listOf(.18f, .82f, .18f, .82f) else columns(forest)
        val row = indexes.map { if (graph) it / 2 * 2 else forest.path(it).lastIndex }
        val xs = indexes.map { animateDpAsState(width * col[it], label = "横坐标").value }
        val ys = indexes.map { animateDpAsState(step * row[it] + diameter / 2, label = "层级").value }
        val tints = edges.map { edge ->
            animateColorAsState(
                when {
                    edge in frame.accepted -> Mint
                    edge in frame.skipped -> Coral
                    edge == frame.current -> Amber
                    else -> SecondaryText
                },
                tween(StudyStyle.quickMs), label = "边颜色",
            ).value
        }
        val strokes = edges.map { edge ->
            animateFloatAsState(
                if (edge == frame.current || edge in frame.accepted) 4f else 1.5f,
                tween(StudyStyle.quickMs), label = "边宽",
            ).value
        }
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            Box(Modifier.width(width).height(diameter + step * 2)
                .clearAndSetSemantics { contentDescription = description }) {
                Canvas(Modifier.matchParentSize()) {
                    fun center(i: Int) = Offset(xs[i].toPx(), ys[i].toPx())
                    if (graph) {
                        edges.forEachIndexed { index, edge ->
                            val dashed = if (edge in frame.skipped) PathEffect.dashPathEffect(floatArrayOf(12f, 8f)) else null
                            drawLine(tints[index], center(edge.u), center(edge.v), strokes[index].dp.toPx(), pathEffect = dashed)
                        }
                    } else for (i in indexes) {
                        val p = forest.parent[i]
                        if (i == p) continue
                        val delta = center(p) - center(i)
                        if (delta.getDistance() < diameter.toPx()) continue
                        val unit = delta / delta.getDistance()
                        val end = center(p) - unit * (diameter.toPx() / 2)
                        val wing = Offset(-unit.y, unit.x) * 4.dp.toPx()
                        val tail = end - unit * 8.dp.toPx()
                        drawLine(Amber, center(i), end, 2.dp.toPx())
                        drawLine(Amber, end, tail + wing, 2.dp.toPx())
                        drawLine(Amber, end, tail - wing, 2.dp.toPx())
                    }
                }
                indexes.forEach { i ->
                    val active = frame.paths.any { i in it } || frame.current?.let { i == it.u || i == it.v } == true
                    Box(Modifier.offset(xs[i] - diameter / 2, ys[i] - diameter / 2)
                        .size(diameter).background(motionColor(if (active) Amber else MintPanel), CircleShape),
                        contentAlignment = Alignment.Center) {
                        Text("$i", color = motionColor(if (active) Ink else Mint), style = StudyStyle.heading)
                    }
                }
                edges.forEach { edge ->
                    val x = (xs[edge.u] + xs[edge.v]) / 2
                    val y = (ys[edge.u] + ys[edge.v]) / 2
                    Box(Modifier.offset(x - diameter / 2, y - diameter / 2).size(diameter)
                        .background(Ink, CircleShape), contentAlignment = Alignment.Center) {
                        Text(edge.weight.toString(), color = motionColor(if (edge == frame.current) Amber else PrimaryText))
                    }
                }
            }
        }
    }
}
