package com.algorithmmirror.experiment

/** 步骤练习的结构化视觉状态：全部由生成题目时的同一条确定性轨迹派生。 */
internal sealed interface PracticeVisual

/** 数组 / 排序 / 窗口 / 前缀和 / dp 一维表等线性结构。 */
internal data class ArrayVisual(
    val values: List<String>,
    val active: Set<Int> = emptySet(),
    val sortedFrom: Int = values.size,
    val prefixSize: Int = 0,
    val note: String? = null,
) : PracticeVisual

/** 链表：next 指针、previous / current / 暂存后继与失去可达性的节点。 */
internal data class ListVisual(
    val nodes: List<String>,
    val next: List<Int?>,
    val previous: Int? = null,
    val current: Int? = null,
    val savedNext: Int? = null,
    val lost: Set<Int> = emptySet(),
    val note: String? = null,
) : PracticeVisual

internal data class StackVisual(val items: List<String>, val note: String? = null) : PracticeVisual

internal data class QueueVisual(
    val items: List<String>,
    val removed: List<String> = emptyList(),
    val note: String? = null,
) : PracticeVisual

/** 最小堆按层序数组呈现，同时标出焦点与违反堆序的下标。 */
internal data class HeapVisual(
    val values: List<Int>,
    val active: Set<Int> = emptySet(),
    val violations: Set<Int> = emptySet(),
    val note: String? = null,
) : PracticeVisual

/** 图：邻接边、当前节点、已访问顺序与活跃边。 */
internal data class GraphVisual(
    val nodeLabels: List<String>,
    val edges: List<Pair<Int, Int>>,
    val activeNodes: Set<Int> = emptySet(),
    val visited: List<Int> = emptyList(),
    val activeEdges: Set<Pair<Int, Int>> = emptySet(),
    val note: String? = null,
) : PracticeVisual

/** 并查集：parent 数组与当前合并涉及的下标。 */
internal data class UnionFindVisual(
    val parent: List<Int>,
    val active: Set<Int> = emptySet(),
    val note: String? = null,
) : PracticeVisual

internal data class TreeNodeVisual(
    val id: Int,
    val label: String,
    val value: String,
    val depth: Int,
    val slot: Int,
    val left: Int? = null,
    val right: Int? = null,
)

/** 树 / 递归状态树：按深度与层内位置布局，标出当前节点与已记录节点。 */
internal data class TreeVisual(
    val nodes: List<TreeNodeVisual>,
    val active: Int? = null,
    val visited: Set<Int> = emptySet(),
    val note: String? = null,
) : PracticeVisual

/** 二维 dp 表：当前单元格与行列表头。 */
internal data class DpTableVisual(
    val rows: List<List<String>>,
    val row: Int,
    val col: Int,
    val rowLabels: List<String>,
    val colLabels: List<String>,
    val note: String? = null,
) : PracticeVisual

/** 文本与模式串的对齐视图：标出当前 i / j 与命中起点，供字符串匹配使用。 */
internal data class TextAlignVisual(
    val text: String,
    val pattern: String,
    val phase: String,
    val textIndex: Int,
    val patternIndex: Int,
    val matches: List<Int> = emptyList(),
    val note: String? = null,
) : PracticeVisual

/** 需要同时观察两块结构时组合展示，例如数组 + 栈、图 + 栈。 */
internal data class CompositeVisual(val parts: List<PracticeVisual>) : PracticeVisual

