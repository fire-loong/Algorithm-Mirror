package com.algorithmmirror.experiment

internal enum class TriePhase { BUILD, QUERY }

internal enum class TrieQueryKind(val label: String) {
    SEARCH("search"), STARTS_WITH("startsWith"),
}

internal enum class TrieAction(val line: Int) {
    START(1), CREATE(3), VISIT(4), MARK(5),
    QUERY_START(6), MISS(8), STEP(9),
    SEARCH_RESULT(10), PREFIX_RESULT(10), FINISH(10),
}

internal data class TrieNode(
    val id: Int,
    val parent: Int?,
    val char: Char?,
    val depth: Int,
    val terminal: Boolean,
)

internal data class TrieQuery(val kind: TrieQueryKind, val value: String) {
    val label get() = kind.label
}

internal data class TrieFrame(
    val action: TrieAction,
    val phase: TriePhase,
    val nodes: List<TrieNode>,
    val path: List<Int>,
    val word: String,
    val queryKind: TrieQueryKind? = null,
    val result: Boolean? = null,
    val missing: Char? = null,
    val note: String = "",
)

internal val trieCode = listOf(
    "root = new Node(); node = root",
    "for ch in word:  # 插入",
    "  if ch not in node.children: node.children[ch] = new Node()",
    "  node = node.children[ch]",
    "node.terminal = true",
    "# 查询：node = root；空串不插入",
    "for ch in word:",
    "  if ch not in node.children: return false",
    "  node = node.children[ch]",
    "return node.terminal  # startsWith 走完即 true",
)

internal data class TrieCase(val words: List<String>, val queries: List<TrieQuery>)

/**
 * 空串不参与插入；search("") 恒为 false；startsWith("") 视为空前缀，恒为 true。
 */
internal fun trieCase(scenario: String): TrieCase = when (scenario) {
    "sample" -> TrieCase(
        listOf("cat", "car", "card"),
        listOf(
            TrieQuery(TrieQueryKind.SEARCH, "car"), TrieQuery(TrieQueryKind.STARTS_WITH, "ca"),
            TrieQuery(TrieQueryKind.SEARCH, "ca"), TrieQuery(TrieQueryKind.SEARCH, "dog"),
            TrieQuery(TrieQueryKind.STARTS_WITH, "dog"),
        ),
    )
    "prefixWord" -> TrieCase(
        listOf("do", "door"),
        listOf(
            TrieQuery(TrieQueryKind.SEARCH, "do"), TrieQuery(TrieQueryKind.STARTS_WITH, "do"),
            TrieQuery(TrieQueryKind.SEARCH, "doo"), TrieQuery(TrieQueryKind.SEARCH, "door"),
        ),
    )
    "duplicate" -> TrieCase(
        listOf("a", "a", "ab"),
        listOf(
            TrieQuery(TrieQueryKind.SEARCH, "a"), TrieQuery(TrieQueryKind.SEARCH, "ab"),
            TrieQuery(TrieQueryKind.SEARCH, "b"),
        ),
    )
    "empty" -> TrieCase(
        listOf("", "a"),
        listOf(
            TrieQuery(TrieQueryKind.SEARCH, ""), TrieQuery(TrieQueryKind.STARTS_WITH, ""),
            TrieQuery(TrieQueryKind.SEARCH, "a"),
        ),
    )
    "missing" -> TrieCase(
        listOf("abc"),
        listOf(
            TrieQuery(TrieQueryKind.SEARCH, "ab"), TrieQuery(TrieQueryKind.SEARCH, "abcd"),
            TrieQuery(TrieQueryKind.STARTS_WITH, "ab"),
        ),
    )
    "single" -> TrieCase(
        listOf("a"),
        listOf(
            TrieQuery(TrieQueryKind.SEARCH, "a"), TrieQuery(TrieQueryKind.STARTS_WITH, "a"),
            TrieQuery(TrieQueryKind.SEARCH, "b"),
        ),
    )
    "branch" -> TrieCase(
        listOf("ab", "ac", "ad"),
        listOf(
            TrieQuery(TrieQueryKind.STARTS_WITH, "a"), TrieQuery(TrieQueryKind.SEARCH, "a"),
            TrieQuery(TrieQueryKind.SEARCH, "ac"),
        ),
    )
    else -> error("未知 Trie 场景")
}

