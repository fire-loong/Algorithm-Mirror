import json
import unittest
from pathlib import Path


def load_lessons():
    pack = json.loads((Path(__file__).resolve().parents[1] / "shared/course-lessons.json")
                      .read_text(encoding="utf8"))
    return pack["lessons"]


class CourseAssetContractTest(unittest.TestCase):
    """与 Android 端 CourseContent.kt 的加载校验保持一致，避免资产通过构建却在启动时崩溃。"""

    def test_every_lesson_satisfies_runtime_contract(self):
        lessons = load_lessons()
        self.assertEqual(len({item["id"] for item in lessons}), len(lessons))
        for lesson in lessons:
            with self.subTest(lesson=lesson["id"]):
                self.assertGreater(lesson["version"], 0)
                self.assertIn(lesson["estimatedMinutes"], (1, 2, 3))
                self.assertTrue(lesson["title"].strip())
                self.assertTrue(lesson["objective"].strip())
                self.assertTrue(lesson["explanation"].strip())
                options = [option["id"] for option in lesson["check"]["options"]]
                self.assertGreaterEqual(len(options), 2)
                self.assertEqual(options, list(dict.fromkeys(options)))
                self.assertTrue(lesson["check"]["prompt"].strip())
                self.assertTrue(lesson["check"]["basis"].strip())
                self.assertIn(lesson["reviewStatus"], ("reviewed", "draft"))
                self.assertTrue(lesson["source"].strip())
                self.assertTrue(lesson["license"].strip())

    def test_prerequisites_reference_existing_lessons(self):
        lessons = load_lessons()
        ids = {item["id"] for item in lessons}
        for lesson in lessons:
            for dep in lesson.get("prerequisiteIds", []):
                self.assertIn(dep, ids, lesson["id"])
                self.assertNotEqual(dep, lesson["id"], lesson["id"])


if __name__ == "__main__":
    unittest.main()