internal fun PracticeVisual.describe(): String = when (this) {
    is ArrayVisual -> "数组 " + values.joinToString(", ") + (note?.let { " · $it" } ?: "")
    is ListVisual -> "链表节点 " + nodes.size + " 个，next " +
        next.mapIndexed { index, target -> "$index→${target ?: "空"}" }.joinToString(", ") +
        (note?.let { " · $it" } ?: "")
    is StackVisual -> "栈（底到顶）" + items.joinToString(", ").ifEmpty { "空" } + (note?.let { " · $it" } ?: "")
    is QueueVisual -> "队列（头到尾）" + items.joinToString(", ").ifEmpty { "空" } + (note?.let { " · $it" } ?: "")
    is HeapVisual -> "堆数组 " + values.joinToString(", ") + (note?.let { " · $it" } ?: "")
    is GraphVisual -> "图节点 " + nodeLabels.joinToString("、") + "，边 " +
        edges.joinToString(", ") { "${nodeLabels.getOrElse(it.first) { "?" }}–${nodeLabels.getOrElse(it.second) { "?" }}" } +
        (note?.let { " · $it" } ?: "")
    is UnionFindVisual -> "parent " + parent.joinToString(", ") + (note?.let { " · $it" } ?: "")
    is TreeVisual -> "树节点 " + nodes.size + " 个" + (note?.let { " · $it" } ?: "")
    is DpTableVisual -> "dp 表 " + rows.size + " 行 × " + (rows.firstOrNull()?.size ?: 0) + " 列，当前 [$row][$col]" +
        (note?.let { " · $it" } ?: "")
    is TextAlignVisual -> "文本 \"$text\"，模式 \"$pattern\"，当前 i=$textIndex，j=$patternIndex，命中 $matches" +
        (note?.let { " · $it" } ?: "")
    is CompositeVisual -> parts.joinToString("；") { it.describe() }
}

/**
 * 取得某一步的结构化视觉。与 [stepPractice] 读取同一条轨迹、同一组固定 seed，
 * 因此题目、答案、伪代码行与视觉状态不会各自漂移。
 */
internal fun practiceVisual(practice: StepPractice, index: Int): PracticeVisual? =
    practiceVisual(practice.interaction, practice.seed, index)

internal fun practiceVisual(kind: CourseInteraction, seed: Int, index: Int): PracticeVisual? =
    practiceVisuals(kind, seed).getOrNull(index)

private fun practiceVisuals(kind: CourseInteraction, seed: Int): List<PracticeVisual> = when (kind) {
    CourseInteraction.BINARY_BOUNDARY -> binaryVisuals(seed)
    CourseInteraction.MIN_HEAP -> heapVisuals(seed)
    CourseInteraction.UNION_FIND -> unionVisuals(seed)
    CourseInteraction.TOPOLOGICAL -> topologicalVisuals(seed)
    CourseInteraction.MONOTONIC_STACK -> monotonicVisuals(seed)
    CourseInteraction.COIN_CHANGE -> coinVisuals(seed)
    CourseInteraction.GREEDY_INTERVALS -> greedyVisuals(seed)
    CourseInteraction.PREFIX_SUM -> prefixVisuals(seed)
    CourseInteraction.DIFFERENCE_ARRAY -> differenceVisuals(seed)
    CourseInteraction.LINKED_SUCCESSOR -> listVisuals(seed)
    CourseInteraction.BRACKET_STACK -> bracketVisuals(seed)
    CourseInteraction.FIFO_QUEUE -> fifoVisuals(seed)
    CourseInteraction.BUBBLE_SORT -> bubbleVisuals(seed)
    CourseInteraction.INSERTION_SORT -> insertionVisuals(seed)
    CourseInteraction.MERGE_SORT -> mergeVisuals(seed)
    CourseInteraction.QUICK_PARTITION -> quickVisuals(seed)
    CourseInteraction.GRAPH_OBJECTIVE -> pathVisuals(seed)
    CourseInteraction.GRAPH_DFS -> dfsVisuals(seed)
    CourseInteraction.TREE_TRAVERSALS -> treeVisuals(seed)
    CourseInteraction.KRUSKAL -> kruskalVisuals(seed)
    CourseInteraction.LOWER_BOUND -> boundVisuals(seed)
    CourseInteraction.SLIDING_WINDOW -> windowVisuals(seed)
    CourseInteraction.ZERO_ONE_KNAPSACK -> knapsackVisuals(seed)
    CourseInteraction.BACKTRACK_SUBSETS -> backtrackVisuals(seed)
    CourseInteraction.LCS_TABLE -> lcsVisuals(seed)
    CourseInteraction.MONOTONIC_DEQUE -> dequeVisuals(seed)
    CourseInteraction.KMP_MATCH -> kmpVisuals(seed)
    CourseInteraction.TRIE_LOOKUP -> trieVisuals(seed)
}

private fun numbers(values: List<Int>) = values.map(Int::toString)

private fun binaryVisuals(seed: Int): List<PracticeVisual> {
    val x = 2 + Math.floorMod(seed, 5)
    val values = listOf(x, x + 2, x + 4, x + 6)
    val target = if (Math.floorMod(seed, 2) == 0) values[2] else x + 1
    return binarySearch(values, target, LoopCondition.INCLUSIVE).frames.map { frame ->
        ArrayVisual(
            numbers(values),
            active = listOfNotNull(frame.left, frame.right, frame.mid).toSet(),
            note = "目标 $target · 候选 [${frame.left}, ${frame.right}] · mid = ${frame.mid ?: "—"}",
        )
    }
}

