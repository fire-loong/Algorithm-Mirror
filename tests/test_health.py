from contextlib import contextmanager
from http.client import HTTPConnection
from http.server import ThreadingHTTPServer
from threading import Thread
import json
import unittest
from unittest.mock import patch

from server.access import ClientGuard
from server.health import HealthHandler
from server.model_gateway import GatewayError


@contextmanager
def health_connection(guard=None):
    with ThreadingHTTPServer(("127.0.0.1", 0), HealthHandler) as server:
        if guard is not None:
            server.client_guard = guard
        thread = Thread(target=server.serve_forever, kwargs={"poll_interval": 0.01})
        thread.start()
        host, port = server.server_address
        connection = HTTPConnection(host, port, timeout=5)
        try:
            yield connection
        finally:
            connection.close()
            server.shutdown()
            thread.join()


class HealthTest(unittest.TestCase):
    def test_health_reports_available_service(self):
        with health_connection() as connection:
            connection.request("GET", "/health")
            response = connection.getresponse()
            self.assertEqual(response.status, 200)
            self.assertEqual(response.getheader("Content-Type"), "application/json; charset=utf-8")
            self.assertEqual(json.load(response), {"status": "正常", "service": "算法镜"})

    def test_unknown_route_returns_json_error(self):
        with health_connection() as connection:
            connection.request("GET", "/missing")
            response = connection.getresponse()
            self.assertEqual(response.status, 404)
            self.assertEqual(json.load(response), {"error": "接口不存在"})

    def test_diagnosis_endpoint_checks_answers_without_api_configuration(self):
        payload = json.dumps({
            "values": [5], "target": 5, "condition": "inclusive", "operations": [],
            "tested_condition": None, "answers": {"direction_right": "left"},
        })
        with health_connection() as connection:
            connection.request("POST", "/diagnosis", payload, {"Content-Type": "application/json"})
            response = connection.getresponse()
            self.assertEqual(response.status, 200)
            data = json.load(response)
            self.assertEqual(data["source"], "rules")
            self.assertTrue(data["unresolved"])
            self.assertEqual(data["candidate_causes"][0]["evidence_refs"], ["answer-direction_right"])

    def test_diagnosis_rejects_invalid_json_and_excessive_body(self):
        for payload, expected_status in ((b"{broken", 400), (b" " * 8193, 413)):
            with self.subTest(expected_status=expected_status), health_connection() as connection:
                connection.request("POST", "/diagnosis", payload, {"Content-Type": "application/json"})
                response = connection.getresponse()
                self.assertEqual(response.status, expected_status)
                self.assertIn("error", json.load(response))

    @patch.dict("os.environ", {"MODEL_API_KEY": ""})
    def test_model_request_without_key_returns_rule_evidence(self):
        payload = {
            "values": [5], "target": 5, "condition": "strict", "operations": [],
            "tested_condition": "strict", "answers": {}, "use_model": True,
        }
        with health_connection() as connection:
            connection.request("POST", "/diagnosis", json.dumps(payload), {"Content-Type": "application/json"})
            response = connection.getresponse()
            self.assertEqual(response.status, 200)
            data = json.load(response)
            self.assertEqual((data["source"], data["model_status"]), ("rules", "unconfigured"))
            self.assertEqual(data["next_question"]["id"], "boundary_single")

    @patch.dict("os.environ", {"MODEL_PROVIDER": "openai", "MODEL_API_KEY": ""})
    def test_interview_endpoint_returns_preselected_question_without_a_key(self):
        payload = json.dumps({"stage": "complexity", "local_question": "explain_halving"})
        with health_connection() as connection:
            connection.request("POST", "/interview-followup", payload, {"Content-Type": "application/json"})
            response = connection.getresponse()
            self.assertEqual(response.status, 200)
            self.assertEqual(json.load(response), {
                "question_id": "explain_halving", "source": "rules", "model_status": "unconfigured",
            })

    @patch("server.health.dispatch")
    def test_ai_route_returns_gateway_result(self, dispatch):
        dispatch.return_value = {"status": "ok", "text": "拓扑排序", "model": "xopdeepseekocr"}
        payload = json.dumps({"image": "aGVsbG8="})
        with health_connection() as connection:
            connection.request("POST", "/ai/ocr", payload, {"Content-Type": "application/json"})
            response = connection.getresponse()
            self.assertEqual(response.status, 200)
            self.assertEqual(json.load(response), dispatch.return_value)
        self.assertEqual(dispatch.call_args.args[0], "/ai/ocr")

    @patch("server.health.dispatch")
    def test_ai_route_maps_gateway_errors(self, dispatch):
        for error, status in ((GatewayError(429, "rate_limited"), 429),
                              (GatewayError(503, "model_unconfigured"), 503)):
            with self.subTest(status=status):
                dispatch.side_effect = error
                with health_connection() as connection:
                    connection.request("POST", "/ai/explain", "{}", {"Content-Type": "application/json"})
                    response = connection.getresponse()
                    self.assertEqual(response.status, status)
                    self.assertEqual(json.load(response), {"status": "error", "error": error.code})

    @patch("server.health.dispatch")
    def test_ai_route_rejects_invalid_json_and_excessive_body(self, dispatch):
        for payload, content_type, status in (
            (b"{broken", "application/json", 400),
            (b"[]", "application/json", 400),
            (b"{}", "text/plain", 415),
        ):
            with self.subTest(status=status), health_connection() as connection:
                connection.request("POST", "/ai/embedding", payload, {"Content-Type": content_type})
                response = connection.getresponse()
                self.assertEqual(response.status, status)
                self.assertIn("error", json.load(response))
        with patch("server.health.MAX_OCR_BYTES", 64):
            with health_connection() as connection:
                connection.request("POST", "/ai/ocr", b" " * 65, {"Content-Type": "application/json"})
                response = connection.getresponse()
                self.assertEqual(response.status, 413)
                self.assertEqual(json.load(response), {"status": "error", "error": "request_too_large"})
        dispatch.assert_not_called()


