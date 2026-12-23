package com.algorithmmirror.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal data class NodeSpec(
    val id: Int,
    val label: String,
    val value: String,
    val position: Offset,
)

internal data class EdgeSpec(val from: Int, val to: Int, val touched: Boolean = false)

@Composable
internal fun NodeGraph(
    nodes: List<NodeSpec>,
    edges: List<EdgeSpec>,
    current: Int?,
    visited: List<Int>,
    onNode: (Int) -> Unit,
) {
    if (nodes.isEmpty()) return
    val nodeSize = 48.dp
    val height = if (nodes.size == 1) 64.dp else 152.dp
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(height)) {
        val spanX = (maxWidth - nodeSize).coerceAtLeast(0.dp)
        val spanY = height - nodeSize
        fun point(id: Int): Offset = nodes.firstOrNull { it.id == id }?.position ?: Offset(.5f, .5f)
        val edgeColors = edges.map { edge ->
            animateColorAsState(
                if (edge.touched) Amber else SecondaryText,
                tween(StudyStyle.quickMs), label = "edge",
            ).value
        }
        val edgeStrokes = edges.map { edge ->
            animateFloatAsState(if (edge.touched) 3f else 2f, tween(StudyStyle.quickMs), label = "stroke").value
        }
        Canvas(Modifier.fillMaxSize()) {
            fun center(id: Int): Offset {
                val offset = if (nodes.size == 1) Offset(.5f, .5f) else point(id)
                return Offset((spanX * offset.x + nodeSize / 2).toPx(), (spanY * offset.y + nodeSize / 2).toPx())
            }
            edges.forEachIndexed { index, edge ->
                drawLine(edgeColors[index], center(edge.from), center(edge.to), strokeWidth = edgeStrokes[index].dp.toPx())
            }
        }
        nodes.forEach { spec ->
            val position = if (nodes.size == 1) Offset(.5f, .5f) else spec.position
            val state = when (spec.id) {
                current -> "当前节点"
                in visited -> "已访问"
                else -> "未访问"
            }
            Surface(
                onClick = { onNode(spec.id) },
                modifier = Modifier.offset(spanX * position.x, spanY * position.y).size(nodeSize)
                    .semantics { contentDescription = "节点 ${spec.label}，值 ${spec.value}，$state" },
                color = motionColor(if (spec.id in visited) MintPanel else Ink),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, motionColor(if (spec.id == current) Amber else Divider)),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(spec.label, color = motionColor(if (spec.id == current) Amber else PrimaryText), style = MaterialTheme.typography.labelLarge)
                        Text(spec.value, color = SecondaryText, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
