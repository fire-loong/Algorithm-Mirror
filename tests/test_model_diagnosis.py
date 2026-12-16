import json
import os
import unittest
from unittest.mock import patch

from server.diagnosis import assess
from server.model_diagnosis import DEFAULT_MODEL, MAAS_DEFAULT_MODEL, with_model


_DEMO = {
    "values": [2, 5, 8], "target": 8, "condition": "inclusive",
    "operations": [{"step": 3, "choice": "left"}],
    "tested_condition": "strict", "answers": {},
}


def _response(item):
    return {"status": "completed", "output": [{"type": "message", "content": [item]}]}


class ModelDiagnosisTest(unittest.TestCase):
    def setUp(self):
        self.report = assess(_DEMO)

    @patch.dict(os.environ, {"MODEL_API_KEY": "sample-not-a-secret", "MODEL_NAME": ""})
    @patch("server.model_diagnosis._post")
    def test_model_can_rank_candidates_and_cannot_replace_facts(self, post):
        post.return_value = _response({
            "type": "output_text",
            "text": '{"candidate_causes":[{"id":"possible_slip","evidence_refs":["operation-1"]}]}',
        })
        result = with_model(self.report)
        self.assertEqual((result.model_status, result.source, result.model), ("used", "model", DEFAULT_MODEL))
        self.assertEqual(result.candidate_causes[0].id, "possible_slip")
        self.assertCountEqual(result.candidate_causes, self.report.candidate_causes)
        self.assertEqual(result.observed_facts, self.report.observed_facts)
        self.assertEqual(result.confidence, self.report.confidence)
        self.assertEqual(result.next_question, self.report.next_question)
        self.assertTrue(result.unresolved)

        request = post.call_args.args[0]
        self.assertEqual(request.full_url, "https://api.openai.com/v1/responses")
        body = json.loads(request.data)
        model_input = json.loads(body["input"][1]["content"])
        self.assertFalse(body["store"])
        self.assertTrue(body["text"]["format"]["strict"])
        self.assertEqual(set(model_input), {"facts", "allowed_candidates"})
        self.assertTrue(all(set(fact) == {"id", "kind", "actual", "expected"} for fact in model_input["facts"]))
        self.assertNotIn("sample-not-a-secret", request.data.decode())

    @patch.dict(os.environ, {"MODEL_API_KEY": "sample-not-a-secret"})
    @patch("server.model_diagnosis._post")
    def test_invalid_json_and_unsupported_evidence_fall_back(self, post):
        for text in (
            "{broken",
            '{"observed_facts":[],"candidate_causes":[]}',
            '{"candidate_causes":[{"id":"boundary_condition","evidence_refs":["operation-1"]}]}',
            '{"candidate_causes":[{"id":"unsupported","evidence_refs":["operation-1"]}]}',
        ):
            with self.subTest(text=text):
                post.return_value = _response({"type": "output_text", "text": text})
                result = with_model(self.report)
                self.assertEqual((result.source, result.model_status), ("rules", "invalid_response"))
                self.assertEqual(result.candidate_causes, self.report.candidate_causes)

    @patch.dict(os.environ, {"MODEL_API_KEY": "sample-not-a-secret"})
    @patch("server.model_diagnosis._post")
    def test_refusal_retains_local_exercise(self, post):
        post.return_value = _response({"type": "refusal", "refusal": "示例拒答"})
        result = with_model(self.report)
        self.assertEqual(result.model_status, "refused")
        self.assertEqual(result.next_question, self.report.next_question)

    @patch.dict(os.environ, {"MODEL_API_KEY": "sample-not-a-secret"})
    @patch("server.model_diagnosis.urlopen", side_effect=TimeoutError)
    def test_timeout_retains_rule_diagnostics(self, _):
        result = with_model(self.report)
        self.assertEqual((result.model_status, result.source), ("timeout", "rules"))
        self.assertEqual(result.next_question, self.report.next_question)

    @patch.dict(os.environ, {"MODEL_API_KEY": ""})
    @patch("server.model_diagnosis._post")
    def test_missing_configuration_and_absent_evidence_never_call_provider(self, post):
        self.assertEqual(with_model(self.report).model_status, "unconfigured")
        no_evidence = assess({**_DEMO, "tested_condition": None, "operations": []})
        self.assertEqual(with_model(no_evidence).model_status, "insufficient_evidence")
        post.assert_not_called()

    @patch.dict(os.environ, {
        "MODEL_PROVIDER": "xfyun-maas", "MODEL_API_KEY": "other-provider",
        "MAAS_API_KEY": "maas-fixture", "MAAS_MODEL_NAME": "",
    })
    @patch("server.model_diagnosis._post")
    def test_maas_uses_its_own_key_and_checks_chat_output(self, post):
        post.return_value = {"choices": [{
            "finish_reason": "stop",
            "message": {"content": '```json\n{"candidate_causes":[{"id":"possible_slip","evidence_refs":["operation-1"]}]}\n```'},
        }]}
        report = with_model(self.report)
        self.assertEqual((report.model_status, report.model), ("used", MAAS_DEFAULT_MODEL))
        self.assertEqual(report.observed_facts, self.report.observed_facts)
        self.assertTrue(report.unresolved)
        request = post.call_args.args[0]
        self.assertEqual(request.full_url, "https://maas-api.cn-huabei-1.xf-yun.com/v2/chat/completions")
        self.assertEqual(request.get_header("Authorization"), "Bearer maas-fixture")
        body = json.loads(request.data)
        self.assertNotIn("response_format", body)
        self.assertEqual(body["thinking"], {"type": "disabled"})
        self.assertNotIn("other-provider", request.data.decode())
        post.return_value["choices"][0]["finish_reason"] = "length"
        self.assertEqual(with_model(self.report).model_status, "invalid_response")

    @patch.dict(os.environ, {"MODEL_PROVIDER": "xfyun-maas", "MODEL_API_KEY": "other-provider", "MAAS_API_KEY": ""})
    @patch("server.model_diagnosis._post")
    def test_maas_does_not_fall_back_to_openai_credentials(self, post):
        self.assertEqual(with_model(self.report).model_status, "unconfigured")
        post.assert_not_called()