private fun heapVisuals(seed: Int): List<PracticeVisual> {
    val insert = if (Math.floorMod(seed, 2) == 0) 2 + Math.floorMod(seed, 4) else null
    return heapTrace(listOf(1, 4, 2, 9, 6, 5), insert).map { frame ->
        HeapVisual(frame.values, frame.focus.toSet(), frame.violations.toSet(), frame.action +
            (if (insert != null) " · 插入 $insert" else " · 取出最小值"))
    }
}

private fun unionVisuals(seed: Int): List<PracticeVisual> {
    val scenario = if (Math.floorMod(seed, 2) == 0) "basic" else "order"
    return unionTrace(scenario, 3, 4).frames.map { frame ->
        UnionFindVisual(
            frame.forest.parent,
            listOfNotNull(frame.question?.left?.firstOrNull(), frame.question?.right?.firstOrNull()).toSet(),
            frame.forest.components,
        )
    }
}

private fun topologicalVisuals(seed: Int): List<PracticeVisual> {
    val graph = dependencyCases.getValue(if (Math.floorMod(seed, 2) == 0) "dag" else "cycle")
    val actions = mutableListOf<Int>()
    var state = graph.replay(emptyList())
    while (!state.done) {
        val node = state.ready.firstOrNull() ?: break
        actions += node
        state = graph.replay(actions)
        while (state.pending != null) {
            val target = state.remaining.firstOrNull { it.first == state.pending } ?: break
            val edge = graph.edges.indexOfFirst { it == target }
            if (edge < 0) break
            actions += -(edge + 1)
            state = graph.replay(actions)
        }
    }
    val labels = graph.replay(emptyList()).degree.indices.map(Int::toString)
    return (0..actions.size).map { size ->
        val order = graph.replay(actions.take(size))
        GraphVisual(
            nodeLabels = labels,
            edges = graph.edges,
            activeNodes = (order.output + listOfNotNull(order.pending)).toSet(),
            visited = order.output,
            activeEdges = order.remaining.toSet(),
            note = "入度 " + order.degree.mapIndexed { node, value -> "$node:$value" }.joinToString("  ") +
                if (order.cyclic) " · 存在环" else "",
        )
    }
}

private fun monotonicVisuals(seed: Int): List<PracticeVisual> {
    val trace = monotonicTrace(if (Math.floorMod(seed, 2) == 0) "sample" else "duplicates")
    return trace.frames.map { frame ->
        CompositeVisual(listOf(
            ArrayVisual(
                numbers(frame.values),
                active = setOf(frame.current).filter { it >= 0 }.toSet(),
                note = "当前下标 ${frame.current}",
            ),
            StackVisual(frame.stack.map { "$it:${frame.values.getOrElse(it) { 0 }}" }, "栈中存下标"),
            ArrayVisual(
                frame.answers.map { it?.toString() ?: "?" },
                active = setOf(frame.popped).filter { it >= 0 }.toSet(),
                note = "answer",
            ),
        ))
    }
}

private fun coinVisuals(seed: Int): List<PracticeVisual> {
    val trace = coinChangeTrace(if (Math.floorMod(seed, 2) == 0) "sample" else "impossible")
    return trace.frames.map { frame ->
        ArrayVisual(
            frame.table.map { value -> when (value) { null -> "?"; -1 -> "∞"; else -> value.toString() } },
            active = setOf(frame.cell).filter { it in 0..frame.amount }.toSet(),
            note = "硬币 ${frame.coins.joinToString(", ")} · 目标 ${frame.amount} 元",
        )
    }
}

private fun greedyVisuals(seed: Int): List<PracticeVisual> {
    val trace = greedyTrace(if (Math.floorMod(seed, 2) == 0) "sample" else "overlap")
    return trace.frames.map { frame ->
        val chosen = frame.chosen.map { interval -> frame.ordered.indexOf(interval) }.filter { it >= 0 }.toSet()
        ArrayVisual(
            frame.ordered.map { it.label },
            active = chosen + frame.index.takeIf { it in frame.ordered.indices }.let(::listOfNotNull),
            sortedFrom = 0,
            note = "按结束时间排序 · lastEnd = ${if (frame.lastEnd == Int.MIN_VALUE) "未选" else frame.lastEnd}",
        )
    }
}

private fun prefixVisuals(seed: Int): List<PracticeVisual> {
    val trace = prefixTrace(if (Math.floorMod(seed, 2) == 0) "sample" else "negative")
    return trace.frames.map { frame ->
        CompositeVisual(listOf(
            ArrayVisual(numbers(frame.values), note = "原数组"),
            ArrayVisual(
                numbers(frame.prefix),
                active = setOf(frame.cell).filter { it >= 0 }.toSet(),
                note = if (frame.cell >= 0) "计算 prefix[${frame.cell}]"
                else "查询 [${frame.left}, ${frame.right})",
            ),
        ))
    }
}

private fun differenceVisuals(seed: Int): List<PracticeVisual> {
    val trace = differenceTrace(if (Math.floorMod(seed, 2) == 0) "sample" else "boundary")
    return trace.frames.map { frame ->
        CompositeVisual(listOf(
            ArrayVisual(numbers(frame.values), note = "还原后的数组"),
            ArrayVisual(
                numbers(frame.diff),
                active = listOf(frame.left, frame.right).filter { it in frame.diff.indices }.toSet(),
                note = if (frame.right > frame.left) "更新 [${frame.left}, ${frame.right}) 加 ${frame.delta}" else "差分起点",
            ),
        ))
    }
}

private fun listVisuals(seed: Int): List<PracticeVisual> {
    val preserve = Math.floorMod(seed, 2) == 0
    return reversalTrace(4, preserve).map { frame ->
        ListVisual(
            nodes = linkedReversalExample.map(Int::toString),
            next = frame.links,
            previous = frame.previous,
            current = frame.current,
            savedNext = frame.next,
            lost = frame.lost.toSet(),
            note = if (preserve) "已保存后继" else "未保存后继",
        )
    }
}

private fun bracketVisuals(seed: Int): List<PracticeVisual> {
    val input = if (Math.floorMod(seed, 2) == 0) bracketExample else "([)]"
    return bracketTrace(input).map { frame ->
        CompositeVisual(listOf(
            ArrayVisual(
                input.map(Char::toString),
                active = setOf(frame.consumed - 1).filter { it >= 0 }.toSet(),
                note = "已读 ${frame.consumed}/${input.length}",
            ),
            StackVisual(frame.stack.map(Char::toString), "栈底 → 栈顶"),
        ))
    }
}

private fun fifoVisuals(seed: Int): List<PracticeVisual> {
    val operations = if (Math.floorMod(seed, 2) == 0) fifoBfsExample else fifoEmptyExample
    return fifoTrace(operations).map { frame ->
        QueueVisual(frame.queue, frame.removed, "操作 ${frame.action.name}")
    }
}

private fun bubbleVisuals(seed: Int): List<PracticeVisual> {
    val values = if (Math.floorMod(seed, 2) == 0) bubbleExample else listOf(3, 1, 2)
    return bubbleTrace(values).map { frame ->
        ArrayVisual(
            numbers(frame.values),
            active = frame.leftIndex?.let { setOf(it, it + 1) }.orEmpty(),
            sortedFrom = frame.sortedFrom,
            note = "第 ${frame.pass} 轮 · ${frame.action}",
        )
    }
}

private fun insertionVisuals(seed: Int): List<PracticeVisual> {
    val values = if (Math.floorMod(seed, 2) == 0) insertionExample else listOf(3, 1, 2)
    return insertionTrace(values).map { frame ->
        ArrayVisual(
            frame.values.map { it?.toString() ?: "空位" },
            active = listOfNotNull(frame.hole, frame.neighbor).toSet(),
            prefixSize = frame.prefixSize,
            note = "key = ${frame.key ?: "—"}",
        )
    }
}

private fun mergeVisuals(seed: Int): List<PracticeVisual> {
    val values = if (Math.floorMod(seed, 2) == 0) mergeExample else listOf(2, 1, 3, 4, 1)
    return mergeTrace(values).map { frame ->
        ArrayVisual(
            numbers(frame.values),
            active = (frame.start until frame.end).toSet(),
            sortedFrom = 0,
            note = "区间 [${frame.start}, ${frame.end}) · ${frame.action}",
        )
    }
}

