package com.algorithmmirror.experiment

import java.util.ArrayDeque

internal val monotonicCode = listOf(
    "stack = []                    // 只存下标，值从底到顶不增",
    "for i in 0 until n:",
    "    while stack 非空 且 a[stack.top] < a[i]:",
    "        j = stack.pop(); answer[j] = a[i]",
    "    stack.push(i)",
    "// 栈内剩下的下标都没有更大的元素",
    "answer[j] = -1",
)

internal enum class MonotonicAction(val line: Int) {
    START(1), ENTER(2), POP(4), PUSH(5), FINISH(7),
}

internal data class MonotonicFrame(
    val action: MonotonicAction,
    val values: List<Int>,
    val stack: List<Int>,
    val answers: List<Int?>,
    val current: Int = -1,
    val popped: Int = -1,
    val question: StepQuestion? = null,
    val text: String,
    val codeLine: Int = action.line,
)

internal data class MonotonicTrace(
    val values: List<Int>,
    val answers: List<Int>,
    val frames: List<MonotonicFrame>,
)

/** 独立实现：逐个向右找第一个严格更大的值，找不到记 -1。 */
internal fun nextGreater(values: List<Int>): List<Int> = values.indices.map { index ->
    values.drop(index + 1).firstOrNull { it > values[index] } ?: -1
}

/** 单调栈实现，用来与 [nextGreater] 的朴素结果互相核对。 */
internal fun monotonicStackAnswers(values: List<Int>): List<Int> {
    val answers = MutableList(values.size) { -1 }
    val stack = mutableListOf<Int>()
    values.indices.forEach { index ->
        while (stack.isNotEmpty() && values[stack.last()] < values[index]) {
            answers[stack.removeAt(stack.lastIndex)] = values[index]
        }
        stack += index
    }
    return answers
}

private val monotonicScenarios = mapOf(
    "sample" to listOf(2, 5, 3, 4, 1),
    "decreasing" to listOf(5, 4, 3),
    "increasing" to listOf(1, 2, 3),
    "duplicates" to listOf(3, 1, 3),
)

internal fun monotonicTrace(scenario: String): MonotonicTrace {
    val values = monotonicScenarios[scenario] ?: monotonicScenarios.getValue("sample")
    val answers = MutableList<Int?>(values.size) { null }
    val stack = mutableListOf<Int>()
    val frames = mutableListOf<MonotonicFrame>()
    frames += MonotonicFrame(
        MonotonicAction.START, values, emptyList(), answers.toList(),
        text = "栈只存下标，栈内值从底到顶保持不增；遇到更大的值时栈顶出栈并得到答案。",
    )
    values.indices.forEach { index ->
        frames += MonotonicFrame(
            MonotonicAction.ENTER, values, stack.toList(), answers.toList(), current = index,
            text = "读入 a[$index] = ${values[index]}，与栈顶比较。",
        )
        while (stack.isNotEmpty() && values[stack.last()] < values[index]) {
            val popped = stack.removeAt(stack.lastIndex)
            answers[popped] = values[index]
            var distractor = if (stack.isEmpty()) -1 else values[stack.last()]
            if (distractor == values[index]) distractor = values[index] + 1
            val firstIsCorrect = popped % 2 == 0
            frames += MonotonicFrame(
                MonotonicAction.POP, values, stack.toList(), answers.toList(), current = index, popped = popped,
                question = StepQuestion(
                    "下标 $popped（值 ${values[popped]}）的下一个更大元素是谁？",
                    (if (firstIsCorrect) values[index] else distractor).toString(),
                    (if (firstIsCorrect) distractor else values[index]).toString(),
                    firstIsCorrect,
                    "当前值 ${values[index]} 比 ${values[popped]} 大，下标 $popped 的答案是 ${values[index]}；" +
                        "相等不算更大，必须严格大于。",
                ),
                text = "a[$popped] = ${values[popped]} < ${values[index]}，下标 $popped 出栈并记录答案。",
            )
        }
        stack += index
        frames += MonotonicFrame(
            MonotonicAction.PUSH, values, stack.toList(), answers.toList(), current = index,
            text = "下标 $index 压栈，等待它右侧更大的值。",
        )
    }
    stack.forEach { answers[it] = -1 }
    frames += MonotonicFrame(
        MonotonicAction.FINISH, values, stack.toList(), answers.toList(),
        text = if (stack.isEmpty()) "扫描结束，所有下标都找到了下一个更大元素。"
        else "扫描结束，栈内 ${stack.size} 个下标右侧没有更大的值，答案记为 -1。",
    )
    return MonotonicTrace(values, nextGreater(values), frames)
}

