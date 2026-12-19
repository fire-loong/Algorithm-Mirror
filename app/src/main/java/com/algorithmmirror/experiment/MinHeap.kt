package com.algorithmmirror.experiment

internal val heapSample = listOf(2, 5, 3, 8, 6, 4, 9)
internal val heapInputs = listOf(-1, 1, 5)
internal val heapCode = listOf(
    "insert(x)",
    "  append(x); i = lastIndex",
    "  while i > 0 and a[i] < a[parent(i)]",
    "    swap(i, parent(i)); i = parent(i)",
    "extractMin()",
    "  if empty: return 无元素",
    "  min = a[0]",
    "  last = pop(); if empty: return min",
    "  a[0] = last; i = 0",
    "  while i 有孩子",
    "    j = 较小孩子的下标（相等选左）",
    "    if a[i] <= a[j]: break",
    "    swap(i, j); i = j",
    "  return min",
)

internal fun heapParent(i: Int) = (i - 1) / 2

internal data class HeapFrame(
    val values: List<Int>,
    val line: Int,
    val action: String,
    val focus: List<Int>,
    val violations: List<Int>,
    val minimum: Int?,
    val predictChild: Int? = null,
)

// Child indices identify the edges that temporarily violate heap order.
internal fun heapViolations(a: List<Int>) = (1 until a.size).filter { a[heapParent(it)] > a[it] }

// A null input selects extract-min. The final occupied slot always completes the last level.
internal fun heapTrace(initial: List<Int>, insert: Int? = null): List<HeapFrame> {
    require(heapViolations(initial).isEmpty())
    val a = initial.toMutableList()
    val frames = mutableListOf<HeapFrame>()
    var minimum: Int? = null
    fun emit(line: Int, action: String, vararg focus: Int, prediction: Int? = null) {
        val violations = heapViolations(a)
        check(focus.all { it in a.indices })
        check(violations.all { it in focus || heapParent(it) in focus })
        frames += HeapFrame(a.toList(), line, action, focus.toList(), violations, minimum, prediction)
    }
    fun swap(i: Int, j: Int) {
        val value = a[i]
        a[i] = a[j]
        a[j] = value
    }
    if (insert != null) {
        emit(1, "插入 $insert · 先找层序末尾的空位")
        a.add(insert)
        var i = a.lastIndex
        emit(2, "追加 $insert 到下标 $i", i)
        while (i > 0) {
            val p = heapParent(i)
            emit(3, "比较 ${a[i]} 与父节点 ${a[p]}", i, p)
            if (a[i] >= a[p]) break
            swap(i, p)
            emit(4, "上浮 · $insert 从 $i 换到 $p", i, p)
            i = p
        }
        emit(3, if (i == 0) "已到根，插入完成" else "不小于父节点，停止上浮", i)
    } else {
        emit(5, "取出最小值 · 最小值在哪里？")
        if (a.isEmpty()) {
            emit(6, "空堆没有堆顶，无法取值")
            return frames
        }
        minimum = a.first()
        emit(7, "记录堆顶 $minimum，准备移走末元素 ${a.last()}", 0, a.lastIndex)
        val last = a.removeAt(a.lastIndex)
        if (a.isEmpty()) {
            emit(8, "取出唯一元素 $minimum，堆已空")
            return frames
        }
        a[0] = last
        emit(9, "末元素 $last 移到堆顶，检查孩子", 0)
        var i = 0
        while (i < a.size / 2) {
            val l = 2 * i + 1
            val r = l + 1
            val j = if (r in a.indices && a[r] < a[l]) r else l
            if (r in a.indices) {
                emit(10, "下沉 · 先选哪个孩子与 ${a[i]} 比较？", i, l, r, prediction = j)
            }
            emit(11, "选下标 $j 的孩子 ${a[j]}", i, j)
            emit(12, "比较父节点 ${a[i]} 与孩子 ${a[j]}", i, j)
            if (a[i] <= a[j]) break
            swap(i, j)
            emit(13, "下沉 · ${a[j]} 从 $i 换到 $j", i, j)
            i = j
        }
        emit(14, "取出 $minimum，调整完成", 0)
    }
    check(frames.last().violations.isEmpty())
    return frames
}

internal fun heapScenario(id: String, input: Int) = when (id) {
    "insert" -> heapTrace(heapSample.dropLast(1), input)
    "extract" -> heapTrace(heapSample)
    "single" -> heapTrace(listOf(2))
    "empty" -> heapTrace(emptyList())
    else -> error("未知堆场景")
}

internal val heapVariant = heapTrace(listOf(2, 3, 3, 8)).first { it.predictChild != null }
internal val heapVariantAnswer = checkNotNull(heapVariant.predictChild)
