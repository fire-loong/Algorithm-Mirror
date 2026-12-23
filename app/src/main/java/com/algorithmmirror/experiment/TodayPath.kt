package com.algorithmmirror.experiment

internal enum class PathKind(val label: String) {
    REVIEW("到期复习"), RETRY("没掌握"), FIX("错因修正"),
    PRACTICE("继续练习"), CONTINUE("继续学习"), READY("先修就绪"),
}

/** 路径任务入口：复习进复习页，错因与手动继续练习优先进步骤练习，其余进课程主例。 */
internal enum class PathEntry { REVIEW, PRACTICE, LESSON }

internal fun pathEntry(task: PathTask, due: Boolean): PathEntry = when {
    task.kind == PathKind.REVIEW && due -> PathEntry.REVIEW
    task.kind == PathKind.FIX || task.kind == PathKind.PRACTICE -> PathEntry.PRACTICE
    else -> PathEntry.LESSON
}

internal data class PathTask(val lesson: CourseLesson, val kind: PathKind, val reason: String) {
    val id get() = lesson.id
}

internal data class TodayPath(
    val day: Int,
    val tasks: List<PathTask>,
    val current: Int = 0,
    val paused: Boolean = false,
    val skipped: Set<String> = emptySet(),
    val blockedNote: String? = null,
) {
    val minutes get() = tasks.sumOf { it.lesson.estimatedMinutes }

    fun pending(done: Set<String>): List<PathTask> =
        tasks.filter { it.lesson.id !in done && it.lesson.id !in skipped }

    /** 暂停期间没有可推进任务：不能继续，也不能跳过；恢复后按原顺序接着走。 */
    fun next(done: Set<String>): PathTask? = if (paused) null else pending(done).firstOrNull()

    /** 顶部进度：已完成与已跳过都计入，保证跳过状态与进度一致。 */
    fun finishedCount(done: Set<String>): Int = tasks.count { it.id in done || it.id in skipped }

    fun indexOf(task: PathTask): Int = tasks.indexOfFirst { it.lesson.id == task.lesson.id }

    fun skip(done: Set<String>): TodayPath {
        val task = next(done) ?: return this
        return copy(skipped = skipped + task.lesson.id, current = (indexOf(task) + 1).coerceAtMost(tasks.size))
    }

    fun togglePause(): TodayPath = copy(paused = !paused)

    fun state(): PathState = PathState(day, tasks.map { it.lesson.id }, current, paused, skipped)
}

internal data class PathState(
    val day: Int,
    val ids: List<String>,
    val current: Int,
    val paused: Boolean,
    val skipped: Set<String>,
)

internal fun restoreTodayPath(base: TodayPath, state: PathState?): TodayPath {
    if (state == null || state.day != base.day || state.ids != base.tasks.map { it.lesson.id }) return base
    return base.copy(
        current = state.current.coerceIn(0, base.tasks.size),
        paused = state.paused,
        skipped = state.skipped,
    )
}

/** 校验稳定课程 ID 先修关系：引用存在、无自环、无循环。返回人类可读的问题列表。 */
internal fun dependencyProblems(lessons: List<CourseLesson>): List<String> {
    val byId = lessons.associateBy { it.id }
    val problems = mutableListOf<String>()
    lessons.forEach { lesson ->
        lesson.prerequisiteIds.forEach { dep ->
            when {
                dep == lesson.id -> problems += "${lesson.id} 的先修指向自身"
                dep !in byId -> problems += "${lesson.id} 引用了不存在的先修 $dep"
            }
        }
    }
    val visiting = mutableSetOf<String>()
    val visited = mutableSetOf<String>()
    fun visit(id: String): Boolean {
        if (id in visiting) return false
        if (id in visited) return true
        visiting += id
        val ok = byId[id]?.prerequisiteIds.orEmpty().all { visit(it) }
        visiting -= id
        if (ok) visited += id
        return ok
    }
    lessons.forEach { lesson ->
        if (!visit(lesson.id)) problems += "${lesson.id} 的先修关系存在循环"
    }
    return problems
}

internal fun requireDependencies(lessons: List<CourseLesson>) {
    val problems = dependencyProblems(lessons)
    require(problems.isEmpty()) { problems.joinToString("；") }
}

