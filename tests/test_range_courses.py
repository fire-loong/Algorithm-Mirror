import json
import unittest
from pathlib import Path


def prefix_sums(values):
    sums = [0]
    total = 0
    for value in values:
        total += value
        sums.append(total)
    return sums


def differences(values):
    diff = [value - (values[index - 1] if index else 0) for index, value in enumerate(values)]
    diff.append(0)
    return diff


def restore(diff, size):
    values, running = [], 0
    for index in range(size):
        running += diff[index]
        values.append(running)
    return values


def apply_updates(values, updates):
    result = list(values)
    for left, right, delta in updates:
        for index in range(left, right):
            result[index] += delta
    return result


class RangeCoursePack(unittest.TestCase):
    def test_prefix_lesson_is_reviewed_and_half_open(self):
        pack = json.loads((Path(__file__).resolve().parents[1] / "shared/course-lessons.json").read_text(encoding="utf8"))
        lessons = {item["id"]: item for item in pack["lessons"]}
        lesson = lessons["prefix-range-sum"]
        self.assertEqual((lesson["category"], lesson["interactionType"]), ("RANGE", "PREFIX_SUM"))
        self.assertEqual(lesson["reviewStatus"], "reviewed")
        self.assertEqual((lesson["version"], lesson["estimatedMinutes"]), (1, 2))
        self.assertTrue(lesson["source"] and lesson["license"] and lesson["check"]["basis"])
        self.assertIn("6", {item["id"] for item in lesson["check"]["options"]})
        values = [3, 1, 4, 1, 5]
        prefix = prefix_sums(values)
        self.assertEqual(prefix, [0, 3, 4, 8, 9, 14])
        self.assertEqual(prefix[4] - prefix[1], 6)
        self.assertEqual(sum(values[1:4]), 6)
        self.assertEqual(prefix[1] - prefix[1], 0)
        self.assertEqual(prefix[5] - prefix[0], sum(values))

    def test_difference_lesson_handles_right_endpoint(self):
        pack = json.loads((Path(__file__).resolve().parents[1] / "shared/course-lessons.json").read_text(encoding="utf8"))
        lessons = {item["id"]: item for item in pack["lessons"]}
        lesson = lessons["difference-range-update"]
        self.assertEqual((lesson["category"], lesson["interactionType"]), ("RANGE", "DIFFERENCE_ARRAY"))
        self.assertEqual(lesson["reviewStatus"], "reviewed")
        self.assertEqual((lesson["version"], lesson["estimatedMinutes"]), (1, 3))
        self.assertTrue(lesson["source"] and lesson["license"] and lesson["check"]["basis"])
        self.assertIn("6-5", {item["id"] for item in lesson["check"]["options"]})
        values = [2, 4, 1, 3, 5]
        updated = apply_updates(values, [(1, 4, 3)])
        self.assertEqual((updated[3], updated[4]), (6, 5))
        diff = differences(values)
        self.assertEqual(diff, [2, 2, -3, 2, 2, 0])
        diff[1] += 3
        diff[4] -= 3
        self.assertEqual(restore(diff, len(values)), updated)
        self.assertEqual(diff[4], -1)
        self.assertEqual(diff[-1], 0)

    def test_small_exhaustive_prefix_and_difference_models(self):
        for size in range(5):
            arrays = [
                [index - 1 for index in range(size)],
                [-index for index in range(size)],
                [2 if index % 2 == 0 else -2 for index in range(size)],
            ]
            for values in arrays:
                prefix = prefix_sums(values)
                self.assertEqual(restore(differences(values), size), values)
                for left in range(size + 1):
                    for right in range(left, size + 1):
                        self.assertEqual(sum(values[left:right]), prefix[right] - prefix[left])
                        for delta in range(-2, 3):
                            diff = differences(values)
                            diff[left] += delta
                            diff[right] -= delta
                            self.assertEqual(restore(diff, size), apply_updates(values, [(left, right, delta)]))


if __name__ == "__main__":
    unittest.main()
