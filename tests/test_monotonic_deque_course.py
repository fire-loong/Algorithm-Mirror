import json
import unittest
from pathlib import Path


def load_lessons():
    pack = json.loads((Path(__file__).resolve().parents[1] / "shared/course-lessons.json")
                      .read_text(encoding="utf8"))
    return pack["lessons"]


def brute_force(values, k):
    if not values or k < 1 or k > len(values):
        return []
    return [max(values[start:start + k]) for start in range(len(values) - k + 1)]


def all_sequences(pool, length):
    if length == 0:
        yield ()
        return
    for prefix in all_sequences(pool, length - 1):
        for value in pool:
            yield prefix + (value,)


class MonotonicDequeCourseTest(unittest.TestCase):
    def test_lesson_asset_and_answer(self):
        lessons = {item["id"]: item for item in load_lessons()}
        self.assertEqual(len(lessons), 26)
        lesson = lessons["sliding-window-maximum"]
        self.assertEqual((lesson["category"], lesson["interactionType"]), ("LINEAR", "MONOTONIC_DEQUE"))
        self.assertEqual(lesson["prerequisiteIds"],
                         ["sliding-window-distinct", "next-greater-monotonic-stack"])
        self.assertEqual(lesson["version"], 1)
        self.assertEqual(lesson["reviewStatus"], "reviewed")
        self.assertTrue(lesson["source"].startswith("算法镜原创"))
        self.assertTrue(lesson["license"] and lesson["check"]["basis"])
        self.assertIn("3,3,5,5,6,7", {option["id"] for option in lesson["check"]["options"]})
        self.assertEqual(brute_force([1, 3, -1, -3, 5, 3, 6, 7], 3), [3, 3, 5, 5, 6, 7])

    def test_named_scenarios(self):
        self.assertEqual(brute_force([4, 2], 2), [4])
        self.assertEqual(brute_force([2, 2, 2, 1], 2), [2, 2, 2])
        self.assertEqual(brute_force([-5, -2, -8, -1], 2), [-2, -2, -1])
        self.assertEqual(brute_force([], 1), [])
        self.assertEqual(brute_force([7], 1), [7])

    def test_exhaustive_small_inputs(self):
        pool = (-2, -1, 0, 1, 2)
        for length in range(5):
            for values in all_sequences(pool, length):
                for k in range(1, max(1, length) + 1):
                    expected = brute_force(list(values), k)
                    self.assertEqual(len(expected), max(0, length - k + 1), (values, k))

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
