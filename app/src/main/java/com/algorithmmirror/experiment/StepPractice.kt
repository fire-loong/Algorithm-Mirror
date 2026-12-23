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

/** 由现有确定性轨迹生成步骤练习：28 类交互，每类两种固定 seed 变式。 */
internal fun stepPractice(kind: CourseInteraction, seed: Int): StepPractice = when (kind) {
    CourseInteraction.BINARY_BOUNDARY -> binaryPractice(seed)
    CourseInteraction.MIN_HEAP -> heapPractice(seed)
    CourseInteraction.UNION_FIND -> unionPractice(seed)
    CourseInteraction.TOPOLOGICAL -> topologicalPractice(seed)
    CourseInteraction.MONOTONIC_STACK -> monotonicPractice(seed)
    CourseInteraction.COIN_CHANGE -> coinPractice(seed)
    CourseInteraction.GREEDY_INTERVALS -> greedyPractice(seed)
    CourseInteraction.PREFIX_SUM -> prefixPractice(seed)
    CourseInteraction.DIFFERENCE_ARRAY -> differencePractice(seed)
    CourseInteraction.LINKED_SUCCESSOR -> linkedPractice(seed)
    CourseInteraction.BRACKET_STACK -> bracketPractice(seed)
    CourseInteraction.FIFO_QUEUE -> fifoPractice(seed)
    CourseInteraction.BUBBLE_SORT -> bubblePractice(seed)
    CourseInteraction.INSERTION_SORT -> insertionPractice(seed)
    CourseInteraction.MERGE_SORT -> mergePractice(seed)
    CourseInteraction.QUICK_PARTITION -> quickPractice(seed)
    CourseInteraction.GRAPH_OBJECTIVE -> pathPractice(seed)
    CourseInteraction.GRAPH_DFS -> dfsPractice(seed)
    CourseInteraction.TREE_TRAVERSALS -> treePractice(seed)
    CourseInteraction.KRUSKAL -> kruskalPractice(seed)
    CourseInteraction.LOWER_BOUND -> boundPractice(seed)
    CourseInteraction.SLIDING_WINDOW -> windowPractice(seed)
    CourseInteraction.ZERO_ONE_KNAPSACK -> knapsackPractice(seed)
    CourseInteraction.BACKTRACK_SUBSETS -> backtrackPractice(seed)
    CourseInteraction.LCS_TABLE -> lcsPractice(seed)
    CourseInteraction.MONOTONIC_DEQUE -> dequePractice(seed)
    CourseInteraction.KMP_MATCH -> kmpPractice(seed)
    CourseInteraction.TRIE_LOOKUP -> triePractice(seed)
}

private fun choiceQuestion(
    prompt: String,
    correct: String,
    wrong: String,
    hint: String,
    rotateSeed: Int,
): PracticeQuestion {
    val options = rotate(listOf(correct, wrong), rotateSeed)
    return PracticeQuestion(prompt, options, options.indexOf(correct), hint)
}

