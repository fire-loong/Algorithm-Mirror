package com.algorithmmirror.experiment

internal enum class CourseExperiment(val title: String) {
    BINARY("二分查找实验"),
    LINKED("链表反转实验"),
    BFS("BFS 图实验"),
    DIJKSTRA("Dijkstra 图实验"),
}

internal enum class CourseTopic(val title: String, val experiments: List<CourseExperiment>) {
    ARRAY("数组与查找", listOf(CourseExperiment.BINARY)),
    RANGE("区间处理", emptyList()),
    LIST("链表与指针", listOf(CourseExperiment.LINKED)),
    GRAPH("图与路径", listOf(CourseExperiment.BFS, CourseExperiment.DIJKSTRA)),
    LINEAR("栈与队列", emptyList()),
    SORT("排序", emptyList()),
    HEAP("堆与优先队列", listOf(CourseExperiment.DIJKSTRA)),
    CONNECTIVITY("连通性与最小生成树", emptyList()),
    TREE("树与递归", emptyList()),
    DP("动态规划", emptyList()),
    GREEDY("贪心与区间", emptyList()),
    STRING("字符串匹配", emptyList()),
}

internal data class CourseCheck(val prompt: String, val options: List<TrainingChoice>, val basis: String)

internal data class CourseLesson(
    val id: String,
    val version: Int,
    val title: String,
    val topic: CourseTopic,
    val objective: String,
    val prerequisites: List<String>,
    val estimatedMinutes: Int,
    val explanation: String,
    val interaction: CourseInteraction,
    val check: CourseCheck,
    val source: String,
    val license: String,
    val reviewStatus: String,
    val prerequisiteIds: List<String> = emptyList(),
) {
    val answerId = interaction.correctAnswer()
}

internal data class CourseRun(val summary: String, val detail: String, val answerValue: String)

private fun sortScenarios(sample: String) = listOf(
    TrainingChoice("small", sample), TrainingChoice("empty", "空数组"), TrainingChoice("single", "单元素"),
)

internal enum class CourseInteraction(
    val operations: List<TrainingChoice>,
    private val referenceOperation: String? = null,
    private val optionalOperation: String? = null,
    private val requiredIds: Set<String>? = null,
) {
    BINARY_BOUNDARY(listOf(TrainingChoice("strict", "运行 left < right"), TrainingChoice("inclusive", "运行 left <= right")), "strict"),
    LINKED_SUCCESSOR(listOf(TrainingChoice("save", "保存后继再改链"), TrainingChoice("omit", "直接改链")), "omit"),
    GRAPH_OBJECTIVE(listOf(TrainingChoice("bfs", "运行 BFS"), TrainingChoice("dijkstra", "运行 Dijkstra")), "dijkstra"),
    BRACKET_STACK(listOf(TrainingChoice("nested", "嵌套括号"), TrainingChoice("empty", "空栈边界"))),
    FIFO_QUEUE(listOf(TrainingChoice("bfs", "BFS 队列"), TrainingChoice("empty", "空队列边界"))),
    BUBBLE_SORT(sortScenarios("四元素"), optionalOperation = "single"),
    INSERTION_SORT(sortScenarios("插入示例"), optionalOperation = "single"),
    MERGE_SORT(sortScenarios("归并示例"), optionalOperation = "single"),
    QUICK_PARTITION(sortScenarios("分区示例"), optionalOperation = "single"),
    GRAPH_DFS(listOf(TrainingChoice("small", "带环图"), TrainingChoice("empty", "空图"),
        TrainingChoice("single", "单节点")), optionalOperation = "single"),
    UNION_FIND(listOf(
        TrainingChoice("basic", "合并与压缩"), TrainingChoice("order", "变式 · 换顺序"),
        TrainingChoice("solo", "单节点"),
    ), optionalOperation = "solo"),
    KRUSKAL(listOf(TrainingChoice("tree", "连通图"), TrainingChoice("forest", "变式 · 断开图"))),
    LOWER_BOUND(listOf(TrainingChoice("repeat", "重复值"), TrainingChoice("missing", "变式 · 无答案"),
        TrainingChoice("empty", "空数组"), TrainingChoice("first", "首位极小值"), TrainingChoice("last", "末位极大值"))),
    TOPOLOGICAL(listOf(TrainingChoice("dag", "有向无环图"), TrainingChoice("cycle", "变式 · 有环图"))),
    MIN_HEAP(listOf(
        TrainingChoice("insert", "插入"), TrainingChoice("extract", "取出最小值"),
        TrainingChoice("single", "单元素"), TrainingChoice("empty", "空堆"),
    )),
    TREE_TRAVERSALS(listOf(
        TrainingChoice("pre", "前序"), TrainingChoice("in", "中序"), TrainingChoice("post", "后序"),
        TrainingChoice("empty", "空树"), TrainingChoice("single", "单节点"),
    ), optionalOperation = "single"),
    SLIDING_WINDOW(listOf(
        TrainingChoice("repeat", "含重复字符"), TrainingChoice("unique", "全不重复"),
        TrainingChoice("empty", "空串边界"),
    ), optionalOperation = "empty"),
    ZERO_ONE_KNAPSACK(listOf(
        TrainingChoice("sample", "容量 5"), TrainingChoice("tight", "容量 1"),
        TrainingChoice("empty", "空物品"),
    ), optionalOperation = "empty"),
    MONOTONIC_STACK(listOf(
        TrainingChoice("sample", "主例 · 下一个更大元素"), TrainingChoice("decreasing", "边界 · 没有更大元素"),
        TrainingChoice("increasing", "变式 · 连续出栈"), TrainingChoice("duplicates", "变式 · 相等不算更大"),
    ), requiredIds = setOf("sample", "decreasing", "duplicates")),
    COIN_CHANGE(listOf(
        TrainingChoice("sample", "主例 · 硬币 [1,2,5]"), TrainingChoice("greedy", "变式 · 贪心不是最优"),
        TrainingChoice("impossible", "边界 · 无法凑出"), TrainingChoice("zero", "变式 · 金额为 0"),
    ), requiredIds = setOf("sample", "greedy", "impossible")),
    GREEDY_INTERVALS(listOf(
        TrainingChoice("sample", "主例 · 最早结束优先"), TrainingChoice("boundary", "边界 · 端点相接"),
        TrainingChoice("single", "变式 · 单区间"), TrainingChoice("overlap", "变式 · 全部重叠"),
        TrainingChoice("empty", "边界 · 空列表"),
    ), requiredIds = setOf("sample", "boundary", "single")),
    PREFIX_SUM(listOf(
        TrainingChoice("sample", "主例 · 半开区间"), TrainingChoice("edges", "边界 · 空区间与端点"),
        TrainingChoice("negative", "变式 · 负数"), TrainingChoice("repeat", "变式 · 重复查询"),
    ), optionalOperation = "repeat"),
    DIFFERENCE_ARRAY(listOf(
        TrainingChoice("sample", "主例 · 单次更新"), TrainingChoice("boundary", "边界 · r = n"),
        TrainingChoice("negative", "变式 · 负增量"), TrainingChoice("overlap", "变式 · 重叠更新"),
        TrainingChoice("single", "变式 · 单元素"), TrainingChoice("empty", "变式 · 空更新"),
    ), requiredIds = setOf("sample", "boundary", "negative", "overlap")),
    BACKTRACK_SUBSETS(listOf(
        TrainingChoice("sample", "主例 · [1,2,3]"), TrainingChoice("pair", "变式 · 两元素"),
        TrainingChoice("single", "变式 · 单元素"), TrainingChoice("empty", "边界 · 空输入"),
    ), requiredIds = setOf("sample", "empty")),
    LCS_TABLE(listOf(
        TrainingChoice("sample", "主例 · abcde / ace"), TrainingChoice("repeat", "变式 · 重复字符"),
        TrainingChoice("empty", "边界 · 空串"), TrainingChoice("nomatch", "边界 · 无公共字符"),
    ), requiredIds = setOf("sample", "empty")),
    MONOTONIC_DEQUE(listOf(
        TrainingChoice("sample", "主例 · 窗口 3"), TrainingChoice("boundary", "边界 · 窗口等于数组"),
        TrainingChoice("duplicate", "变式 · 重复值"), TrainingChoice("negative", "变式 · 负数"),
        TrainingChoice("empty", "边界 · 空数组"),
    ), requiredIds = setOf("sample", "boundary", "negative")),
    KMP_MATCH(listOf(
        TrainingChoice("sample", "主例 · 重叠命中"), TrainingChoice("full", "变式 · 完全匹配"),
        TrainingChoice("none", "变式 · 无匹配"), TrainingChoice("single", "边界 · 单字符"),
        TrainingChoice("repeat", "变式 · 重复前后缀"), TrainingChoice("fallback", "变式 · 连续回退"),
        TrainingChoice("overlap", "变式 · 重叠匹配"), TrainingChoice("longPattern", "边界 · 模式串更长"),
        TrainingChoice("emptyText", "边界 · 空文本"), TrainingChoice("emptyPattern", "边界 · 空模式"),
    ), requiredIds = setOf("sample", "none", "overlap")),
    TRIE_LOOKUP(listOf(
        TrainingChoice("sample", "主例 · cat / car / card"), TrainingChoice("prefixWord", "变式 · 词是另一个词的前缀"),
        TrainingChoice("duplicate", "变式 · 重复插入"), TrainingChoice("branch", "变式 · 共享前缀分支"),
        TrainingChoice("missing", "边界 · 缺失路径"), TrainingChoice("single", "边界 · 单字符"),
        TrainingChoice("empty", "边界 · 空字符串定义"),
    ), requiredIds = setOf("sample", "prefixWord", "missing"));

    val guidedChoice get() = this == LOWER_BOUND || this == TOPOLOGICAL
    val skill get() = when (this) {
        LOWER_BOUND -> "半开区间 · 重复值"
        TOPOLOGICAL -> "入度 · 环判断"
        BINARY_BOUNDARY -> "闭区间边界"
        SLIDING_WINDOW -> "窗口收缩"
        ZERO_ONE_KNAPSACK -> "子问题转移"
        GRAPH_OBJECTIVE -> "路径目标"
        PREFIX_SUM -> "半开区间 · prefix 哨兵"
        DIFFERENCE_ARRAY -> "差分 · 边界哨兵"
        MONOTONIC_STACK -> "单调栈 · 下一个更大"
        COIN_CHANGE -> "完全背包 · 最少硬币"
        GREEDY_INTERVALS -> "贪心 · 最早结束"
        BACKTRACK_SUBSETS -> "回溯 · 选与不选"
        LCS_TABLE -> "二维 DP · 转移方向"
        MONOTONIC_DEQUE -> "单调队列 · 窗口最大值"
        KMP_MATCH -> "KMP · 前缀函数与失配回退"
        TRIE_LOOKUP -> "Trie · 共享前缀与完整单词"
        else -> null
    }
    val connectivity get() = this == UNION_FIND || this == KRUSKAL
    val practiceIssue: Difficulty get() = when (this) {
        BINARY_BOUNDARY, LOWER_BOUND, PREFIX_SUM -> Difficulty.BOUNDARY
        LINKED_SUCCESSOR -> Difficulty.POINTER
        GRAPH_OBJECTIVE -> Difficulty.TARGET
        BRACKET_STACK -> Difficulty.STACK
        FIFO_QUEUE -> Difficulty.QUEUE
        BUBBLE_SORT, INSERTION_SORT, MERGE_SORT, QUICK_PARTITION -> Difficulty.SORT
        GRAPH_DFS, TREE_TRAVERSALS -> Difficulty.ORDER
        MIN_HEAP -> Difficulty.CHILD
        UNION_FIND -> Difficulty.UNION
        KRUSKAL -> Difficulty.CYCLE
        TOPOLOGICAL -> Difficulty.DEPENDENCY
        SLIDING_WINDOW -> Difficulty.WINDOW
        ZERO_ONE_KNAPSACK -> Difficulty.TRANSFER
        DIFFERENCE_ARRAY -> Difficulty.RESTORE
        MONOTONIC_STACK -> Difficulty.MONOTONE
        COIN_CHANGE -> Difficulty.COIN
        GREEDY_INTERVALS -> Difficulty.GREEDY
        BACKTRACK_SUBSETS -> Difficulty.BACKTRACK
        LCS_TABLE -> Difficulty.LCS
        MONOTONIC_DEQUE -> Difficulty.DEQUE
        KMP_MATCH -> Difficulty.KMP
        TRIE_LOOKUP -> Difficulty.TRIE
    }
    val isTrace: Boolean get() = referenceOperation == null
    val requiredOperations: List<TrainingChoice> get() = if (requiredIds != null) operations.filter {
        it.id in requiredIds
    } else operations.filterNot {
        (this == LOWER_BOUND && it.id !in setOf("repeat", "missing")) || it.id == optionalOperation || (this == MIN_HEAP && it.id in setOf("empty", "single"))
    }

    fun correctAnswer(): String = when (this) {
        UNION_FIND -> unionTrace("order").frames.last().forest.parent[0].toString()
        KRUSKAL -> spanningLesson("tree").frames.last().total.toString()
        LOWER_BOUND -> boundCases.getValue("repeat").answer.toString()
        TOPOLOGICAL -> dependencyCases.getValue("cycle").replay(listOf(0, -1)).cyclic.toString()
        MIN_HEAP -> heapTrace(heapSample).last().values.first().toString()
        BRACKET_STACK -> bracketTrace(bracketExample)[2].stack.last().toString()
        FIFO_QUEUE -> fifoTrace(fifoBfsExample).first { it.action == FifoAction.ENQUEUE && it.value == "D" }
            .queue.joinToString(",")
        BUBBLE_SORT -> bubbleTrace(bubbleExample).first { it.action == BubbleAction.PASS_COMPLETE }.sortedFrom.toString()
        INSERTION_SORT -> insertionTrace(insertionExample).first { it.action == InsertionAction.SHIFT }.let {
            checkNotNull(it.values[checkNotNull(it.neighbor)]).toString()
        }
        MERGE_SORT -> mergeTrace(mergeExample).first {
            it.action == MergeAction.WRITE && it.end - it.start == mergeExample.size
        }.let { checkNotNull(it.side).name.lowercase() }
        QUICK_PARTITION -> {
            val frames = partitionTrace(partitionExample)
            val comparison = frames.indexOfFirst { it.action == PartitionAction.COMPARE && it.values[checkNotNull(it.scan)] == it.pivot }
            if (frames[comparison + 1].action == PartitionAction.MOVE_LEFT) "left" else "right"
        }
        GRAPH_DFS -> traversalLabel(dfsTrace(dfsExample).first { it.action == DfsAction.RETURN && it.node == 3 }.stack.last())
        TREE_TRAVERSALS -> treeTrace(treeExample, TreeOrder.INORDER).last().visited.joinToString("-") { traversalLabel(it) }
        SLIDING_WINDOW -> windowTrace("abcabcbb").last().best.toString()
        ZERO_ONE_KNAPSACK -> knapsackTrace("sample").last().best.toString()
        PREFIX_SUM -> rangeSum(prefixTrace("sample").prefix, 1, 4).toString()
        DIFFERENCE_ARRAY -> differenceTrace("sample").frames.last().values.let { "${it[3]}-${it[4]}" }
        MONOTONIC_STACK -> monotonicTrace("sample").answers.joinToString(",")
        COIN_CHANGE -> coinChangeTrace("sample").dp.last().toString()
        GREEDY_INTERVALS -> greedyTrace("sample").chosen.size.toString()
        BACKTRACK_SUBSETS -> subsetTrace(subsetExample).count { it.action == SubsetAction.EMIT }.toString()
        LCS_TABLE -> lcsTrace("abcde", "ace").last().value.toString()
        MONOTONIC_DEQUE -> dequeTrace(dequeCase("sample").first, dequeCase("sample").second).last()
            .result.joinToString(",")
        KMP_MATCH -> kmpTrace(kmpCase("sample").first, kmpCase("sample").second).last()
            .matches.joinToString(",")
        TRIE_LOOKUP -> {
            val case = trieCase("sample")
            val frames = trieTrace(case.words, case.queries)
            val search = frames.first { it.action == TrieAction.SEARCH_RESULT && it.word == "ca" }
            val prefix = frames.first { it.action == TrieAction.PREFIX_RESULT && it.word == "ca" }
            "${search.result} / ${prefix.result}"
        }
        else -> run(checkNotNull(referenceOperation)).answerValue
    }

    fun run(operation: String): CourseRun {
        require(operations.any { it.id == operation })
        return when (this) {
            BINARY_BOUNDARY -> runBoundary(if (operation == "strict") LoopCondition.STRICT else LoopCondition.INCLUSIVE)
            LINKED_SUCCESSOR -> runRewire(preserveNext = operation == "save")
            GRAPH_OBJECTIVE -> runPath(if (operation == "bfs") GraphMethod.BFS else GraphMethod.DIJKSTRA)
            else -> error("逐步微课由独立轨迹执行")
        }
    }
}

private fun runBoundary(condition: LoopCondition): CourseRun {
    val trace = BinaryExample.SINGLE_HIT.trace(condition)
    val interval = trace.frames.first { it.action == Action.CHECK_INTERVAL }
    val compared = trace.frames.count { it.action == Action.COMPARE }
    val outcome = if (compared > 0) "成立，检查唯一候选。" else "不成立，循环体被跳过。"
    return CourseRun(
        "比较 $compared 次，返回 ${trace.result}",
        "初始闭区间 [${interval.left}, ${interval.right}]。条件 ${interval.left} ${condition.operator} ${interval.right} $outcome",
        trace.result.toString(),
    )
}

private fun runRewire(preserveNext: Boolean): CourseRun {
    val frame = reversalTrace(linkedReversalExample.size, preserveNext).first { it.action == LinkAction.REWIRE }
    val current = checkNotNull(frame.current)
    val saved = frame.next?.let(linkedReversalExample::get)?.toString() ?: "空"
    val changed = frame.links[current]?.let(linkedReversalExample::get)?.toString() ?: "空"
    val lost = frame.lost.map(linkedReversalExample::get)
    return CourseRun(
        if (lost.isEmpty()) "所有节点仍可访问" else "失去可达性 · ${lost.joinToString("、")}",
        "节点 ${linkedReversalExample[current]} 改链后，current.next 指向 $changed，保存的 next 指向 $saved。",
        lost.size.toString(),
    )
}

private fun runPath(method: GraphMethod): CourseRun {
    val graph = pathComparisonGraph()
    val path = graphTrace(graph, method).last().path
    val route = path.joinToString(" → ") { ('A' + it).toString() }
    return CourseRun(
        "路径 · $route",
        "${method.objective}。边数 ${path.size - 1}，权重和 ${graph.pathWeight(path)}。",
        path.joinToString("-") { ('A' + it).toString() },
    )
}
