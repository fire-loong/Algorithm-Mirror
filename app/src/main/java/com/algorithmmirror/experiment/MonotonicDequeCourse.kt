package com.algorithmmirror.experiment

internal enum class DequeAction(val line: Int) {
    START(1), POP_BACK(3), PUSH(4), POP_FRONT(5), EMIT(6), FINISH(7),
}

internal data class DequeFrame(
    val action: DequeAction,
    val values: List<Int>,
    val windowSize: Int,
    val right: Int,
    val deque: List<Int>,
    val window: List<Int>,
    val maximum: Int? = null,
    val result: List<Int> = emptyList(),
)

internal val dequeCode = listOf(
    "deque = []; result = []",
    "for right in 0 ..< n:",
    "  while deque and a[deque.back] <= a[right]: popBack()",
    "  deque.pushBack(right)",
    "  if deque.front <= right - k: popFront()",
    "  if right >= k - 1: result.append(a[deque.front])",
    "return result",
)

/** 课程场景：主例、窗口长度等于数组、重复值、负数与空数组。 */
internal fun dequeCase(scenario: String): Pair<List<Int>, Int> = when (scenario) {
    "sample" -> listOf(1, 3, -1, -3, 5, 3, 6, 7) to 3
    "boundary" -> listOf(4, 2) to 2
    "duplicate" -> listOf(2, 2, 2, 1) to 2
    "negative" -> listOf(-5, -2, -8, -1) to 2
    "empty" -> emptyList<Int>() to 1
    else -> error("未知单调队列场景")
}

/** 步骤练习的两种固定 seed 变式。 */
internal fun dequeScenario(seed: Int): String = if (Math.floorMod(seed, 2) == 0) "sample" else "duplicate"

/**
 * 单调队列求每个长度为 k 的窗口最大值。
 * 队尾在 `a[back] <= a[right]` 时弹出，保证队列里的值严格递减；队头过期才弹出。
 */
internal fun dequeTrace(values: List<Int>, k: Int): List<DequeFrame> {
    require(k >= 1 && values.size <= 8)
    val deque = ArrayDeque<Int>()
    val result = mutableListOf<Int>()
    val frames = mutableListOf<DequeFrame>()
    fun window(right: Int) = (maxOf(0, right - k + 1)..right).toList()
    fun record(action: DequeAction, right: Int, maximum: Int? = null) {
        val window = if (right >= 0) window(right) else emptyList()
        frames += DequeFrame(action, values, k, right, deque.toList(), window, maximum, result.toList())
    }
    record(DequeAction.START, -1)
    values.indices.forEach { right ->
        while (deque.isNotEmpty() && values[deque.last()] <= values[right]) {
            deque.removeLast()
            record(DequeAction.POP_BACK, right)
        }
        deque.addLast(right)
        record(DequeAction.PUSH, right)
        if (deque.first() <= right - k) {
            deque.removeFirst()
            record(DequeAction.POP_FRONT, right)
        }
        if (right >= k - 1) {
            result += values[deque.first()]
            record(DequeAction.EMIT, right, values[deque.first()])
        }
    }
    record(DequeAction.FINISH, values.lastIndex)
    return frames.toList()
}

/** 独立朴素参考实现：直接取每个窗口的最大值，用于测试对照。 */
internal fun dequeBruteForce(values: List<Int>, k: Int): List<Int> {
    if (values.isEmpty() || k < 1 || k > values.size) return emptyList()
    return (0..values.size - k).map { start -> values.subList(start, start + k).max() }
}
