package com.algorithmmirror.experiment

internal enum class PartitionAction(val line: Int) { START(1), EMPTY(1), COMPARE(4), MOVE_LEFT(5), KEEP_RIGHT(6), PLACE(7) }

internal data class PartitionFrame(
    val values: List<Int>,
    val action: PartitionAction,
    val boundary: Int,
    val pivotIndex: Int? = null,
    val scan: Int? = null,
) {
    val pivot: Int? get() = pivotIndex?.let(values::get)
}

internal val partitionExample = listOf(5, 2, 4, 1, 4)

internal fun partitionTrace(input: List<Int>): List<PartitionFrame> {
    require(input.size <= 8)
    val values = input.toMutableList()
    val tail = values.lastIndex.takeIf { it >= 0 }
    return buildList {
        add(PartitionFrame(values.toList(), PartitionAction.START, 0, tail))
        if (tail == null) {
            add(PartitionFrame(emptyList(), PartitionAction.EMPTY, 0))
            return@buildList
        }
        val pivot = values[tail]
        var boundary = 0
        for (scan in 0 until tail) {
            add(PartitionFrame(values.toList(), PartitionAction.COMPARE, boundary, tail, scan))
            if (values[scan] < pivot) {
                val value = values[scan]
                values[scan] = values[boundary]
                values[boundary] = value
                boundary++
                add(PartitionFrame(values.toList(), PartitionAction.MOVE_LEFT, boundary, tail, scan))
            } else {
                add(PartitionFrame(values.toList(), PartitionAction.KEEP_RIGHT, boundary, tail, scan))
            }
        }
        values[tail] = values[boundary]
        values[boundary] = pivot
        add(PartitionFrame(values.toList(), PartitionAction.PLACE, boundary, boundary))
    }
}

internal val partitionCode = listOf(
    "if a is empty: return none",
    "pivot = a[n - 1]",
    "i = 0; for j from 0 to n - 2:",
    "  compare a[j] with pivot",
    "  if a[j] < pivot: swap(a[i], a[j]); i += 1",
    "  else leave a[j] on the right side",
    "swap(a[i], a[n - 1]); return i",
)
