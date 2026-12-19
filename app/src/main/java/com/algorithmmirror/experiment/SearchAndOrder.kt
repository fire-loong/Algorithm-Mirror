package com.algorithmmirror.experiment

internal data class BoundStep(val lo: Int, val hi: Int, val mid: Int?, val moveLeftBoundary: Boolean)
internal data class BoundCase(val values: List<Int>, val target: Int) {
    val steps = buildList {
        val result = lowerBound(values, target) { lo, hi, mid ->
            add(BoundStep(lo, hi, mid, values[mid] < target))
        }
        add(BoundStep(result, result, null, false))
    }
    val answer get() = steps.last().lo
}

internal val boundCases = linkedMapOf(
    "repeat" to BoundCase(listOf(2, 5, 5, 8), 5),
    "missing" to BoundCase(listOf(1, 3, 7), 9),
    "empty" to BoundCase(emptyList(), 1),
    "first" to BoundCase(listOf(Int.MIN_VALUE, 0, 1), Int.MIN_VALUE),
    "last" to BoundCase(listOf(0, 1, Int.MAX_VALUE), Int.MAX_VALUE),
)

internal val boundCode = listOf("lo = 0; hi = n", "while lo < hi: mid = lo + (hi-lo)/2",
    "  if a[mid] < x: lo = mid + 1", "  else: hi = mid", "return lo")

internal data class DependencyGraph(val n: Int, val edges: List<Pair<Int, Int>>) {
    init {
        require(n in 1..9 && edges.distinct() == edges)
        require(edges.all { it.first in 0 until n && it.second in 0 until n })
    }

    // Replay only validated taps. Negative actions encode an outgoing edge by its index.
    fun replay(actions: List<Int>): OrderState {
        val remaining = edges.toMutableList()
        val output = mutableListOf<Int>()
        var pending: Int? = null
        for (action in actions) {
            if (action >= 0) {
                require(pending == null && action in 0 until n && action !in output && remaining.none { it.second == action })
                output += action
                pending = action
            } else {
                val edge = edges.getOrNull(-action - 1)
                require(edge != null && edge.first == pending && remaining.remove(edge))
            }
            if (remaining.none { it.first == pending }) pending = null
        }
        val degree = List(n) { i -> remaining.count { it.second == i } }
        return OrderState(output, remaining, degree, pending)
    }
}

internal data class OrderState(
    val output: List<Int>, val remaining: List<Pair<Int, Int>>, val degree: List<Int>, val pending: Int?,
) {
    val ready = degree.indices.filter { it !in output && degree[it] == 0 }
    val done = pending == null && ready.isEmpty()
    val cyclic = done && output.size < degree.size
    val line get() = when {
        done -> 5
        pending != null -> 4
        output.isEmpty() -> 1
        else -> 3
    }
    fun errorFor(node: Int): String? = when {
        pending != null -> "先删除节点 $pending 的出边，更新后继入度。"
        node in output -> "节点 $node 已输出，每个节点只能输出一次。"
        degree[node] > 0 -> "节点 $node 仍有 ${degree[node]} 条入边，先处理前驱 " +
            remaining.filter { it.second == node }.joinToString { it.first.toString() }
        else -> null
    }
    fun errorFor(edge: Pair<Int, Int>): String? = when {
        edge !in remaining -> "这条边已经删除，不能重复减入度。"
        pending == null -> "先选一个零入度节点，再移除它的出边。"
        pending != edge.first -> "要找起点为 $pending 的边。只有它的后继入度会减一。"
        else -> null
    }
}

internal val dependencyCases = mapOf(
    "dag" to DependencyGraph(5, listOf(0 to 2, 1 to 2, 1 to 4, 2 to 3, 4 to 3)),
    "cycle" to DependencyGraph(4, listOf(0 to 1, 1 to 2, 2 to 3, 3 to 1)),
)
internal val orderCode = listOf("统计入度，找出所有零入度点", "while 有可选节点:", "  选一个零入度点并输出",
    "  逐条移除出边，后继入度减一", "输出不足 n 个节点则有环")

internal fun CourseAttempt.orderTap(action: Int): CourseAttempt {
    val id = operation ?: "dag"
    val history = taps + action
    val next = dependencyCases.getValue(id).replay(history)
    return copy(operation = id, taps = history, traceStep = history.size,
        explored = if (next.done) explored + id else explored)
}

internal fun CourseAttempt.backOrder(): CourseAttempt =
    copy(taps = taps.dropLast(1), traceStep = (taps.size - 1).coerceAtLeast(0))