private fun quickVisuals(seed: Int): List<PracticeVisual> {
    val values = if (Math.floorMod(seed, 2) == 0) partitionExample else listOf(2, 2, 2, 1)
    return partitionTrace(values).map { frame ->
        ArrayVisual(
            numbers(frame.values),
            active = listOfNotNull(frame.scan, frame.pivotIndex).toSet(),
            prefixSize = frame.boundary,
            note = "基准 ${frame.pivot ?: "—"} · 边界 ${frame.boundary}",
        )
    }
}

private fun pathVisuals(seed: Int): List<PracticeVisual> {
    val method = if (Math.floorMod(seed, 2) == 0) GraphMethod.BFS else GraphMethod.DIJKSTRA
    val graph = pathComparisonGraph()
    return graphTrace(graph, method).map { frame ->
        CompositeVisual(listOf(
            GraphVisual(
                nodeLabels = List(graph.nodeCount) { traversalLabel(it) },
                edges = graph.edges.map { it.from to it.to },
                activeNodes = listOfNotNull(frame.current).toSet(),
                visited = frame.settled.sorted(),
                activeEdges = frame.edge?.let { setOf(it.from to it.to) }.orEmpty(),
                note = "${method.label} · ${method.objective}",
            ),
            ArrayVisual(
                frame.distances.map { it?.toString() ?: "∞" },
                active = listOfNotNull(frame.current).toSet(),
                note = "队列 " + frame.queue.joinToString(", ") { "${it.node}:${it.distance}" }.ifEmpty { "空" },
            ),
        ))
    }
}

private fun dfsVisuals(seed: Int): List<PracticeVisual> {
    val graph = if (Math.floorMod(seed, 2) == 0) dfsExample
    else DfsGraph(values = listOf(1, 2, 3), edges = listOf(0 to 1))
    return dfsTrace(graph).map { frame ->
        CompositeVisual(listOf(
            GraphVisual(
                nodeLabels = graph.values.mapIndexed { index, value -> "${traversalLabel(index)}($value)" },
                edges = graph.edges,
                activeNodes = listOfNotNull(frame.node).toSet(),
                visited = frame.visited,
                note = "DFS 访问顺序",
            ),
            StackVisual(frame.stack.map { traversalLabel(it) }, "递归栈（底 → 顶）"),
        ))
    }
}

private fun treeVisuals(seed: Int): List<PracticeVisual> {
    val order = if (Math.floorMod(seed, 2) == 0) TreeOrder.INORDER else TreeOrder.POSTORDER
    val layout = treeLayout(treeExample)
    return treeTrace(treeExample, order).map { frame ->
        CompositeVisual(listOf(
            TreeVisual(
                nodes = layout,
                active = frame.node?.id,
                visited = frame.visited.toSet(),
                note = "${order.label}遍历",
            ),
            ArrayVisual(
                frame.visited.map { traversalLabel(it) },
                note = "已记录 ${frame.visited.size} 个",
            ),
        ))
    }
}

private fun treeLayout(root: LessonTreeNode): List<TreeNodeVisual> {
    val nodes = mutableListOf<TreeNodeVisual>()
    val depthSlots = mutableMapOf<Int, Int>()
    fun walk(node: LessonTreeNode, depth: Int): Int {
        val slot = depthSlots.getOrDefault(depth, 0)
        depthSlots[depth] = slot + 1
        val id = nodes.size
        nodes += TreeNodeVisual(id, traversalLabel(node.id), node.value.toString(), depth, slot)
        val left = node.left?.let { walk(it, depth + 1) }
        val right = node.right?.let { walk(it, depth + 1) }
        nodes[id] = nodes[id].copy(left = left, right = right)
        return id
    }
    walk(root, 0)
    return nodes
}

private fun kruskalVisuals(seed: Int): List<PracticeVisual> {
    val trace = spanningLesson(if (Math.floorMod(seed, 2) == 0) "tree" else "forest")
    return trace.frames.map { frame ->
        CompositeVisual(listOf(
            UnionFindVisual(
                frame.forest.parent,
                listOfNotNull(frame.current?.u, frame.current?.v).toSet(),
                "连通块 ${frame.forest.count}",
            ),
            ArrayVisual(
                frame.accepted.map { "${it.u}–${it.v}(${it.weight})" },
                active = frame.accepted.indices.lastOrNull()?.let(::setOf).orEmpty(),
                prefixSize = 0,
                note = "总权重 ${frame.total} · 跳过 ${frame.skipped.size} 条",
            ),
        ))
    }
}