/**
 * 生成 2–3 项今日路径：到期复习 → 手动没掌握 → 未解决错因 → 手动继续练习 → 已开始的课 → 先修就绪的新课。
 * 已掌握课程不进入路径；手动状态与错因任务也受先修阻塞约束；同一课只出现一次；没有建议开关时返回 null。
 */
internal fun buildTodayPath(
    lessons: List<CourseLesson>,
    progress: CourseProgress,
    review: ReviewProgress,
    today: Int,
    limit: Int = 3,
): TodayPath? {
    if (!review.suggestionsEnabled) return null
    val byId = lessons.associateBy { it.id }
    fun attempt(lesson: CourseLesson) = progress.attempt(lesson)
    fun mastered(lesson: CourseLesson) = skillState(lesson, progress, review, today) == SkillState.MASTERED
    fun ready(lesson: CourseLesson) = lesson.prerequisiteIds.all { dep ->
        byId[dep]?.let { attempt(it).completed(it) } == true
    }
    fun started(lesson: CourseLesson): Boolean {
        val record = attempt(lesson)
        return record.explored.isNotEmpty() || record.answer != null || record.operation != null ||
            record.practiceSeed > 0 || record.practiceSolved > 0
    }

    val tasks = mutableListOf<PathTask>()
    val picked = mutableSetOf<String>()
    fun add(lesson: CourseLesson, kind: PathKind, reason: String) {
        if (picked.add(lesson.id)) tasks += PathTask(lesson, kind, reason)
    }
    fun manual(lesson: CourseLesson) = attempt(lesson).evidence.manual
    fun eligible(lesson: CourseLesson) = !mastered(lesson) && ready(lesson)

    review.due(lessons, today).filterNot(::mastered).forEach { lesson ->
        add(lesson, PathKind.REVIEW, "到期复习：先独立回忆，再核对步骤。")
    }
    lessons.filter { manual(it) == SkillState.REVIEW && eligible(it) }.forEach { lesson ->
        add(lesson, PathKind.RETRY, "你标记了没掌握：先重走主例，再用换题练习核对。")
    }
    lessons.filter { lesson ->
        attempt(lesson).evidence.unresolved != null && eligible(lesson)
    }.sortedByDescending { lesson ->
        val evidence = attempt(lesson).evidence
        evidence.unresolved?.let { evidence.wrong[it] } ?: 0
    }.forEach { lesson ->
        val evidence = attempt(lesson).evidence
        val issue = checkNotNull(evidence.unresolved)
        add(lesson, PathKind.FIX, "${issue.label} ${evidence.wrong[issue] ?: 1} 次未纠正，先改写这一步。")
    }
    lessons.filter { manual(it) == SkillState.LEARNING && eligible(it) }.forEach { lesson ->
        add(lesson, PathKind.PRACTICE, "你标记了继续练习：优先进入轨迹步骤练习。")
    }
    lessons.filter { lesson ->
        started(lesson) && !attempt(lesson).completed(lesson) && !mastered(lesson) && ready(lesson)
    }.forEach { lesson ->
        val record = attempt(lesson)
        add(lesson, PathKind.CONTINUE,
            if (record.explored.isNotEmpty() || record.answer != null) "上次没走完，接着完成主例和检查。"
            else "做过换题练习，回到主例把步骤走完。")
    }
    lessons.filter { lesson ->
        !started(lesson) && !mastered(lesson) && ready(lesson)
    }.forEach { lesson ->
        add(lesson, PathKind.READY, "先修已就绪，按目录顺序学习下一项。")
    }

    val blocked = lessons.firstOrNull { lesson ->
        !attempt(lesson).completed(lesson) && !mastered(lesson) && !ready(lesson)
    }?.let { lesson ->
        val missing = lesson.prerequisiteIds.firstOrNull { dep ->
            byId[dep]?.let { !attempt(it).completed(it) } == true
        }
        missing?.let { dep -> "「${lesson.title}」需要先完成「${byId[dep]?.title ?: dep}」。" }
    }
    return TodayPath(today, tasks.take(limit), blockedNote = blocked)
}
