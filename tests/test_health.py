from contextlib import contextmanager
from http.client import HTTPConnection
from http.server import ThreadingHTTPServer
from threading import Thread
import json
import unittest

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