private fun boundVisuals(seed: Int): List<PracticeVisual> {
    val case = boundCases.getValue(if (Math.floorMod(seed, 2) == 0) "repeat" else "missing")
    return case.steps.map { step ->
        ArrayVisual(
            numbers(case.values),
            active = listOfNotNull(step.lo, step.hi, step.mid).filter { it in case.values.indices }.toSet(),
            note = "目标 ${case.target} · [${step.lo}, ${step.hi}) · mid = ${step.mid ?: "结束"}",
        )
    }
}

private fun windowVisuals(seed: Int): List<PracticeVisual> {
    val input = if (Math.floorMod(seed, 2) == 0) "abcabcbb" else "pwwkew"
    return windowTrace(input).map { frame ->
        ArrayVisual(
            input.map(Char::toString),
            active = if (frame.right >= frame.left) (frame.left..frame.right).toSet() else emptySet(),
            note = "left=${frame.left} · right=${frame.right} · 窗口 ${frame.window.ifEmpty { "空" }} · best=${frame.best}",
        )
    }
}

private fun knapsackVisuals(seed: Int): List<PracticeVisual> {
    val scenario = if (Math.floorMod(seed, 2) == 0) "sample" else "tight"
    val trace = knapsackTrace(scenario)
    return trace.map { frame ->
        DpTableVisual(
            rows = frame.table.map { row -> row.map { it?.toString() ?: "?" } },
            row = frame.row,
            col = frame.capacity,
            rowLabels = List(frame.items.size + 1) { if (it == 0) "0" else "$it" },
            colLabels = List(frame.limit + 1) { "$it" },
            note = "skip=${frame.skip} · take=${frame.take ?: "不可选"} · 当前最优 ${frame.best}",
        )
    }
}

private fun backtrackVisuals(seed: Int): List<PracticeVisual> {
    val input = if (Math.floorMod(seed, 2) == 0) subsetExample else subsetPairExample
    val layout = subsetTreeLayout(input)
    return subsetTrace(input).map { frame ->
        val mask = if (frame.depth == 0) 0 else frame.chosen.fold(0) { bits, value ->
            val index = input.indexOf(value)
            if (index in 0 until frame.depth) bits or (1 shl index) else bits
        }
        val active = if (frame.depth == 0) 0 else (1 shl frame.depth) - 1 + mask
        val visited = frame.emitted.map { (1 shl input.size) - 1 + subsetMask(it, input) }.toSet()
        CompositeVisual(listOf(
            TreeVisual(layout, active, visited, (emittedSubset(frame.chosen))),
            StackVisual(frame.chosen.map(Int::toString), "chosen（深度 ${frame.depth}）"),
        ))
    }
}

private fun emittedSubset(chosen: List<Int>) =
    if (chosen.isEmpty()) "chosen 为空" else "chosen = " + chosen.joinToString(", ", "[", "]")

private fun subsetMask(values: List<Int>, input: List<Int>): Int =
    values.fold(0) { bits, value ->
        val index = input.indexOf(value)
        if (index >= 0) bits or (1 shl index) else bits
    }

/** 完整二叉决策树布局：第 d 层有 2^d 个节点，节点 id = (2^d − 1) + mask。 */
private fun subsetTreeLayout(input: List<Int>): List<TreeNodeVisual> {
    val nodes = mutableListOf<TreeNodeVisual>()
    for (depth in 0..input.size) {
        for (mask in 0 until (1 shl depth)) {
            val id = (1 shl depth) - 1 + mask
            val chosen = (0 until depth).filter { mask and (1 shl it) != 0 }.map { input[it] }
            nodes += TreeNodeVisual(
                id = id,
                label = if (depth == 0) "起点" else "${if (mask and (1 shl (depth - 1)) != 0) "选" else "不选"} ${input[depth - 1]}",
                value = chosen.joinToString(",", "[", "]"),
                depth = depth,
                slot = mask,
                left = if (depth < input.size) (1 shl (depth + 1)) - 1 + (mask shl 1) else null,
                right = if (depth < input.size) (1 shl (depth + 1)) - 1 + (mask shl 1) + 1 else null,
            )
        }
    }
    return nodes
}