internal val coinCode = listOf(
    "dp[0] = 0                     // 金额 0 需要 0 枚",
    "for c in 1..amount:",
    "    dp[c] = min over coin <= c of dp[c-coin] + 1",
    "    // 逐枚硬币比较，保留最小的硬币数",
    "    if 所有硬币都不可用: dp[c] = 不可达",
    "return dp[amount]  // 不可达输出 -1",
)

internal enum class CoinAction(val line: Int) {
    START(1), CELL(3), IMPOSSIBLE(5), FINISH(6),
}

internal data class CoinFrame(
    val action: CoinAction,
    val coins: List<Int>,
    val amount: Int,
    val cell: Int = 0,
    val table: List<Int?>,
    val from: Int = -1,
    val best: Int = -1,
    val question: StepQuestion? = null,
    val text: String,
    val codeLine: Int = action.line,
)

internal data class CoinTrace(
    val coins: List<Int>,
    val amount: Int,
    val dp: List<Int>,
    val frames: List<CoinFrame>,
)

/** 独立实现：把金额当节点做 BFS，每条边是一枚硬币，首次到达即最少硬币数。 */
internal fun minCoins(coins: List<Int>, amount: Int): Int {
    require(coins.all { it > 0 })
    if (amount <= 0) return if (amount == 0) 0 else -1
    val distance = IntArray(amount + 1) { -1 }
    distance[0] = 0
    val queue = ArrayDeque<Int>()
    queue.add(0)
    while (queue.isNotEmpty()) {
        val current = queue.removeFirst()
        for (coin in coins) {
            val next = current + coin
            if (next <= amount && distance[next] < 0) {
                distance[next] = distance[current] + 1
                if (next == amount) return distance[next]
                queue.add(next)
            }
        }
    }
    return -1
}

private val coinScenarios = mapOf(
    "sample" to (listOf(1, 2, 5) to 6),
    "greedy" to (listOf(1, 3, 4) to 6),
    "impossible" to (listOf(2, 4) to 7),
    "zero" to (listOf(2, 3) to 0),
)

internal fun coinChangeTrace(scenario: String): CoinTrace {
    val (coins, amount) = coinScenarios[scenario] ?: coinScenarios.getValue("sample")
    val sorted = coins.sorted()
    val inf = amount + 1
    val dp = IntArray(amount + 1) { inf }
    dp[0] = 0
    val visible = MutableList<Int?>(amount + 1) { null }
    visible[0] = 0
    val frames = mutableListOf<CoinFrame>()
    frames += CoinFrame(
        CoinAction.START, sorted, amount, table = visible.toList(),
        text = "dp[0] = 0：凑出 0 元不需要硬币，它也是所有金额的起点。",
    )
    for (cell in 1..amount) {
        var best = inf
        var from = -1
        for (coin in sorted) {
            if (coin <= cell && dp[cell - coin] + 1 < best) {
                best = dp[cell - coin] + 1
                from = coin
            }
        }
        dp[cell] = best
        val reachable = best < inf
        visible[cell] = if (reachable) best else -1
        val question = if (reachable) {
            val distractor = best + 1
            val firstIsCorrect = cell % 2 == 0
            StepQuestion(
                "凑出 $cell 元最少需要几枚硬币？",
                (if (firstIsCorrect) best else distractor).toString(),
                (if (firstIsCorrect) distractor else best).toString(),
                firstIsCorrect,
                "用 $from 元硬币接上 dp[${cell - from}] = ${dp[cell - from]}，得到 $best 枚；" +
                    "其他硬币只会更多。",
            )
        } else {
            StepQuestion(
                "$cell 元能用这些硬币凑出吗？",
                "不能，保留不可达",
                "能，再补一枚硬币就行",
                true,
                "所有硬币都大于剩余金额或前驱不可达，dp[$cell] 保持不可达。",
            )
        }
        frames += CoinFrame(
            if (reachable) CoinAction.CELL else CoinAction.IMPOSSIBLE, sorted, amount, cell,
            visible.toList(), from = from, best = if (reachable) best else -1, question = question,
            text = if (reachable) "dp[$cell] = $best：用 $from 元硬币接上 dp[${cell - from}] = ${dp[cell - from]}。"
            else "$cell 元没有可用组合，保持不可达。",
        )
    }
    val answer = if (dp[amount] >= inf) -1 else dp[amount]
    frames += CoinFrame(
        CoinAction.FINISH, sorted, amount, cell = amount, table = visible.toList(), best = answer,
        text = if (answer >= 0) "凑出 $amount 元最少 $answer 枚硬币。"
        else "$amount 元无法用这些硬币凑出，返回 -1。",
    )
    val result = dp.map { if (it >= inf) -1 else it }
    return CoinTrace(sorted, amount, result, frames)
}
