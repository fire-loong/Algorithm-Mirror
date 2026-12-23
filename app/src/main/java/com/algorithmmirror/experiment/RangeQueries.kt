package com.algorithmmirror.experiment

internal val prefixCode = listOf(
    "prefix[0] = 0                 // 哨兵，空区间直接相减",
    "for i in 1..n:",
    "    prefix[i] = prefix[i-1] + a[i-1]",
    "sum(l, r) = prefix[r] - prefix[l]   // 半开区间 [l, r)",
    "return sum(l, r)",
)

internal val differenceCode = listOf(
    "diff[0] = a[0]",
    "for i in 1..n-1: diff[i] = a[i] - a[i-1]",
    "diff[n] = 0                   // 末尾哨兵",
    "range_add(l, r, d):",
    "    diff[l] += d; diff[r] -= d",
    "a[i] = a[i-1] + diff[i]       // 前缀累加还原",
)

internal enum class PrefixAction(val line: Int) {
    START(1), BUILD(3), QUERY(4), ANSWER(4), FINISH(5)
}

internal enum class DifferenceAction(val line: Int) {
    START(1), HEAD(4), APPLY(5), RESTORE(6), FINISH(6)
}

internal data class StepQuestion(
    val prompt: String,
    val first: String,
    val second: String,
    val firstIsCorrect: Boolean,
    val hint: String,
)

internal data class PrefixFrame(
    val action: PrefixAction,
    val values: List<Int>,
    val prefix: List<Int>,
    val question: StepQuestion? = null,
    val cell: Int = -1,
    val left: Int = 0,
    val right: Int = 0,
    val text: String,
    val codeLine: Int = action.line,
)

internal data class PrefixTrace(
    val values: List<Int>,
    val prefix: List<Int>,
    val queries: List<Pair<Int, Int>>,
    val frames: List<PrefixFrame>,
)

internal data class DifferenceFrame(
    val action: DifferenceAction,
    val values: List<Int>,
    val diff: List<Int>,
    val left: Int = 0,
    val right: Int = 0,
    val delta: Int = 0,
    val question: StepQuestion? = null,
    val text: String,
    val codeLine: Int = action.line,
)

internal data class DifferenceTrace(
    val start: List<Int>,
    val updates: List<Triple<Int, Int, Int>>,
    val frames: List<DifferenceFrame>,
)

/** 独立实现：逐个累加，作为前缀和轨迹的对照。 */
internal fun prefixSums(values: List<Int>): List<Int> {
    val sums = ArrayList<Int>(values.size + 1)
    var total = 0
    sums += total
    values.forEach { value ->
        total += value
        sums += total
    }
    return sums
}

/** 半开区间 [left, right) 的和，要求 0 <= left <= right <= n。 */
internal fun rangeSum(prefix: List<Int>, left: Int, right: Int): Int {
    require(left in 0..right && right < prefix.size)
    return prefix[right] - prefix[left]
}

/** 独立实现：按定义求差分数组，末尾留一个 0 哨兵。 */
internal fun differences(values: List<Int>): List<Int> {
    val diff = ArrayList<Int>(values.size + 1)
    values.forEachIndexed { index, value ->
        diff += if (index == 0) value else value - values[index - 1]
    }
    diff += 0
    return diff
}

/** 独立实现：对每个元素逐个应用区间更新，作为差分轨迹的对照。 */
internal fun applyUpdates(values: List<Int>, updates: List<Triple<Int, Int, Int>>): List<Int> {
    val result = values.toMutableList()
    updates.forEach { (left, right, delta) ->
        require(left in 0..right && right <= result.size)
        for (index in left until right) result[index] += delta
    }
    return result
}

/** 由差分数组前缀累加还原数组，哨兵 diff[n] 不参与还原。 */
internal fun restore(diff: List<Int>, size: Int): List<Int> {
    require(size >= 0 && diff.size == size + 1)
    val values = ArrayList<Int>(size)
    var running = 0
    for (index in 0 until size) {
        running += diff[index]
        values += running
    }
    return values
}

