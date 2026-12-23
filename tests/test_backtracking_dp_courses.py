import json
import unittest
from pathlib import Path


def load_lessons():
    pack = json.loads((Path(__file__).resolve().parents[1] / "shared/course-lessons.json")
                      .read_text(encoding="utf8"))
    return pack["lessons"]


def subsets_by_mask(values):
    return {tuple(value for index, value in enumerate(values) if mask & (1 << index))
            for mask in range(1 << len(values))}


def lcs_length(a, b):
    """独立对照：一维滚动数组，不复用课程填表与回溯逻辑。"""
    row = [0] * (len(b) + 1)
    for char_a in a:
        previous = 0
        for index, char_b in enumerate(b, start=1):
            saved = row[index]
            row[index] = previous + 1 if char_a == char_b else max(row[index], row[index - 1])
            previous = saved
    return row[-1]


class BacktrackingDpCourseTest(unittest.TestCase):
    def test_lesson_assets_and_prerequisites(self):
        lessons = {item["id"]: item for item in load_lessons()}
        self.assertEqual(len(lessons), 26)
        backtracking = lessons["backtracking-subsets"]
        self.assertEqual((backtracking["category"], backtracking["interactionType"]), ("TREE", "BACKTRACK_SUBSETS"))
        self.assertEqual(backtracking["prerequisiteIds"], ["tree-orders"])
        self.assertIn("8", {option["id"] for option in backtracking["check"]["options"]})
        lcs = lessons["lcs-table"]
        self.assertEqual((lcs["category"], lcs["interactionType"]), ("DP", "LCS_TABLE"))
        self.assertEqual(lcs["prerequisiteIds"], ["zero-one-knapsack", "coin-change-dp"])
        self.assertIn("3", {option["id"] for option in lcs["check"]["options"]})
        for lesson in (backtracking, lcs):
            self.assertEqual(lesson["version"], 1)
            self.assertEqual(lesson["reviewStatus"], "reviewed")
            self.assertTrue(lesson["source"].startswith("算法镜原创"))
            self.assertTrue(lesson["license"] and lesson["check"]["basis"])
            self.assertIn(lesson["estimatedMinutes"], (2, 3))

    def test_subset_reference_covers_variants_and_empty(self):
        self.assertEqual(len(subsets_by_mask([1, 2, 3])), 8)
        self.assertIn((), subsets_by_mask([1, 2, 3]))
        self.assertEqual(subsets_by_mask([]), {()})
        self.assertEqual(subsets_by_mask([5, 9]), {(), (5,), (9,), (5, 9)})
        self.assertEqual(subsets_by_mask([7]), {(), (7,)})

    def test_lcs_reference_covers_variants_and_boundaries(self):
        self.assertEqual(lcs_length("abcde", "ace"), 3)
        self.assertEqual(lcs_length("ababc", "bb"), 2)
        self.assertEqual(lcs_length("", "abc"), 0)
        self.assertEqual(lcs_length("ab", "cd"), 0)
        self.assertEqual(lcs_length("abc", "abc"), 3)

    def test_dependencies_still_acyclic_with_new_courses(self):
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
