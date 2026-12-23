import json
import unittest
from pathlib import Path


def load_lessons():
    pack = json.loads((Path(__file__).resolve().parents[1] / "shared/course-lessons.json")
                      .read_text(encoding="utf8"))
    return pack["lessons"]


def brute_force(text, pattern):
    """独立朴素匹配：逐起点比较，空模式与超长模式返回空列表。"""
    if not pattern or len(pattern) > len(text):
        return []
    return [start for start in range(len(text) - len(pattern) + 1)
            if text[start:start + len(pattern)] == pattern]


def all_strings(alphabet, length):
    if length == 0:
        yield ""
        return
    for prefix in all_strings(alphabet, length - 1):
        for char in alphabet:
            yield prefix + char


class KmpCourseTest(unittest.TestCase):
    def test_lesson_asset_and_answer(self):
        lessons = {item["id"]: item for item in load_lessons()}
        self.assertEqual(len(lessons), 28)
        lesson = lessons["kmp-string-match"]
        self.assertEqual((lesson["category"], lesson["interactionType"]), ("STRING", "KMP_MATCH"))
        self.assertEqual(lesson["prerequisiteIds"], ["sliding-window-distinct", "prefix-range-sum"])
        self.assertEqual(lesson["version"], 1)
        self.assertEqual(lesson["reviewStatus"], "reviewed")
        self.assertTrue(lesson["source"].startswith("算法镜原创"))
        self.assertTrue(lesson["license"] and lesson["check"]["basis"])
        self.assertIn("0,2,4", {option["id"] for option in lesson["check"]["options"]})
        self.assertEqual(brute_force("abababab", "abab"), [0, 2, 4])

    def test_named_scenarios(self):
        self.assertEqual(brute_force("hello", "hello"), [0])
        self.assertEqual(brute_force("abcdef", "gh"), [])
        self.assertEqual(brute_force("a", "a"), [0])
        self.assertEqual(brute_force("aaaaa", "aa"), [0, 1, 2, 3])
        self.assertEqual(brute_force("aaaa", "aa"), [0, 1, 2])
        self.assertEqual(brute_force("ababac", "ababab"), [])
        self.assertEqual(brute_force("ab", "abcde"), [])
        self.assertEqual(brute_force("", "ab"), [])
        self.assertEqual(brute_force("abc", ""), [])

    def test_exhaustive_small_inputs(self):
        for text_length in range(5):
            for text in all_strings("ab", text_length):
                for pattern_length in range(4):
                    for pattern in all_strings("ab", pattern_length):
                        expected = brute_force(text, pattern)
                        # 与预期再次独立核对，避免只相信同一实现。
                        self.assertEqual(expected, [
                            start for start in range(len(text) - len(pattern) + 1)
                            if all(text[start + offset] == pattern[offset] for offset in range(len(pattern)))
                        ] if pattern and pattern_length <= text_length else [])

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
