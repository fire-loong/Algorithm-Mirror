package com.algorithmmirror.experiment

internal data class CourseAttempt(
    val version: Int,
    val explored: Set<String> = emptySet(),
    val operation: String? = null,
    val answer: String? = null,
    val traceStep: Int = 0,
    val heapInput: Int = -1,
    val prediction: Int? = null,
    val variant: Int? = null,
    val firstNode: Int = 3,
    val secondNode: Int = 4,
    val taps: List<Int> = emptyList(),
    val evidence: Evidence = Evidence(),
    val practiceSeed: Int = 0,
    val practiceSolved: Int = 0,
    val practiceStep: Int = 0,
) {
    fun canAnswer(lesson: CourseLesson): Boolean = lesson.interaction.requiredOperations.all { it.id in explored }

    fun completed(lesson: CourseLesson): Boolean = canAnswer(lesson) && answer == lesson.answerId

    fun progress(lesson: CourseLesson): Float {
        if (version != lesson.version) return 0f
        val required = lesson.interaction.requiredOperations
        val done = required.count { it.id in explored } + if (completed(lesson)) 1 else 0
        return done.toFloat() / (required.size + 1).coerceAtLeast(1)
    }

    fun run(lesson: CourseLesson, choice: String): CourseAttempt {
        require(lesson.interaction.operations.any { it.id == choice })
        return copy(explored = explored + choice, operation = choice)
    }

    fun answer(lesson: CourseLesson, choice: String): CourseAttempt {
        require(canAnswer(lesson) && lesson.check.options.any { it.id == choice })
        return copy(answer = choice,
            evidence = if (choice == lesson.answerId) evidence.solved(Difficulty.CHECK) else evidence.miss(Difficulty.CHECK),
            variant = if (choice == lesson.answerId) variant else null)
    }

    fun selectScenario(lesson: CourseLesson, choice: String): CourseAttempt {
        require(lesson.interaction.isTrace && lesson.interaction.operations.any { it.id == choice })
        return copy(operation = choice, traceStep = 0, prediction = null, taps = emptyList())
    }

    fun moveThrough(lesson: CourseLesson, choice: String, step: Int, lastStep: Int): CourseAttempt {
        require(lastStep > 0)
        val next = step.coerceIn(0, lastStep)
        return selectScenario(lesson, choice).copy(
            traceStep = next,
            prediction = prediction.takeIf { !lesson.interaction.connectivity && choice == operation && next > 0 },
            explored = if (next == lastStep) explored + choice else explored,
        )
    }

    fun links(lesson: CourseLesson): ConnectivityTrace {
        val scenario = operation ?: lesson.interaction.operations.first().id
        return when (lesson.interaction) {
            CourseInteraction.UNION_FIND -> unionTrace(scenario, firstNode, secondNode)
            CourseInteraction.KRUSKAL -> spanningLesson(scenario)
            else -> error("非连通性课程")
        }
    }

    fun decide(lesson: CourseLesson, join: Boolean): CourseAttempt {
        val choice = operation ?: lesson.interaction.operations.first().id
        val frames = links(lesson).frames
        val expected = checkNotNull(frames[traceStep].question).joins
        val issue = if (lesson.interaction == CourseInteraction.KRUSKAL) Difficulty.CYCLE else Difficulty.UNION
        return if (expected == join) moveThrough(lesson, choice, traceStep + 1, frames.lastIndex)
            .copy(evidence = evidence.solved(issue))
        else copy(operation = choice, prediction = if (join) 1 else 0, evidence = evidence.miss(issue))
    }

    fun checked(lesson: CourseLesson): CourseAttempt {
        if (version != lesson.version) return CourseAttempt(lesson.version)
        val valid = lesson.interaction.operations.map { it.id }.toSet()
        val selected = operation?.takeIf { it in valid && (lesson.interaction.isTrace || it in explored) }
        val restored = copy(
            firstNode = firstNode.takeIf { it in 0..4 } ?: 3,
            secondNode = secondNode.takeIf { it in 0..4 } ?: 4,
            explored = explored.intersect(valid),
            operation = selected,
            heapInput = heapInput.takeIf { it in heapInputs } ?: -1,
            prediction = prediction?.takeIf { selected == "extract" && it in 1..2 },
            variant = variant?.takeIf { lesson.interaction == CourseInteraction.MIN_HEAP && completed(lesson) && it in 1..2 },
            answer = answer?.takeIf { canAnswer(lesson) && lesson.check.options.any { option -> option.id == it } },
            traceStep = if (lesson.interaction.isTrace && selected != null) traceStep.coerceAtLeast(0) else 0,
            practiceSeed = practiceSeed.coerceIn(0, 9999),
            practiceSolved = practiceSolved.coerceIn(0, 9999),
            practiceStep = practiceStep.coerceIn(0, 9999),
        )
        if (lesson.interaction == CourseInteraction.TOPOLOGICAL) {
            val graph = dependencyCases[selected]
            val validTaps = if (graph != null && taps.size <= graph.n + graph.edges.size &&
                runCatching { graph.replay(taps) }.isSuccess) taps else emptyList()
            return restored.copy(taps = validTaps, traceStep = validTaps.size)
        }
        if (!lesson.interaction.connectivity) return restored.copy(taps = emptyList())
        val frames = restored.links(lesson).frames
        val step = restored.traceStep.coerceIn(frames.indices)
        return restored.copy(traceStep = step, prediction = prediction?.takeIf {
            it in 0..1 && frames[step].question != null
        })
    }
}

internal data class CourseProgress(
    val lastLessonId: String? = null,
    val attempts: Map<String, CourseAttempt> = emptyMap(),
) {
    fun attempt(lesson: CourseLesson): CourseAttempt = attempts[lesson.id] ?: CourseAttempt(lesson.version)

    fun update(lesson: CourseLesson, attempt: CourseAttempt = attempt(lesson)): CourseProgress =
        CourseProgress(lesson.id, attempts + (lesson.id to attempt))

    fun continueWith(lessons: List<CourseLesson>): CourseLesson {
        val recent = lessons.firstOrNull { it.id == lastLessonId }
        return recent?.takeUnless { attempt(it).completed(it) }
            ?: nextPractice(lessons)
            ?: recent ?: lessons.first()
    }

    fun nextPractice(lessons: List<CourseLesson>): CourseLesson? =
        lessons.firstOrNull { !attempt(it).completed(it) }
}
