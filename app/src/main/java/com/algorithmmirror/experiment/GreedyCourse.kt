package com.algorithmmirror.experiment

internal data class Interval(val start: Int, val end: Int) {
    init {
        require(start >= 0 && start < end)
    }

    val label get() = "$start–$end"
}

internal val greedyCode = listOf(
    "按结束时间升序排序，相同结束比开始",
    "lastEnd = 起点之前，chosen = []",
    "for 每个区间 [s, e):",
    "    if s >= lastEnd: chosen += 区间; lastEnd = e",
    "    else: 跳过，它与最近选中的区间重叠",
    "return chosen",
)

internal enum class GreedyAction(val line: Int) {
    START(1), CONSIDER(3), CHOOSE(4), SKIP(5), FINISH(6),
}

internal data class GreedyFrame(
    val action: GreedyAction,
    val ordered: List<Interval>,
    val index: Int,
    val chosen: List<Interval>,
    val lastEnd: Int,
    val question: StepQuestion? = null,
    val text: String,
    val codeLine: Int = action.line,
)

internal data class GreedyTrace(
    val intervals: List<Interval>,
    val ordered: List<Interval>,
    val chosen: List<Interval>,
    val frames: List<GreedyFrame>,
)

/** 独立实现：按结束时间排序后扫描，作为轨迹算法的对照。 */
internal fun scheduleIntervals(intervals: List<Interval>): List<Interval> {
    val chosen = mutableListOf<Interval>()
    var lastEnd = Int.MIN_VALUE
    intervals.sortedWith(compareBy({ it.end }, { it.start })).forEach { interval ->
        if (interval.start >= lastEnd) {
            chosen += interval
            lastEnd = interval.end
        }
    }
    return chosen
}

private val greedyScenarios = mapOf(
    "sample" to listOf(
        Interval(1, 4), Interval(3, 5), Interval(0, 6), Interval(5, 7), Interval(8, 9),
    ),
    "boundary" to listOf(Interval(0, 2), Interval(2, 4), Interval(4, 6)),
    "single" to listOf(Interval(3, 5)),
    "overlap" to listOf(Interval(0, 10), Interval(1, 9), Interval(2, 8)),
    "empty" to emptyList(),
)

internal fun greedyTrace(scenario: String): GreedyTrace {
    val intervals = greedyScenarios[scenario] ?: greedyScenarios.getValue("sample")
    val ordered = intervals.sortedWith(compareBy({ it.end }, { it.start }))
    val chosen = mutableListOf<Interval>()
    var lastEnd = Int.MIN_VALUE
    val frames = mutableListOf<GreedyFrame>()
    frames += GreedyFrame(
        GreedyAction.START, ordered, -1, emptyList(), lastEnd,
        text = "先按结束时间升序排序：结束越早，后面的空间越大。",
    )
    ordered.forEachIndexed { index, interval ->
        val compatible = interval.start >= lastEnd
        frames += GreedyFrame(
            GreedyAction.CONSIDER, ordered, index, chosen.toList(), lastEnd,
            question = StepQuestion(
                "区间 ${interval.label} 能选吗？",
                "选它", "跳过", compatible,
                if (compatible) "起点 ${interval.start} ≥ 上一个结束 " +
                    (if (lastEnd == Int.MIN_VALUE) "（尚未选择）" else lastEnd.toString()) + "，不重叠，选最早结束的。"
                else "起点 ${interval.start} < 上一个结束 $lastEnd，与已选区间重叠，跳过。",
            ),
            text = "检查 ${interval.label} 是否与已选区间重叠。",
        )
        if (compatible) {
            chosen += interval
            lastEnd = interval.end
            frames += GreedyFrame(
                GreedyAction.CHOOSE, ordered, index, chosen.toList(), lastEnd,
                text = "选择 ${interval.label}，lastEnd 更新为 $lastEnd。",
            )
        } else {
            frames += GreedyFrame(
                GreedyAction.SKIP, ordered, index, chosen.toList(), lastEnd,
                text = "跳过 ${interval.label}，已选区间保持不变。",
            )
        }
    }
    frames += GreedyFrame(
        GreedyAction.FINISH, ordered, ordered.lastIndex, chosen.toList(), lastEnd,
        text = "扫描结束，一共选了 ${chosen.size} 个互不重叠的区间。",
    )
    return GreedyTrace(intervals, ordered, chosen.toList(), frames)
}