private val prefixScenarios = mapOf(
    "sample" to (listOf(3, 1, 4, 1, 5) to listOf(1 to 4, 0 to 5)),
    "edges" to (listOf(7, 2, 6) to listOf(0 to 0, 0 to 3, 2 to 3)),
    "negative" to (listOf(-2, 5, -1, 3) to listOf(0 to 3, 1 to 4)),
    "repeat" to (listOf(2, 7, 3, 5, 4) to listOf(1 to 3, 1 to 3, 2 to 5)),
)

internal fun prefixTrace(scenario: String): PrefixTrace {
    val (values, queries) = prefixScenarios[scenario] ?: prefixScenarios.getValue("sample")
    val full = prefixSums(values)
    val frames = mutableListOf<PrefixFrame>()
    frames += PrefixFrame(
        PrefixAction.START, values, listOf(0),
        text = "prefix[0] = 0 是哨兵，让查询写法不用单独判断 l = 0。",
    )
    for (index in 1..values.size) {
        val ancestor = full[index - 1]
        val correct = full[index]
        var distractor = ancestor
        if (distractor == correct) distractor = correct + 1
        val firstIsCorrect = index % 2 == 1
        val hint = "prefix[$index] = prefix[${index - 1}] + a[${index - 1}] = " +
            "$ancestor + ${values[index - 1]} = $correct。"
        frames += PrefixFrame(
            PrefixAction.BUILD, values, full.take(index),
            question = StepQuestion(
                "prefix[$index] = ?",
                (if (firstIsCorrect) correct else distractor).toString(),
                (if (firstIsCorrect) distractor else correct).toString(),
                firstIsCorrect, hint,
            ),
            cell = index,
            left = index - 1,
            right = index,
            text = "把 a[${index - 1}] 累加到 prefix[${index - 1}] 上。",
        )
    }
    queries.forEachIndexed { queryIndex, query ->
        val (left, right) = query
        val sum = rangeSum(full, left, right)
        val question = if (queryIndex == 0) {
            if (right > left) StepQuestion(
                "要取 [$left, $right) 的和，应使用哪两个前缀？",
                "prefix[$right] − prefix[$left]",
                "prefix[${right - 1}] − prefix[$left]",
                true,
                "半开区间 [$left, $right) 覆盖下标 $left..${right - 1}；丢掉 prefix[$right] 会少算 a[${right - 1}]。",
            ) else StepQuestion(
                "空区间 [$left, $right) 的和是多少？",
                "0", "1", true,
                "l = r 时不包含任何元素，prefix[$right] − prefix[$left] = 0。",
            )
        } else {
            var distractor = if (right > left) rangeSum(full, left, right - 1) else sum + 1
            if (distractor == sum) distractor = sum + 1
            val firstIsCorrect = queryIndex % 2 == 0
            StepQuestion(
                "sum($left, $right) = ?",
                (if (firstIsCorrect) sum else distractor).toString(),
                (if (firstIsCorrect) distractor else sum).toString(),
                firstIsCorrect,
                "prefix[$right] − prefix[$left] = ${full[right]} − ${full[left]} = $sum。",
            )
        }
        frames += PrefixFrame(
            PrefixAction.QUERY, values, full, question,
            left = left, right = right,
            text = "查询 [$left, $right)：从 prefix[$right] 中减去 prefix[$left]。",
        )
        frames += PrefixFrame(
            PrefixAction.ANSWER, values, full,
            left = left, right = right,
            text = "sum($left, $right) = prefix[$right] − prefix[$left] = " +
                "${full[right]} − ${full[left]} = $sum。",
        )
    }
    frames += PrefixFrame(
        PrefixAction.FINISH, values, full,
        text = "全部查询完成。前缀和把每次区间求和变成一次减法。",
    )
    return PrefixTrace(values, full, queries, frames)
}