/** 步骤练习的两种固定 seed 变式：共享前缀分支与「词是另一个词的前缀」。 */
internal fun trieScenario(seed: Int): String =
    if (Math.floorMod(seed, 2) == 0) "sample" else "prefixWord"

/**
 * 单一路径的 Trie 轨迹：先逐词插入（复用已有边、必要时新建、最后标终止），
 * 再对查询逐字符走边；缺边立即返回 false，走完由终止标记决定 search 结果。
 */
internal fun trieTrace(words: List<String>, queries: List<TrieQuery>): List<TrieFrame> {
    require(words.size <= 6 && words.all { it.length <= 6 } && queries.size <= 8)
    val nodes = mutableListOf(TrieNode(0, null, null, 0, false))
    val children = HashMap<Pair<Int, Char>, Int>()
    val frames = mutableListOf<TrieFrame>()
    fun record(
        action: TrieAction,
        phase: TriePhase,
        path: List<Int>,
        word: String,
        queryKind: TrieQueryKind? = null,
        result: Boolean? = null,
        missing: Char? = null,
        note: String = "",
    ) {
        frames += TrieFrame(action, phase, nodes.toList(), path.toList(), word, queryKind, result, missing, note)
    }
    record(TrieAction.START, TriePhase.BUILD, listOf(0), "", note = "根节点，不含字符")

    words.filter { it.isNotEmpty() }.forEach { word ->
        var node = 0
        val path = mutableListOf(0)
        word.forEach { char ->
            val existing = children[node to char]
            if (existing == null) {
                val id = nodes.size
                nodes += TrieNode(id, node, char, nodes[node].depth + 1, false)
                children[node to char] = id
                node = id
                path += id
                record(TrieAction.CREATE, TriePhase.BUILD, path, word, note = "新建边 '$char'")
            } else {
                node = existing
                path += node
                record(TrieAction.VISIT, TriePhase.BUILD, path, word, note = "复用已有边 '$char'")
            }
        }
        val already = nodes[node].terminal
        nodes[node] = nodes[node].copy(terminal = true)
        record(
            TrieAction.MARK, TriePhase.BUILD, path, word,
            note = if (already) "重复插入：终止标记已存在" else "标记 \"$word\" 的结尾",
        )
    }

    queries.forEach { query ->
        val path = mutableListOf(0)
        record(
            TrieAction.QUERY_START, TriePhase.QUERY, path, query.value, query.kind,
            note = "${query.label}(\"${query.value}\")",
        )
        var node = 0
        var found = true
        for (char in query.value) {
            val child = children[node to char]
            if (child == null) {
                found = false
                record(
                    TrieAction.MISS, TriePhase.QUERY, path, query.value, query.kind,
                    missing = char, note = "缺少边 '$char'",
                )
                break
            }
            node = child
            path += node
            record(
                TrieAction.STEP, TriePhase.QUERY, path, query.value, query.kind,
                note = "沿边 '$char' 走到深度 ${nodes[node].depth}",
            )
        }
        val result = if (!found) false else when (query.kind) {
            TrieQueryKind.SEARCH -> query.value.isNotEmpty() && nodes[node].terminal
            TrieQueryKind.STARTS_WITH -> true
        }
        val suffix = if (query.kind == TrieQueryKind.SEARCH && found && query.value.isNotEmpty() &&
            !nodes[node].terminal
        ) "：路径存在，但不是完整单词" else ""
        record(
            if (query.kind == TrieQueryKind.SEARCH) TrieAction.SEARCH_RESULT else TrieAction.PREFIX_RESULT,
            TriePhase.QUERY, path, query.value, query.kind, result = result,
            note = (if (result) "返回 true" else "返回 false") + suffix,
        )
    }
    record(TrieAction.FINISH, TriePhase.QUERY, listOf(0), "", note = "查询结束")
    return frames.toList()
}

/** 独立朴素集合参考：search 要求完整单词，startsWith 只要求存在该前缀。 */
internal fun naiveSearch(words: List<String>, word: String): Boolean =
    word.isNotEmpty() && words.any { it == word }

internal fun naiveStartsWith(words: List<String>, prefix: String): Boolean =
    prefix.isEmpty() || words.any { it.isNotEmpty() && it.startsWith(prefix) }
