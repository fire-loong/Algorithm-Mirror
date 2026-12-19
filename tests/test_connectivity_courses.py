import json
import unittest
from pathlib import Path


class ConnectivityPack(unittest.TestCase):
    def test_lessons_and_reference_answers(self):
        path = Path(__file__).resolve().parents[1] / "shared" / "course-lessons.json"
        pack = json.loads(path.read_text(encoding="utf8"))
        lessons = {item["id"]: item for item in pack["lessons"]}
        self.assertEqual(len(lessons), len(pack["lessons"]))
        for name, interaction, answer in [
            ("union-find-compression", "UNION_FIND", "1"),
            ("kruskal-spanning-forest", "KRUSKAL", "6"),
        ]:
            lesson = lessons[name]
            self.assertEqual((lesson["version"], lesson["category"], lesson["interactionType"]),
                             (1, "CONNECTIVITY", interaction))
            self.assertEqual("reviewed", lesson["reviewStatus"])
            self.assertTrue(lesson["license"] and lesson["source"] and lesson["check"]["basis"])
            ids = [item["id"] for item in lesson["check"]["options"]]
            self.assertEqual(len(ids), len(set(ids)))
            self.assertIn(answer, ids)