private fun triQuestion(
    prompt: String,
    correct: String,
    others: List<String>,
    hint: String,
    rotateSeed: Int,
): PracticeQuestion {
    val options = rotate(listOf(correct) + others, rotateSeed)
    return PracticeQuestion(prompt, options, options.indexOf(correct), hint)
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

private fun linkedPractice(seed: Int): StepPractice {
    val preserve = Math.floorMod(seed, 2) == 0
    val frames = reversalTrace(4, preserve)
    val steps = frames.mapIndexed { index, frame ->
        val lost = frame.lost
        val question = if (frame.action == LinkAction.REWIRE) {
            choiceQuestion(
                "把 current.next 改为 previous 后，后续节点还找得到吗？",
                if (lost.isEmpty()) "能，后继仍然可达" else "会丢失 ${lost.size} 个节点",
                if (lost.isEmpty()) "会丢失 ${frame.links.size} 个节点" else "仍能访问所有节点",
                if (preserve) "改链前已把 next 存起来，所以链路不断。"
                else "没有保存 next，下标 ${lost.joinToString("、")} 已失去入口。",
                index,
            )
        } else null
        PracticeStep(
            title = "链表反转 · ${if (preserve) "保存后继" else "不保存后继"}",
            lines = listOf(
                "链接：" + frame.links.mapIndexed { node, next -> "$node → ${next ?: "空"}" }.joinToString("  "),
                "previous = ${frame.previous ?: "空"} · current = ${frame.current ?: "空"} · next = ${frame.next ?: "空"}",
                if (lost.isEmpty()) "可达节点完整" else "暂时失去入口：${lost.joinToString("、")}",
            ),
            codeLine = frame.action.line,
            text = frame.action.explanation,
            question = question,
        )
    }
    return StepPractice(CourseInteraction.LINKED_SUCCESSOR, seed, reversalCode(preserve), steps)
}

private fun bracketPractice(seed: Int): StepPractice {
    val input = if (Math.floorMod(seed, 2) == 0) bracketExample else "([)]"
    val frames = bracketTrace(input)
    val steps = frames.mapIndexed { index, frame ->
        val question = if (index > 0) {
            val char = input[frame.consumed - 1]
            val correct = when (frame.action) {
                BracketAction.PUSH -> "压入 $char"
                BracketAction.POP -> "弹出栈顶"
                else -> "拒绝匹配"
            }
            triQuestion(
                "读到第 ${frame.consumed} 个字符 $char，栈怎么处理？",
                correct,
                listOf("压入 $char", "弹出栈顶", "拒绝匹配").filter { it != correct },
                when (frame.action) {
                    BracketAction.PUSH -> "左括号只压栈，不判断匹配。"
                    BracketAction.POP -> "栈顶与 $char 配对，弹出后栈变短。"
                    BracketAction.EMPTY_STACK -> "栈为空，没有左括号可与右括号匹配。"
                    else -> "栈顶括号类型不匹配，直接判为不合法。"
                } + (frame.result?.let { " 结果：${it.label}。" } ?: ""),
                index,
            )
        } else null
        PracticeStep(
            title = "括号栈 · 已读 ${frame.consumed} 个字符",
            lines = listOf(
                "输入：$input",
                "栈（底→顶）：${frame.stack.joinToString("").ifEmpty { "空" }}",
                "结果：${frame.result?.label ?: "进行中"}",
            ),
            codeLine = frame.action.line,
            text = when (frame.action) {
                BracketAction.START -> "从空栈开始，逐个读取字符。"
                BracketAction.PUSH -> "左括号入栈。"
                BracketAction.POP -> "匹配成功，弹出栈顶。"
                else -> "无法匹配，流程结束。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.BRACKET_STACK, seed, bracketCode, steps)
}

private fun fifoPractice(seed: Int): StepPractice {
    val operations = if (Math.floorMod(seed, 2) == 0) fifoBfsExample else fifoEmptyExample
    val frames = fifoTrace(operations)
    val steps = frames.mapIndexed { index, frame ->
        val question = when (frame.action) {
            FifoAction.DEQUEUE -> choiceQuestion(
                "队列 ${frame.removed} 已出队后，这次取走了谁？",
                "队头 ${frame.value}", "队尾", "先到先出，取走的是队头元素。",
                index,
            )
            FifoAction.EMPTY -> choiceQuestion(
                "空队列执行出队会怎样？", "返回无元素", "取出队尾",
                "队头指针没有元素可取，返回无元素。",
                index,
            )
            else -> null
        }
        PracticeStep(
            title = "队列 · ${frame.action}",
            lines = listOf(
                "队列（头→尾）：${frame.queue.joinToString(" → ").ifEmpty { "空" }}",
                "已出队：${frame.removed.joinToString(" → ").ifEmpty { "无" }}",
            ),
            codeLine = frame.action.line,
            text = when (frame.action) {
                FifoAction.START -> "从空队列开始。"
                FifoAction.ENQUEUE -> "把 ${frame.value} 加到队尾。"
                FifoAction.DEQUEUE -> "取出队头 ${frame.value}。"
                FifoAction.EMPTY -> "队列为空，没有元素可取。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.FIFO_QUEUE, seed, fifoCode, steps)
}

private fun bubblePractice(seed: Int): StepPractice {
    val values = if (Math.floorMod(seed, 2) == 0) bubbleExample else listOf(3, 1, 2)
    val frames = bubbleTrace(values)
    val steps = frames.mapIndexed { index, frame ->
        val next = frames.getOrNull(index + 1)
        val question = if (frame.action == BubbleAction.COMPARE) {
            val swap = next?.action == BubbleAction.SWAP
            val left = checkNotNull(frame.leftIndex)
            choiceQuestion(
                "比较 a[$left] = ${frame.values[left]} 与 a[${left + 1}] = ${frame.values[left + 1]}，要交换吗？",
                if (swap) "交换" else "不交换",
                if (swap) "不交换" else "交换",
                if (swap) "左值更大，交换把大值向右推。" else "左值不大于右值，相等也不交换。",
                index,
            )
        } else null
        PracticeStep(
            title = "冒泡 · 第 ${frame.pass} 轮",
            lines = listOf(
                "a = ${frame.values.joinToString(", ")}",
                "比较位置：${frame.leftIndex?.let { "$it 与 ${it + 1}" } ?: "—"} · 已排序从下标 ${frame.sortedFrom} 起",
            ),
            codeLine = frame.action.line,
            text = when (frame.action) {
                BubbleAction.START -> "从右端开始一轮轮冒泡。"
                BubbleAction.COMPARE -> "比较相邻元素。"
                BubbleAction.SWAP -> "交换相邻元素。"
                BubbleAction.PASS_COMPLETE -> "本轮结束，右端已就位。"
                BubbleAction.FINISH -> "数组已有序。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.BUBBLE_SORT, seed, bubbleCode, steps)
}

private fun insertionPractice(seed: Int): StepPractice {
    val values = if (Math.floorMod(seed, 2) == 0) insertionExample else listOf(3, 1, 2)
    val frames = insertionTrace(values)
    val steps = frames.mapIndexed { index, frame ->
        val next = frames.getOrNull(index + 1)
        val question = if (frame.action == InsertionAction.COMPARE) {
            val shift = next?.action == InsertionAction.SHIFT
            val neighbor = checkNotNull(frame.neighbor)
            choiceQuestion(
                "key = ${frame.key}，a[$neighbor] = ${frame.values[neighbor]}，下一步？",
                if (shift) "右移这个元素" else "停止并插入 key",
                if (shift) "停止并插入 key" else "右移这个元素",
                if (shift) "邻居大于 key，要右移腾出空位。" else "邻居不大于 key，key 放在它右边。",
                index,
            )
        } else null
        PracticeStep(
            title = "插入排序 · 前缀长度 ${frame.prefixSize}",
            lines = listOf(
                "a = ${frame.values.joinToString(", ") { it?.toString() ?: "空位" }}",
                "key = ${frame.key ?: "—"} · hole = ${frame.hole ?: "—"} · neighbor = ${frame.neighbor ?: "—"}",
            ),
            codeLine = frame.action.line,
            text = when (frame.action) {
                InsertionAction.START -> "第一个元素自成有序前缀。"
                InsertionAction.PICK -> "取出 key，留下空位。"
                InsertionAction.COMPARE -> "与空位左侧元素比较。"
                InsertionAction.SHIFT -> "右移一格，空位左移。"
                InsertionAction.INSERT -> "把 key 放入空位。"
                InsertionAction.FINISH -> "插入排序完成。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.INSERTION_SORT, seed, insertionCode, steps)
}

private fun mergePractice(seed: Int): StepPractice {
    val values = if (Math.floorMod(seed, 2) == 0) mergeExample else listOf(2, 1, 3, 4, 1)
    val frames = mergeTrace(values)
    val steps = frames.mapIndexed { index, frame ->
        val next = frames.getOrNull(index + 1)
        val question = if (frame.action == MergeAction.COMPARE) {
            val leftFirst = next?.side != MergeSide.RIGHT
            val run = checkNotNull(frame.run)
            choiceQuestion(
                "左首 ${run.left[frame.leftUsed]} 与右首 ${run.right[frame.rightUsed]}，先写谁？",
                if (leftFirst) "取左首" else "取右首",
                if (leftFirst) "取右首" else "取左首",
                if (run.left[frame.leftUsed] == run.right[frame.rightUsed]) "相等时取左首，保证稳定。"
                else if (leftFirst) "左首更小，先写左首。" else "右首更小，先写右首。",
                index,
            )
        } else null
        PracticeStep(
            title = "归并 · 区间 [${frame.start}, ${frame.end})",
            lines = listOf(
                "a = ${frame.values.joinToString(", ")}",
                "左半：${frame.run?.left?.joinToString(", ") ?: "—"} · 右半：${frame.run?.right?.joinToString(", ") ?: "—"}",
                "leftUsed = ${frame.leftUsed} · rightUsed = ${frame.rightUsed}",
            ),
            codeLine = frame.codeLine,
            text = when (frame.action) {
                MergeAction.START -> "从整个数组开始分治。"
                MergeAction.BASE -> "长度不超过 1，直接返回。"
                MergeAction.SPLIT -> "从中点拆开，先排左右两半。"
                MergeAction.COMPARE -> "比较两个有序段的首元素。"
                MergeAction.WRITE -> "写入较小的一侧首元素。"
                MergeAction.REMAINING -> "一侧用尽，按顺序写出剩余。"
                MergeAction.MERGED -> "这一区间已经有序。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.MERGE_SORT, seed, mergeCode, steps)
}

private fun quickPractice(seed: Int): StepPractice {
    val values = if (Math.floorMod(seed, 2) == 0) partitionExample else listOf(2, 2, 2, 1)
    val frames = partitionTrace(values)
    val steps = frames.mapIndexed { index, frame ->
        val question = if (frame.action == PartitionAction.COMPARE) {
            val scan = checkNotNull(frame.scan)
            val pivot = checkNotNull(frame.pivot)
            val moveLeft = frame.values[scan] < pivot
            choiceQuestion(
                "a[$scan] = ${frame.values[scan]} 与基准 $pivot 比较，怎么处理？",
                if (moveLeft) "换入左区，边界右移" else "留在右区",
                if (moveLeft) "留在右区" else "换入左区，边界右移",
                if (moveLeft) "严格小于基准才换入左区。" else "相等或更大都留在右区。",
                index,
            )
        } else null
        PracticeStep(
            title = "快速分区 · 边界 ${frame.boundary}",
            lines = listOf(
                "a = ${frame.values.joinToString(", ")}",
                "基准：${frame.pivot ?: "—"} · 扫描下标：${frame.scan ?: "—"}",
            ),
            codeLine = frame.action.line,
            text = when (frame.action) {
                PartitionAction.START -> "选末尾元素作为基准。"
                PartitionAction.EMPTY -> "空数组没有可分区元素。"
                PartitionAction.COMPARE -> "逐个扫描基准之前的元素。"
                PartitionAction.MOVE_LEFT -> "换入左区，边界右移。"
                PartitionAction.KEEP_RIGHT -> "留在右区，继续扫描。"
                PartitionAction.PLACE -> "基准落到最终位置。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.QUICK_PARTITION, seed, partitionCode, steps)
}

private fun pathPractice(seed: Int): StepPractice {
    val method = if (Math.floorMod(seed, 2) == 0) GraphMethod.BFS else GraphMethod.DIJKSTRA
    val graph = pathComparisonGraph()
    val frames = graphTrace(graph, method)
    fun distance(value: Long?) = value?.toString() ?: "∞"
    val steps = frames.mapIndexed { index, frame ->
        val question = if (frame.action == GraphAction.INSPECT) {
            val from = checkNotNull(frame.current)
            val edge = checkNotNull(frame.edge)
            val to = edge.other(from)
            val cost = if (method == GraphMethod.BFS) 1L else edge.weight.toLong()
            val candidate = (frame.distances[from] ?: 0L) + cost
            val old = frame.distances[to]
            val improve = old == null || candidate < old
            choiceQuestion(
                "边 ${traversalLabel(from)}→${traversalLabel(to)}：候选距离 $candidate，旧值 ${distance(old)}，更新吗？",
                if (improve) "更新距离并入队" else "保持旧值",
                if (improve) "保持旧值" else "更新距离并入队",
                "${method.label}：${method.objective}。候选更短才更新。",
                index,
            )
        } else null
        PracticeStep(
            title = "${method.label} · ${method.objective}",
            lines = listOf(
                "距离：" + frame.distances.mapIndexed { node, value -> "${traversalLabel(node)}=${distance(value)}" }.joinToString("  "),
                "队列：" + frame.queue.joinToString("  ") { "${traversalLabel(it.node)}:${it.distance}" }.ifEmpty { "空" },
                "已确定：${frame.settled.sorted().joinToString("、") { traversalLabel(it) }.ifEmpty { "无" }}",
            ),
            codeLine = frame.action.line,
            text = when (frame.action) {
                GraphAction.INITIALIZE -> "源点距离为 0，其余为 ∞。"
                GraphAction.TAKE -> "取出队首 / 距离最小的节点。"
                GraphAction.SKIP_OUTDATED -> "这是过期入队记录，跳过。"
                GraphAction.INSPECT -> "检查一条出边。"
                GraphAction.IMPROVE -> "距离被更新，重新入队。"
                GraphAction.FINISH -> "路径：${frame.path.joinToString(" → ") { traversalLabel(it) }.ifEmpty { "不可达" }}"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.GRAPH_OBJECTIVE, seed, graphCode(method), steps)
}

private fun dfsPractice(seed: Int): StepPractice {
    val graph = if (Math.floorMod(seed, 2) == 0) dfsExample
    else DfsGraph(values = listOf(1, 2, 3), edges = listOf(0 to 1))
    val frames = dfsTrace(graph)
    val steps = frames.mapIndexed { index, frame ->
        val question = when (frame.action) {
            DfsAction.CHOOSE -> {
                val neighbor = checkNotNull(frame.neighbor)
                choiceQuestion(
                    "${traversalLabel(checkNotNull(frame.node))} 的邻居 ${traversalLabel(neighbor)} 还没访问，下一步？",
                    "递归访问 ${traversalLabel(neighbor)}", "跳过它并返回",
                    "邻居按编号顺序处理，未访问就递归进入。",
                    index,
                )
            }
            DfsAction.RETURN -> choiceQuestion(
                "${traversalLabel(checkNotNull(frame.node))} 返回后，栈顶是谁？",
                frame.stack.lastOrNull()?.let { traversalLabel(it) } ?: "栈为空",
                "继续访问新节点",
                "递归返回只回到调用者，不会自动访问新节点。",
                index,
            )
            else -> null
        }
        PracticeStep(
            title = "DFS · 已访问 ${frame.visited.size} 个节点",
            lines = listOf(
                "访问顺序：${frame.visited.joinToString(" → ") { traversalLabel(it) }.ifEmpty { "无" }}",
                "递归栈：${frame.stack.joinToString(" → ") { traversalLabel(it) }.ifEmpty { "空" }}",
                "节点值：" + graph.values.mapIndexed { node, value -> "${traversalLabel(node)}=$value" }.joinToString("  "),
            ),
            codeLine = frame.action.line,
            text = when (frame.action) {
                DfsAction.START -> "从源点出发，递归访问。"
                DfsAction.EMPTY -> "空图没有源点。"
                DfsAction.ENTER -> "进入节点并标记已访问。"
                DfsAction.CHOOSE -> "选择下一个未访问邻居。"
                DfsAction.SKIP -> "邻居已访问，跳过避免重复。"
                DfsAction.RETURN -> "当前分支结束，返回上一层。"
                DfsAction.FINISH -> "DFS 结束。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.GRAPH_DFS, seed, dfsCode, steps)
}

private fun treePractice(seed: Int): StepPractice {
    val order = if (Math.floorMod(seed, 2) == 0) TreeOrder.INORDER else TreeOrder.POSTORDER
    val frames = treeTrace(treeExample, order)
    val steps = frames.mapIndexed { index, frame ->
        val question = if (frame.action == TreeAction.VISIT) {
            val node = checkNotNull(frame.node)
            val previous = frame.visited.dropLast(1).lastOrNull()?.let { traversalLabel(it) } ?: "根节点"
            triQuestion(
                "${order.label}遍历，此时记录哪个节点？",
                traversalLabel(node.id),
                listOf(previous, "栈顶").filter { it != traversalLabel(node.id) }.distinct().take(2),
                when (order) {
                    TreeOrder.PREORDER -> "前序：根、左、右。"
                    TreeOrder.INORDER -> "中序：左、根、右。"
                    TreeOrder.POSTORDER -> "后序：左、右、根。"
                },
                index,
            )
        } else null
        PracticeStep(
            title = "${order.label}遍历 · 已记录 ${frame.visited.size} 个",
            lines = listOf(
                "已记录：${frame.visited.joinToString(" → ") { traversalLabel(it) }.ifEmpty { "无" }}",
                "递归栈：${frame.stack.joinToString(" → ") { traversalLabel(it) }.ifEmpty { "空" }}",
                "当前节点：${frame.node?.let { "${traversalLabel(it.id)}（值 ${it.value}）" } ?: "无"}",
            ),
            codeLine = frame.codeLine,
            text = when (frame.action) {
                TreeAction.START -> "从根节点开始${order.label}遍历。"
                TreeAction.EMPTY -> "空树没有可访问节点。"
                TreeAction.ENTER -> "进入节点，尚未记录。"
                TreeAction.LEFT -> "先处理左子树。"
                TreeAction.RIGHT -> "再处理右子树。"
                TreeAction.VISIT -> "按${order.label}顺序记录当前节点。"
                TreeAction.RETURN, TreeAction.FINISH -> "返回上一层 / 遍历结束。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.TREE_TRAVERSALS, seed, treeCode(order), steps)
}

private fun kruskalPractice(seed: Int): StepPractice {
    val scenario = if (Math.floorMod(seed, 2) == 0) "tree" else "forest"
    val trace = spanningLesson(scenario)
    val steps = trace.frames.mapIndexed { index, frame ->
        val question = frame.question?.let { merge ->
            val edge = frame.current
            choiceQuestion(
                "边 ${edge?.u}–${edge?.v}（权 ${edge?.weight}）：接受还是跳过？",
                if (merge.joins) "接受这条边" else "跳过这条边",
                if (merge.joins) "跳过这条边" else "接受这条边",
                merge.reason,
                index,
            )
        }
        PracticeStep(
            title = "Kruskal · 已选 ${frame.accepted.size} 条边",
            lines = listOf(
                "连通块：${frame.forest.components}",
                "已选：${frame.accepted.joinToString("、") { "${it.u}–${it.v}(${it.weight})" }.ifEmpty { "无" }}",
                "总权重：${frame.total} · 已跳过：${frame.skipped.size} 条",
            ),
            codeLine = frame.line,
            text = frame.text,
            question = question,
        )
    }
    return StepPractice(CourseInteraction.KRUSKAL, seed, kruskalCode, steps)
}

private fun boundPractice(seed: Int): StepPractice {
    val case = boundCases.getValue(if (Math.floorMod(seed, 2) == 0) "repeat" else "missing")
    val steps = case.steps.mapIndexed { index, step ->
        val question = if (step.mid != null) {
            val goRight = step.moveLeftBoundary
            choiceQuestion(
                "a[${step.mid}] = ${case.values[step.mid]}，目标 ${case.target}，边界怎么移动？",
                if (goRight) "lo = mid + 1" else "hi = mid",
                if (goRight) "hi = mid" else "lo = mid + 1",
                if (goRight) "a[mid] < target，答案只能在右侧。"
                else "a[mid] ≥ target，mid 本身仍可能是答案，所以 hi = mid。",
                index,
            )
        } else null
        PracticeStep(
            title = "lower_bound · lo=${step.lo} hi=${step.hi}",
            lines = listOf(
                "a = ${case.values.joinToString(", ").ifEmpty { "空数组" }} · 目标 ${case.target}",
                "mid = ${step.mid ?: "循环结束"}",
                if (step.mid == null) "答案下标：${case.answer}" else "半开区间 [${step.lo}, ${step.hi})",
            ),
            codeLine = when {
                step.mid == null -> 5
                step.moveLeftBoundary -> 3
                else -> 4
            },
            text = if (step.mid == null) "循环结束，lo 就是答案。" else "取中点并比较，缩小区间。",
            question = question,
        )
    }
    return StepPractice(CourseInteraction.LOWER_BOUND, seed, boundCode, steps)
}

private fun windowPractice(seed: Int): StepPractice {
    val input = if (Math.floorMod(seed, 2) == 0) "abcabcbb" else "pwwkew"
    val frames = windowTrace(input)
    val steps = frames.mapIndexed { index, frame ->
        val question = if (frame.action == WindowAction.DUPLICATE) {
            val previous = checkNotNull(frame.previous)
            choiceQuestion(
                "right=${frame.right} 的字符在窗口内重复（上次在 $previous），left 移到哪？",
                "left = ${previous + 1}", "left = $previous",
                "要排除重复字符，left 必须越过上次出现位置，而不是停在它上面。",
                index,
            )
        } else null
        PracticeStep(
            title = "滑动窗口 · best = ${frame.best}",
            lines = listOf(
                "输入：${frame.input}",
                "left=${frame.left} · right=${frame.right} · 窗口=${frame.window.ifEmpty { "空" }}",
                "上次重复位置：${frame.previous ?: "无"}",
            ),
            codeLine = frame.action.line,
            text = when (frame.action) {
                WindowAction.START -> "从空窗口开始扩展。"
                WindowAction.EXTEND -> "没有重复，扩展窗口并更新 best。"
                WindowAction.DUPLICATE -> "发现重复，需要移动左边界。"
                WindowAction.SHRINK -> "左边界越过重复位置。"
                WindowAction.FINISH -> "best 就是最长无重复子串长度。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.SLIDING_WINDOW, seed, windowCode, steps)
}

private fun knapsackPractice(seed: Int): StepPractice {
    val scenario = if (Math.floorMod(seed, 2) == 0) "sample" else "tight"
    val frames = knapsackTrace(scenario)
    val steps = frames.mapIndexed { index, frame ->
        val item = frame.items.getOrNull(frame.row - 1)
        val question = if (frame.action == KnapsackAction.CELL) {
            if (frame.take == null) choiceQuestion(
                "物品 ${frame.row} 重 ${item?.weight}，容量 ${frame.capacity}，能取吗？",
                "装不下，沿用上一行", "取这个物品",
                "物品重量超过当前容量，take 分支不存在。",
                index,
            ) else {
                val take = checkNotNull(frame.take) > frame.skip
                choiceQuestion(
                    "物品 ${frame.row}（重 ${item?.weight} 值 ${item?.value}），容量 ${frame.capacity}：take=${frame.take}，skip=${frame.skip}，选谁？",
                    if (take) "取这个物品" else "不取，沿用上一行",
                    if (take) "不取，沿用上一行" else "取这个物品",
                    "dp[i][c] = max(skip, take)，取较大者。",
                    index,
                )
            }
        } else null
        PracticeStep(
            title = "01 背包 · 行 ${frame.row} 容量 ${frame.capacity}",
            lines = listOf(
                "容量上限：${frame.limit} · 物品数：${frame.items.size}",
                "skip=${frame.skip} · take=${frame.take ?: "不可选"} · 当前最优=${frame.best}",
                "本行：" + (frame.table.getOrNull(frame.row)?.joinToString(", ") { it?.toString() ?: "—" } ?: "未填写"),
            ),
            codeLine = frame.codeLine,
            text = when (frame.action) {
                KnapsackAction.START -> "第 0 行表示没有物品，全为 0。"
                KnapsackAction.CELL -> "只比较取与不取两种选择。"
                KnapsackAction.FINISH -> "右下角就是答案。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.ZERO_ONE_KNAPSACK, seed, knapsackCode, steps)
}

private fun backtrackPractice(seed: Int): StepPractice {
    val input = if (Math.floorMod(seed, 2) == 0) subsetExample else subsetPairExample
    val frames = subsetTrace(input)
    fun chosenText(values: List<Int>) = values.joinToString(", ", "[", "]")
    val steps = frames.mapIndexed { index, frame ->
        val question = when (frame.action) {
            SubsetAction.TAKE -> choiceQuestion(
                "选入 ${input[frame.depth]} 后，chosen 变成什么？",
                "chosen = ${chosenText(frame.chosen)}",
                "chosen = ${chosenText(frame.chosen.dropLast(1))}",
                "选分支先把当前元素加入 chosen，再进入下一层。",
                index,
            )
            SubsetAction.BACKTRACK -> choiceQuestion(
                "递归返回到深度 ${frame.depth}，撤销之后 chosen 是什么？",
                "chosen = ${chosenText(frame.chosen)}",
                "chosen = ${chosenText(frame.chosen + input[frame.depth])}",
                "撤销与选入成对：移除 input[${frame.depth}]，恢复进入本层前的状态。",
                index,
            )
            else -> null
        }
        PracticeStep(
            title = "回溯子集 · 深度 ${frame.depth}",
            lines = listOf(
                "输入：${chosenText(input)}",
                "chosen = ${chosenText(frame.chosen)}",
                "已输出 ${frame.emitted.size} 个子集（含空集）",
            ),
            codeLine = frame.action.line,
            text = when (frame.action) {
                SubsetAction.START -> "从深度 0 开始，chosen 为空。"
                SubsetAction.DECIDE -> "对 input[${frame.depth}] 做选 / 不选分支。"
                SubsetAction.TAKE -> "选入当前元素并递归。"
                SubsetAction.BACKTRACK -> "递归返回，撤销选择。"
                SubsetAction.SKIP -> "走不选分支。"
                SubsetAction.EMIT -> "输出子集 ${chosenText(frame.chosen)}。"
                SubsetAction.FINISH -> "共 ${frame.emitted.size} 个子集，等于 2^${input.size}。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.BACKTRACK_SUBSETS, seed, subsetCode, steps)
}

private fun lcsPractice(seed: Int): StepPractice {
    val (a, b) = lcsScenario(if (Math.floorMod(seed, 2) == 0) "sample" else "repeat")
    val frames = lcsTrace(a, b)
    val steps = frames.mapIndexed { index, frame ->
        val question = when (frame.action) {
            LcsAction.CELL -> {
                val match = frame.match
                choiceQuestion(
                    "a[${frame.row - 1}] = ${a[frame.row - 1]}，b[${frame.col - 1}] = ${b[frame.col - 1]}，dp[${frame.row}][${frame.col}] 怎么填？",
                    if (match) "对角 +1，填 ${frame.value}" else "取上 / 左较大值，填 ${frame.value}",
                    if (match) "取上 / 左较大值，填 ${(frame.value - 1).coerceAtLeast(0)}"
                    else "对角 +1，填 ${frame.value + 1}",
                    if (match) "两个字符相等，dp[i][j] = dp[i-1][j-1] + 1。"
                    else "字符不同，不能走对角，只能取上方或左方的较大值。",
                    index,
                )
            }
            LcsAction.BACKTRACK -> choiceQuestion(
                "回溯到 (${frame.row}, ${frame.col})，下一步往哪走？",
                if (frame.match) "走对角并记录字符" else "走向较大邻居，并列时向上",
                if (frame.match) "直接向上跳过字符" else "走对角并记录字符",
                if (frame.match) "相等字符一定属于这个最优解，记录后两个下标都减一。"
                else "不等时保留较大的邻居；并列时向上，保证结果唯一可复现。",
                index,
            )
            else -> null
        }
        PracticeStep(
            title = "LCS · dp[${frame.row}][${frame.col}]",
            lines = listOf(
                "a = ${a.ifEmpty { "空串" }} · b = ${b.ifEmpty { "空串" }}",
                "当前值：${frame.value} · 已回溯序列：${frame.collected.ifEmpty { "无" }}",
            ) + frame.table.mapIndexed { row, values ->
                "行 $row：" + values.joinToString(" ") { it?.toString() ?: "·" }
            },
            codeLine = frame.codeLine,
            text = when (frame.action) {
                LcsAction.START -> "第 0 行与第 0 列都是 0。"
                LcsAction.CELL -> if (frame.match) "字符相等，对角 +1。" else "字符不等，取上 / 左较大值。"
                LcsAction.BACKTRACK -> if (frame.match) "走对角并记录公共字符。" else "走向较大邻居，并列时向上。"
                LcsAction.FINISH -> "长度 ${frame.value} · 子序列 ${frame.collected.ifEmpty { "为空" }}"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.LCS_TABLE, seed, lcsCode, steps)
}

private fun dequePractice(seed: Int): StepPractice {
    val (values, windowSize) = dequeCase(dequeScenario(seed))
    val frames = dequeTrace(values, windowSize)
    fun queueText(deque: List<Int>) = deque.joinToString(", ") { "$it:${values[it]}" }.ifEmpty { "空" }
    val steps = frames.mapIndexed { index, frame ->
        val question = when (frame.action) {
            DequeAction.POP_BACK -> {
                val back = frame.deque.lastOrNull()
                val current = values[frame.right]
                choiceQuestion(
                    "队尾 ${back?.let { "$it:${values[it]}" } ?: "空"} 与当前值 $current 比较，队尾要弹出吗？",
                    "弹出队尾", "保留队尾",
                    "队尾值不大于当前值，之后窗口里它不可能再当最大值，直接弹出。",
                    index,
                )
            }
            DequeAction.PUSH -> choiceQuestion(
                "下标 ${frame.right} 应加入双端队列的哪一端？",
                "队尾", "队头",
                "队列按时间顺序从队头到队尾，新下标只能从队尾进入。",
                index,
            )
            DequeAction.POP_FRONT -> {
                val front = frame.deque.firstOrNull()
                choiceQuestion(
                    "队头 ${front?.let { "$it:${values[it]}" } ?: "空"} 是否已经离开窗口？",
                    "是，弹出队头", "否，保留队头",
                    "队头下标不大于 right − k，已经不在窗口 [${frame.window.firstOrNull()}, ${frame.right}] 内。",
                    index,
                )
            }
            DequeAction.EMIT -> {
                val front = frame.deque.firstOrNull()
                val correct = front?.let { values[it].toString() } ?: "—"
                val other = frame.window.map { values[it] }.firstOrNull { it.toString() != correct }?.toString() ?: "0"
                choiceQuestion(
                    "窗口 [${frame.window.firstOrNull()}, ${frame.right}] 的最大值是多少？",
                    correct, other,
                    "队头始终保存当前窗口的最大值下标，直接读 a[${front ?: 0}]。",
                    index,
                )
            }
            else -> null
        }
        PracticeStep(
            title = "单调队列 · right = ${frame.right}",
            lines = listOf(
                "a = ${values.joinToString(", ").ifEmpty { "空数组" }} · 窗口长度 $windowSize",
                "双端队列（头 → 尾）：${queueText(frame.deque)}",
                "当前窗口：${frame.window.joinToString(", ").ifEmpty { "无" }} · 已输出：${frame.result.joinToString(", ").ifEmpty { "无" }}",
            ),
            codeLine = frame.action.line,
            text = when (frame.action) {
                DequeAction.START -> "队列为空，从第一个元素开始扫描。"
                DequeAction.POP_BACK -> "队尾值不大于当前值，弹出，保持队列值严格递减。"
                DequeAction.PUSH -> "当前下标加入队尾。"
                DequeAction.POP_FRONT -> "队头下标已过期，弹出。"
                DequeAction.EMIT -> "队头就是窗口最大值 ${frame.maximum}，写入结果。"
                DequeAction.FINISH -> "扫描结束，输出 ${frame.result.joinToString(", ").ifEmpty { "空" }}。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.MONOTONIC_DEQUE, seed, dequeCode, steps)
}

private fun kmpPractice(seed: Int): StepPractice {
    val (text, pattern) = kmpCase(kmpScenario(seed))
    val frames = kmpTrace(text, pattern)
    val steps = frames.mapIndexed { index, frame ->
        val phaseLabel = if (frame.phase == KmpPhase.PREFIX) "前缀函数" else "搜索"
        val question = when (frame.action) {
            KmpAction.PI_COMPARE -> {
                val equal = pattern[frame.i] == pattern[frame.j]
                choiceQuestion(
                    "比较 p[${frame.i}] = ${pattern[frame.i]} 与 p[${frame.j}] = ${pattern[frame.j]}，相等吗？",
                    if (equal) "相等" else "不相等",
                    if (equal) "不相等" else "相等",
                    "前缀函数只比较模式串自身：相等就让 j 加一，否则沿 pi 回退 j。",
                    index,
                )
            }
            KmpAction.PI_FALLBACK -> choiceQuestion(
                "前后缀失配，j 回退到哪里？",
                "j = ${frame.j}", "j = ${frame.j + 1}",
                "回退到 pi[j-1]，而不是把 j 直接清零，才能复用已匹配的前缀。",
                index,
            )
            KmpAction.PI_SET -> choiceQuestion(
                "pi[${frame.i}] 应填多少？",
                "${frame.j}", if (frame.j == 0) "${frame.j + 1}" else "${frame.j - 1}",
                "pi[i] 记录 p[0..i] 的最长相等前后缀长度，也就是当前 j。",
                index,
            )
            KmpAction.SEARCH_START -> if (pattern.isEmpty()) null else choiceQuestion(
                "进入搜索阶段时 i 和 j 从哪里开始？",
                "i = 0，j = 0", "i = 0，j = ${pattern.length}",
                "搜索从文本开头开始，j 从模式开头开始。",
                index,
            )
            KmpAction.COMPARE -> choiceQuestion(
                "j = 0 时文本 ${text[frame.i]} 与模式首字符不同，下一步？",
                "i 前进，j 保持 0", "i 后退一位",
                "j 已经是 0，没有更短的前缀可回退，只能让文本继续前进。",
                index,
            )
            KmpAction.MATCH -> choiceQuestion(
                "文本 ${text[frame.i]} 与模式匹配后，j 变成多少？",
                "${frame.j}", "${(frame.j - 1).coerceAtLeast(0)}",
                "每匹配一个字符，j 加一，指向模式串的下一位。",
                index,
            )
            KmpAction.FALLBACK -> choiceQuestion(
                "文本第 ${frame.i} 位失配，j 回退到哪里？",
                "j 回退到 ${frame.j}", "文本 i 回退到 ${frame.i - 1}",
                "失配只回退模式下标 j；文本下标 i 不后退，这是 KMP 线性的原因。",
                index,
            )
            KmpAction.EMIT -> choiceQuestion(
                "模式串完整匹配，命中起点是？",
                "${frame.i - pattern.length + 1}", "${frame.i - pattern.length}",
                "命中起点是 i − m + 1；随后 j = pi[j-1] 继续寻找重叠匹配。",
                index,
            )
            else -> null
        }
        PracticeStep(
            title = "KMP · $phaseLabel i = ${frame.i}，j = ${frame.j}",
            lines = listOf(
                "文本：${text.ifEmpty { "空串" }}",
                "模式：${pattern.ifEmpty { "空串" }}",
                "pi = ${frame.pi.joinToString(", ") { it?.toString() ?: "?" }}",
                "命中起点：${frame.matches.joinToString(", ").ifEmpty { "无" }}",
            ),
            codeLine = frame.action.line,
            text = when (frame.action) {
                KmpAction.START -> "pi[0] = 0，准备从模式串第二位开始构建前缀函数。"
                KmpAction.PI_COMPARE -> "比较模式串自身的前后缀。"
                KmpAction.PI_FALLBACK -> "失配，沿 pi 回退 j。"
                KmpAction.PI_SET -> "写入 pi[${frame.i}] = ${frame.j}。"
                KmpAction.SEARCH_START -> "前缀函数完成，开始在文本中搜索。"
                KmpAction.COMPARE -> "首字符就不同，i 前进。"
                KmpAction.MATCH -> "字符匹配，j 加一。"
                KmpAction.FALLBACK -> "失配，j 回退到 ${frame.j}，i 不变。"
                KmpAction.EMIT -> "命中起点 ${frame.i - pattern.length + 1}，回退 j 继续找重叠匹配。"
                KmpAction.FINISH -> "搜索结束，命中 ${frame.matches.joinToString(", ").ifEmpty { "无" }}。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.KMP_MATCH, seed, kmpCode, steps)
}

private fun triePractice(seed: Int): StepPractice {
    val case = trieCase(trieScenario(seed))
    val frames = trieTrace(case.words, case.queries)
    val inserted = case.words.filter { it.isNotEmpty() }
    val steps = frames.mapIndexed { index, frame ->
        val current = frame.nodes.firstOrNull { it.id == frame.path.lastOrNull() }
        val phaseLabel = if (frame.phase == TriePhase.BUILD) "插入" else "查询"
        val queryLabel = frame.queryKind?.label ?: ""
        val question = when (frame.action) {
            TrieAction.CREATE -> choiceQuestion(
                "边 '${frame.nodes.last().char}' 还不存在，怎么处理？",
                "新建节点并挂到当前节点", "直接返回 false",
                "插入时会按需创建缺失的边，只有查询才会因为缺边失败。",
                index,
            )
            TrieAction.VISIT -> choiceQuestion(
                "边 '${frame.nodes.last().char}' 已存在，怎么走？",
                "复用已有节点并沿边前进", "再新建一个重复节点",
                "共享前缀只保留一个节点，不能重复建边。",
                index,
            )
            TrieAction.MARK -> choiceQuestion(
                "单词 \"${frame.word}\" 走完，最后要做什么？",
                "标记当前节点为单词结尾", "删除当前节点",
                "终止标记让 search 区分「完整单词」和「只是前缀」。",
                index,
            )
            TrieAction.QUERY_START -> choiceQuestion(
                "${queryLabel}(\"${frame.word}\") 从哪个节点开始？",
                "根节点", "上次插入停留的节点",
                "每次查询都从根出发，不能沿用上一次的游标。",
                index,
            )
            TrieAction.STEP -> {
                val depth = checkNotNull(current).depth
                choiceQuestion(
                    "沿边 '${checkNotNull(current).char}' 前进后，当前深度是多少？",
                    "$depth", "${depth - 1}",
                    "每走一条边深度加一，根节点深度为 0。",
                    index,
                )
            }
            TrieAction.MISS -> choiceQuestion(
                "缺少字符 '${frame.missing}' 的边，${queryLabel} 返回什么？",
                "返回 false", "返回 true",
                "路径都走不通，说明既不是单词也不是前缀。",
                index,
            )
            TrieAction.SEARCH_RESULT -> choiceQuestion(
                "search(\"${frame.word}\") 的结果？",
                "${frame.result}", "${!checkNotNull(frame.result)}",
                if (frame.result == true) "走完且当前节点带终止标记，说明是完整单词。"
                else "路径可能存在，但没有终止标记时只能算前缀，search 返回 false。",
                index,
            )
            TrieAction.PREFIX_RESULT -> choiceQuestion(
                "startsWith(\"${frame.word}\") 的结果？",
                "${frame.result}", "${!checkNotNull(frame.result)}",
                "前缀查询只要路径走得通就返回 true，不要求终止标记。",
                index,
            )
            else -> null
        }
        PracticeStep(
            title = "Trie · $phaseLabel${if (frame.word.isNotEmpty()) " \"${frame.word}\"" else ""}",
            lines = listOf(
                "已插入：${inserted.joinToString("、").ifEmpty { "空集合" }}",
                "当前路径：${frame.path.map { id -> frame.nodes.first { it.id == id }.char?.toString() ?: "根" }.joinToString(" → ")}",
                "当前节点：深度 ${current?.depth ?: 0}${if (current?.terminal == true) " · 单词结尾" else ""}",
                frame.note,
            ),
            codeLine = frame.action.line,
            text = when (frame.action) {
                TrieAction.START -> "建立根节点，根节点不对应任何字符。"
                TrieAction.VISIT -> "前缀已存在，复用这条边。"
                TrieAction.CREATE -> "缺少这条边，新建节点。"
                TrieAction.MARK -> if (frame.note.startsWith("重复插入")) "重复插入不再新建节点，只确认终止标记。"
                else "写入终止标记，表示到这里是一个完整单词。"
                TrieAction.QUERY_START -> "从根节点开始查询。"
                TrieAction.STEP -> "沿已有边前进。"
                TrieAction.MISS -> "缺少边，路径中断。"
                TrieAction.SEARCH_RESULT -> "search 读取终止标记得到结果。"
                TrieAction.PREFIX_RESULT -> "startsWith 只要路径存在就成立。"
                TrieAction.FINISH -> "所有查询结束。"
            },
            question = question,
        )
    }
    return StepPractice(CourseInteraction.TRIE_LOOKUP, seed, trieCode, steps)
}
