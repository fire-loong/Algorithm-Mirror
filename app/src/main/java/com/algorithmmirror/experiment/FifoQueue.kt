package com.algorithmmirror.experiment

internal sealed interface QueueOperation {
    data class Enqueue(val value: String) : QueueOperation
    data object Dequeue : QueueOperation
}

internal enum class FifoAction(val line: Int) { START(1), ENQUEUE(2), DEQUEUE(4), EMPTY(3) }

internal data class FifoFrame(
    val queue: List<String>,
    val removed: List<String>,
    val action: FifoAction,
    val value: String? = null,
)

// Visit A, discover B and C. Visiting B discovers D while C is still waiting.
internal val fifoBfsExample = listOf(
    QueueOperation.Enqueue("A"), QueueOperation.Dequeue,
    QueueOperation.Enqueue("B"), QueueOperation.Enqueue("C"), QueueOperation.Dequeue,
    QueueOperation.Enqueue("D"), QueueOperation.Dequeue, QueueOperation.Dequeue,
)
internal val fifoEmptyExample = listOf(QueueOperation.Dequeue)

internal fun fifoTrace(operations: List<QueueOperation>): List<FifoFrame> = buildList {
    add(FifoFrame(emptyList(), emptyList(), FifoAction.START))
    for (operation in operations) {
        val frame = last()
        val head = frame.queue.firstOrNull()
        add(when (operation) {
            is QueueOperation.Enqueue -> FifoFrame(frame.queue + operation.value, frame.removed, FifoAction.ENQUEUE, operation.value)
            QueueOperation.Dequeue -> if (head == null) {
                FifoFrame(frame.queue, frame.removed, FifoAction.EMPTY)
            } else {
                FifoFrame(frame.queue.drop(1), frame.removed + head, FifoAction.DEQUEUE, head)
            }
        })
    }
}

internal val fifoCode = listOf(
    "queue = []",
    "enqueue(x): add_last(x)",
    "dequeue(): if empty: return none",
    "           return remove_first()",
)