def permissive_guard(**overrides):
    params = {
        "ocr_per_minute": 100,
        "ai_per_minute": 100,
        "ocr_per_day": 1000,
        "ai_per_day": 1000,
        "daily_total": 10000,
    }
    params.update(overrides)
    return ClientGuard({"trial-token"}, **params)


class ClientAuthHealthTest(unittest.TestCase):
    def test_health_stays_open_with_token_enabled(self):
        with health_connection(permissive_guard()) as connection:
            connection.request("GET", "/health")
            response = connection.getresponse()
            self.assertEqual(response.status, 200)

    @patch("server.health.dispatch")
    def test_ai_route_rejects_missing_and_wrong_token(self, dispatch):
        for headers in (
            {"Content-Type": "application/json"},
            {"Content-Type": "application/json", "X-Client-Token": "nope"},
        ):
            with self.subTest(headers=headers), health_connection(permissive_guard()) as connection:
                connection.request("POST", "/ai/ocr", b'{"image":"aGVsbG8="}', headers)
                response = connection.getresponse()
                self.assertEqual(response.status, 401)
                self.assertEqual(json.load(response), {"status": "error", "error": "unauthorized"})
        dispatch.assert_not_called()

    @patch("server.health.dispatch")
    def test_ai_route_accepts_valid_token_and_passes_headers(self, dispatch):
        dispatch.return_value = {"status": "ok", "text": "拓扑排序", "model": "x"}
        with health_connection(permissive_guard()) as connection:
            connection.request(
                "POST", "/ai/ocr", b'{"image":"aGVsbG8="}',
                {"Content-Type": "application/json", "X-Client-Token": "trial-token"},
            )
            response = connection.getresponse()
            self.assertEqual(response.status, 200)
            self.assertEqual(json.load(response), dispatch.return_value)

    @patch("server.health.dispatch")
    def test_ai_route_returns_quota_429_envelope(self, dispatch):
        dispatch.return_value = {"status": "ok", "explanation": "a", "hint": "b"}
        guard = permissive_guard(ai_per_minute=1)
        with health_connection(guard) as connection:
            headers = {"Content-Type": "application/json", "X-Client-Token": "trial-token"}
            connection.request("POST", "/ai/explain", b"{}", headers)
            first = connection.getresponse()
            self.assertEqual(first.status, 200)
            first.read()
            connection.request("POST", "/ai/explain", b"{}", headers)
            second = connection.getresponse()
            self.assertEqual(second.status, 429)
            self.assertEqual(json.load(second), {"status": "error", "error": "rate_limited"})

    def test_diagnosis_requires_token_with_chinese_error(self):
        payload = json.dumps({
            "values": [5], "target": 5, "condition": "inclusive", "operations": [],
            "tested_condition": None, "answers": {"direction_right": "left"},
        })
        with health_connection(permissive_guard()) as connection:
            connection.request("POST", "/diagnosis", payload, {"Content-Type": "application/json"})
            response = connection.getresponse()
            self.assertEqual(response.status, 401)
            self.assertEqual(json.load(response), {"error": "客户端未授权"})
