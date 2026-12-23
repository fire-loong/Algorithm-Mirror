package com.algorithmmirror.experiment

internal enum class Difficulty(val label: String) {
    LEFT("把仍可能命中的 mid 丢掉"), RIGHT("保留了小于目标的 mid"),
    DEPENDENCY("零入度节点选择错误"), EDGE("后继入度更新错误"),
    UNION("合并结果判断错误"), CYCLE("成环判断错误"), CHILD("下沉选子错误"),
    BOUNDARY("半开区间与哨兵理解错误"), POINTER("改链前没有保存后继"),
    TARGET("路径目标判断错误"), STACK("栈顶与括号判断错误"),
    QUEUE("出入队顺序错误"), SORT("排序步骤判断错误"),
    ORDER("遍历顺序判断错误"), WINDOW("窗口收缩位置错误"),
    TRANSFER("子问题转移判断错误"), RESTORE("差分还原方向错误"),
    MONOTONE("弹栈条件判断错误"), COIN("硬币组合判断错误"),
    GREEDY("贪心选择判断错误"), BACKTRACK("回溯撤销与分支选择错误"), LCS("二维转移与回溯方向错误"),
    DEQUE("窗口最大值与队首过期判断错误"), KMP("失配回退与重叠匹配判断错误"),
    TRIE("共享前缀与完整单词判断错误"),
    CHECK("理解检查答错"),
}

internal enum class SkillState(val label: String) {
    NEW("未学习"), LEARNING("练习中"), REVIEW("待复习"), MASTERED("已掌握")
}

internal data class Evidence(
    val wrong: Map<Difficulty, Int> = emptyMap(),
    val hints: Int = 0,
    val corrections: Int = 0,
    val manual: SkillState? = null,
    val unresolved: Difficulty? = null,
) {
    fun miss(kind: Difficulty) = copy(
        wrong = wrong + (kind to ((wrong[kind] ?: 0) + 1).coerceAtMost(9999)),
        unresolved = kind, manual = null,
    )

    fun solved(vararg kinds: Difficulty) = if (unresolved in kinds)
        copy(unresolved = null, corrections = (corrections + 1).coerceAtMost(9999)) else this

    fun describe(): String {
        val issues = wrong.entries.sortedByDescending { it.value }.joinToString("、") { "${it.key.label} ${it.value} 次" }
        return (if (issues.isEmpty()) "暂无错答记录" else issues) + " · 纠正 $corrections 次 · 展开原理 $hints 次"
    }
}

internal fun skillState(lesson: CourseLesson, progress: CourseProgress, review: ReviewProgress, today: Int): SkillState {
    val record = review.records[lesson.id]?.takeIf { it.version == lesson.version }
    val attempt = progress.attempts[lesson.id]
    return attempt?.evidence?.manual ?: when {
        record != null && record.dueDay <= today -> SkillState.REVIEW
        attempt?.evidence?.unresolved != null -> SkillState.LEARNING
        record?.rating == ReviewRating.MASTERED && record.correct == true -> SkillState.MASTERED
        record?.rating != null -> SkillState.REVIEW
        attempt == null -> SkillState.NEW
        else -> SkillState.LEARNING
    }
}

internal data class Recommendation(val lesson: CourseLesson, val reason: String, val due: Boolean = false)

internal fun recommend(
    lessons: List<CourseLesson>, progress: CourseProgress, review: ReviewProgress, today: Int,
): Recommendation? {
    if (!review.suggestionsEnabled) return null
    val due = review.due(lessons, today)
    val eligible = lessons.filter { skillState(it, progress, review, today) != SkillState.MASTERED }
    eligible.firstOrNull { progress.attempt(it).evidence.manual == SkillState.REVIEW }?.let {
        return Recommendation(it, "你标记了没掌握，先回看操作，再做两道换题练习。")
    }
    due.firstOrNull { it in eligible }?.let {
        val record = review.records.getValue(it.id)
        return Recommendation(it, if (record.correct == false) "上次复习答错，今天已到复习日。" else
            "本课已到复习日，先做一次独立回忆。", true)
    }
    val weak = eligible.filter { progress.attempt(it).evidence.unresolved != null }.maxByOrNull {
        val evidence = progress.attempt(it).evidence
        evidence.wrong[evidence.unresolved] ?: 0
    }
    if (weak != null) {
        val evidence = progress.attempt(weak).evidence
        val issue = checkNotNull(evidence.unresolved)
        return Recommendation(weak, "${issue.label} ${evidence.wrong[issue]} 次，先做换题练习再回看这一步。")
    }
    eligible.firstOrNull { progress.attempt(it).evidence.manual == SkillState.LEARNING }?.let {
        return Recommendation(it, "你选择了继续练习，可以换一组变式。")
    }
    return progress.nextPractice(eligible)?.let { Recommendation(it, "按目录顺序，学习下一项尚未完成的技能。") }
}

