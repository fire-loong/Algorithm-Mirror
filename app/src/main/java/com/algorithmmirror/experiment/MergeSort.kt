package com.algorithmmirror.experiment

internal enum class MergeAction(val line: Int) { START(1), BASE(1), SPLIT(2), COMPARE(5), WRITE(6), REMAINING(8), MERGED(9) }
internal enum class MergeSide { LEFT, RIGHT }

internal data class MergeRun(
    val left: List<Int>,
    val right: List<Int>,
)

internal data class MergeFrame(
    val values: List<Int>,
    val action: MergeAction,
    val start: Int,
    val end: Int,
    val middle: Int? = null,
    val run: MergeRun? = null,
    val leftUsed: Int = 0,
    val rightUsed: Int = 0,
    val side: MergeSide? = null,
) {
    val codeLine: Int get() = if (action == MergeAction.WRITE && side == MergeSide.RIGHT) 7 else action.line
}

internal val mergeExample = listOf(1, 4, 1, 3)

internal fun mergeTrace(input: List<Int>): List<MergeFrame> {
    require(input.size <= 8)
    val values = input.toMutableList()
    val frames = mutableListOf(MergeFrame(values.toList(), MergeAction.START, 0, values.size))

    fun sort(start: Int, end: Int) {
        if (end - start < 2) {
            frames += MergeFrame(values.toList(), MergeAction.BASE, start, end)
            return
        }
        val middle = start + (end - start) / 2
        frames += MergeFrame(values.toList(), MergeAction.SPLIT, start, end, middle)
        sort(start, middle)
        sort(middle, end)
        val run = MergeRun(values.subList(start, middle).toList(), values.subList(middle, end).toList())
        var leftUsed = 0
        var rightUsed = 0
        fun record(action: MergeAction, side: MergeSide? = null) {
            frames += MergeFrame(values.toList(), action, start, end, middle, run, leftUsed, rightUsed, side)
        }
        while (leftUsed < run.left.size && rightUsed < run.right.size) {
            record(MergeAction.COMPARE)
            val destination = start + leftUsed + rightUsed
            if (run.left[leftUsed] <= run.right[rightUsed]) {
                values[destination] = run.left[leftUsed]
                leftUsed++
                record(MergeAction.WRITE, MergeSide.LEFT)
            } else {
                values[destination] = run.right[rightUsed]
                rightUsed++
                record(MergeAction.WRITE, MergeSide.RIGHT)
            }
        }
        while (leftUsed < run.left.size) {
            values[start + leftUsed + rightUsed] = run.left[leftUsed]
            leftUsed++
            record(MergeAction.REMAINING, MergeSide.LEFT)
        }
        while (rightUsed < run.right.size) {
            values[start + leftUsed + rightUsed] = run.right[rightUsed]
            rightUsed++
            record(MergeAction.REMAINING, MergeSide.RIGHT)
        }
        record(MergeAction.MERGED)
    }

    sort(0, values.size)
    return frames
}

internal val mergeCode = listOf(
    "if hi - lo <= 1: return",
    "mid = lo + (hi - lo) / 2",
    "sort(lo, mid); sort(mid, hi)",
    "copy both sorted halves; i = j = 0",
    "while both heads exist: compare them",
    "  if left[i] <= right[j]: write left[i++]",
    "  else: write right[j++]",
    "write the remaining items in order",
    "return merged interval",
)
