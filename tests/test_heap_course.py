import heapq
import json
import unittest
from pathlib import Path


class HeapCourseTest(unittest.TestCase):
    def test_offline_lesson(self):
        path = Path(__file__).resolve().parents[1] / "shared" / "course-lessons.json"
        pack = json.loads(path.read_text(encoding="utf-8"))
        self.assertEqual(1, pack["version"])
        lessons = pack["lessons"]
        self.assertEqual(len(lessons), len({item["id"] for item in lessons}))
        lesson = next(item for item in lessons if item["id"] == "min-heap-priority-queue")
        self.assertEqual(("HEAP", "MIN_HEAP", "reviewed"),
                         (lesson["category"], lesson["interactionType"], lesson["reviewStatus"]))
        self.assertTrue(lesson["source"] and lesson["license"] and lesson["version"] > 0)
        values = [2, 5, 3, 8, 6, 4, 9]
        check = lesson["check"]
        self.assertIn(str(values), check["prompt"])
        heapq.heappop(values)
        self.assertIn(str(values), check["basis"])
        answers = [item["id"] for item in check["options"] if item["label"] == str(values[0])]
        self.assertEqual([str(values[0])], answers)
