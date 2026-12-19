package com.algorithmmirror.experiment

internal enum class WindowAction(val line: Int) {
    START(1), EXTEND(3), DUPLICATE(4), SHRINK(5), FINISH(6),
}

internal data class WindowFrame(
    val action: WindowAction,
    val input: String,
    val left: Int,
    val right: Int,
    val previous: Int? = null,
    val window: String,
    val best: Int,
)

internal fun windowTrace(input: String): List<WindowFrame> {
    val frames = mutableListOf(WindowFrame(WindowAction.START, input, 0, -1, window = "", best = 0))
    val last = mutableMapOf<Char, Int>()
    var left = 0
    var best = 0
    input.forEachIndexed { right, char ->
        val previous = last[char]?.takeIf { it >= left }
        if (previous == null) {
            best = maxOf(best, right - left + 1)
            frames += WindowFrame(WindowAction.EXTEND, input, left, right,
                window = input.substring(left..right), best = best)
        } else {
            frames += WindowFrame(WindowAction.DUPLICATE, input, left, right, previous,
                window = input.substring(left..right), best = best)
            left = previous + 1
            frames += WindowFrame(WindowAction.SHRINK, input, left, right, previous,
                window = input.substring(left..right), best = best)
        }
        last[char] = right
    }
    val window = if (input.isEmpty()) "" else input.substring(left..input.lastIndex)
    frames += WindowFrame(WindowAction.FINISH, input, left, input.lastIndex, window = window, best = best)
    return frames
}

internal enum class KnapsackAction {
    START, CELL, FINISH,
}

internal data class KnapsackItem(val weight: Int, val value: Int)

internal data class KnapsackFrame(
    val action: KnapsackAction,
    val items: List<KnapsackItem>,
    val row: Int = 0,
    val capacity: Int = 0,
    val limit: Int,
    val table: List<List<Int?>>,
    val skip: Int = 0,
    val take: Int? = null,
    val best: Int = 0,
) {
    val chooseTake: Boolean? get() = take?.let { it > skip }
    val codeLine: Int get() = when (action) {
        KnapsackAction.START -> 1
        KnapsackAction.CELL -> if (take == null) 3 else 4
        KnapsackAction.FINISH -> 6
    }
}

internal val knapsackItems = listOf(KnapsackItem(2, 3), KnapsackItem(3, 4), KnapsackItem(4, 5))

internal fun knapsackBest(items: List<KnapsackItem>, limit: Int): Int {
    val dp = IntArray(limit + 1)
    for (item in items) {
        for (capacity in limit downTo item.weight) {
            dp[capacity] = maxOf(dp[capacity], dp[capacity - item.weight] + item.value)
        }
    }
    return dp[limit]
}

internal fun knapsackTrace(scenario: String): List<KnapsackFrame> {
    val items = if (scenario == "empty") emptyList() else knapsackItems
    val limit = if (scenario == "tight") 1 else 5
    val cells = when (scenario) {
        "sample" -> listOf(1 to 1, 1 to 2, 1 to 5, 2 to 1, 2 to 5, 3 to 5)
        "tight" -> List(items.size) { index -> index + 1 to 1 }
        else -> emptyList()
    }
    val dp = Array(items.size + 1) { IntArray(limit + 1) }
    for (row in 1..items.size) {
        val item = items[row - 1]
        for (capacity in 0..limit) {
            dp[row][capacity] = dp[row - 1][capacity]
            if (capacity >= item.weight) {
                dp[row][capacity] = maxOf(dp[row][capacity], dp[row - 1][capacity - item.weight] + item.value)
            }
        }
    }
    val visible = MutableList(items.size + 1) { MutableList<Int?>(limit + 1) { null } }
    visible[0].indices.forEach { visible[0][it] = 0 }
    fun snapshot() = visible.map { it.toList() }
    val frames = mutableListOf(KnapsackFrame(KnapsackAction.START, items, limit = limit, table = snapshot()))
    for ((row, capacity) in cells) {
        val item = items[row - 1]
        val take = if (capacity >= item.weight) dp[row - 1][capacity - item.weight] + item.value else null
        visible[row][capacity] = dp[row][capacity]
        frames += KnapsackFrame(
            KnapsackAction.CELL, items, row, capacity, limit, snapshot(),
            skip = dp[row - 1][capacity], take = take, best = dp[row][capacity],
        )
    }
    frames += KnapsackFrame(KnapsackAction.FINISH, items, limit = limit, table = snapshot(), best = dp[items.size][limit])
    return frames
}

internal val windowCode = listOf(
    "left = 0; best = 0; last = {}",
    "for right in 0 ..< n:",
    "  if s[right] not in window: extend and update best",
    "  else: locate previous duplicate",
    "  left = previous + 1",
    "return best",
)

internal val knapsackCode = listOf(
    "dp[0][0..capacity] = 0",
    "for item i in 1 .. n:",
    "  skip = dp[i-1][c] if weight > c",
    "  take = dp[i-1][c-weight] + value",
    "  dp[i][c] = max(skip, take)",
    "return dp[n][capacity]",
)
