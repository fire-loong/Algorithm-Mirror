from contextlib import contextmanager
from http.client import HTTPConnection
from http.server import ThreadingHTTPServer
from threading import Thread
import json
import unittest
from unittest.mock import patch

from server.health import HealthHandler


@contextmanager
def health_connection():
    with ThreadingHTTPServer(("127.0.0.1", 0), HealthHandler) as server:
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
