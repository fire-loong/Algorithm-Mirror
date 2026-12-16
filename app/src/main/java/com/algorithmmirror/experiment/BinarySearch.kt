package com.algorithmmirror.experiment

enum class LoopCondition(val operator: String) {
    INCLUSIVE("<="),
    STRICT("<");

    fun keepsSearching(left: Int, right: Int): Boolean = when (this) {
        INCLUSIVE -> left <= right
        STRICT -> left < right
    }
}

enum class Action(val codeLine: Int) {
    INITIALIZE(2),
    CHECK_INTERVAL(3),
    CHOOSE_MID(4),
    COMPARE(5),
    SEARCH_RIGHT(6),
    SEARCH_LEFT(7),
    FOUND(5),
    NOT_FOUND(9),
}

enum class Comparison { SMALLER, MATCH, LARGER }

enum class Prediction(val label: String) {
    LEFT("保留左侧"),
    MATCH("命中中点"),
    RIGHT("保留右侧"),
}

data class TraceFrame(
    val step: Int,
    val action: Action,
    val left: Int,
    val right: Int,
    val mid: Int?,
    val comparison: Comparison?,
    val result: Int?,
) {
    val correctPrediction: Prediction?
        get() = if (action == Action.COMPARE) {
            when (comparison) {
                Comparison.SMALLER -> Prediction.RIGHT
                Comparison.MATCH -> Prediction.MATCH
                Comparison.LARGER -> Prediction.LEFT
                null -> null
            }
        } else {
            null
        }
}

data class BinaryTrace(
    val values: List<Int>,
    val target: Int,
    val condition: LoopCondition,
    val frames: List<TraceFrame>,
) {
    val result: Int get() = checkNotNull(frames.last().result)
}

fun binarySearch(values: List<Int>, target: Int, condition: LoopCondition): BinaryTrace {
    val input = values.toList()
    require((1 until input.size).all { input[it - 1] < input[it] }) {
        "数组必须严格递增"
    }

    var left = 0
    var right = input.lastIndex
    val frames = mutableListOf<TraceFrame>()
    fun frame(
        action: Action,
        mid: Int? = null,
        comparison: Comparison? = null,
        result: Int? = null,
    ) {
        frames += TraceFrame(frames.size, action, left, right, mid, comparison, result)
    }

    frame(Action.INITIALIZE)
    while (true) {
        frame(Action.CHECK_INTERVAL)
        if (!condition.keepsSearching(left, right)) break

        val mid = left + (right - left) / 2
        frame(Action.CHOOSE_MID, mid)
        val comparison = when {
            input[mid] < target -> Comparison.SMALLER
            input[mid] > target -> Comparison.LARGER
            else -> Comparison.MATCH
        }
        frame(Action.COMPARE, mid, comparison)
        when (comparison) {
            Comparison.MATCH -> {
                frame(Action.FOUND, mid, comparison, result = mid)
                return BinaryTrace(input, target, condition, frames.toList())
            }
            Comparison.SMALLER -> {
                left = mid + 1
                frame(Action.SEARCH_RIGHT)
            }
            Comparison.LARGER -> {
                right = mid - 1
                frame(Action.SEARCH_LEFT)
            }
        }
    }
    frame(Action.NOT_FOUND, result = -1)
    return BinaryTrace(input, target, condition, frames.toList())
}

fun binarySearchCode(condition: LoopCondition): List<String> = listOf(
    "int search(const vector<int>& a, int target) {",
    "    int left = 0, right = int(a.size()) - 1;",
    "    while (left ${condition.operator} right) {",
    "        int mid = left + (right - left) / 2;",
    "        if (a[mid] == target) return mid;",
    "        if (a[mid] < target) left = mid + 1;",
    "        else right = mid - 1;",
    "    }",
    "    return -1;",
    "}",
)
