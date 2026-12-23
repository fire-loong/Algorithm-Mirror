package com.algorithmmirror.experiment

internal data class PracticeQuestion(
    val prompt: String,
    val options: List<String>,
    val answer: Int,
    val hint: String,
)

internal data class PracticeStep(
    val title: String,
    val lines: List<String>,
    val codeLine: Int,
    val text: String,
    val question: PracticeQuestion? = null,
)

internal data class StepPractice(
    val interaction: CourseInteraction,
    val seed: Int,
    val code: List<String>,
    val steps: List<PracticeStep>,
) {
    val lastIndex get() = steps.lastIndex
}

private fun rotate(options: List<String>, seed: Int): List<String> {
    if (options.isEmpty()) return options
    val shift = Math.floorMod(seed, options.size)
    return options.drop(shift) + options.take(shift)
}

/** 由现有确定性轨迹生成步骤练习：6 类交互，每类两种固定 seed 变式。 */
internal fun stepPractice(kind: CourseInteraction, seed: Int): StepPractice? = when (kind) {
    CourseInteraction.BINARY_BOUNDARY -> binaryPractice(seed)
    CourseInteraction.MIN_HEAP -> heapPractice(seed)
    CourseInteraction.UNION_FIND -> unionPractice(seed)
    CourseInteraction.TOPOLOGICAL -> topologicalPractice(seed)
    CourseInteraction.MONOTONIC_STACK -> monotonicPractice(seed)
    CourseInteraction.COIN_CHANGE -> coinPractice(seed)
    CourseInteraction.GREEDY_INTERVALS -> greedyPractice(seed)
    CourseInteraction.PREFIX_SUM -> prefixPractice(seed)
    CourseInteraction.DIFFERENCE_ARRAY -> differencePractice(seed)
    else -> null
}

