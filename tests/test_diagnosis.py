import unittest

from server.diagnosis import TASKS, assess


def example(**overrides):
    return {
        "values": [2, 5, 8, 11, 14, 19, 23],
        "target": 19,
        "condition": "inclusive",
        "operations": [],
        "tested_condition": None,
        "answers": {},
        **overrides,
    }


class DiagnosisTest(unittest.TestCase):
    def test_reports_boundary_fact_and_selects_checked_question(self):
        report = assess(example(tested_condition="strict"))
        self.assertEqual(report.observed_facts[0].id, "test-singleton")
        self.assertEqual((report.observed_facts[0].expected, report.observed_facts[0].actual), (0, -1))
        self.assertEqual(report.candidate_causes[0].id, "boundary_condition")
        self.assertEqual(report.candidate_causes[0].evidence_refs, ("test-singleton",))
        self.assertEqual(report.next_question["id"], "boundary_single")
        self.assertNotIn("answer", report.next_question)
        self.assertTrue(report.unresolved)

    def test_wrong_operation_selects_direction_task_and_retains_possible_slip(self):
        report = assess(example(operations=[{"step": 3, "choice": "left"}]))
        fact = report.observed_facts[0]
        self.assertEqual((fact.actual, fact.expected), ("left", "right"))
        self.assertEqual(
            [cause.id for cause in report.candidate_causes], ["comparison_direction", "possible_slip"],
        )
        self.assertEqual(report.next_question["id"], "direction_right")
        self.assertTrue(report.unresolved)

    def test_correction_recomputes_candidate_and_preserves_provenance(self):
        first = assess(example(answers={"boundary_single": "stop"}))
        repaired = assess(example(answers={"boundary_single": "compare"}))
        self.assertEqual(first.candidate_causes[0].evidence_refs, ("answer-boundary_single",))
        self.assertEqual(repaired.observed_facts[0].id, "answer-boundary_single")
        self.assertTrue(repaired.observed_facts[0].matches)
        self.assertFalse(repaired.candidate_causes)
        self.assertEqual(repaired.confidence, "证据不足")

    def test_completed_questions_keep_understanding_unresolved(self):
        report = assess(example(
            operations=[{"step": 3, "choice": "left"}, {"step": 7, "choice": "match"}],
            answers={task.id: task.answer for task in TASKS.values()},
        ))
        self.assertIsNone(report.next_question)
        self.assertTrue(report.unresolved)
        ids = {fact.id for fact in report.observed_facts}
        self.assertTrue(set(report.evidence_refs) <= ids)
        self.assertIn("answer-recheck_left", report.candidate_causes[-1].evidence_refs)

    def test_rejects_impossible_comparison_and_forged_results(self):
        invalid = (
            example(operations=[{"step": 2, "choice": "left"}]),
            example(operations=[{"step": 3, "choice": "left", "expected": "left"}]),
            example(operations=[{"step": 3, "choice": "left"}] * 7),
            example(values=[5, 5]),
            example(answers={"boundary_single": "left"}),
            example(answers={"invented": "left"}),
            example(tested_condition=["strict"]),
            example(observed_facts=[]),
        )
        for payload in invalid:
            with self.subTest(payload=payload), self.assertRaises(ValueError):
                assess(payload)
