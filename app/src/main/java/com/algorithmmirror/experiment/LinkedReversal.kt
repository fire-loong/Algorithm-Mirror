package com.algorithmmirror.experiment

internal val linkedReversalExample = listOf(2, 5, 8, 11)

internal enum class LinkAction(val line: Int, val explanation: String) {
    INITIALIZE(1, "previous 为空，current 指向原链表头。"),
    CHECK(2, "检查 current 是否仍指向一个节点。"),
    SAVE_NEXT(3, "检查下一条连线。选中 previous 指向的节点，或选择空指针。"),
    REWIRE(4, "将当前节点的 next 改为 previous。"),
    ADVANCE_PREVIOUS(5, "previous 向前移动到当前节点。"),
    ADVANCE_CURRENT(6, "将 current 移到下一处候选节点。"),
    FINISH(8, "遍历结束，从 previous 出发读取结果链表。"),
}

internal data class LinkFrame(
    val action: LinkAction,
    val links: List<Int?>,
    val previous: Int?,
    val current: Int?,
    val next: Int?,
) {
    val resultOrder: List<Int> get() = reachable(previous)
    val lost: Set<Int> get() {
        val accessible = (reachable(previous) + reachable(current) + reachable(next)).toSet()
        return links.indices.filterNot { it in accessible }.toSet()
    }

    fun acceptsLink(target: Int?): Boolean = action == LinkAction.SAVE_NEXT && previous == target

    private fun reachable(head: Int?): List<Int> {
        val nodes = linkedSetOf<Int>()
        var node = head
        while (node != null && nodes.add(node)) {
            node = links[node]
        }
        return nodes.toList()
    }
}

internal fun reversalTrace(size: Int, preserveNext: Boolean): List<LinkFrame> {
    require(size in 0..16) { "链表实验支持 0 至 16 个节点" }
    val links = MutableList<Int?>(size) { index -> (index + 1).takeIf { it < size } }
    var previous: Int? = null
    var current: Int? = links.indices.firstOrNull()
    var next: Int? = null

    return buildList {
        fun step(action: LinkAction) = add(LinkFrame(action, links.toList(), previous, current, next))

        step(LinkAction.INITIALIZE)
        while (true) {
            step(LinkAction.CHECK)
            val node = current ?: break
            next = if (preserveNext) links[node] else null
            step(LinkAction.SAVE_NEXT)
            links[node] = previous
            step(LinkAction.REWIRE)
            previous = node
            step(LinkAction.ADVANCE_PREVIOUS)
            current = if (preserveNext) next else links[node]
            step(LinkAction.ADVANCE_CURRENT)
            next = null
        }
        step(LinkAction.FINISH)
    }
}

internal fun reversalCode(preserveNext: Boolean): List<String> = listOf(
    "Node* previous = nullptr, *current = head;",
    "while (current != nullptr) {",
    if (preserveNext) "    Node* next = current->next;" else "    Node* next = nullptr;",
    "    current->next = previous;",
    "    previous = current;",
    if (preserveNext) "    current = next;" else "    current = current->next;",
    "}",
    "return previous;",
)
