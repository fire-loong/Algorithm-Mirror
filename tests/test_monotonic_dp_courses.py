import itertools
import json
import unittest
from collections import deque
from pathlib import Path


def next_greater_bruteforce(values):
    return [next((value for value in values[index + 1:] if value > values[index]), -1)
            for index in range(len(values))]


def next_greater_stack(values):
    answers = [-1] * len(values)
    stack = []
    for index, value in enumerate(values):
        while stack and values[stack[-1]] < value:
            answers[stack.pop()] = value
        stack.append(index)
    return answers


def min_coins_bfs(coins, amount):
    if amount == 0:
        return 0
    distance = {0: 0}
    queue = deque([0])
    while queue:
        current = queue.popleft()
        for coin in coins:
            following = current + coin
            if following <= amount and following not in distance:
                distance[following] = distance[current] + 1
                if following == amount:
                    return distance[following]
                queue.append(following)
    return -1


def min_coins_dp(coins, amount):
    inf = amount + 1
    dp = [inf] * (amount + 1)
    dp[0] = 0
    for cell in range(1, amount + 1):
        for coin in coins:
            if coin <= cell:
                dp[cell] = min(dp[cell], dp[cell - coin] + 1)
    return -1 if dp[amount] >= inf else dp[amount]


def greedy_coins(coins, amount):
    remaining, used = amount, 0
    for coin in sorted(coins, reverse=True):
        while remaining >= coin:
            remaining -= coin
            used += 1
    return used if remaining == 0 else -1


class MonotonicDpCoursePack(unittest.TestCase):
    def lessons(self):
        pack = json.loads((Path(__file__).resolve().parents[1] / "shared/course-lessons.json")
                          .read_text(encoding="utf8"))
        return {item["id"]: item for item in pack["lessons"]}

    def test_next_greater_lesson_is_reviewed(self):
        lesson = self.lessons()["next-greater-monotonic-stack"]
        self.assertEqual((lesson["category"], lesson["interactionType"]), ("LINEAR", "MONOTONIC_STACK"))
        self.assertEqual((lesson["version"], lesson["estimatedMinutes"]), (1, 2))
        self.assertEqual(lesson["reviewStatus"], "reviewed")
        self.assertTrue(lesson["source"] and lesson["license"] and lesson["check"]["basis"])
        self.assertIn("5,-1,4,-1,-1", {item["id"] for item in lesson["check"]["options"]})
        values = [2, 5, 3, 4, 1]
        self.assertEqual(next_greater_bruteforce(values), [5, -1, 4, -1, -1])
        self.assertEqual(next_greater_stack(values), next_greater_bruteforce(values))

    def test_coin_change_lesson_is_reviewed(self):
        lesson = self.lessons()["coin-change-dp"]
        self.assertEqual((lesson["category"], lesson["interactionType"]), ("DP", "COIN_CHANGE"))
        self.assertEqual((lesson["version"], lesson["estimatedMinutes"]), (1, 3))
        self.assertEqual(lesson["reviewStatus"], "reviewed")
        self.assertTrue(lesson["source"] and lesson["license"] and lesson["check"]["basis"])
        self.assertIn("2", {item["id"] for item in lesson["check"]["options"]})
        self.assertEqual(min_coins_dp([1, 2, 5], 6), 2)
        self.assertEqual(min_coins_bfs([1, 2, 5], 6), 2)

    def test_small_exhaustive_next_greater(self):
        alphabet = [-1, 0, 1, 2]
        for size in range(6):
            for values in itertools.product(alphabet, repeat=size):
                self.assertEqual(next_greater_stack(list(values)), next_greater_bruteforce(list(values)))

    def test_small_exhaustive_coin_change(self):
        for coins in ([1], [2], [1, 3], [1, 2, 5], [2, 4]):
            for amount in range(9):
                expected = min_coins_bfs(coins, amount)
                self.assertEqual(min_coins_dp(coins, amount), expected, (coins, amount))
        self.assertEqual(min_coins_dp([2, 4], 7), -1)
        self.assertEqual(min_coins_dp([1, 3, 4], 6), 2)
        self.assertEqual(greedy_coins([1, 3, 4], 6), 3)


if __name__ == "__main__":
    unittest.main()
