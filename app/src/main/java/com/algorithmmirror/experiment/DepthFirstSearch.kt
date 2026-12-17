package com.algorithmmirror.experiment

internal data class DfsGraph(
    val values: List<Int>,
    val edges: List<Pair<Int, Int>> = emptyList(),
    val source: Int? = values.indices.firstOrNull(),
) {
    init {
        require(values.size <= 8)
        require(if (values.isEmpty()) source == null else source != null && source in values.indices)
        require(edges.all { (a, b) -> a in values.indices && b in values.indices && a != b })
        require(edges.map { (a, b) -> minOf(a, b) to maxOf(a, b) }.toSet().size == edges.size)
    }

    fun neighbors(node: Int): List<Int> = edges.mapNotNull { (a, b) -> when (node) {
        a -> b
        b -> a
        else -> null
    } }.sorted()
}

internal enum class DfsAction(val line: Int) {
    START(1), EMPTY(1), ENTER(3), CHOOSE(6), SKIP(5), RETURN(7), FINISH(2),
}

internal data class DfsFrame(
    val action: DfsAction,
    val stack: List<Int>,
    val visited: List<Int>,
    val node: Int? = null,
    val neighbor: Int? = null,
)

internal val dfsExample = DfsGraph(
    values = listOf(7, 2, 2, 9),
    edges = listOf(0 to 1, 0 to 2, 1 to 3, 2 to 3),
)

internal fun dfsTrace(graph: DfsGraph): List<DfsFrame> {
    val stack = mutableListOf<Int>()
    val visited = linkedSetOf<Int>()
    val frames = mutableListOf<DfsFrame>()
    fun record(action: DfsAction, node: Int? = null, neighbor: Int? = null) {
        frames += DfsFrame(action, stack.toList(), visited.toList(), node, neighbor)
    }

    fun visit(node: Int) {
        stack.add(node)
        visited.add(node)
        record(DfsAction.ENTER, node)
        for (next in graph.neighbors(node)) {
            if (next in visited) {
                record(DfsAction.SKIP, node, next)
            } else {
                record(DfsAction.CHOOSE, node, next)
                visit(next)
            }
        }
        stack.removeAt(stack.lastIndex)
        record(DfsAction.RETURN, node)
    }

    record(DfsAction.START)
    if (graph.source == null) {
        record(DfsAction.EMPTY)
    } else {
        visit(graph.source)
        record(DfsAction.FINISH)
    }
    return frames
}

internal val dfsCode = listOf(
    "if graph is empty: return",
    "dfs(source)",
    "dfs(v): mark v visited",
    "  for u in neighbors(v) in node order:",
    "    if visited(u): continue",
    "    dfs(u)",
    "  return to caller",
)
