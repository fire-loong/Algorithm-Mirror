"""提供本地健康检查和学习诊断。"""

from dataclasses import asdict
import json
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlsplit

from .diagnosis import assess
from .interview import recommend_followup
from .model_diagnosis import with_model


MAX_DIAGNOSIS_BYTES = 8192


class HealthHandler(BaseHTTPRequestHandler):
    def do_GET(self) -> None:
        if urlsplit(self.path).path == "/health":
            self.send_json(HTTPStatus.OK, {"status": "正常", "service": "算法镜"})
        else:
            self.send_json(HTTPStatus.NOT_FOUND, {"error": "接口不存在"})

    def do_POST(self) -> None:
        path = urlsplit(self.path).path
        if path not in {"/diagnosis", "/interview-followup"}:
            self.send_json(HTTPStatus.NOT_FOUND, {"error": "接口不存在"})
            return
        lengths = self.headers.get_all("Content-Length", [])
        if self.headers.get("Transfer-Encoding") or len(lengths) != 1 or not lengths[0].isascii() or not lengths[0].isdigit():
            self.send_json(HTTPStatus.BAD_REQUEST, {"error": "请求长度无效"})
            return
        if len(lengths[0]) > 4 or int(lengths[0]) > MAX_DIAGNOSIS_BYTES:
            self.send_json(HTTPStatus.REQUEST_ENTITY_TOO_LARGE, {"error": "诊断记录过大"})
            return
        if self.headers.get_content_type() != "application/json":
            self.send_json(HTTPStatus.UNSUPPORTED_MEDIA_TYPE, {"error": "请求应为 JSON"})
            return
        self.connection.settimeout(3)
        try:
            size = int(lengths[0])
            body = self.rfile.read(size)
            if len(body) != size:
                raise ValueError("诊断记录不完整")
            payload = json.loads(body.decode("utf-8"))
            if path == "/interview-followup":
                result = asdict(recommend_followup(payload))
            else:
                use_model = payload.pop("use_model", False) if isinstance(payload, dict) else False
                if type(use_model) is not bool:
                    raise ValueError("use_model 必须为布尔值")
                report = assess(payload)
                result = asdict(with_model(report) if use_model else report)
        except (json.JSONDecodeError, UnicodeError, RecursionError):
            self.send_json(HTTPStatus.BAD_REQUEST, {"error": "诊断请求不是有效 JSON"})
        except ValueError as error:
            self.send_json(HTTPStatus.BAD_REQUEST, {"error": str(error)})
        except TimeoutError:
            self.send_json(HTTPStatus.REQUEST_TIMEOUT, {"error": "读取诊断请求超时"})
        else:
            self.send_json(HTTPStatus.OK, result)

    def log_message(self, format: str, *args) -> None:
        pass

    def send_json(self, status: HTTPStatus, payload: dict) -> None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)


if __name__ == "__main__":
    with ThreadingHTTPServer(("127.0.0.1", 8000), HealthHandler) as server:
        print("算法镜本地服务：http://127.0.0.1:8000")
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass
