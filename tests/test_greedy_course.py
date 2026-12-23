import itertools
import json
import unittest
from pathlib import Path


def load_lessons():
    pack = json.loads((Path(__file__).resolve().parents[1] / "shared/course-lessons.json")
                      .read_text(encoding="utf8"))
    return pack["lessons"]


def schedule(intervals):
    chosen = []
    last_end = None
    for start, end in sorted(intervals, key=lambda item: (item[1], item[0])):
        if last_end is None or start >= last_end:
            chosen.append((start, end))
            last_end = end
    return chosen


def brute_force(intervals):
    best = 0
    for size in range(len(intervals) + 1):
        for subset in itertools.combinations(intervals, size):
            ordered = sorted(subset)
            if all(ordered[index][0] >= ordered[index - 1][1] for index in range(1, len(ordered))):
                best = max(best, size)
    return best


class GreedyCourseTest(unittest.TestCase):
    def test_lesson_asset_and_check_answer(self):
        lessons = {item["id"]: item for item in load_lessons()}
        lesson = lessons["greedy-interval-scheduling"]
        self.assertEqual((lesson["category"], lesson["interactionType"]), ("GREEDY", "GREEDY_INTERVALS"))
        self.assertEqual((lesson["version"], lesson["estimatedMinutes"]), (1, 2))
        self.assertEqual(lesson["reviewStatus"], "reviewed")
        self.assertTrue(lesson["source"].startswith("算法镜原创"))
        self.assertTrue(lesson["license"] and lesson["check"]["basis"])
        self.assertEqual(lesson["prerequisiteIds"], [])
        self.assertIn("3", {option["id"] for option in lesson["check"]["options"]})
        sample = [(1, 4), (3, 5), (0, 6), (5, 7), (8, 9)]
        self.assertEqual(schedule(sample), [(1, 4), (5, 7), (8, 9)])

    def test_boundaries(self):
        self.assertEqual(schedule([(0, 2), (2, 4), (4, 6)]), [(0, 2), (2, 4), (4, 6)])
        self.assertEqual(schedule([]), [])
        self.assertEqual(len(schedule([(2, 8), (1, 9), (0, 10)])), 1)

    def test_exhaustive_small_inputs_match_brute_force(self):
        pool = [(start, end) for start in range(4) for end in range(start + 1, 5)]
        for count in range(6):
            for subset in itertools.combinations(pool, count):
                self.assertEqual(len(schedule(list(subset))), brute_force(list(subset)), subset)

    def test_dependencies_are_stable_and_acyclic(self):
        lessons = load_lessons()
        self.assertGreaterEqual(len(lessons), 23)
        ids = {item["id"] for item in lessons}
        self.assertEqual(len(ids), len(lessons))
        for lesson in lessons:
            for dep in lesson.get("prerequisiteIds", []):
                self.assertIn(dep, ids, lesson["id"])
                self.assertNotEqual(dep, lesson["id"], lesson["id"])

        graph = {item["id"]: item.get("prerequisiteIds", []) for item in lessons}
        visiting, visited = set(), set()

        def visit(node):
            if node in visiting:
                return False
            if node in visited:
                return True
            visiting.add(node)
            ok = all(visit(dep) for dep in graph[node])
            visiting.discard(node)
            if ok:
                visited.add(node)
            return ok

        self.assertTrue(all(visit(node) for node in graph))


if __name__ == "__main__":
    unittest.main()
