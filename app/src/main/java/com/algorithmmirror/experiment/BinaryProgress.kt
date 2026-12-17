package com.algorithmmirror.experiment

internal data class BinaryProgress(
    val inTraining: Boolean = false,
    val example: BinaryExample = BinaryExample.TYPICAL,
    val condition: LoopCondition = LoopCondition.INCLUSIVE,
    val replay: Replay = Replay(),
    val testedCondition: LoopCondition? = null,
    val answers: Map<String, String> = emptyMap(),
)

internal fun restoreBinaryReplay(
    trace: BinaryTrace, step: Int, selections: List<Pair<Int, Prediction>>,
): Replay {
    val attempts = selections.mapNotNull { (position, selection) ->
        trace.frames.getOrNull(position)?.correctPrediction?.let { expected ->
            PredictionAttempt(position, selection, expected)
        }
    }
    return Replay(step.coerceIn(trace.frames.indices), attempts)
}