private val differenceScenarios = mapOf(
    "sample" to (listOf(2, 4, 1, 3, 5) to listOf(Triple(1, 4, 3))),
    "boundary" to (listOf(1, 2, 3, 4) to listOf(Triple(2, 4, 2))),
    "negative" to (listOf(5, 5, 5, 5) to listOf(Triple(0, 3, -2))),
    "overlap" to (listOf(2, 4, 1, 3, 5) to listOf(Triple(1, 4, 3), Triple(2, 5, -1))),
    "single" to (listOf(4, 6, 2, 8) to listOf(Triple(2, 3, 5))),
    "empty" to (listOf(3, 1, 4) to listOf(Triple(1, 1, 9))),
)

internal fun differenceTrace(scenario: String): DifferenceTrace {
    val (start, updates) = differenceScenarios[scenario] ?: differenceScenarios.getValue("sample")
    val size = start.size
    var values = start
    var diff = differences(values)
    val frames = mutableListOf<DifferenceFrame>()
    frames += DifferenceFrame(
        DifferenceAction.START, values, diff,
        text = "diff[0] = a[0]，diff[i] = a[i] − a[i−1]；末尾留 0 号哨兵 diff[n]，还原时不用它。",
    )
    updates.forEach { update ->
        val (left, right, delta) = update
        val empty = left == right
        frames += DifferenceFrame(
            DifferenceAction.HEAD, values, diff, left, right, delta,
            question = if (empty) StepQuestion(
                "空区间 [$left, $left) 要改哪两个差分位置？",
                "diff[$left] 与 diff[$left]，一加一减相互抵消",
                "diff[$left] 与 diff[${left + 1}]",
                true,
                "l = r 时区间不含元素，两次修改落在同一位置。",
            ) else StepQuestion(
                "给 [$left, $right) 加 $delta，要改哪两个差分位置？",
                "diff[$left] 与 diff[$right]",
                "diff[$left] 与 diff[${right - 1}]",
                true,
                "右端点 $right 是半开边界，diff[$right] −= $delta；写成 ${right - 1} 会漏掉 a[${right - 1}]。",
            ),
            text = "区间 [$left, $right) 的每个元素都要加上 $delta。",
        )
        diff = diff.toMutableList()
        diff[left] += delta
        diff[right] -= delta
        val restored = restore(diff, size)
        frames += DifferenceFrame(
            DifferenceAction.APPLY, values, diff, left, right, delta,
            text = when {
                empty -> "空区间不改变任何元素：diff[$left] 一加一减，净变化为 0。"
                right == size -> "r = n：仍在哨兵 diff[$right] 上减去 $delta，它不参与还原。"
                else -> "diff[$left] += $delta，diff[$right] −= $delta。"
            },
        )
        if (!empty) {
            val index = right - 1
            val correct = restored[index]
            var distractor = values[index]
            if (distractor == correct) distractor = correct + 1
            frames += DifferenceFrame(
                DifferenceAction.RESTORE, values, diff, left, right, delta,
                question = StepQuestion(
                    "前缀累加后 a[$index] = ?",
                    correct.toString(), distractor.toString(), true,
                    "a[$index] = a[${index - 1}] + diff[$index]，区间内的元素都加上了 $delta。",
                ),
                text = "把 diff 前缀累加，得到更新后的数组。",
            )
        }
        values = restored
        if (!empty) {
            frames += DifferenceFrame(
                DifferenceAction.RESTORE, values, diff, left, right, delta,
                text = "更新后的数组：区间 [$left, $right) 已加上 $delta。",
            )
        }
    }
    frames += DifferenceFrame(
        DifferenceAction.FINISH, values, diff,
        text = "全部更新完成。差分把一次区间加法变成两次单点修改。",
    )
    return DifferenceTrace(start, updates, frames)
}
