package com.algorithmmirror.experiment

internal data class PaperCrop(val left: Int = 0, val top: Int = 0, val right: Int = 100, val bottom: Int = 100) {
    init {
        require(left in 0..90 && top in 0..90 && right in left+10..100 && bottom in top+10..100)
    }

    fun bounds(width: Int, height: Int): List<Int> {
        require(width > 0 && height > 0)
        val x = width * left / 100
        val y = height * top / 100
        return listOf(x, y, maxOf(x+1, width*right/100), maxOf(y+1, height*bottom/100))
    }
}

internal fun paperSuggestion(text: String): CourseInteraction? {
    val rules = mapOf(
        CourseInteraction.LOWER_BOUND to listOf("lower_bound", "第一个不小于"),
        CourseInteraction.TOPOLOGICAL to listOf("拓扑排序", "入度", "topological"),
        CourseInteraction.KRUSKAL to listOf("最小生成树", "kruskal"),
        CourseInteraction.UNION_FIND to listOf("并查集", "union-find"),
        CourseInteraction.MIN_HEAP to listOf("最小堆", "优先队列", "priority_queue"),
        CourseInteraction.BINARY_BOUNDARY to listOf("二分查找", "binary search"),
        CourseInteraction.GRAPH_OBJECTIVE to listOf("dijkstra", "最短路径"),
    )
    val compact = text.filterNot(Char::isWhitespace)
    return rules.filterValues { keys -> keys.any { compact.contains(it.replace(" ", ""), ignoreCase = true) } }
        .keys.singleOrNull()
}