private fun binaryPractice(seed: Int): StepPractice {
    val x = 2 + Math.floorMod(seed, 5)
    val values = listOf(x, x + 2, x + 4, x + 6)
    val target = if (Math.floorMod(seed, 2) == 0) values[2] else x + 1
    val trace = binarySearch(values, target, LoopCondition.INCLUSIVE)
    val steps = trace.frames.map { frame ->
        val question = if (frame.action == Action.COMPARE) {
            val options = listOf("保留左侧（right = mid − 1）", "保留右侧（left = mid + 1）", "命中，直接返回下标")
            val answer = when (frame.comparison) {
                Comparison.SMALLER -> 1
                Comparison.LARGER -> 0
                else -> 2
            }
            PracticeQuestion(
                "a[mid] = ${values[frame.mid ?: 0]}，与目标 $target 比较后下一步怎么走？",
                rotate(options, frame.step),
                rotate(options, frame.step).indexOf(options[answer]),
                when (frame.comparison) {
                    Comparison.SMALLER -> "a[mid] 小于 $target，mid 及左侧都不可能，left = mid + 1。"
                    Comparison.LARGER -> "a[mid] 大于 $target，mid 及右侧都不可能，right = mid − 1。"
                    else -> "命中目标，直接返回 mid。"
                },
            )
        } else null
        PracticeStep(
            title = "区间 [${frame.left}, ${frame.right}]",
            lines = listOf(
                "a = ${values.joinToString(", ")}",
                "left = ${frame.left} · right = ${frame.right} · mid = ${frame.mid ?: "—"}",
            ),
            codeLine = frame.action.codeLine,
            text = when (frame.action) {
                Action.INITIALIZE -> "left 指向 0，right 指向末尾，区间左闭右闭。"
                Action.CHECK_INTERVAL -> "检查 left ≤ right，区间非空才继续。"
                Action.CHOOSE_MID -> "取中点 mid = left + (right − left) / 2。"
                Action.COMPARE -> "比较 a[$frame.mid] 与目标。"
                Action.SEARCH_RIGHT -> "目标更大，丢弃 mid 及左侧。"
                Action.SEARCH_LEFT -> "目标更小，丢弃 mid 及右侧。"
                Action.FOUND -> "命中下标 ${frame.result}，返回。"
                Action.NOT_FOUND -> "区间为空，返回 −1。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.BINARY_BOUNDARY, seed, binarySearchCode(LoopCondition.INCLUSIVE), steps)
}

private fun heapPractice(seed: Int): StepPractice {
    val insert = if (Math.floorMod(seed, 2) == 0) 2 + Math.floorMod(seed, 4) else null
    val initial = listOf(1, 4, 2, 9, 6, 5)
    val frames = heapTrace(initial, insert)
    val steps = frames.mapIndexed { index, frame ->
        val next = frames.getOrNull(index + 1)
        val question = when {
            frame.predictChild != null -> {
                val left = 2 * frame.focus.first() + 1
                val right = left + 1
                val options = listOf("左孩子（下标 $left，值 ${frame.values.getOrNull(left) ?: "—"}）",
                    "右孩子（下标 $right，值 ${frame.values.getOrNull(right) ?: "—"}）")
                PracticeQuestion("下沉时先与哪个孩子交换？", options,
                    if (frame.predictChild == left) 0 else 1,
                    "选较小的孩子交换，相等时选左孩子。")
            }
            frame.line == 5 -> PracticeQuestion(
                "最小值在堆的什么位置？",
                listOf("堆顶 a[0]", "最后一个元素", "需要遍历才能确定"),
                0, "最小堆的根就是最小值，直接取 a[0]。",
            )
            frame.action.startsWith("比较") && next != null -> {
                val floats = next.action.startsWith("上浮")
                PracticeQuestion("${frame.action}，要上浮吗？",
                    listOf("要上浮", "不用，位置已正确"), if (floats) 0 else 1,
                    if (floats) "子节点小于父节点，破坏堆序，需要交换上浮。" else "子节点不小于父节点，堆序满足，停止。")
            }
            else -> null
        }
        PracticeStep(
            title = if (insert != null) "插入 $insert · ${frame.action}" else "取出最小值 · ${frame.action}",
            lines = listOf(
                "堆：${frame.values.joinToString(", ")}",
                "焦点下标：${frame.focus.joinToString(", ").ifEmpty { "—" }} · 冲突：${frame.violations.joinToString(", ").ifEmpty { "无" }}",
            ),
            codeLine = frame.line,
            text = frame.action,
            question = question,
        )
    }
    return StepPractice(CourseInteraction.MIN_HEAP, seed, heapCode, steps)
}

private fun unionPractice(seed: Int): StepPractice {
    val scenario = if (Math.floorMod(seed, 2) == 0) "basic" else "order"
    val trace = unionTrace(scenario, 3, 4)
    val steps = trace.frames.mapIndexed { frameIndex, frame ->
        val merge = frame.question
        val question = merge?.let {
            PracticeQuestion(
                "这一步 union 会合并两个集合吗？",
                listOf("会，分量数减一", "不会，两端已经在同一集合"),
                if (it.joins) 0 else 1, it.reason,
            )
        }
        PracticeStep(
            title = "并查集 · 第 ${frameIndex + 1} 步",
            lines = listOf(
                "parent = ${frame.forest.parent.joinToString(", ")}",
                "分量：${frame.forest.components}",
            ),
            codeLine = frame.line,
            text = frame.text,
            question = question,
        )
    }
    return StepPractice(CourseInteraction.UNION_FIND, seed, unionCode, steps)
}

private fun topologicalPractice(seed: Int): StepPractice {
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
    val states = (0..actions.size).map { graph.replay(actions.take(it)) }
    val steps = states.mapIndexed { index, order ->
        val action = actions.getOrNull(index)
        val question = when {
            action == null -> null
            action >= 0 -> {
                val correct = "节点 $action"
                val blocked = order.degree.indices.firstOrNull { it !in order.output && it != action }
                val distractor = blocked?.let { "节点 $it（入度 ${order.degree[it]}）" } ?: "没有其他节点"
                val options = rotate(listOf(correct, distractor), index)
                PracticeQuestion("下一步应输出哪个零入度节点？", options, options.indexOf(correct),
                    "只有入度为 0 的节点能输出；输出后要删除它的出边。")
            }
            else -> {
                val edge = graph.edges[-action - 1]
                val correct = "删除 ${edge.first} → ${edge.second}"
                val other = order.remaining.firstOrNull { it.first != edge.first }
                val options = rotate(listOf(correct, other?.let { "删除 ${it.first} → ${it.second}" } ?: "直接输出下一个节点"), index)
                PracticeQuestion("下一步要更新哪条出边？", options, options.indexOf(correct),
                    "只删除刚输出节点的出边，后继入度减一。")
            }
        }
        PracticeStep(
            title = "输出：${order.output.joinToString(" → ").ifEmpty { "空" }}",
            lines = listOf(
                "入度：${order.degree.mapIndexed { node, value -> "$node:$value" }.joinToString("  ")}",
                "剩余边：${order.remaining.joinToString("  ") { "${it.first}→${it.second}" }.ifEmpty { "无" }}",
            ),
            codeLine = order.line,
            text = when {
                order.cyclic -> "输出不足 ${order.degree.size} 个节点，图中存在环。"
                order.done -> "所有节点已输出，拓扑序完成。"
                order.pending != null -> "已输出 ${order.pending}，继续删除它的出边。"
                order.output.isEmpty() -> "先统计入度，找出零入度节点。"
                else -> "更新入度后，重新选择零入度节点。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.TOPOLOGICAL, seed, orderCode, steps)
}

private fun monotonicPractice(seed: Int): StepPractice {
    val scenario = if (Math.floorMod(seed, 2) == 0) "sample" else "duplicates"
    val trace = monotonicTrace(scenario)
    val steps = trace.frames.mapIndexed { frameIndex, frame ->
        PracticeStep(
            title = "单调栈 · 第 ${frameIndex + 1} 步",
            lines = listOf(
                "a = ${frame.values.joinToString(", ")}",
                "栈（下标）：${frame.stack.joinToString(", ").ifEmpty { "空" }}",
                "answer：${frame.answers.joinToString(", ") { it?.toString() ?: "?" }}",
            ),
            codeLine = frame.codeLine,
            text = frame.text,
            question = frame.question?.let { question ->
                val options = listOf(question.first, question.second)
                PracticeQuestion(question.prompt, options,
                    if (question.firstIsCorrect) 0 else 1, question.hint)
            },
        )
    }
    return StepPractice(CourseInteraction.MONOTONIC_STACK, seed, monotonicCode, steps)
}

private fun coinPractice(seed: Int): StepPractice {
    val scenario = if (Math.floorMod(seed, 2) == 0) "sample" else "impossible"
    val trace = coinChangeTrace(scenario)
    val steps = trace.frames.map { frame ->
        PracticeStep(
            title = "dp · 目标 ${frame.amount} 元",
            lines = listOf(
                "硬币：${frame.coins.joinToString(", ")}",
                "dp：${frame.table.joinToString(", ") { value -> when (value) { null -> "?"; -1 -> "∞"; else -> value.toString() } }}",
                if (frame.cell in 0..frame.amount) "当前金额：${frame.cell} 元" else "起点",
            ),
            codeLine = frame.codeLine,
            text = frame.text,
            question = frame.question?.let { question ->
                val options = listOf(question.first, question.second)
                PracticeQuestion(question.prompt, options,
                    if (question.firstIsCorrect) 0 else 1, question.hint)
            },
        )
    }
    return StepPractice(CourseInteraction.COIN_CHANGE, seed, coinCode, steps)
}

private fun StepQuestion.asPractice(): PracticeQuestion =
    PracticeQuestion(prompt, listOf(first, second), if (firstIsCorrect) 0 else 1, hint)

private fun greedyPractice(seed: Int): StepPractice {
    val scenario = if (Math.floorMod(seed, 2) == 0) "sample" else "overlap"
    val trace = greedyTrace(scenario)
    val steps = trace.frames.mapIndexed { index, frame ->
        PracticeStep(
            title = "区间调度 · 第 ${index + 1} 步",
            lines = listOf(
                "区间（按结束排序）：${frame.ordered.joinToString(", ") { it.label }}",
                "已选：${frame.chosen.joinToString(", ") { it.label }.ifEmpty { "无" }}",
                "lastEnd：${if (frame.lastEnd == Int.MIN_VALUE) "尚未选择" else frame.lastEnd}",
            ),
            codeLine = frame.codeLine,
            text = frame.text,
            question = frame.question?.asPractice(),
        )
    }
    return StepPractice(CourseInteraction.GREEDY_INTERVALS, seed, greedyCode, steps)
}

private fun prefixPractice(seed: Int): StepPractice {
    val scenario = if (Math.floorMod(seed, 2) == 0) "sample" else "negative"
    val trace = prefixTrace(scenario)
    val steps = trace.frames.mapIndexed { index, frame ->
        PracticeStep(
            title = "前缀和 · 第 ${index + 1} 步",
            lines = listOf(
                "a = ${frame.values.joinToString(", ")}",
                "prefix = ${frame.prefix.joinToString(", ")}",
                if (frame.cell >= 0) "正在计算下标 ${frame.cell}"
                else "查询区间 [${frame.left}, ${frame.right})",
            ),
            codeLine = frame.codeLine,
            text = frame.text,
            question = frame.question?.asPractice(),
        )
    }
    return StepPractice(CourseInteraction.PREFIX_SUM, seed, prefixCode, steps)
}

private fun differencePractice(seed: Int): StepPractice {
    val scenario = if (Math.floorMod(seed, 2) == 0) "sample" else "boundary"
    val trace = differenceTrace(scenario)
    val steps = trace.frames.mapIndexed { index, frame ->
        PracticeStep(
            title = "差分数组 · 第 ${index + 1} 步",
            lines = listOf(
                "a = ${frame.values.joinToString(", ")}",
                "diff = ${frame.diff.joinToString(", ")}",
                if (frame.right > frame.left) "更新 [${frame.left}, ${frame.right}) 加 ${frame.delta}"
                else "起点",
            ),
            codeLine = frame.codeLine,
            text = frame.text,
            question = frame.question?.asPractice(),
        )
    }
    return StepPractice(CourseInteraction.DIFFERENCE_ARRAY, seed, differenceCode, steps)
}
