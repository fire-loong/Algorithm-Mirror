package com.algorithmmirror.experiment

internal data class CourseAttempt(
    val version: Int,
    val explored: Set<String> = emptySet(),
    val operation: String? = null,
    val answer: String? = null,
    val traceStep: Int = 0,
) {
    fun canAnswer(lesson: CourseLesson): Boolean = lesson.interaction.requiredOperations.all { it.id in explored }

    fun completed(lesson: CourseLesson): Boolean = canAnswer(lesson) && answer == lesson.answerId

    fun run(lesson: CourseLesson, choice: String): CourseAttempt {
        require(lesson.interaction.operations.any { it.id == choice })
        return copy(explored = explored + choice, operation = choice)
    }

    fun answer(lesson: CourseLesson, choice: String): CourseAttempt {
        require(canAnswer(lesson) && lesson.check.options.any { it.id == choice })
        return copy(answer = choice)
    }

    fun selectScenario(lesson: CourseLesson, choice: String): CourseAttempt {
        require(lesson.interaction.isTrace && lesson.interaction.operations.any { it.id == choice })
        return copy(operation = choice, traceStep = 0)
    }

    fun moveThrough(lesson: CourseLesson, choice: String, step: Int, lastStep: Int): CourseAttempt {
        require(lastStep > 0)
        val next = step.coerceIn(0, lastStep)
        return selectScenario(lesson, choice).copy(
            traceStep = next,
            explored = if (next == lastStep) explored + choice else explored,
        )
    }

    fun checked(lesson: CourseLesson): CourseAttempt {
        if (version != lesson.version) return CourseAttempt(lesson.version)
        val valid = lesson.interaction.operations.map { it.id }.toSet()
        val selected = operation?.takeIf { it in valid && (lesson.interaction.isTrace || it in explored) }
        return copy(
            explored = explored.intersect(valid),
            operation = selected,
            answer = answer?.takeIf { canAnswer(lesson) && lesson.check.options.any { option -> option.id == it } },
            traceStep = if (lesson.interaction.isTrace && selected != null) traceStep.coerceAtLeast(0) else 0,
        )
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
