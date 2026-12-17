package com.algorithmmirror.experiment

import java.util.ArrayDeque
import java.util.PriorityQueue
import java.util.Queue

internal enum class GraphMethod(val label: String, val objective: String) {
    BFS("BFS", "按边数最少，忽略边权"),
    DIJKSTRA("Dijkstra", "按权重和最小，边权非负"),
}

internal fun pathComparisonGraph(ab: Int = 9, ac: Int = 1, cb: Int = 1): GraphCase =
    GraphCase(3, listOf(GraphEdge(0, 1, ab), GraphEdge(0, 2, ac), GraphEdge(2, 1, cb)), 0, 1)

internal data class GraphEdge(val from: Int, val to: Int, val weight: Int) {
    fun other(node: Int): Int = if (from == node) to else from
}

internal data class GraphCase(
    val nodeCount: Int,
    val edges: List<GraphEdge>,
    val source: Int,
    val target: Int,
) {
    init {
        require(nodeCount in 1..32 && source in 0 until nodeCount && target in 0 until nodeCount)
        require(edges.all { it.from in 0 until nodeCount && it.to in 0 until nodeCount && it.from != it.to && it.weight >= 0 }) {
            "需要使用合法的节点编号、无自环和非负边权"
        }
        require(edges.map { minOf(it.from, it.to) to maxOf(it.from, it.to) }.distinct().size == edges.size) {
            "同一对节点之间只能有一条无向边"
        }
    }

    fun pathWeight(path: List<Int>): Long = path.zipWithNext().sumOf { (start, end) ->
        edges.first { (it.from == start && it.to == end) || (it.from == end && it.to == start) }.weight.toLong()
    }
}

internal enum class GraphAction(val line: Int) {
    INITIALIZE(1),
    TAKE(3),
    SKIP_OUTDATED(4),
    INSPECT(6),
    IMPROVE(8),
    FINISH(10),
}

internal data class QueueEntry(val node: Int, val distance: Long)

internal data class GraphFrame(
    val action: GraphAction,
    val current: Int?,
    val edge: GraphEdge?,
    val queue: List<QueueEntry>,
    val distances: List<Long?>,
    val settled: Set<Int>,
    val path: List<Int> = emptyList(),
)

internal fun graphTrace(graph: GraphCase, method: GraphMethod): List<GraphFrame> {
    val adjacency = List(graph.nodeCount) { mutableListOf<GraphEdge>() }
    for (edge in graph.edges) {
        adjacency[edge.from].add(edge)
        adjacency[edge.to].add(edge)
    }
    adjacency.forEachIndexed { node, edges -> edges.sortBy { it.other(node) } }

    val byDistance = compareBy<QueueEntry> { it.distance }.thenBy { it.node }
    val queue: Queue<QueueEntry> = when (method) {
        GraphMethod.BFS -> ArrayDeque()
        GraphMethod.DIJKSTRA -> PriorityQueue(byDistance)
    }
    val distances = MutableList<Long?>(graph.nodeCount) { null }
    val parents = MutableList<Int?>(graph.nodeCount) { null }
    val settled = mutableSetOf<Int>()
    val frames = mutableListOf<GraphFrame>()

    fun step(action: GraphAction, current: Int? = null, edge: GraphEdge? = null, path: List<Int> = emptyList()) {
        val worklist = if (method == GraphMethod.BFS) queue.toList() else queue.sortedWith(byDistance)
        frames += GraphFrame(action, current, edge, worklist, distances.toList(), settled.toSet(), path)
    }

    distances[graph.source] = 0
    queue.add(QueueEntry(graph.source, 0))
    step(GraphAction.INITIALIZE)
    while (queue.isNotEmpty()) {
        val entry = queue.remove()
        if (distances[entry.node] != entry.distance) {
            step(GraphAction.SKIP_OUTDATED, entry.node)
            continue
        }
        settled += entry.node
        step(GraphAction.TAKE, entry.node)
        if (entry.node == graph.target) break
        for (edge in adjacency[entry.node]) {
            val neighbor = edge.other(entry.node)
            step(GraphAction.INSPECT, entry.node, edge)
            val cost = if (method == GraphMethod.BFS) 1L else edge.weight.toLong()
            val candidate = entry.distance + cost
            val old = distances[neighbor]
            if (old == null || candidate < old) {
                distances[neighbor] = candidate
                parents[neighbor] = entry.node
                queue.add(QueueEntry(neighbor, candidate))
                step(GraphAction.IMPROVE, entry.node, edge)
            }
        }
    }
    val path = if (graph.target in settled) {
        generateSequence(graph.target) { parents[it] }.toList().asReversed()
    } else {
        emptyList()
    }
    step(GraphAction.FINISH, graph.target, path = path)
    return frames.toList()
}

internal fun graphCode(method: GraphMethod): List<String> = listOf(
    "distance[source] = 0; enqueue(source, 0);",
    "while (queue is not empty) {",
    if (method == GraphMethod.BFS) "    entry = popFront();" else "    entry = popMinimumDistance();",
    "    if (entry.distance != distance[entry.node]) continue;",
    "    if (entry.node == target) break;",
    if (method == GraphMethod.BFS) "    for each neighbor: candidate = entry.distance + 1;"
    else "    for each edge: candidate = entry.distance + edge.weight;",
    "    if (candidate improves distance[neighbor]) {",
    "        update distance and parent; enqueue(neighbor, candidate); }",
    "}",
    "return reconstructPath(parent, target);",
)
