"""通过环境变量显式开启的在线集成测试，仅使用合成示例。"""

import os
import unittest

from server.diagnosis import assess
from server.interview import recommend_followup
from server.model_diagnosis import with_model


@unittest.skipUnless(os.environ.get("RUN_LIVE_MODEL_TEST") == "1", "在线模型测试需要显式开启")
class LiveModelTest(unittest.TestCase):
    def test_preapproved_interview_followup_from_configured_provider(self):
        result = recommend_followup({"stage": "boundary", "local_question": "trace_singleton"})
        self.assertEqual(result.model_status, "used", f"在线接口状态 {result.model_status}")
        self.assertIn(result.question_id, {"trace_singleton", "missing_boundary"})

    def test_structured_candidates_from_configured_provider(self):
        baseline = assess({
            "values": [2, 5, 8], "target": 8, "condition": "inclusive", "tested_condition": "strict",
            "operations": [{"step": 3, "choice": "left"}], "answers": {},
        })
        report = with_model(baseline)
        self.assertEqual(report.model_status, "used", f"在线接口状态 {report.model_status}")
        self.assertEqual(report.observed_facts, baseline.observed_facts)
        self.assertEqual(report.next_question, baseline.next_question)
        self.assertTrue(report.unresolved)
