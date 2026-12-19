import json
import unittest
from pathlib import Path


class OrderCoursePack(unittest.TestCase):
    def test_pack(self):
        pack = json.loads((Path(__file__).resolve().parents[1] / "shared/course-lessons.json").read_text(encoding="utf8"))
        lessons = pack["lessons"]
        self.assertEqual(len(lessons), len({x["id"] for x in lessons}))
        for lesson in lessons:
            self.assertTrue(lesson["license"] and lesson["source"] and lesson["reviewStatus"] == "reviewed")
        for kind, answer in (("LOWER_BOUND", "1"), ("TOPOLOGICAL", "true")):
            entry, = [x for x in lessons if x["interactionType"] == kind]
            self.assertIn(answer, {x["id"] for x in entry["check"]["options"]})
