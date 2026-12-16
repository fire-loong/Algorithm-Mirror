"""二分查找搜索预算、确定性生成、缩减与重放测试。"""

import unittest
from dataclasses import replace
from unittest.mock import patch

from server.judge.binary_case import BinaryCase, INT_MAX, INT_MIN
from server.judge.counterexample import (
    SearchBudget, _boundary_cases, _parse_replay_id, _random_cases, _replay_id, _shrink, replay, search,
)
from server.judge.cpp import CaseResult, Report, Status, Variant, available_compiler, prepared_program


class CounterexampleTest(unittest.TestCase):
    def test_boundary_enumeration_is_unique_and_covers_extremes(self):
        cases = list(_boundary_cases())
        self.assertEqual(len(cases), len(set(cases)))
        self.assertEqual(cases[2], BinaryCase((5,), 5))
        self.assertIn(BinaryCase((), 0), cases)
        self.assertIn(BinaryCase((INT_MIN, 0, INT_MAX), INT_MAX), cases)
        self.assertIn(BinaryCase((-2, 2), 3), cases)

    def test_random_inputs_are_valid_and_reproducible(self):
        first = list(_random_cases(2026, 32))
        self.assertEqual(first, list(_random_cases(2026, 32)))
        self.assertNotEqual(first, list(_random_cases(2027, 32)))
        self.assertTrue(any(case.expected >= 0 for case in first))
        self.assertTrue(any(case.expected == -1 for case in first))
        for case in first:
            self.assertLessEqual(len(case.values), 12)
            self.assertTrue(all(-64 <= value <= 64 for value in case.values))
            self.assertTrue(-65 <= case.target <= 65)

    def test_search_rejects_invalid_budgets(self):
        for values in (
            {"seed": -1}, {"seed": 2**32}, {"max_cases": 0}, {"max_cases": 129},
            {"max_shrink_checks": -1}, {"max_shrink_checks": 33},
        ):
            with self.subTest(values=values), self.assertRaises(ValueError):
                SearchBudget(**values)

    def test_invalid_and_stale_replay_ids_are_rejected(self):
        case = BinaryCase((INT_MIN, INT_MAX), INT_MAX)
        token = _replay_id(Variant.CORRECT, "0" * 64, case)
        self.assertEqual(_parse_replay_id(token), (Variant.CORRECT, "0" * 64, case))
        for invalid in ("", "am1.@@@", "am1." + "a" * 2048, "am1.e30"):
            with self.subTest(invalid=invalid[:10]), self.assertRaisesRegex(ValueError, "无效"):
                replay(invalid)
        with patch("server.judge.cpp.available_compiler") as compiler:
            with self.assertRaisesRegex(ValueError, "源码版本"):
                replay(token)
            compiler.assert_not_called()

    def test_shrink_obeys_the_independent_budget(self):
        case = BinaryCase((1, 3, 5, 7, 9), 9)
        report = Report(Status.WRONG_ANSWER, "run", 0, "-1", "")
        original = CaseResult(case, 4, -1, report)
        tested = []

        def check(candidate):
            tested.append(candidate)
            return CaseResult(candidate, candidate.expected, candidate.expected, replace(report, status=Status.PASSED))

        result = _shrink(original, check, 1)
        self.assertEqual(result.result, original)
        self.assertEqual(result.checked, 1)
        self.assertEqual(tested, [BinaryCase((), 9)])
        self.assertEqual(_shrink(original, check, 0).checked, 0)


@unittest.skipUnless(available_compiler(), "需要可以运行 cl.exe 的 x64 Native Tools 环境")
class CounterexampleCompilerIntegrationTest(unittest.TestCase):
    def test_search_and_replay_singleton_with_real_cpp(self):
        result = search(Variant.STRICT_BOUNDARY, SearchBudget())
        self.assertEqual(result.status, "found")
        self.assertEqual((result.boundary_checked, result.random_checked, result.shrink_checked), (3, 0, 1))
        self.assertEqual(result.counterexample.input, BinaryCase((5,), 5))
        self.assertEqual((result.counterexample.expected, result.counterexample.actual), (0, -1))
        variant, revision, checked = replay(result.replay_id)
        self.assertIs(variant, Variant.STRICT_BOUNDARY)
        self.assertEqual(revision, result.revision)
        self.assertEqual(checked, result.counterexample)

    def test_search_correct_variant_exercises_both_search_phases_within_budget(self):
        result = search(Variant.CORRECT, SearchBudget(seed=2026, max_cases=8))
        self.assertEqual(result.status, "not_found")
        self.assertEqual((result.boundary_checked, result.random_checked), (4, 4))
        self.assertIsNone(result.counterexample)
        self.assertIsNone(result.replay_id)

    def test_shrinks_a_real_failure_and_keeps_a_reproducible_mismatch(self):
        original = BinaryCase((1, 3, 5, 7, 9), 9)
        with prepared_program(Variant.STRICT_BOUNDARY) as program:
            failure = program.check(original)
            self.assertIs(failure.report.status, Status.WRONG_ANSWER)
            reduced = _shrink(failure, program.check, 16)
        self.assertEqual(reduced.result.input, BinaryCase((9,), 9))
        self.assertEqual((reduced.result.expected, reduced.result.actual), (0, -1))
        self.assertTrue(reduced.reductions)
        self.assertLessEqual(reduced.checked, 16)
