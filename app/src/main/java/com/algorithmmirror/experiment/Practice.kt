package com.algorithmmirror.experiment

internal enum class Difficulty(val label: String) {
    LEFT("把仍可能命中的 mid 丢掉"), RIGHT("保留了小于目标的 mid"),
    DEPENDENCY("零入度节点选择错误"), EDGE("后继入度更新错误"),
    UNION("合并结果判断错误"), CYCLE("成环判断错误"), CHILD("下沉选子错误"),
    CHECK("理解检查答错"),
}

internal enum class SkillState(val label: String) {
    NEW("未学习"), LEARNING("练习中"), REVIEW("待复习"), MASTERED("已掌握")
}

internal data class Evidence(
    val wrong: Map<Difficulty, Int> = emptyMap(),
    val hints: Int = 0,
    val corrections: Int = 0,
    val manual: SkillState? = null,
    val unresolved: Difficulty? = null,
) {
    fun miss(kind: Difficulty) = copy(
        wrong = wrong + (kind to ((wrong[kind] ?: 0) + 1).coerceAtMost(9999)),
        unresolved = kind, manual = null,
    )

    fun solved(vararg kinds: Difficulty) = if (unresolved in kinds)
        copy(unresolved = null, corrections = (corrections + 1).coerceAtMost(9999)) else this

    fun describe(): String {
        val issues = wrong.entries.sortedByDescending { it.value }.joinToString("、") { "${it.key.label} ${it.value} 次" }
        return (if (issues.isEmpty()) "暂无错答记录" else issues) + " · 纠正 $corrections 次 · 展开原理 $hints 次"
    }
}

internal fun skillState(lesson: CourseLesson, progress: CourseProgress, review: ReviewProgress, today: Int): SkillState {
    val record = review.records[lesson.id]?.takeIf { it.version == lesson.version }
    val attempt = progress.attempts[lesson.id]
    return attempt?.evidence?.manual ?: when {
        record != null && record.dueDay <= today -> SkillState.REVIEW
        attempt?.evidence?.unresolved != null -> SkillState.LEARNING
        record?.rating == ReviewRating.MASTERED && record.correct == true -> SkillState.MASTERED
        record?.rating != null -> SkillState.REVIEW
        attempt == null -> SkillState.NEW
        else -> SkillState.LEARNING
    }
}

internal data class Recommendation(val lesson: CourseLesson, val reason: String, val due: Boolean = false)

internal fun recommend(
    lessons: List<CourseLesson>, progress: CourseProgress, review: ReviewProgress, today: Int,
): Recommendation? {
    if (!review.suggestionsEnabled) return null
    val due = review.due(lessons, today)
    val eligible = lessons.filter { progress.attempt(it).evidence.manual != SkillState.MASTERED }
    eligible.firstOrNull { progress.attempt(it).evidence.manual == SkillState.REVIEW }?.let {
        return Recommendation(it, "你标记了没掌握，先回看操作。")
    }
    due.firstOrNull { it in eligible }?.let {
        val record = review.records.getValue(it.id)
        return Recommendation(it, if (record.correct == false) "上次复习答错，今天已到复习日。" else
            "本课已到复习日，先做一次独立回忆。", true)
    }
    val weak = eligible.filter { progress.attempt(it).evidence.unresolved != null }.maxByOrNull {
        val evidence = progress.attempt(it).evidence
        evidence.wrong[evidence.unresolved] ?: 0
    }
    if (weak != null) {
        val evidence = progress.attempt(weak).evidence
        val issue = checkNotNull(evidence.unresolved)
        return Recommendation(weak, "${issue.label} ${evidence.wrong[issue]} 次，回到这一步再试。")
    }
    eligible.firstOrNull { progress.attempt(it).evidence.manual == SkillState.LEARNING }?.let {
        return Recommendation(it, "你选择了继续练习。")
    }
    return progress.nextPractice(eligible)?.let { Recommendation(it, "按目录顺序，学习下一项尚未完成的技能。") }
}

internal data class MiniPractice(val prompt: String, val options: List<String>, val answer: String, val basis: String)

internal fun practiceVariant(kind: CourseInteraction, seed: Int): MiniPractice? {
    val x = 2 + Math.floorMod(seed, 6)
    return when (kind) {
        CourseInteraction.LOWER_BOUND -> {
            val a = List(x % 3) { x - 1 } + listOf(x, x, x + 1)
            MiniPractice("$a 中首个不小于 $x 的下标？", a.indices.map { it.toString() },
                lowerBound(a, x).toString(), "相等也要向左找，数一数严格小于 $x 的元素。")
        }
        CourseInteraction.MIN_HEAP -> {
            val a = listOf(1, x, x+1, x+3)
            MiniPractice("$a 取最小值后堆顶是多少？", a.map { it.toString() },
                heapTrace(a).last().values.first().toString(), "移顶后要与较小孩子比较。")
        }
        CourseInteraction.UNION_FIND, CourseInteraction.KRUSKAL -> {
            val d = DisjointSet(4)
            d.union(0,1)
            d.union(1,2)
            val end = 2 + x % 2
            val result = d.union(0,end)
            MiniPractice("已连 0–1、1–2，再接 0–$end 会成环吗？", listOf("会","不会"),
                if (result.joins) "不会" else "会", result.reason)
        }
        CourseInteraction.TOPOLOGICAL -> {
            val a = x % 3
            val b = (a + 1) % 3
            val c = (a + 2) % 3
            val g = DependencyGraph(3, listOf(a to b, b to c))
            MiniPractice("$a → $b → $c，先输出谁？", listOf("0","1","2"),
                g.replay(emptyList()).ready.single().toString(), "先找没有前驱的点。")
        }
        CourseInteraction.SLIDING_WINDOW -> {
            val inputs = listOf("abcabcbb", "bbbbb", "pwwkew", "abba", "abcdef")
            val input = inputs[Math.floorMod(seed, inputs.size)]
            val answer = windowTrace(input).last().best
            MiniPractice("「$input」的最长无重复子串长度？", listOf(answer - 1, answer, answer + 1).map(Int::toString),
                answer.toString(), "重复时 left 移到上次出现位置的下一位，窗口内始终不重复。")
        }
        CourseInteraction.ZERO_ONE_KNAPSACK -> {
            val capacity = 1 + Math.floorMod(seed, 5)
            val answer = knapsackBest(knapsackItems, capacity)
            MiniPractice("物品 (重2/值3)、(重3/值4)、(重4/值5)，容量 $capacity 的最大价值？",
                listOf(answer, answer + 1, answer + 2).map(Int::toString), answer.toString(),
                "每个物品只能选一次，dp 取不选与选入的较大值。")
        }
        else -> null
    }
}