internal data class MiniPractice(val prompt: String, val options: List<String>, val answer: String, val basis: String)

/** 前缀和微练习的固定输入，测试可用独立实现重算答案。 */
internal data class PrefixPracticeCase(val values: List<Int>, val left: Int, val right: Int)

internal fun prefixPracticeCase(seed: Int): PrefixPracticeCase {
    val x = Math.floorMod(seed, 5)
    val values = listOf(3 + x, -2, 5, 1 + x, -4)
    val left = Math.floorMod(seed, 4)
    val span = 1 + Math.floorMod(seed / 2, values.size - left)
    return PrefixPracticeCase(values, left, (left + span).coerceAtMost(values.size))
}

/** 差分数组微练习的固定输入，测试可用独立实现重算答案。 */
internal data class DifferencePracticeCase(val values: List<Int>, val left: Int, val right: Int, val delta: Int)

internal fun differencePracticeCase(seed: Int): DifferencePracticeCase {
    val x = Math.floorMod(seed, 4)
    val values = listOf(2 + x, 4, 1 + x, 3, 5)
    val left = Math.floorMod(seed, 3)
    val right = if (Math.floorMod(seed, 2) == 0) {
        values.size
    } else {
        (left + 1 + Math.floorMod(seed, values.size - left)).coerceAtMost(values.size)
    }
    val delta = if (Math.floorMod(seed, 3) == 0) -1 - x else 1 + x
    return DifferencePracticeCase(values, left, right, delta)
}

private fun rotate(options: List<String>, seed: Int): List<String> {
    val shift = Math.floorMod(seed, options.size)
    return options.drop(shift) + options.take(shift)
}

private fun numbered(answer: Int, seed: Int, vararg wrong: Int): List<String> {
    val picks = mutableListOf(answer)
    wrong.forEach { if (it != answer && it !in picks && picks.size < 3) picks += it }
    var step = 1
    while (picks.size < 3) {
        if (answer + step !in picks) picks += answer + step
        step++
    }
    return rotate(picks.map(Int::toString), seed)
}

private fun labels(answer: String, seed: Int, vararg wrong: String): List<String> {
    val picks = mutableListOf(answer)
    wrong.forEach { if (it != answer && it !in picks && picks.size < 3) picks += it }
    var extra = 1
    while (picks.size < 3) {
        val candidate = "$answer 的混淆项 $extra"
        if (candidate !in picks) picks += candidate
        extra++
    }
    return rotate(picks, seed)
}

private fun signed(delta: Int) = if (delta > 0) "+$delta" else delta.toString()

