package com.algorithmmirror.experiment

internal data class LessonTreeNode(
    val id: Int,
    val value: Int,
    val left: LessonTreeNode? = null,
    val right: LessonTreeNode? = null,
)

internal enum class TreeOrder(val label: String, val visitLine: Int) {
    PREORDER("前序", 3), INORDER("中序", 5), POSTORDER("后序", 7),
}

internal enum class TreeAction(val line: Int) {
    START(1), EMPTY(1), ENTER(2), LEFT(4), RIGHT(6), VISIT(3), RETURN(8), FINISH(8),
}

internal data class TreeFrame(
    val action: TreeAction,
    val node: LessonTreeNode?,
    val stack: List<Int>,
    val visited: List<Int>,
    val codeLine: Int,
)

internal val treeExample = LessonTreeNode(
    id = 0, value = 8,
    left = LessonTreeNode(1, 4, LessonTreeNode(3, 1), LessonTreeNode(4, 6)),
    right = LessonTreeNode(2, 4),
)

internal fun treeTrace(root: LessonTreeNode?, order: TreeOrder): List<TreeFrame> {
    val ids = mutableSetOf<Int>()
    val stack = mutableListOf<Int>()
    val visited = mutableListOf<Int>()
    val frames = mutableListOf<TreeFrame>()
    fun record(action: TreeAction, node: LessonTreeNode? = null) {
        val line = if (action == TreeAction.VISIT) order.visitLine else action.line
        frames += TreeFrame(action, node, stack.toList(), visited.toList(), line)
    }

    fun walk(node: LessonTreeNode) {
        require(ids.size < 8 && ids.add(node.id))
        stack += node.id
        record(TreeAction.ENTER, node)
        fun emit(phase: TreeOrder) {
            if (order == phase) {
                visited += node.id
                record(TreeAction.VISIT, node)
            }
        }
        emit(TreeOrder.PREORDER)
        record(TreeAction.LEFT, node)
        node.left?.let(::walk)
        emit(TreeOrder.INORDER)
        record(TreeAction.RIGHT, node)
        node.right?.let(::walk)
        emit(TreeOrder.POSTORDER)
        stack.removeAt(stack.lastIndex)
        record(TreeAction.RETURN, node)
    }

    record(TreeAction.START)
    if (root == null) {
        record(TreeAction.EMPTY)
    } else {
        walk(root)
        record(TreeAction.FINISH)
    }
    return frames
}

internal fun treeCode(order: TreeOrder) = listOf(
    "walk(node): if node == null: return",
    "  enter recursive call",
    if (order == TreeOrder.PREORDER) "  visit(node)" else "  // no visit before left",
    "  walk(node.left)",
    if (order == TreeOrder.INORDER) "  visit(node)" else "  // no visit between children",
    "  walk(node.right)",
    if (order == TreeOrder.POSTORDER) "  visit(node)" else "  // no visit after right",
    "  return to caller",
)

internal fun traversalLabel(id: Int): String = ('A' + id).toString()
