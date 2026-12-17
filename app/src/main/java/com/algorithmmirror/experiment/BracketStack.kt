package com.algorithmmirror.experiment

internal enum class BracketAction(val line: Int) {
    START(1), PUSH(3), POP(6), EMPTY_STACK(4), MISMATCH(5),
}

internal enum class BracketResult(val label: String) {
    BALANCED("括号匹配"), EMPTY_STACK("空栈，无法匹配右括号"), MISMATCH("栈顶括号类型不匹配"), UNCLOSED("仍有未闭合的左括号"),
}

internal data class BracketFrame(
    val consumed: Int,
    val stack: List<Char>,
    val action: BracketAction,
    val result: BracketResult? = null,
)

internal const val bracketExample = "([])"
internal const val bracketEmptyStackExample = "]"

internal fun bracketTrace(input: String): List<BracketFrame> {
    val pairs = mapOf(')' to '(', ']' to '[', '}' to '{')
    require(input.all { it in pairs || it in pairs.values })
    var stack = emptyList<Char>()
    val frames = mutableListOf(BracketFrame(0, stack, BracketAction.START,
        BracketResult.BALANCED.takeIf { input.isEmpty() }))
    for ((index, char) in input.withIndex()) {
        val opening = pairs[char]
        val action = when {
            opening == null -> BracketAction.PUSH
            stack.isEmpty() -> BracketAction.EMPTY_STACK
            stack.last() != opening -> BracketAction.MISMATCH
            else -> BracketAction.POP
        }
        when (action) {
            BracketAction.PUSH -> stack = stack + char
            BracketAction.POP -> stack = stack.dropLast(1)
            else -> Unit
        }
        val result = when (action) {
            BracketAction.EMPTY_STACK -> BracketResult.EMPTY_STACK
            BracketAction.MISMATCH -> BracketResult.MISMATCH
            else -> if (index != input.lastIndex) null
                else if (stack.isEmpty()) BracketResult.BALANCED else BracketResult.UNCLOSED
        }
        frames += BracketFrame(index + 1, stack, action, result)
        if (result != null) break
    }
    return frames
}

internal val bracketCode = listOf(
    "stack = []",
    "for ch in input:",
    "  if opening(ch): push(ch)",
    "  else if stack.empty(): reject",
    "  else if top() != pair[ch]: reject",
    "  else: pop()",
    "return stack.empty()",
)
