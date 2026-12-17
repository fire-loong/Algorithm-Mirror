package com.algorithmmirror.experiment

internal enum class InsertionAction(val line: Int) { START(1), PICK(2), COMPARE(3), SHIFT(4), INSERT(5), FINISH(6) }

internal data class InsertionFrame(
    val values: List<Int?>,
    val action: InsertionAction,
    val prefixSize: Int,
    val key: Int? = null,
    val hole: Int? = null,
    val neighbor: Int? = null,
)

internal val insertionExample = listOf(2, 4, 3, 3)

internal fun insertionTrace(input: List<Int>): List<InsertionFrame> {
    require(input.size <= 8)
    val values = mutableListOf<Int?>().apply { addAll(input) }
    return buildList {
        add(InsertionFrame(values.toList(), InsertionAction.START, minOf(1, values.size)))
        for (index in 1 until values.size) {
            val key = checkNotNull(values[index])
            var hole = index
            values[hole] = null
            add(InsertionFrame(values.toList(), InsertionAction.PICK, index, key, hole))
            while (hole > 0) {
                val neighbor = hole - 1
                add(InsertionFrame(values.toList(), InsertionAction.COMPARE, index, key, hole, neighbor))
                if (checkNotNull(values[neighbor]) <= key) break
                values[hole] = values[neighbor]
                values[neighbor] = null
                hole = neighbor
                add(InsertionFrame(values.toList(), InsertionAction.SHIFT, index, key, hole, hole + 1))
            }
            values[hole] = key
            add(InsertionFrame(values.toList(), InsertionAction.INSERT, index + 1, neighbor = hole))
        }
        add(InsertionFrame(values.toList(), InsertionAction.FINISH, values.size))
    }
}

internal val insertionCode = listOf(
    "for i from 1 to n - 1:",
    "  key = take a[i]; hole = i",
    "  while hole > 0 and a[hole - 1] > key:",
    "    shift a[hole - 1] right; hole -= 1",
    "  a[hole] = key",
    "return a",
)
