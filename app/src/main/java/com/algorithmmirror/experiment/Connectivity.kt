package com.algorithmmirror.experiment

internal data class Forest(val parent: List<Int>) {
    fun path(node: Int): List<Int> = buildList {
        var p = node
        add(p)
        while (parent[p] != p) {
            p = parent[p]
            add(p)
            check(size <= parent.size)
        }
    }

    val groups = parent.indices.groupBy { path(it).last() }
    val count get() = groups.size
    val components get() = groups.values.joinToString("  ") { it.joinToString(",", "{", "}") }
}

internal data class Merge(
    val before: Forest, val compressed: Forest, val after: Forest,
    val left: List<Int>, val right: List<Int>,
) {
    val joins get() = before.count != after.count
    val root get() = after.parent[left.last()]
    val reason: String get() {
        val a = left.last()
        val b = right.last()
        if (a == b) return "两端同根 $a，已在同一分量，重复连接不会减少集合数。"
        val x = before.groups.getValue(a).size
        val y = before.groups.getValue(b).size
        val rule = if (x == y) "同大小留小编号根" else "小集合挂到大集合"
        return "根 $a 和 $b 不同，大小为 $x 和 $y。$rule，保留根 $root。"
    }
}

// Both finds use the same snapshot so that the learner can inspect both original paths.
internal class DisjointSet(n: Int) {
    private val parent = IntArray(n) { it }
    private val sizes = IntArray(n) { 1 }
    fun snapshot() = Forest(parent.toList())

    fun union(u: Int, v: Int): Merge {
        val before = snapshot()
        val left = before.path(u)
        val right = before.path(v)
        for (path in listOf(left, right)) for (node in path) parent[node] = path.last()
        val compressed = snapshot()
        val a = left.last()
        val b = right.last()
        if (a != b) {
            val keepA = sizes[a] > sizes[b] || sizes[a] == sizes[b] && a < b
            val root = if (keepA) a else b
            val child = if (keepA) b else a
            parent[child] = root
            sizes[root] += sizes[child]
        }
        return Merge(before, compressed, snapshot(), left, right)
    }
}

internal data class WeightedEdge(val u: Int, val v: Int, val weight: Int) {
    val label get() = "$u–$v"
    fun normalized() = if (u <= v) this else WeightedEdge(v, u, weight)
}

internal data class ConnectivityFrame(
    val forest: Forest, val line: Int, val text: String,
    val question: Merge? = null,
    val paths: List<List<Int>> = emptyList(),
    val current: WeightedEdge? = null,
    val accepted: List<WeightedEdge> = emptyList(),
    val skipped: List<WeightedEdge> = emptyList(),
) {
    val total get() = accepted.sumOf { it.weight.toLong() }
    fun feedback(join: Boolean): String {
        val merge = checkNotNull(question)
        val why = if (current == null) merge.reason else {
            val a = merge.left.last()
            val b = merge.right.last()
            if (a == b) "两端同属 ${forest.groups.getValue(a)}，已有路径，再接会成环。"
            else "两端分别在 ${forest.groups.getValue(a)} 和 ${forest.groups.getValue(b)}，连接不会成环。"
        }
        return (if (join == merge.joins) "正确。" else "再试一次。") + why
    }
}

internal data class ConnectivityTrace(val frames: List<ConnectivityFrame>, val edges: List<WeightedEdge> = emptyList())

internal val unionCode = listOf(
    "parent[i] = i",
    "a, b = find(u), find(v)",
    "沿两条路径，把父指针改为根",
    "if a == b: continue",
    "小树接到大树，同大小留小编号根",
    "return 分量数",
)

internal fun unionTrace(scenario: String, u: Int = 3, v: Int = 4): ConnectivityTrace {
    val pairs = when (scenario) {
        "basic" -> listOf(0 to 1, 2 to 3, 0 to 2, u to v)
        "order" -> listOf(1 to 2, 1 to 3, 0 to 3, 3 to 1)
        "solo" -> listOf(0 to 0)
        else -> error("未知并查集场景")
    }
    val sets = DisjointSet(if (scenario == "solo") 1 else 5)
    val steps = mutableListOf(ConnectivityFrame(sets.snapshot(), 1, "初始每个节点自成一个集合"))
    for ((a, b) in pairs) {
        val m = sets.union(a, b)
        val paths = listOf(m.left, m.right)
        steps += ConnectivityFrame(m.before, 2, "union($a, $b) 会减少集合数吗？", m, paths)
        val changes = m.before.parent.indices.filter { m.before.parent[it] != m.compressed.parent[it] }
        if (changes.isNotEmpty()) {
            val detail = changes.joinToString("、") { "parent[$it] 从 ${m.before.parent[it]} 改为 ${m.compressed.parent[it]}" }
            steps += ConnectivityFrame(m.compressed, 3, "路径压缩 · $detail，集合数不变", paths = paths)
        }
        steps += ConnectivityFrame(m.after, if (m.joins) 5 else 4, m.reason)
    }
    steps += ConnectivityFrame(sets.snapshot(), 6, "操作结束，剩余 ${sets.snapshot().count} 个集合")
    return ConnectivityTrace(steps)
}

internal val kruskalCode = listOf(
    "按 (权重, 小端点, 大端点) 排序",
    "逐边检查 find(u) 与 find(v)",
    "同根则跳过，防止成环",
    "否则合并，加入边，累加权重",
    "选满 n−1 条边，返回最小生成树",
    "边耗尽仍未连通，返回最小生成森林",
)

internal fun kruskalTrace(n: Int, input: List<WeightedEdge>): ConnectivityTrace {
    require(n >= 1 && input.all { it.u in 0 until n && it.v in 0 until n })
    val edges = input.map { it.normalized() }.sortedWith(compareBy({ it.weight }, { it.u }, { it.v }))
    val sets = DisjointSet(n)
    val frames = mutableListOf<ConnectivityFrame>()
    val chosen = mutableListOf<WeightedEdge>()
    val rejected = mutableListOf<WeightedEdge>()
    fun emit(line: Int, text: String, edge: WeightedEdge? = null, question: Merge? = null) {
        frames += ConnectivityFrame(question?.before ?: sets.snapshot(), line, text, question,
            current = edge, accepted = chosen.toList(), skipped = rejected.toList())
    }
    emit(1, "先按权重升序，同权再按小端点、大端点升序")
    for (edge in edges) {
        if (chosen.size == n - 1) break
        val m = sets.union(edge.u, edge.v)
        emit(2, "边 ${edge.label} · 权重 ${edge.weight}，接受还是跳过？", edge, m)
        if (m.joins) {
            chosen += edge
            emit(4, "接受 ${edge.label}，合并两个分量", edge)
        } else {
            rejected += edge
            emit(3, "跳过 ${edge.label}，两端已连通，再接会成环", edge)
        }
    }
    if (chosen.size == n - 1) emit(5, "已选 n−1 = ${n-1} 条边，得到最小生成树，停止")
    else emit(6, "边已耗尽，仍有 ${sets.snapshot().count} 个分量，得到最小生成森林")
    return ConnectivityTrace(frames, edges)
}

internal fun spanningLesson(scenario: String): ConnectivityTrace {
    val triangle = listOf(WeightedEdge(1, 2, 2), WeightedEdge(0, 1, 1), WeightedEdge(2, 0, 2))
    return when (scenario) {
        "tree" -> kruskalTrace(4, triangle + listOf(WeightedEdge(1, 3, 4), WeightedEdge(2, 3, 3)))
        "forest" -> kruskalTrace(4, triangle)
        else -> error("未知生成树场景")
    }
}
