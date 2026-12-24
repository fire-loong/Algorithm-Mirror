"""提供本地健康检查和学习诊断。"""

from dataclasses import asdict
import json
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from socket import SHUT_WR
from time import monotonic
from urllib.parse import urlsplit

from .access import ClientGuard, Rejection
from .diagnosis import assess
from .interview import recommend_followup
from .model_diagnosis import with_model
from .model_gateway import GatewayError, dispatch


MAX_DIAGNOSIS_BYTES = 8192
MAX_AI_BYTES = 16384
MAX_OCR_BYTES = 4_600_000

# 本地开发默认不配置 AM_CLIENT_TOKEN，鉴权关闭；生产经 gateway.env 注入令牌后启用。
_default_guard: ClientGuard | None = None


def get_guard() -> ClientGuard:
    global _default_guard
    if _default_guard is None:
        _default_guard = ClientGuard.from_env()
    return _default_guard


class HealthHandler(BaseHTTPRequestHandler):
    def do_GET(self) -> None:
        if urlsplit(self.path).path == "/health":
            self.send_json(HTTPStatus.OK, {"status": "正常", "service": "算法镜"})
        else:
            self.send_json(HTTPStatus.NOT_FOUND, {"error": "接口不存在"})

    def do_POST(self) -> None:
        path = urlsplit(self.path).path
        if path in {"/ai/ocr", "/ai/explain", "/ai/embedding", "/ai/rerank", "/ai/image"}:
            self.handle_model(path)
            return
        if path not in {"/diagnosis", "/interview-followup"}:
            self.send_json(HTTPStatus.NOT_FOUND, {"error": "接口不存在"})
            return
        lengths = self.headers.get_all("Content-Length", [])
        if self.headers.get("Transfer-Encoding") or len(lengths) != 1 or not lengths[0].isascii() or not lengths[0].isdigit():
            self.send_json(HTTPStatus.BAD_REQUEST, {"error": "请求长度无效"})
            return
        if len(lengths[0]) > 4 or int(lengths[0]) > MAX_DIAGNOSIS_BYTES:
            self.send_json(HTTPStatus.REQUEST_ENTITY_TOO_LARGE, {"error": "诊断记录过大"})
            self.finish_oversized_request(lengths[0])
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
            rejection = self.client_guard().check(path, self.headers, self.client_address)
            if rejection is not None:
                self.send_guard_rejection(rejection, model_route=False)
                return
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

    def handle_model(self, path: str) -> None:
        """把云端模型请求限制在服务端网关内，正文不写日志、不落盘。"""
        limit = MAX_OCR_BYTES if path == "/ai/ocr" else MAX_AI_BYTES
        lengths = self.headers.get_all("Content-Length", [])
        if self.headers.get("Transfer-Encoding") or len(lengths) != 1 or not lengths[0].isascii() or not lengths[0].isdigit():
            self.send_json(HTTPStatus.BAD_REQUEST, {"status": "error", "error": "invalid_length"})
            return
        if len(lengths[0]) > 7 or int(lengths[0]) > limit:
            self.send_json(HTTPStatus.REQUEST_ENTITY_TOO_LARGE, {"status": "error", "error": "request_too_large"})
            self.finish_oversized_request(lengths[0])
            return
        if self.headers.get_content_type() != "application/json":
            self.send_json(HTTPStatus.UNSUPPORTED_MEDIA_TYPE, {"status": "error", "error": "json_required"})
            return
        self.connection.settimeout(35 if path == "/ai/ocr" else 10)
        try:
            size = int(lengths[0])
            body = self.rfile.read(size)
            if len(body) != size:
                raise ValueError("incomplete")
            payload = json.loads(body.decode("utf-8"))
            if not isinstance(payload, dict):
                raise ValueError("object")
            rejection = self.client_guard().check(path, self.headers, self.client_address)
            if rejection is not None:
                self.send_guard_rejection(rejection, model_route=True)
                return
            result = dispatch(path, payload)
        except (json.JSONDecodeError, UnicodeError, RecursionError, ValueError):
            self.send_json(HTTPStatus.BAD_REQUEST, {"status": "error", "error": "invalid_json"})
        except TimeoutError:
            self.send_json(HTTPStatus.REQUEST_TIMEOUT, {"status": "error", "error": "read_timeout"})
        except GatewayError as error:
            self.send_json(HTTPStatus(error.status), {"status": "error", "error": error.code})
        except (OSError, KeyError, TypeError):
            self.send_json(HTTPStatus.SERVICE_UNAVAILABLE, {"status": "error", "error": "gateway_failure"})
        else:
            self.send_json(HTTPStatus.OK, result)

    def log_message(self, format: str, *args) -> None:
        pass

    def finish_oversized_request(self, length: str) -> None:
        # Windows can reset a connection closed with unread data before the client reads the 413.
        deadline = monotonic() + 0.25
        remaining = min(int(length), 65_536) if len(length) <= 5 else 65_536
        try:
            self.connection.shutdown(SHUT_WR)
            while remaining > 0:
                seconds_left = deadline - monotonic()
                if seconds_left <= 0:
                    break
                self.connection.settimeout(seconds_left)
                chunk = self.rfile.read1(min(remaining, 8192))
                if not chunk:
                    break
                remaining -= len(chunk)
        except OSError:
            pass

    def send_json(self, status: HTTPStatus, payload: dict) -> None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def client_guard(self) -> ClientGuard:
        # 测试可在 ThreadingHTTPServer 实例上挂 client_guard 注入隔离配置。
        return getattr(self.server, "client_guard", None) or get_guard()

    def send_guard_rejection(self, rejection: Rejection, *, model_route: bool) -> None:
        if model_route:
            self.send_json(
                HTTPStatus(rejection.status),
                {"status": "error", "error": rejection.code},
            )
            return
        messages = {
            "unauthorized": "客户端未授权",
            "rate_limited": "请求过于频繁，请稍后再试",
            "quota_exceeded": "今日云端体验额度已用完",
        }
        self.send_json(
            HTTPStatus(rejection.status),
            {"error": messages.get(rejection.code, "请求被拒绝")},
        )


if __name__ == "__main__":
    with ThreadingHTTPServer(("127.0.0.1", 8000), HealthHandler) as server:
        print("算法镜本地服务：http://127.0.0.1:8000")
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass
