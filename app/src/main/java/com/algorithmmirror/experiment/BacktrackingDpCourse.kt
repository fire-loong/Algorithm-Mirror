package com.algorithmmirror.experiment

internal enum class SubsetAction(val line: Int) {
    START(1), DECIDE(2), TAKE(3), BACKTRACK(4), SKIP(5), EMIT(2), FINISH(6),
}

internal data class SubsetFrame(
    val action: SubsetAction,
    val input: List<Int>,
    val depth: Int,
    val chosen: List<Int>,
    val emitted: List<List<Int>>,
)

internal val subsetExample = listOf(1, 2, 3)
internal val subsetPairExample = listOf(5, 9)

internal val subsetCode = listOf(
    "fun walk(depth, chosen):",
    "  if depth == n: emit(chosen); return",
    "  chosen.add(input[depth]); walk(depth + 1)  // 选",
    "  chosen.removeLast()  // 撤销，恢复状态",
    "  walk(depth + 1)  // 不选",
    "walk(0, []); return subsets",
)

/** 子集回溯：选 → 递归 → 撤销 → 不选，帧与伪代码行一一对应。 */
internal fun subsetTrace(input: List<Int>): List<SubsetFrame> {
    require(input.size <= 5 && input.distinct().size == input.size)
    val frames = mutableListOf<SubsetFrame>()
    val emitted = mutableListOf<List<Int>>()
    fun record(action: SubsetAction, depth: Int, chosen: List<Int>) {
        frames += SubsetFrame(action, input, depth, chosen, emitted.toList())
    }
    fun walk(depth: Int, chosen: List<Int>) {
        if (depth == input.size) {
            emitted += chosen
            record(SubsetAction.EMIT, depth, chosen)
            return
        }
        record(SubsetAction.DECIDE, depth, chosen)
        record(SubsetAction.TAKE, depth, chosen + input[depth])
        walk(depth + 1, chosen + input[depth])
        record(SubsetAction.BACKTRACK, depth, chosen)
        record(SubsetAction.SKIP, depth, chosen)
        walk(depth + 1, chosen)
    }
    record(SubsetAction.START, 0, emptyList())
    walk(0, emptyList())
    record(SubsetAction.FINISH, input.size, emptyList())
    return frames.toList()
}

internal enum class LcsAction { START, CELL, BACKTRACK, FINISH }

internal data class LcsFrame(
    val action: LcsAction,
    val a: String,
    val b: String,
    val row: Int = 0,
    val col: Int = 0,
    val table: List<List<Int?>>,
    val match: Boolean = false,
    val value: Int = 0,
    val collected: String = "",
) {
    val codeLine get() = when (action) {
        LcsAction.START -> 1
        LcsAction.CELL -> if (match) 3 else 4
        LcsAction.BACKTRACK -> 5
        LcsAction.FINISH -> 6
    }
}

internal val lcsCode = listOf(
    "dp[0][*] = dp[*][0] = 0",
    "for i in 1..n, j in 1..m:",
    "  if a[i-1] == b[j-1]: dp[i][j] = dp[i-1][j-1] + 1",
    "  else: dp[i][j] = max(dp[i-1][j], dp[i][j-1])",
    "从 (n, m) 回溯：相等走对角并记录字符，否则走向较大邻居，并列向上",
    "return dp[n][m] 与回溯得到的序列",
)

internal fun lcsScenario(name: String): Pair<String, String> = when (name) {
    "sample" -> "abcde" to "ace"
    "repeat" -> "ababc" to "bb"
    "empty" -> "" to "abc"
    "nomatch" -> "ab" to "cd"
    else -> error("未知 LCS 场景")
}

/** 二维 DP 填表 + 确定性回溯；并列时向上，保证答案唯一可复现。 */
internal fun lcsTrace(a: String, b: String): List<LcsFrame> {
    require(a.length <= 6 && b.length <= 6)
    val n = a.length
    val m = b.length
    val dp = Array(n + 1) { IntArray(m + 1) }
    val frames = mutableListOf<LcsFrame>()
    // 已填写的格子用显式标记，避免把未填的 0 与真实的 0 混淆。
    val filled = Array(n + 1) { BooleanArray(m + 1) }
    for (row in 0..n) filled[row][0] = true
    for (col in 0..m) filled[0][col] = true
    fun table() = List(n + 1) { row -> List(m + 1) { col -> dp[row][col].takeIf { filled[row][col] } } }
    frames += LcsFrame(LcsAction.START, a, b, table = table())
    for (row in 1..n) {
        for (col in 1..m) {
            val match = a[row - 1] == b[col - 1]
            dp[row][col] = if (match) dp[row - 1][col - 1] + 1 else maxOf(dp[row - 1][col], dp[row][col - 1])
            filled[row][col] = true
            frames += LcsFrame(LcsAction.CELL, a, b, row, col, table(), match, dp[row][col])
        }
    }
    var row = n
    var col = m
    var collected = ""
    while (row > 0 && col > 0) {
        val match = a[row - 1] == b[col - 1]
        if (match) collected = a[row - 1] + collected
        frames += LcsFrame(LcsAction.BACKTRACK, a, b, row, col, table(), match, dp[row][col], collected)
        when {
            match -> { row -= 1; col -= 1 }
            dp[row - 1][col] >= dp[row][col - 1] -> row -= 1
            else -> col -= 1
        }
    }
    frames += LcsFrame(LcsAction.FINISH, a, b, table = table(), value = dp[n][m], collected = collected)
    return frames.toList()
}
