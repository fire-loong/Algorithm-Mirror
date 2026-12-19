package com.algorithmmirror.experiment

internal data class TrainingChoice(val id: String, val label: String)

internal data class TrainingChallenge(
    val id: String,
    val title: String,
    val prompt: String,
    val choices: List<TrainingChoice>,
    val answerId: String,
    val explanation: String,
) {
    val answerLabel: String get() = choices.first { it.id == answerId }.label
}

/** 返回非降序数组中首个不小于目标的位置，未找到时返回数组长度。 */
internal fun lowerBound(values: List<Int>, target: Int, observe: ((Int, Int, Int) -> Unit)? = null): Int {
    var left = 0
    var right = values.size
    while (left < right) {
        val mid = left + (right - left) / 2
        observe?.invoke(left, right, mid)
        if (values[mid] < target) left = mid + 1 else right = mid
    }
    return left
}

internal val trainingChallenges = listOf(
    TrainingChallenge(
        "boundary", "边界条件", "严格递增数组 [5]，目标为 5。闭区间循环条件写成 left < right，直接运行会返回什么？",
        listOf(TrainingChoice("0", "0"), TrainingChoice("-1", "-1"), TrainingChoice("1", "1")),
        BinaryExample.SINGLE_HIT.trace(LoopCondition.STRICT).result.toString(),
        "初始 left 和 right 都是 0。严格小于不成立，唯一候选未比较，程序返回 -1。",
    ),
    TrainingChallenge(
        "algorithm", "算法选择", "边权均为非负数。要找一条边权和最小的路径，应选哪种算法？",
        listOf(
            TrainingChoice("bfs", "BFS"),
            TrainingChoice("dijkstra", "Dijkstra"),
            TrainingChoice("binary_search", "二分查找"),
        ),
        "dijkstra", "在非负权图中，Dijkstra 按当前距离扩展。BFS 以经过的边数为目标。",
    ),
    TrainingChallenge(
        "complexity", "复杂度", "对可 O(1) 访问下标的有序数组执行迭代二分查找，最坏时间复杂度是多少？",
        listOf(
            TrainingChoice("linear", "O(n)"),
            TrainingChoice("log", "O(log n)"),
            TrainingChoice("nlog", "O(n log n)"),
        ),
        "log", "每次比较最多保留约一半候选，最坏需要 O(log n) 次。迭代实现的额外空间为 O(1)。",
    ),
    TrainingChallenge(
        "lower_bound", "重复元素变式", "非降序数组 [2, 5, 5, 8] 中，第一个大于等于 5 的下标是多少？下标从 0 开始。",
        listOf(TrainingChoice("0", "0"), TrainingChoice("1", "1"), TrainingChoice("2", "2")),
        lowerBound(listOf(2, 5, 5, 8), 5).toString(),
        "找到 5 后仍可向左收缩。使用半开区间 [left, right)，遇到 a[mid] ≥ 5 就令 right = mid，最终得到第一个 5。",
    ),
)

internal fun checkedTrainingAnswers(saved: Map<String, String>): Map<String, String> =
    trainingChallenges.mapNotNull { challenge ->
        saved[challenge.id]?.takeIf { choice -> challenge.choices.any { it.id == choice } }
            ?.let { challenge.id to it }
    }.toMap()

internal fun trainingScore(answers: Map<String, String>): Int =
    trainingChallenges.count { answers[it.id] == it.answerId }