private fun lcsVisuals(seed: Int): List<PracticeVisual> {
    val (a, b) = lcsScenario(if (Math.floorMod(seed, 2) == 0) "sample" else "repeat")
    return lcsTrace(a, b).map { frame ->
        DpTableVisual(
            rows = frame.table.map { row -> row.map { it?.toString() ?: "·" } },
            row = frame.row,
            col = frame.col,
            rowLabels = List(a.length + 1) { if (it == 0) "∅" else a[it - 1].toString() },
            colLabels = List(b.length + 1) { if (it == 0) "∅" else b[it - 1].toString() },
            note = if (frame.match) "字符相等 · 走对角" else "字符不等 · 取上 / 左较大值",
        )
    }
}

private fun dequeVisuals(seed: Int): List<PracticeVisual> {
    val (values, windowSize) = dequeCase(dequeScenario(seed))
    return dequeTrace(values, windowSize).map { frame ->
        CompositeVisual(listOf(
            ArrayVisual(
                numbers(frame.values),
                active = frame.window.toSet(),
                note = "窗口 k=${frame.windowSize} · right=${frame.right}" +
                    (frame.maximum?.let { " · 当前最大值 $it" } ?: ""),
            ),
            QueueVisual(
                frame.deque.map { index -> "$index:${frame.values[index]}" },
                removed = emptyList(),
                note = "双端队列（下标:值，头 → 尾）",
            ),
            ArrayVisual(
                frame.result.map(Int::toString),
                note = "已输出的窗口最大值",
            ),
        ))
    }
}

private fun kmpVisuals(seed: Int): List<PracticeVisual> {
    val (text, pattern) = kmpCase(kmpScenario(seed))
    return kmpTrace(text, pattern).map { frame ->
        CompositeVisual(listOf(
            TextAlignVisual(
                text = text,
                pattern = pattern,
                phase = frame.phase.name,
                textIndex = frame.i,
                patternIndex = frame.j,
                matches = frame.matches,
                note = when (frame.phase) {
                    KmpPhase.PREFIX -> "前缀函数：i = ${frame.i}，j = ${frame.j} · ${frame.action.name}"
                    KmpPhase.SEARCH -> "搜索：i = ${frame.i}，j = ${frame.j}，命中 ${frame.matches} · ${frame.action.name}"
                },
            ),
            ArrayVisual(
                frame.pi.map { it?.toString() ?: "?" },
                active = if (frame.phase == KmpPhase.PREFIX) {
                    setOf(frame.i).filter { it in frame.pi.indices }.toSet()
                } else emptySet(),
                note = "pi 前缀函数（? 表示尚未计算）",
            ),
            ArrayVisual(frame.matches.map(Int::toString), note = "已命中起点"),
        ))
    }
}

private fun trieVisuals(seed: Int): List<PracticeVisual> {
    val case = trieCase(trieScenario(seed))
    return trieTrace(case.words, case.queries).map { frame -> trieFrameVisual(frame) }
}

/** 把一帧 Trie 状态转成树 + 路径的视觉，课程页与步骤练习共用。 */
internal fun trieFrameVisual(frame: TrieFrame): PracticeVisual {
    val treeNodes = frame.nodes.map { node ->
        val sameDepth = frame.nodes.filter { it.depth == node.depth }
        TreeNodeVisual(
            id = node.id,
            label = node.char?.toString() ?: "根",
            value = if (node.terminal) "词" else "",
            depth = node.depth,
            slot = sameDepth.indexOf(node),
        )
    }
    val pathLabels = frame.path.map { id ->
        frame.nodes.firstOrNull { it.id == id }?.char?.toString() ?: "根"
    }
    return CompositeVisual(listOf(
        TreeVisual(
            nodes = treeNodes,
            active = frame.path.lastOrNull(),
            visited = frame.path.toSet(),
            note = (frame.queryKind?.let { "${it.label} · " } ?: "") + frame.note,
        ),
        ArrayVisual(pathLabels, note = "当前路径（根 → 当前节点）"),
        ArrayVisual(
            frame.path.drop(1).map { id -> frame.nodes.first { it.id == id }.char?.toString() ?: "?" },
            note = "已走字符 ${frame.word.ifEmpty { "无" }}",
        ),
    ))
}
