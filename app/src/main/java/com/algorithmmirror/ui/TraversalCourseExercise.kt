package com.algorithmmirror.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.DfsAction
import com.algorithmmirror.experiment.DfsGraph
import com.algorithmmirror.experiment.LessonTreeNode
import com.algorithmmirror.experiment.TreeAction
import com.algorithmmirror.experiment.TreeOrder
import com.algorithmmirror.experiment.dfsCode
import com.algorithmmirror.experiment.dfsExample
import com.algorithmmirror.experiment.dfsTrace
import com.algorithmmirror.experiment.traversalLabel
import com.algorithmmirror.experiment.treeCode
import com.algorithmmirror.experiment.treeExample
import com.algorithmmirror.experiment.treeTrace

private val graphLayout = listOf(Offset(.5f, 0f), Offset(.16f, .5f), Offset(.84f, .5f), Offset(.5f, 1f))
private val treeLayout = listOf(Offset(.5f, 0f), Offset(.24f, .5f), Offset(.84f, .5f), Offset(0f, 1f), Offset(.49f, 1f))

@Composable
internal fun DfsExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val graph = remember(scenario) { when (scenario) {
        "empty" -> DfsGraph(emptyList())
        "single" -> DfsGraph(listOf(7))
        else -> dfsExample
    } }
    val frames = remember(graph) { dfsTrace(graph) }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val current = frame.stack.lastOrNull()
    var message by remember(step) { mutableStateOf<String?>(null) }
    val detail = when (frame.action) {
        DfsAction.START -> "准备从起点访问图。"
        DfsAction.EMPTY -> "空图 · 没有节点可访问"
        DfsAction.ENTER -> "进入节点 ${frame.node.label()}，将它加入递归栈。"
        DfsAction.CHOOSE -> "选择下一未访问邻点，按字母顺序检查。"
        DfsAction.SKIP -> "节点 ${frame.neighbor.label()} 已访问，跳过这条边。"
        DfsAction.RETURN -> if (current == null) "节点 ${frame.node.label()} 返回 · 调用栈已空"
            else "节点 ${frame.node.label()} 返回到 ${current.label()}"
        DfsAction.FINISH -> "深度优先搜索结束"
    }
    val values = graph.values.mapIndexed { id, value -> id to value }.toMap()
    val neighborChoices = if (frame.action == DfsAction.CHOOSE) graph.neighbors(checkNotNull(current)) else emptyList()
    ExerciseWithCode(dfsCode, frame.action.line) {
        LessonPlayback(step, frames.lastIndex, choose = { jump ->
            fun pick(id: Int) {
                message = when {
                    frame.action != DfsAction.CHOOSE -> "节点 ${id.label()} · 值 ${values.getValue(id)}"
                    id !in neighborChoices -> "请选择当前节点的邻点。"
                    id in frame.visited -> "节点 ${id.label()} 已访问。"
                    id != frame.neighbor -> "还有字母更靠前的未访问邻点。"
                    else -> {
                        jump(step + 1)
                        null
                    }
                }
            }
            Outcome(detail)
            NodeGraph(
                nodes = values.map { (id, value) -> NodeSpec(id, id.label(), value.toString(), graphLayout[id]) },
                edges = graph.edges.map { (from, to) -> EdgeSpec(from, to, current == from || current == to) },
                current = current,
                visited = frame.visited,
                onNode = ::pick,
            )
            Text("递归栈底到栈顶 · ${sequence(frame.stack)}", color = SecondaryText)
            Text("访问 · ${sequence(frame.visited)}", color = SecondaryText)
            if (neighborChoices.isNotEmpty()) TraversalNodeButtons(neighborChoices, "访问", ::pick)
            message?.let { Outcome(it) }
        }) { onStep(it, frames.lastIndex) }
    }
}

@Composable
internal fun TreeExercise(scenario: String, savedStep: Int, onStep: (Int, Int) -> Unit) {
    val order = when (scenario) {
        "in" -> TreeOrder.INORDER
        "post" -> TreeOrder.POSTORDER
        else -> TreeOrder.PREORDER
    }
    val root = when (scenario) {
        "empty" -> null
        "single" -> LessonTreeNode(0, 7)
        else -> treeExample
    }
    val frames = remember(root, order) { treeTrace(root, order) }
    val nodes = remember(frames) { frames.filter { it.action == TreeAction.ENTER }.map { checkNotNull(it.node) }.sortedBy { it.id } }
    val values = remember(nodes) { nodes.associate { it.id to it.value } }
    val edges = remember(nodes) { nodes.flatMap { parent -> listOfNotNull(parent.left, parent.right).map { parent.id to it.id } } }
    val step = savedStep.coerceIn(frames.indices)
    val frame = frames[step]
    val next = frames.getOrNull(step + 1)
    val askVisit = next?.action == TreeAction.VISIT
    val node = frame.node?.id.label()
    val detail = when (frame.action) {
        TreeAction.START -> "${order.label}遍历准备开始。"
        TreeAction.EMPTY -> "空树 · 没有节点可访问"
        TreeAction.ENTER -> "进入节点 $node 的递归调用。"
        TreeAction.LEFT -> "处理 $node 的左子树。"
        TreeAction.RIGHT -> "处理 $node 的右子树。"
        TreeAction.VISIT -> "记录节点 $node 的访问。"
        TreeAction.RETURN -> "节点 $node 返回 · 栈顶 ${frame.stack.lastOrNull().label()}"
        TreeAction.FINISH -> "${order.label}遍历结束"
    }
    var message by remember(step) { mutableStateOf<String?>(null) }
    ExerciseWithCode(treeCode(order), frame.codeLine) {
        LessonPlayback(step, frames.lastIndex, choose = { jump ->
            fun pick(id: Int) {
                message = if (askVisit) {
                    if (id == next?.node?.id) {
                        jump(step + 1)
                        null
                    } else "再看${order.label}中记录当前根节点的时机。"
                } else {
                    val rank = frame.visited.indexOf(id) + 1
                    if (rank == 0) "节点 ${id.label()} 尚未记录访问。" else "节点 ${id.label()} 是第 $rank 个访问节点。"
                }
            }
            Outcome(detail)
            if (askVisit) Text("选择下一个要记录访问的节点。", color = SecondaryText)
            message?.let { Outcome(it) }
            NodeGraph(
                nodes = values.map { (id, value) -> NodeSpec(id, id.label(), value.toString(), treeLayout[id]) },
                edges = edges.map { (from, to) ->
                    val top = frame.stack.lastOrNull()
                    EdgeSpec(from, to, top == from || top == to)
                },
                current = frame.stack.lastOrNull(),
                visited = frame.visited,
                onNode = ::pick,
            )
            Text("访问 · ${sequence(frame.visited)}", color = SecondaryText)
            Text("递归栈底到栈顶 · ${sequence(frame.stack)}", color = SecondaryText)
            if (values.isNotEmpty()) TraversalNodeButtons(values.keys.toList(), if (askVisit) "访问" else "查看", ::pick)
        }) { onStep(it, frames.lastIndex) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TraversalNodeButtons(nodes: List<Int>, verb: String, onNode: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        nodes.forEach { id ->
            OutlinedButton(onClick = { onNode(id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("$verb ${id.label()}") }
        }
    }
}

private fun Int?.label(): String = this?.let(::traversalLabel) ?: "空"

private fun sequence(nodes: List<Int>): String = nodes.joinToString(" → ") { it.label() }.ifEmpty { "空" }
