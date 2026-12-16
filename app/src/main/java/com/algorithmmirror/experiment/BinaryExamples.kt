package com.algorithmmirror.experiment

enum class BinaryExample(val label: String, val values: List<Int>, val target: Int) {
    TYPICAL("常规查找", listOf(2, 5, 8, 11, 14, 19, 23), 19),
    EMPTY("空数组", emptyList(), 5),
    SINGLE_HIT("单元素命中", listOf(5), 5),
    SINGLE_MISS("单元素未命中", listOf(5), 8),
    FIRST("首元素命中", listOf(2, 5, 8, 11), 2),
    LAST("尾元素命中", listOf(2, 5, 8, 11), 11),
    MISSING("目标不存在", listOf(2, 5, 8, 11), 7);

    fun trace(condition: LoopCondition): BinaryTrace = binarySearch(values, target, condition)
}

data class ExampleResult(val example: BinaryExample, val actual: Int) {
    val expected: Int get() = example.values.indexOf(example.target)
    val passed: Boolean get() = actual == expected
}

fun evaluateExamples(condition: LoopCondition): List<ExampleResult> =
    BinaryExample.entries.map { ExampleResult(it, it.trace(condition).result) }

data class ExampleRun(val condition: LoopCondition, val results: List<ExampleResult>)

data class PredictionAttempt(val step: Int, val selection: Prediction, val expected: Prediction) {
    val correct: Boolean get() = selection == expected
}

data class Replay(val step: Int = 0, val attempts: List<PredictionAttempt> = emptyList()) {
    fun jump(trace: BinaryTrace, destination: Int): Replay =
        copy(step = destination.coerceIn(trace.frames.indices))

    fun predict(trace: BinaryTrace, selection: Prediction): Replay {
        val expected = trace.frames[step].correctPrediction ?: return this
        val attempt = PredictionAttempt(step, selection, expected)
        return copy(attempts = attempts + attempt)
    }

    fun undo(): Replay = copy(attempts = attempts.dropLast(1))
}
