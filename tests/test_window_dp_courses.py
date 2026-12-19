import json
import unittest
from pathlib import Path


class WindowDpCoursePack(unittest.TestCase):
    def test_new_lessons_have_reviewed_answers(self):
        pack = json.loads((Path(__file__).resolve().parents[1] / "shared/course-lessons.json").read_text(encoding="utf8"))
        lessons = {item["id"]: item for item in pack["lessons"]}
        window = lessons["sliding-window-distinct"]
        knapsack = lessons["zero-one-knapsack"]
        self.assertEqual(window["interactionType"], "SLIDING_WINDOW")
        self.assertEqual(knapsack["interactionType"], "ZERO_ONE_KNAPSACK")
        self.assertIn("3", {item["id"] for item in window["check"]["options"]})
        self.assertIn("7", {item["id"] for item in knapsack["check"]["options"]})
        text = "abcabcbb"
        longest = max(len(text[start:end]) for start in range(len(text)) for end in range(start + 1, len(text) + 1)
                      if len(set(text[start:end])) == end - start)
        self.assertEqual(longest, 3)
        best = max(sum(value for index, (_, value) in enumerate(((2, 3), (3, 4), (4, 5))) if mask & (1 << index))
                   for mask in range(8)
                   if sum(weight for index, (weight, _) in enumerate(((2, 3), (3, 4), (4, 5))) if mask & (1 << index)) <= 5)
        self.assertEqual(best, 7)
        for lesson in (window, knapsack):
            self.assertEqual(lesson["reviewStatus"], "reviewed")
            self.assertEqual(lesson["estimatedMinutes"], 3)
            self.assertTrue(lesson["source"] and lesson["license"])


if __name__ == "__main__":
    unittest.main()
