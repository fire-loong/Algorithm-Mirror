package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrieCourseTest {
    private val pool = listOf("", "a", "b", "aa", "ab", "ba", "bb")

    private fun wordLists(length: Int): List<List<String>> =
        if (length == 0) listOf(emptyList())
        else wordLists(length - 1).flatMap { prefix -> pool.map { prefix + it } }

    private fun results(words: List<String>, kind: TrieQueryKind, queries: List<String>): List<Boolean> {
        val frames = trieTrace(words, queries.map { TrieQuery(kind, it) })
        val action = if (kind == TrieQueryKind.SEARCH) TrieAction.SEARCH_RESULT else TrieAction.PREFIX_RESULT
        return frames.filter { it.action == action }.map { checkNotNull(it.result) }
    }

    private fun pathOf(frame: TrieFrame, node: TrieNode): String {
        val chars = mutableListOf<Char>()
        var current: TrieNode? = node
        while (current != null) {
            current.char?.let { chars.add(0, it) }
            current = current.parent?.let { parent -> frame.nodes.first { it.id == parent } }
        }
        return chars.joinToString("")
    }

    @Test fun everyScenarioMatchesNaiveReference() {
        listOf("sample", "prefixWord", "duplicate", "empty", "missing", "single", "branch").forEach { scenario ->
            val case = trieCase(scenario)
            val frames = trieTrace(case.words, case.queries)
            val results = frames.filter { it.result != null }
            assertEquals(scenario, case.queries.size, results.size)
            case.queries.forEachIndexed { index, query ->
                val expected = when (query.kind) {
                    TrieQueryKind.SEARCH -> naiveSearch(case.words, query.value)
                    TrieQueryKind.STARTS_WITH -> naiveStartsWith(case.words, query.value)
                }
                assertEquals("$scenario ${query.label}(\"${query.value}\")", expected, results[index].result)
            }
            assertTrue(frames.all { it.action.line in 1..trieCode.size })
        }
        assertEquals("false / true", CourseInteraction.TRIE_LOOKUP.correctAnswer())
    }

    @Test fun exhaustiveShortAlphabetsAgreeWithNaiveSet() {
        val searchQueries = pool
        val prefixQueries = pool
        for (length in 0..3) {
            wordLists(length).forEach { words ->
                val search = results(words, TrieQueryKind.SEARCH, searchQueries)
                val prefix = results(words, TrieQueryKind.STARTS_WITH, prefixQueries)
                searchQueries.forEachIndexed { index, word ->
                    assertEquals("search $words/$word", naiveSearch(words, word), search[index])
                    assertEquals("独立集合参考 $words/$word", word.isNotEmpty() && words.contains(word), search[index])
                }
                prefixQueries.forEachIndexed { index, prefixValue ->
                    assertEquals("startsWith $words/$prefixValue",
                        naiveStartsWith(words, prefixValue), prefix[index])
                    assertEquals("独立集合参考 $words/$prefixValue",
                        prefixValue.isEmpty() || words.any { it.isNotEmpty() && it.startsWith(prefixValue) }, prefix[index])
                }
            }
        }
    }

    @Test fun nodesReuseSharedPrefixAndMarkTerminals() {
        val case = trieCase("sample")
        val frames = trieTrace(case.words, case.queries)
        val built = frames.last { it.action == TrieAction.MARK && it.word == "card" }
        assertEquals("cat / car / card 共用 c、a，共 6 个节点", 6, built.nodes.size)
        val byLabel = { word: String -> built.nodes.first { pathOf(built, it) == word } }
        assertTrue(byLabel("cat").terminal)
        assertTrue(byLabel("car").terminal)
        assertTrue(byLabel("card").terminal)
        assertFalse(byLabel("ca").terminal)
        assertFalse(byLabel("c").terminal)
        frames.forEach { frame ->
            frame.nodes.forEach { node ->
                if (node.id == 0) {
                    assertTrue(node.parent == null && node.char == null && node.depth == 0)
                } else {
                    assertTrue(node.parent!! < node.id)
                    assertTrue(node.char != null)
                    assertEquals(frame.nodes.first { it.id == node.parent }.depth + 1, node.depth)
                }
            }
            assertTrue(frame.path.first() == 0)
            frame.path.zipWithNext().forEach { (parent, child) ->
                assertEquals(parent, frame.nodes.first { it.id == child }.parent)
            }
        }
    }

    @Test fun duplicateInsertAndEmptyStringsStayExplicit() {
        val duplicate = trieTrace(trieCase("duplicate").words, trieCase("duplicate").queries)
        assertTrue(duplicate.any { it.note.contains("重复插入") })
        val marks = duplicate.filter { it.action == TrieAction.MARK && it.word == "a" }
        assertEquals(2, marks.size)
        assertEquals(marks.first().nodes.size, marks.last().nodes.size)

        val empty = trieCase("empty")
        val frames = trieTrace(empty.words, empty.queries)
        assertEquals("空串不插入，只建 a 的节点", 2, frames.last().nodes.size)
        val result = frames.filter { it.result != null }
        assertEquals(listOf(false, true, true), result.map { it.result })
        assertFalse(naiveSearch(empty.words, ""))
        assertTrue(naiveStartsWith(empty.words, ""))
    }

    @Test fun missingEdgeAndPrefixOnlyAreDistinguished() {
        val case = trieCase("missing")
        val frames = trieTrace(case.words, case.queries)
        val missing = frames.first { it.action == TrieAction.MISS }
        assertEquals('d', missing.missing)
        assertEquals(null, missing.result)
        val missingResult = frames.first { it.action == TrieAction.SEARCH_RESULT && it.word == "abcd" }
        assertEquals(false, missingResult.result)
        val prefixOnly = frames.first { it.action == TrieAction.SEARCH_RESULT && it.word == "ab" }
        assertEquals(false, prefixOnly.result)
        assertTrue(prefixOnly.note.contains("路径存在"))
        assertFalse(frames.any { it.phase == TriePhase.QUERY && it.word == "ab" && it.missing != null })
    }

    @Test fun stepPracticeHasTwoStableVariants() {
        val sample = stepPractice(CourseInteraction.TRIE_LOOKUP, 0)
        val prefixWord = stepPractice(CourseInteraction.TRIE_LOOKUP, 1)
        assertTrue(sample != prefixWord)
        listOf(sample, prefixWord).forEach { practice ->
            assertEquals(practice, stepPractice(CourseInteraction.TRIE_LOOKUP, practice.seed))
            assertTrue(practice.steps.any { it.question?.hint?.contains("终止标记") == true })
            practice.steps.forEach { step ->
                assertTrue(step.codeLine in 1..practice.code.size)
                step.question?.let { question ->
                    assertEquals(question.options.distinct(), question.options)
                    assertTrue(question.answer in question.options.indices)
                    assertTrue(question.hint.isNotBlank())
                }
            }
        }
        assertTrue(sample.steps.any { it.question?.prompt?.contains("缺少字符") == true })
        assertTrue(prefixWord.steps.any { it.question?.prompt?.contains("search(") == true })
        assertTrue(sample.steps.last().title.contains("查询"))
        assertTrue(prefixWord.steps.any { it.lines.any { line -> line.contains("do、door") } })
    }

    @Test fun visualsCoverTreeAndPathForEveryStep() {
        for (seed in 0..3) {
            val practice = stepPractice(CourseInteraction.TRIE_LOOKUP, seed)
            val visuals = practice.steps.indices.map {
                checkNotNull(practiceVisual(CourseInteraction.TRIE_LOOKUP, seed, it))
            }
            assertEquals(practice.steps.size, visuals.size)
            assertTrue(visuals.all { visual ->
                visual.hasVisual { it is TreeVisual } && visual.hasVisual { it is ArrayVisual }
            })
            assertTrue(visuals.map { it.describe() }.distinct().size >= 2)
        }
    }

    private fun PracticeVisual.hasVisual(predicate: (PracticeVisual) -> Boolean): Boolean =
        predicate(this) || (this is CompositeVisual && parts.any { it.hasVisual(predicate) })

    @Test fun attemptRestoreKeepsStepAndVersionMigrationResetsIt() {
        val lesson = CourseLesson(
            id = "trie", version = 1, title = "Trie", topic = CourseTopic.STRING, objective = "",
            prerequisites = emptyList(), estimatedMinutes = 3, explanation = "",
            interaction = CourseInteraction.TRIE_LOOKUP,
            check = CourseCheck("", listOf(TrainingChoice("x", "x"), TrainingChoice("y", "y")), ""),
            source = "", license = "", reviewStatus = "reviewed",
        )
        val stored = CourseAttempt(1, practiceSeed = 1, practiceStep = 4).checked(lesson)
        assertEquals(4, stored.practiceStep)
        assertEquals(stored, stored.checked(lesson))
        val migrated = stored.copy(version = 0).checked(lesson)
        assertEquals(0, migrated.practiceStep)
        assertEquals(0, migrated.practiceSolved)
    }
}
