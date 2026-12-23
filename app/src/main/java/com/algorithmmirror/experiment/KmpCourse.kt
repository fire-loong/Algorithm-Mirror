package com.algorithmmirror.experiment

internal enum class KmpPhase { PREFIX, SEARCH }

internal enum class KmpAction(val line: Int) {
    START(1), PI_COMPARE(3), PI_FALLBACK(3), PI_SET(5),
    SEARCH_START(6), COMPARE(7), MATCH(8), FALLBACK(7), EMIT(9), FINISH(10),
}

internal data class KmpFrame(
    val action: KmpAction,
    val phase: KmpPhase,
    val text: String,
    val pattern: String,
    val pi: List<Int?>,
    val i: Int,
    val j: Int,
    val matches: List<Int> = emptyList(),
)

internal val kmpCode = listOf(
    "pi[0] = 0; j = 0",
    "for i in 1 ..< m:",
    "  while j > 0 and p[i] != p[j]: j = pi[j-1]",
    "  if p[i] == p[j]: j += 1",
    "  pi[i] = j",
    "# 搜索：j 归零，i 从 0 扫文本",
    "while j > 0 and text[i] != p[j]: j = pi[j-1]",
    "if text[i] == p[j]: j += 1",
    "if j == m: 记录命中 i-m+1，然后 j = pi[j-1]",
    "return 命中位置",
)

/**
 * 课程场景。空文本与空模式都定义为「没有匹配」，空模式不视为在每个位置命中。
 */
internal fun kmpCase(scenario: String): Pair<String, String> = when (scenario) {
    "sample" -> "abababab" to "abab"
    "full" -> "hello" to "hello"
    "none" -> "abcdef" to "gh"
    "single" -> "a" to "a"
    "repeat" -> "aaaaa" to "aa"
    "fallback" -> "ababac" to "ababab"
    "overlap" -> "aaaa" to "aa"
    "longPattern" -> "ab" to "abcde"
    "emptyText" -> "" to "ab"
    "emptyPattern" -> "abc" to ""
    else -> error("未知 KMP 场景")
}

/** 步骤练习的两种固定 seed 变式：主例（重叠命中）与连续回退。 */
internal fun kmpScenario(seed: Int): String = if (Math.floorMod(seed, 2) == 0) "sample" else "fallback"

/**
 * 单一路径的 KMP 轨迹：先逐步构建前缀函数 pi，再用同一组 i / j 扫描文本。
 * 每次失配只回退 j，文本下标 i 不后退；命中后 j = pi[j-1] 以继续寻找重叠匹配。
 */
internal fun kmpTrace(text: String, pattern: String): List<KmpFrame> {
    require(text.length <= 12 && pattern.length <= 8)
    val pi = MutableList<Int?>(pattern.length) { null }
    val frames = mutableListOf<KmpFrame>()
    fun record(action: KmpAction, phase: KmpPhase, i: Int, j: Int, matches: List<Int> = emptyList()) {
        frames += KmpFrame(action, phase, text, pattern, pi.toList(), i, j, matches)
    }
    if (pattern.isNotEmpty()) pi[0] = 0
    record(KmpAction.START, KmpPhase.PREFIX, -1, 0)

    if (pattern.isEmpty()) {
        record(KmpAction.SEARCH_START, KmpPhase.SEARCH, -1, 0)
        record(KmpAction.FINISH, KmpPhase.SEARCH, -1, 0)
        return frames.toList()
    }

    var j = 0
    for (i in 1 until pattern.length) {
        if (j > 0) record(KmpAction.PI_COMPARE, KmpPhase.PREFIX, i, j)
        while (j > 0 && pattern[i] != pattern[j]) {
            j = checkNotNull(pi[j - 1])
            record(KmpAction.PI_FALLBACK, KmpPhase.PREFIX, i, j)
        }
        if (pattern[i] == pattern[j]) j += 1
        pi[i] = j
        record(KmpAction.PI_SET, KmpPhase.PREFIX, i, j)
    }

    val matches = mutableListOf<Int>()
    record(KmpAction.SEARCH_START, KmpPhase.SEARCH, 0, 0)
    j = 0
    text.indices.forEach { i ->
        while (j > 0 && text[i] != pattern[j]) {
            j = checkNotNull(pi[j - 1])
            record(KmpAction.FALLBACK, KmpPhase.SEARCH, i, j, matches.toList())
        }
        if (text[i] == pattern[j]) {
            j += 1
            record(KmpAction.MATCH, KmpPhase.SEARCH, i, j, matches.toList())
            if (j == pattern.length) {
                matches += i - pattern.length + 1
                record(KmpAction.EMIT, KmpPhase.SEARCH, i, j, matches.toList())
                j = checkNotNull(pi[j - 1])
            }
        } else {
            record(KmpAction.COMPARE, KmpPhase.SEARCH, i, 0, matches.toList())
        }
    }
    record(KmpAction.FINISH, KmpPhase.SEARCH, text.lastIndex, j, matches.toList())
    return frames.toList()
}

/** 独立朴素参考实现：逐起点比较，空模式与超长模式都返回空列表。 */
internal fun kmpBruteForce(text: String, pattern: String): List<Int> {
    if (pattern.isEmpty() || pattern.length > text.length) return emptyList()
    return (0..text.length - pattern.length).filter { start ->
        (pattern.indices).all { offset -> text[start + offset] == pattern[offset] }
    }
}
