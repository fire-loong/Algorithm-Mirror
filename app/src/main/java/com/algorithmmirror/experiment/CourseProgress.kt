package com.algorithmmirror.experiment

internal data class CourseAttempt(
    val version: Int,
    val explored: Set<String> = emptySet(),
    val operation: String? = null,
    val answer: String? = null,
) {
    fun canAnswer(lesson: CourseLesson): Boolean = lesson.interaction.operations.all { it.id in explored }

    fun completed(lesson: CourseLesson): Boolean = canAnswer(lesson) && answer == lesson.answerId

    fun run(lesson: CourseLesson, choice: String): CourseAttempt {
        require(lesson.interaction.operations.any { it.id == choice })
        return copy(explored = explored + choice, operation = choice)
    }

    fun answer(lesson: CourseLesson, choice: String): CourseAttempt {
        require(canAnswer(lesson) && lesson.check.options.any { it.id == choice })
        return copy(answer = choice)
    }

    fun checked(lesson: CourseLesson): CourseAttempt {
        if (version != lesson.version) return CourseAttempt(lesson.version)
        val valid = lesson.interaction.operations.map { it.id }.toSet()
        return copy(
            explored = explored.intersect(valid),
            operation = operation?.takeIf { it in explored && it in valid },
            answer = answer?.takeIf { canAnswer(lesson) && lesson.check.options.any { option -> option.id == it } },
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
            ?: lessons.firstOrNull { !attempt(it).completed(it) }
            ?: recent ?: lessons.first()
    }

    fun today(lessons: List<CourseLesson>, localDay: Int): CourseLesson =
        lessons.firstOrNull { !attempt(it).completed(it) } ?: lessons[localDay.mod(lessons.size)]
}