internal fun practiceVariant(kind: CourseInteraction, seed: Int): MiniPractice? {
    val x = 2 + Math.floorMod(seed, 6)
    val family = Math.floorMod(seed, 2)
    return when (kind) {
        CourseInteraction.BINARY_BOUNDARY -> if (family == 0) {
            val values = listOf(x, x + 2, x + 4)
            val target = values[1]
            val result = binarySearch(values, target, LoopCondition.INCLUSIVE).result
            MiniPractice("$values 中查找 $target，闭区间写法返回哪个下标？", numbered(result, seed, 0, 2),
                result.toString(), "mid 第一次就命中下标 1 的 $target，比较后直接返回。")
        } else {
            val values = listOf(x)
            val result = binarySearch(values, x, LoopCondition.STRICT).result
            MiniPractice("[$x] 只有一个元素，用 left < right 的写法查找 $x 会返回？",
                numbered(result, seed, 0, 1), result.toString(),
                "left = 0、right = 0，0 < 0 不成立，循环体一次也不执行。")
        }
        CourseInteraction.LINKED_SUCCESSOR -> {
            val preserve = family == 1
            val frames = reversalTrace(4, preserve)
            val lost = frames.first { it.action == LinkAction.REWIRE }.lost.size
            MiniPractice(
                if (preserve) "反转 4 个节点时先保存 next，会丢失几个节点？"
                else "反转 4 个节点时不保存 next 就改链，会丢失几个节点？",
                numbered(lost, seed, 0, 1), lost.toString(),
                if (preserve) "每次改链前保存 next，旧链仍能继续前进。"
                else "current.next 被覆盖后，后面的节点已经没有入口。",
            )
        }
        CourseInteraction.GRAPH_OBJECTIVE -> {
            val method = if (family == 0) GraphMethod.DIJKSTRA else GraphMethod.BFS
            val path = graphTrace(pathComparisonGraph(), method).last().path
            val route = path.joinToString("-") { ('A' + it).toString() }
            val wrong = if (method == GraphMethod.DIJKSTRA) arrayOf("A-B", "A-C") else arrayOf("A-C-B", "A-C")
            MiniPractice(
                if (method == GraphMethod.DIJKSTRA) "A–B 权重 9，A–C–B 权重 1 + 1。Dijkstra 返回哪条路径？"
                else "同一张图中 BFS 按边数最少返回哪条路径？",
                labels(route, seed, *wrong), route,
                if (method == GraphMethod.DIJKSTRA) "权重和 2 小于 9，Dijkstra 按权重和选路。"
                else "BFS 忽略边权，A 到 B 一条边即可到达。",
            )
        }
        CourseInteraction.BRACKET_STACK -> if (family == 0) {
            val frames = bracketTrace(bracketExample)
            val pop = frames.indexOfFirst { it.action == BracketAction.POP }
            val top = frames[pop - 1].stack.last().toString()
            MiniPractice("输入 $bracketExample，读到 ] 时栈顶是哪个括号？",
                labels(top, seed, "(", "空栈"), top, "最后一个左括号是 [，它与 ] 配对后弹出。")
        } else {
            val result = bracketTrace(bracketEmptyStackExample).last().result
            val answer = checkNotNull(result).label
            MiniPractice("输入 $bracketEmptyStackExample 时栈为空，算法的结论是？",
                labels(answer, seed, "括号匹配", "仍有未闭合的左括号"), answer,
                "右括号到来时栈里没有左括号，直接拒绝匹配。")
        }
        CourseInteraction.FIFO_QUEUE -> if (family == 0) {
            val queue = fifoTrace(fifoBfsExample)
                .first { it.action == FifoAction.ENQUEUE && it.value == "D" }.queue.joinToString(",")
            MiniPractice("依次入队 A、B、C，出队两次后再入队 D，队列从队头到队尾是？",
                labels(queue, seed, "D,C", "只有 C"), queue,
                "先到先出：A、B 已经离开，C 仍在队头，D 排在队尾。")
        } else {
            val answer = "返回无元素，队列保持为空"
            MiniPractice("空队列执行一次出队操作会怎样？",
                labels(answer, seed, "取出队尾元素", "自动补一个队头"), answer,
                "队头指针指向空位置，出队只能返回无元素。")
        }
        CourseInteraction.BUBBLE_SORT -> if (family == 0) {
            val frame = bubbleTrace(bubbleExample).first { it.action == BubbleAction.PASS_COMPLETE }
            MiniPractice("$bubbleExample 冒泡第一轮结束后，从哪个下标起已就位？",
                numbered(frame.sortedFrom, seed, 0, bubbleExample.size - 2), frame.sortedFrom.toString(),
                "每轮把当前最大值送到右端，第一轮后下标 ${frame.sortedFrom} 已确定。")
        } else {
            val swaps = bubbleTrace(bubbleExample).count { it.action == BubbleAction.SWAP && it.pass == 1 }
            MiniPractice("$bubbleExample 冒泡第一轮一共交换几次？",
                numbered(swaps, seed, 1, 3), swaps.toString(),
                "4 与 2、2 与 1 各交换一次，相等的 2 与 2 不交换。")
        }
        CourseInteraction.INSERTION_SORT -> if (family == 0) {
            val shifts = insertionTrace(insertionExample).count { it.action == InsertionAction.SHIFT }
            MiniPractice("插入排序处理 $insertionExample，一共右移几次？",
                numbered(shifts, seed, 2, 3), shifts.toString(),
                "插入 3 时只把 4 右移一格；第二个 3 不小于前一个 3，不再移动。")
        } else {
            val values = insertionTrace(insertionExample).last().values.joinToString(",") { it.toString() }
            MiniPractice("插入排序结束后数组是？", labels(values, seed, "2,4,3,3", "3,2,3,4"), values,
                "相同元素保持原有先后顺序，4 被移到两个 3 之后。")
        }
        CourseInteraction.MERGE_SORT -> if (family == 0) {
            val side = mergeTrace(mergeExample)
                .first { it.action == MergeAction.WRITE && it.end - it.start == mergeExample.size }.side
            val answer = if (side == MergeSide.LEFT) "左侧的 1" else "右侧的 1"
            MiniPractice("合并 [1, 4] 与 [1, 3] 时，第一个写出的是哪个 1？",
                labels(answer, seed, "右侧的 1", "两个 1 同时写出"), answer,
                "两侧相等时优先取左侧，归并排序因此保持稳定。")
        } else {
            val comparisons = mergeTrace(mergeExample)
                .count { it.action == MergeAction.COMPARE && it.start == 0 && it.end == mergeExample.size }
            MiniPractice("顶层合并 [1, 4] 与 [1, 3] 一共比较几次？",
                numbered(comparisons, seed, 2, 4), comparisons.toString(),
                "比较 1 与 1、4 与 1、4 与 3 共三次；剩余 4 直接写出，不再比较。")
        }
        CourseInteraction.QUICK_PARTITION -> if (family == 0) {
            val boundary = partitionTrace(partitionExample).last().boundary
            MiniPractice("$partitionExample 以末尾 4 为基准分区，基准最终停在下标几？",
                numbered(boundary, seed, 0, partitionExample.lastIndex), boundary.toString(),
                "小于 4 的 2 和 1 被换到左区，基准落在下标 $boundary。")
        } else {
            val moves = partitionTrace(partitionExample).count { it.action == PartitionAction.MOVE_LEFT }
            MiniPractice("$partitionExample 分区时几个元素被换到基准左侧？",
                numbered(moves, seed, 1, 4), moves.toString(),
                "只有严格小于基准的 2 和 1 进入左区，相等或更大的元素留在右侧。")
        }
        CourseInteraction.GRAPH_DFS -> if (family == 0) {
            val top = dfsTrace(dfsExample).first { it.action == DfsAction.RETURN && it.node == 3 }.stack.last()
            val answer = traversalLabel(top)
            MiniPractice("从 A 出发，节点 D 回溯完成后栈顶是谁？",
                labels(answer, seed, "A", "C"), answer, "D 返回时从栈中弹出，剩下 A、B，栈顶是 B。")
        } else {
            val skips = dfsTrace(dfsExample).count { it.action == DfsAction.SKIP }
            MiniPractice("从 A 出发遍历这张图，DFS 一共跳过几次已访问的邻居？",
                numbered(skips, seed, 2, 6), skips.toString(),
                "B 跳回 A，D 跳回 B，C 跳过 A 和 D，合计 $skips 次。")
        }
        CourseInteraction.TREE_TRAVERSALS -> {
            val inorder = family == 0
            val visited = treeTrace(treeExample, if (inorder) TreeOrder.INORDER else TreeOrder.POSTORDER).last().visited
            val answer = traversalLabel(if (inorder) visited.first() else visited.last())
            MiniPractice(
                if (inorder) "示例二叉树的中序遍历第一个访问哪个节点？" else "示例二叉树的后序遍历最后一个访问哪个节点？",
                labels(answer, seed, "A", "B", "C"), answer,
                if (inorder) "一直向左走到最左的 D，D 最先被访问。"
                else "根 A 要等左右子树都遍历完，最后才访问。",
            )
        }
        CourseInteraction.UNION_FIND -> if (family == 0) {
            val d = DisjointSet(4)
            d.union(0, 1)
            d.union(1, 2)
            val end = 2 + Math.floorMod(seed, 2)
            val result = d.union(0, end)
            val answer = if (result.joins) "不会" else "会"
            MiniPractice("已连 0–1、1–2，再接 0–$end 会成环吗？",
                labels(answer, seed, if (result.joins) "会" else "不会", "取决于连接顺序"),
                answer, result.reason)
        } else {
            val d = DisjointSet(4)
            d.union(0, 1)
            d.union(1, 2)
            val root = d.snapshot().path(2).last()
            MiniPractice("已连 0–1、1–2，find(2) 返回哪个根？",
                numbered(root, seed, 1, 2), root.toString(),
                "路径 2 → 0，根是 0；集合大小相同时保留小编号根。")
        }
        CourseInteraction.KRUSKAL -> if (family == 0) {
            val triangle = listOf(WeightedEdge(1, 2, 2), WeightedEdge(0, 1, 1), WeightedEdge(2, 0, 2))
            val total = kruskalTrace(3, triangle).frames.last().total.toInt()
            MiniPractice("3 个点、三条边权重 1、2、2，最小生成树总权重？",
                numbered(total, seed, total + 1, total + 2), total.toString(),
                "选 0–1（权重 1）与 1–2（权重 2），第三条会成环，总权重 $total。")
        } else {
            val accepted = spanningLesson("forest").frames.last().accepted.size
            MiniPractice("4 个点只有三角形三条边，Kruskal 会接受几条边？",
                numbered(accepted, seed, 3, 1), accepted.toString(),
                "边耗尽仍有 2 个分量，接受 2 条边后得到最小生成森林。")
        }
        CourseInteraction.LOWER_BOUND -> if (family == 0) {
            val values = List(x % 3) { x - 1 } + listOf(x, x, x + 1)
            MiniPractice("$values 中首个不小于 $x 的下标？", values.indices.map { it.toString() },
                lowerBound(values, x).toString(), "相等也要向左找，数一数严格小于 $x 的元素。")
        } else {
            val values = listOf(x, x, x + 2)
            val answer = lowerBound(values, x + 2)
            MiniPractice("$values 中首个不小于 ${x + 2} 的下标？",
                numbered(answer, seed, 0, 3), answer.toString(),
                "前两个元素都小于 ${x + 2}，lo 收缩到下标 $answer。")
        }
        CourseInteraction.TOPOLOGICAL -> if (family == 0) {
            val a = Math.floorMod(seed, 3)
            val b = (a + 1) % 3
            val c = (a + 2) % 3
            val g = DependencyGraph(3, listOf(a to b, b to c))
            MiniPractice("$a → $b → $c，先输出谁？", listOf("0", "1", "2"),
                g.replay(emptyList()).ready.single().toString(), "先找没有前驱的点。")
        } else {
            val a = Math.floorMod(seed, 3)
            val b = (a + 1) % 3
            val c = (a + 2) % 3
            val g = DependencyGraph(3, listOf(a to b, b to c))
            val answer = g.replay(listOf(a, -1)).ready.single()
            MiniPractice("输出 $a 并删除 ${a} → $b 之后，下一个零入度节点是谁？",
                listOf(b, c, a).map(Int::toString).let { rotate(it, seed) }, answer.toString(),
                "删除 $a 的出边后，只有 $b 的入度降到 0。")
        }
        CourseInteraction.MIN_HEAP -> if (family == 0) {
            val a = listOf(1, x, x + 1, x + 3)
            MiniPractice("$a 取最小值后堆顶是多少？", a.map { it.toString() },
                heapTrace(a).last().values.first().toString(), "移顶后要与较小孩子比较。")
        } else {
            val index = 5
            val answer = heapSample[heapParent(index)]
            MiniPractice("$heapSample 中下标 $index 的父节点值是多少？",
                numbered(answer, seed, heapSample[index], index), answer.toString(),
                "父节点下标 = (5 − 1) / 2 = 2，值为 $answer。")
        }
        CourseInteraction.SLIDING_WINDOW -> if (family == 0) {
            val inputs = listOf("abcabcbb", "bbbbb", "pwwkew", "abba", "abcdef")
            val input = inputs[Math.floorMod(seed, inputs.size)]
            val answer = windowTrace(input).last().best
            MiniPractice("「$input」的最长无重复子串长度？", numbered(answer, seed, answer - 1, answer + 1),
                answer.toString(), "重复时 left 移到上次出现位置的下一位，窗口内始终不重复。")
        } else {
            val duplicate = windowTrace("abcabcbb").first { it.action == WindowAction.DUPLICATE }
            MiniPractice("abcabcbb 中第一次遇到窗口内重复字符是在下标几？",
                numbered(duplicate.right, seed, 2, 4), duplicate.right.toString(),
                "前三个 a、b、c 都不重复，下标 3 的 a 与窗口内下标 0 的 a 重复。")
        }
        CourseInteraction.ZERO_ONE_KNAPSACK -> if (family == 0) {
            val capacity = 1 + Math.floorMod(seed, 5)
            val answer = knapsackBest(knapsackItems, capacity)
            MiniPractice("物品 (重2/值3)、(重3/值4)、(重4/值5)，容量 $capacity 的最大价值？",
                numbered(answer, seed, answer + 1, answer + 2), answer.toString(),
                "每个物品只能选一次，dp 取不选与选入的较大值。")
        } else {
            val capacity = 4
            val answer = knapsackBest(knapsackItems, capacity)
            MiniPractice("同一组物品，容量 $capacity 的最大价值？",
                numbered(answer, seed, answer - 1, answer + 1), answer.toString(),
                "重 4 / 值 5 的单件与重 2 + 重 3 / 值 3 + 4 的组合比较，取较大的 $answer。")
        }
        CourseInteraction.MONOTONIC_STACK -> if (family == 0) {
            val values = listOf(x, x + 2, x + 1)
            val answer = nextGreater(values).first()
            MiniPractice("严格更大：$values 中下标 0 的下一个更大元素？",
                numbered(answer, seed, values[1], -1), answer.toString(),
                "下标 1 的 ${x + 2} 是右侧第一个严格更大的值，遇到它就记录答案。")
        } else {
            val answer = nextGreater(listOf(x, x)).first()
            MiniPractice("相等不算更大：[$x, $x] 中下标 0 的下一个更大元素？",
                numbered(answer, seed, x, 0), answer.toString(),
                "只有严格大于才弹栈，相等的两个值都保持等待，结果为 -1。")
        }
        CourseInteraction.COIN_CHANGE -> {
            val (coins, amount) = if (family == 0) listOf(1, 2, 5) to 3 + Math.floorMod(seed, 4)
            else listOf(2, 4) to 5 + Math.floorMod(seed, 3)
            val answer = minCoins(coins, amount)
            MiniPractice("硬币 $coins 凑 $amount 元最少几枚？",
                numbered(answer, seed, answer + 1, answer + 2), answer.toString(),
                if (answer < 0) "所有组合都到不了 $amount 元，返回 -1。"
                else "dp 逐格比较 dp[$amount−coin] + 1，最少 $answer 枚。")
        }
        CourseInteraction.BACKTRACK_SUBSETS -> {
            val input = if (family == 0) subsetExample else subsetPairExample
            val count = subsetTrace(input).count { it.action == SubsetAction.EMIT }
            MiniPractice("对 $input 做选 / 不选回溯，共输出多少个子集（含空集）？",
                numbered(count, seed, count - 2, count - 1), count.toString(),
                "每个元素都有选与不选两条独立分支，总数是 2^${input.size}，空集也算。")
        }
        CourseInteraction.LCS_TABLE -> {
            val scenario = if (family == 0) "sample" else "repeat"
            val (a, b) = lcsScenario(scenario)
            val value = lcsTrace(a, b).last().value
            MiniPractice("a = $a，b = $b，最长公共子序列的长度是多少？",
                numbered(value, seed, value + 1, (value - 1).coerceAtLeast(0)), value.toString(),
                "相等走对角 +1，不等取上 / 左较大值；回溯得到的序列长度必须等于 dp 右下角。")
        }
        CourseInteraction.TRIE_LOOKUP -> {
            val case = trieCase(trieScenario(seed))
            val frames = trieTrace(case.words, case.queries)
            val target = frames.first { it.action == TrieAction.SEARCH_RESULT }
            val correct = target.result.toString()
            val words = case.words.filter { it.isNotEmpty() }.joinToString("、")
            MiniPractice("插入 $words 后，search(\"${target.word}\") 返回什么？",
                rotate(listOf(correct, if (correct == "true") "false" else "true", "取决于树高"), seed), correct,
                "search 必须走到带终止标记的节点；路径存在但只是前缀时返回 false。")
        }
        CourseInteraction.KMP_MATCH -> {
            val (text, pattern) = kmpCase(kmpScenario(seed))
            val matches = kmpTrace(text, pattern).last().matches
            val correct = matches.joinToString(",").ifEmpty { "无" }
            val wrongs = listOf(
                matches.dropLast(1).joinToString(",").ifEmpty { "0" },
                matches.map { it + 1 }.joinToString(",").ifEmpty { "1" },
                (text.indices step 2).joinToString(",").ifEmpty { "无" },
            ).filter { it != correct }.distinct().toMutableList()
            while (wrongs.size < 2) wrongs += "无法确定（缺少 ${wrongs.size + 1} 个候选）"
            MiniPractice("文本 \"$text\"，模式 \"$pattern\"，命中起点是？",
                rotate(listOf(correct) + wrongs.take(2), seed), correct,
                "失配只回退 j，文本 i 不后退；命中后 j = pi[j-1]，所以重叠匹配也能找到。")
        }
        CourseInteraction.MONOTONIC_DEQUE -> {
            val (values, window) = dequeCase(dequeScenario(seed))
            val result = dequeTrace(values, window).last().result
            val correct = result.joinToString(",")
            val wrongs = listOf(
                values.sortedDescending().take(result.size).joinToString(","),
                values.take(result.size).joinToString(","),
                result.reversed().joinToString(","),
                values.sorted().take(result.size).joinToString(","),
            ).filter { it != correct }.distinct().toMutableList()
            while (wrongs.size < 2) wrongs += "无法确定（缺少 ${wrongs.size + 1} 个窗口）"
            MiniPractice("数组 $values、窗口长度 $window，每个窗口的最大值序列是什么？",
                rotate(listOf(correct) + wrongs.take(2), seed), correct,
                "队尾遇到不大于当前值的下标就弹出，队头过期再弹出，队头始终是当前窗口最大值。")
        }
        CourseInteraction.GREEDY_INTERVALS -> if (family == 0) {
            val x = 1 + Math.floorMod(seed, 4)
            val intervals = listOf(
                Interval(x, x + 3), Interval(x + 2, x + 5),
                Interval(x + 5, x + 7), Interval(x + 7, x + 9),
            )
            val answer = scheduleIntervals(intervals).size
            MiniPractice("活动 $intervals 最多能参加几个？",
                numbered(answer, seed, answer + 1, answer - 1), answer.toString(),
                "按结束时间排序，能接上就选，互不重叠的区间共 $answer 个。")
        } else {
            val x = Math.floorMod(seed, 4)
            val intervals = listOf(Interval(x, x + 2), Interval(x + 2, x + 4), Interval(x + 4, x + 6))
            val answer = scheduleIntervals(intervals).size
            MiniPractice("$intervals 中端点相接，能同时参加几个？",
                numbered(answer, seed, 2, 1), answer.toString(),
                "半开区间首尾相接不算重叠，三个都能选。")
        }
        CourseInteraction.PREFIX_SUM -> {
            val case = prefixPracticeCase(seed)
            val prefix = prefixSums(case.values)
            if (family == 0) {
                val answer = rangeSum(prefix, case.left, case.right)
                MiniPractice(
                    "${case.values} 的半开区间 [${case.left}, ${case.right}) 和是多少？",
                    numbered(answer, seed, answer + 1, answer - 1), answer.toString(),
                    "prefix[${case.right}] − prefix[${case.left}] = ${prefix[case.right]} − ${prefix[case.left]} = $answer。",
                )
            } else {
                val count = case.right - case.left
                MiniPractice(
                    "半开区间 [${case.left}, ${case.right}) 覆盖几个元素？",
                    numbered(count, seed, count + 1, count - 1), count.toString(),
                    "半开区间包含 ${case.left} 到 ${case.right - 1}，共 $count 个元素。",
                )
            }
        }
        CourseInteraction.DIFFERENCE_ARRAY -> {
            val case = differencePracticeCase(seed)
            if (family == 0) {
                val restored = applyUpdates(case.values, listOf(Triple(case.left, case.right, case.delta)))
                val index = case.right - 1
                val answer = restored[index]
                MiniPractice(
                    "对 ${case.values} 执行 [${case.left}, ${case.right}) 加 ${signed(case.delta)} 后，a[$index] = ?",
                    numbered(answer, seed, case.values[index], answer - case.delta), answer.toString(),
                    "区间覆盖下标 ${case.left} 到 $index，$index 也在区间内，所以结果是 $answer。",
                )
            } else {
                val answer = "diff[${case.left}] 与 diff[${case.right}]"
                MiniPractice(
                    "给 [${case.left}, ${case.right}) 加 ${signed(case.delta)}，要改哪两个差分位置？",
                    labels(answer, seed, "diff[${case.left}] 与 diff[${case.right - 1}]",
                        "diff[${case.left}] 与 diff[${case.right + 1}]"),
                    answer,
                    if (case.right == case.values.size) "r = n 落在哨兵 diff[n] 上，它不参与还原。"
                    else "右端是半开边界 ${case.right}，在 diff[${case.right}] 减去增量。",
                )
            }
        }
    }
}
