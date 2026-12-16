"""提供本地开发用的健康检查。"""

import json
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlsplit


class HealthHandler(BaseHTTPRequestHandler):
    def do_GET(self) -> None:
        if urlsplit(self.path).path == "/health":
            self.send_json(HTTPStatus.OK, {"status": "正常", "service": "算法镜"})
        else:
            self.send_json(HTTPStatus.NOT_FOUND, {"error": "接口不存在"})

    def send_json(self, status: HTTPStatus, payload: dict[str, str]) -> None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)


if __name__ == "__main__":
    with ThreadingHTTPServer(("127.0.0.1", 8000), HealthHandler) as server:
        print("算法镜健康检查：http://127.0.0.1:8000/health")
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass
