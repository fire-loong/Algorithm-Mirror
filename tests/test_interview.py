import unittest
from unittest.mock import patch

from server.interview import recommend_followup
from server.model_diagnosis import ModelObject


_REQUEST = {"stage": "boundary", "local_question": "trace_singleton"}


class InterviewFollowUpTest(unittest.TestCase):
    @patch("server.interview.request_model_object")
    def test_model_may_choose_from_approved_questions_only(self, request):
        request.return_value = ModelObject("used", {"question_id": "missing_boundary"}, "fixture")
        result = recommend_followup(_REQUEST)
        self.assertEqual((result.question_id, result.source, result.model_status), ("missing_boundary", "model", "used"))
        model_input = request.call_args.args[0]
        self.assertEqual(set(model_input), {"stage", "local_question", "allowed_questions"})
        self.assertEqual(set(model_input["allowed_questions"]), {"trace_singleton", "missing_boundary"})

        request.return_value = ModelObject("used", {"question_id": "why_sorted"}, "fixture")
        fallback = recommend_followup(_REQUEST)
        self.assertEqual((fallback.question_id, fallback.model_status), ("trace_singleton", "invalid_response"))

    @patch("server.interview.request_model_object")
    def test_provider_failure_falls_back_to_original_question(self, request):
        for status in ("unconfigured", "timeout", "refused", "unavailable"):
            with self.subTest(status=status):
                request.return_value = ModelObject(status)
                result = recommend_followup(_REQUEST)
                self.assertEqual((result.question_id, result.source, result.model_status), ("trace_singleton", "rules", status))

    @patch("server.interview.request_model_object")
    def test_rejects_free_text_and_cross_stage_ids_before_contacting_provider(self, request):
        for payload in (
            {**_REQUEST, "answer": "任意文本"},
            {**_REQUEST, "local_question": "why_sorted"},
            {**_REQUEST, "stage": "unknown"},
        ):
            with self.subTest(payload=payload), self.assertRaises(ValueError):
                recommend_followup(payload)
        request.assert_not_called()
