package com.algorithmmirror.experiment

internal enum class BubbleAction(val line: Int) { START(1), COMPARE(3), SWAP(4), PASS_COMPLETE(5), FINISH(6) }

internal data class BubbleFrame(
    val values: List<Int>,
    val action: BubbleAction,
    val pass: Int,
    val sortedFrom: Int,
    val leftIndex: Int? = null,
)

internal val bubbleExample = listOf(4, 2, 2, 1)
internal val bubbleSingleExample = listOf(7)

internal fun bubbleTrace(input: List<Int>): List<BubbleFrame> {
    require(input.size <= 8)
    val values = input.toMutableList()
    return buildList {
        add(BubbleFrame(values.toList(), BubbleAction.START, 0, values.size))
        for (end in values.lastIndex downTo 1) {
            val pass = values.size - end
            for (left in 0 until end) {
                add(BubbleFrame(values.toList(), BubbleAction.COMPARE, pass, end + 1, left))
                if (values[left] > values[left + 1]) {
                    val larger = values[left]
                    values[left] = values[left + 1]
                    values[left + 1] = larger
                    add(BubbleFrame(values.toList(), BubbleAction.SWAP, pass, end + 1, left))
                }
            }
            add(BubbleFrame(values.toList(), BubbleAction.PASS_COMPLETE, pass, end))
        }
        add(BubbleFrame(values.toList(), BubbleAction.FINISH, values.lastIndex.coerceAtLeast(0), 0))
    }
}

internal val bubbleCode = listOf(
    "for end = n - 1 down to 1:",
    "  for j = 0 to end - 1:",
    "    compare a[j] and a[j + 1]",
    "    if a[j] > a[j + 1]: swap",
    "  mark a[end] as sorted",
    "return a",
)
