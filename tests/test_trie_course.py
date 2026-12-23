import json
import unittest
from pathlib import Path


def load_lessons():
    pack = json.loads((Path(__file__).resolve().parents[1] / "shared/course-lessons.json")
                      .read_text(encoding="utf8"))
    return pack["lessons"]


def naive_search(words, word):
    return bool(word) and word in words


def naive_starts_with(words, prefix):
    return prefix == "" or any(word.startswith(prefix) for word in words if word)


def all_word_lists(pool, length):
    if length == 0:
        yield []
        return
    for prefix in all_word_lists(pool, length - 1):
        for word in pool:
            yield prefix + [word]


class TrieCourseTest(unittest.TestCase):
    def test_lesson_asset_and_answer(self):
        lessons = {item["id"]: item for item in load_lessons()}
        self.assertEqual(len(lessons), 28)
        lesson = lessons["trie-prefix-tree"]
        self.assertEqual((lesson["category"], lesson["interactionType"]), ("STRING", "TRIE_LOOKUP"))
        self.assertEqual(lesson["prerequisiteIds"], ["tree-orders", "kmp-string-match"])
        self.assertEqual(lesson["version"], 1)
        self.assertEqual(lesson["reviewStatus"], "reviewed")
        self.assertTrue(lesson["source"].startswith("算法镜原创"))
        self.assertTrue(lesson["license"] and lesson["check"]["basis"])
        self.assertIn("false / true", {option["id"] for option in lesson["check"]["options"]})

    def test_named_scenarios(self):
        sample = ["cat", "car", "card"]
        self.assertTrue(naive_search(sample, "car"))
        self.assertFalse(naive_search(sample, "ca"))
        self.assertTrue(naive_starts_with(sample, "ca"))
        self.assertFalse(naive_starts_with(sample, "dog"))
        prefix_word = ["do", "door"]
        self.assertTrue(naive_search(prefix_word, "do"))
        self.assertTrue(naive_starts_with(prefix_word, "do"))
        self.assertFalse(naive_search(prefix_word, "doo"))
        self.assertEqual(naive_search(["", "a"], ""), False)
        self.assertEqual(naive_starts_with(["", "a"], ""), True)

    def test_exhaustive_short_alphabet(self):
        pool = ["", "a", "b", "aa", "ab", "ba", "bb"]
        for length in range(4):
            for words in all_word_lists(pool, length):
                for word in pool:
                    self.assertEqual(naive_search(words, word), bool(word) and word in words)
                for prefix in pool:
                    self.assertEqual(naive_starts_with(words, prefix),
                                     prefix == "" or any(w.startswith(prefix) for w in words if w))

    def test_duplicates_do_not_change_membership(self):
        self.assertTrue(naive_search(["a", "a", "ab"], "a"))
        self.assertTrue(naive_search(["a", "a", "ab"], "ab"))
        self.assertFalse(naive_search(["a", "a", "ab"], "b"))

    def test_dependencies_remain_acyclic(self):
        lessons = load_lessons()
        graph = {item["id"]: item.get("prerequisiteIds", []) for item in lessons}
        self.assertEqual(len(graph), len(lessons))
        for node, deps in graph.items():
            for dep in deps:
                self.assertIn(dep, graph, node)
                self.assertNotEqual(dep, node, node)
        order, ready = [], {node for node, deps in graph.items() if not deps}
        while ready:
            node = sorted(ready)[0]
            ready.discard(node)
            order.append(node)
            for other, deps in graph.items():
                if other not in order and all(dep in order for dep in deps):
                    ready.add(other)
        self.assertEqual(len(order), len(graph), "先修关系存在循环")


if __name__ == "__main__":
    unittest.main()
