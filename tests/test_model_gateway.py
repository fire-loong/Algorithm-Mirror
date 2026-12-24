import base64
import hashlib
import hmac
import json
import tempfile
import unittest
from contextlib import contextmanager
from http.client import HTTPConnection
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Thread
from unittest.mock import patch
from urllib.error import HTTPError, URLError

from server import model_gateway
from server.health import HealthHandler
from server.model_gateway import GatewayError, ModelConfig, Window, load_config


def _config(**changes):
    values = dict(
        base_url="https://maas-api.cn-huabei-1.xf-yun.com/v2",
        api_key="maas-fixture",
        chat_models=("spark-x2.6",),
        ocr_models=("xopdeepseekocr", "xoppaddleocrv16"),
        embedding_models=("xop3qwen8bembedding",),
        rerank_models=("xop3qwen8breranker",),
        embedding_path="/embeddings",
        rerank_path="/rerank",
        image_url="wss://spark-api.cn-huabei-1.xf-yun.com/v2.1/image",
        image_appid="app-fixture",
        image_key="image-key-fixture",
        image_secret="image-secret-fixture",
        image_qps=2,
    )
    values.update(changes)
    return ModelConfig(**values)


def _chat(text):
    return {"choices": [{"message": {"content": text}, "finish_reason": "stop"}]}


class ConfigTest(unittest.TestCase):
    def test_local_file_is_read_and_bearer_prefix_removed(self):
        data = {
            "maas": {
                "base_url": "https://maas-api.cn-huabei-1.xf-yun.com/v2",
                "auth": "Bearer ak-file-key",
                "endpoints": {
                    "chat": {"path": "/chat/completions", "models": [
                        {"id": "spark-x2.6", "type": "llm", "cap": ["text", "vision"]},
                        {"id": "xopdeepseekocr", "type": "ocr", "cap": ["ocr"]},
                    ]},
                    "embedding": {"path": "/embeddings", "models": [{"id": "xop3qwen8bembedding"}]},
                    "rerank": {"path": "/rerank", "models": [{"id": "xop3qwen8breranker"}]},
                },
            },
            "spark_image_wss": {
                "url": "wss://spark-api.cn-huabei-1.xf-yun.com/v2.1/image",
                "auth": {"appid": "app-file", "api_key": "key-file", "api_secret": "secret-file"},
                "qps": 2,
            },
        }
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "model.json"
            path.write_text(json.dumps(data), encoding="utf-8")
            config = load_config(env={}, config_path=path)
        self.assertEqual(config.api_key, "ak-file-key")
        self.assertEqual(config.chat_models, ("spark-x2.6",))
        self.assertEqual(config.ocr_models, ("xopdeepseekocr",))
        self.assertEqual((config.image_appid, config.image_key, config.image_secret), ("app-file", "key-file", "secret-file"))
        self.assertTrue(config.configured and config.image_configured)

    def test_environment_overrides_and_unsafe_base_url_falls_back(self):
        env = {
            "MAAS_API_KEY": "env-key", "MAAS_BASE_URL": "http://insecure.example/v2",
            "MAAS_CHAT_MODEL": "spark-x2.6-4b", "MAAS_OCR_MODEL": "xophunyuanocr",
            "SPARK_IMAGE_QPS": "9",
        }
        config = load_config(env=env, config_path=Path(tempfile.gettempdir()) / "missing-model.json")
        self.assertEqual(config.api_key, "env-key")
        self.assertEqual(config.base_url, model_gateway.MAAS_DEFAULT_URL)
        self.assertEqual(config.chat_models, ("spark-x2.6-4b",))
        self.assertEqual(config.ocr_models, ("xophunyuanocr",))
        self.assertEqual(config.image_qps, 2)

    def test_missing_configuration_is_reported(self):
        config = load_config(env={}, config_path=Path(tempfile.gettempdir()) / "missing-model.json")
        self.assertFalse(config.configured)
        self.assertFalse(config.image_configured)


class WindowTest(unittest.TestCase):
    def test_window_rejects_requests_over_limit(self):
        now = [0.0]
        window = Window(2, clock=lambda: now[0])
        self.assertTrue(window.allow())
        self.assertTrue(window.allow())
        self.assertFalse(window.allow())
        now[0] = 1.1
        self.assertTrue(window.allow())


class GatewayTest(unittest.TestCase):
    def setUp(self):
        self.config = _config()
        self.window = Window(1_000)
        for name, value in (
            ("load_config", lambda: self.config), ("_AI_WINDOW", self.window),
            ("_MODEL_SLOTS", model_gateway.BoundedSemaphore(8)),
            ("_CHAT_SLOTS", model_gateway.BoundedSemaphore(8)),
            ("_OCR_SLOTS", model_gateway.BoundedSemaphore(8)),
        ):
            patcher = patch.object(model_gateway, name, value)
            patcher.start()
            self.addCleanup(patcher.stop)

    @patch.object(model_gateway, "_post")
    def test_ocr_sends_cropped_image_with_bearer_header(self, post):
        post.return_value = _chat("拓扑排序\nif (left <= right)")
        result = model_gateway.ocr({"image": base64.b64encode(b"jpeg-bytes").decode(), "model": "xoppaddleocrv16"})
        self.assertEqual(result["text"], "拓扑排序\nif (left <= right)")
        self.assertEqual(result["model"], "xoppaddleocrv16")
        request = post.call_args.args[2]
        self.assertEqual(request["model"], "xoppaddleocrv16")
        self.assertEqual(request["temperature"], 0)
        self.assertEqual(request["messages"][0]["content"][1]["text"], model_gateway._OCR_PROMPT)
        url = request["messages"][0]["content"][0]["image_url"]["url"]
        self.assertTrue(url.startswith("data:image/jpeg;base64,"))
        self.assertNotIn("maas-fixture", json.dumps(request))

    @patch.object(model_gateway, "_post")
    def test_ocr_rejects_unknown_model_and_oversized_image(self, post):
        with self.assertRaises(GatewayError) as unknown:
            model_gateway.ocr({"image": base64.b64encode(b"x").decode(), "model": "spark-x2.6"})
        self.assertEqual((unknown.exception.status, unknown.exception.code), (400, "unsupported_model"))
        with patch.object(model_gateway, "OCR_IMAGE_BYTES", 2):
            with self.assertRaises(GatewayError) as oversized:
                model_gateway.ocr({"image": base64.b64encode(b"abc").decode()})
        self.assertEqual((oversized.exception.status, oversized.exception.code), (413, "invalid_image"))
        post.assert_not_called()

    @patch.object(model_gateway, "_post")
    def test_ocr_default_prefers_hunyuan_for_chinese_problem_text(self, post):
        post.return_value = _chat("拓扑排序")
        config = _config(ocr_models=("xopdeepseekocr", "xoppaddleocrv16", "xophunyuanocr"))
        with patch.object(model_gateway, "load_config", return_value=config):
            result = model_gateway.ocr({"image": base64.b64encode(b"x").decode()})
        self.assertEqual(result["model"], "xophunyuanocr")
        self.assertEqual(post.call_args.args[2]["model"], "xophunyuanocr")

    @patch.object(model_gateway, "_post")
    def test_ocr_rejects_truncated_or_long_provider_output(self, post):
        post.return_value = {"choices": [{"finish_reason": "length", "message": {"content": "半截"}}]}
        with self.assertRaises(GatewayError) as truncated:
            model_gateway.ocr({"image": base64.b64encode(b"x").decode()})
        self.assertEqual((truncated.exception.status, truncated.exception.code), (502, "provider_truncated"))
        post.return_value = _chat("字" * 20_001)
        with self.assertRaises(GatewayError) as long:
            model_gateway.ocr({"image": base64.b64encode(b"x").decode()})
        self.assertEqual(long.exception.code, "provider_result_too_long")

    def test_degenerate_ocr_detects_sentence_loop_but_keeps_normal_code(self):
        self.assertTrue(model_gateway._degenerate_ocr("请勿修改内容，否则会直接删除。" * 20))
        self.assertTrue(model_gateway._degenerate_ocr("\n".join(["同一句重复的题面文字"] * 6)))
        normal = "拓扑排序\n给定 1 ≤ n ≤ 10^5，按入度输出拓扑序。\n" \
                 "if (left <= right) {\n    indegree[v] -= 1;\n}\nO(n log n)"
        self.assertFalse(model_gateway._degenerate_ocr(normal))
        repeated_code = "if (left <= right) {\n    indegree[v] -= 1;\n}\n" * 2
        self.assertFalse(model_gateway._degenerate_ocr(repeated_code))

    @patch.object(model_gateway, "_post")
    def test_ocr_rejects_degenerate_repetition(self, post):
        post.return_value = _chat("这是模型复读出来的同一句话。" * 20)
        with self.assertRaises(GatewayError) as failure:
            model_gateway.ocr({"image": base64.b64encode(b"x").decode()})
        self.assertEqual((failure.exception.status, failure.exception.code), (502, "provider_invalid_response"))

    @patch.object(model_gateway, "_post")
    def test_explain_uses_lesson_allowlist_and_validates_shape(self, post):
        post.return_value = _chat('{"explanation":"闭区间只剩一个位置时仍要比较。","hint":"检查 left 与 right 是否相等。"}')
        result = model_gateway.explain({
            "lesson_id": "binary-boundary", "step": 3, "state": "left=0 right=0",
            "chosen": "跳过循环", "answer": "再比较一次", "cause": "把闭区间当成半开区间",
        })
        self.assertEqual(result["hint"], "检查 left 与 right 是否相等。")
        body = post.call_args.args[2]
        self.assertEqual(body["model"], "spark-x2.6")
        self.assertEqual(body["thinking"], {"type": "disabled"})
        self.assertIn("binary-boundary", body["messages"][1]["content"])
        for text in ("{broken", '{"explanation":"a"}', '{"explanation":"a","hint":"b","extra":"c"}',
                     '{"explanation":"```x```","hint":"b"}', '{"explanation":"' + "长" * 161 + '","hint":"b"}'):
            with self.subTest(text=text):
                post.return_value = _chat(text)
                with self.assertRaises(GatewayError) as failure:
                    model_gateway.explain({
                        "lesson_id": "binary-boundary", "step": 1, "state": "s",
                        "chosen": "a", "answer": "b", "cause": "c",
                    })
                self.assertEqual(failure.exception.status, 502)
        with self.assertRaises(GatewayError) as unknown:
            model_gateway.explain({
                "lesson_id": "not-a-lesson", "step": 1, "state": "s",
                "chosen": "a", "answer": "b", "cause": "c",
            })
        self.assertEqual((unknown.exception.status, unknown.exception.code), (400, "invalid_lesson_step"))

    @staticmethod
    def _explain_input():
        return {"lesson_id": "binary-boundary", "step": 1, "state": "s",
                "chosen": "a", "answer": "b", "cause": "c"}

    @patch.object(model_gateway, "_post")
    def test_explain_falls_back_to_next_model_on_invalid_reply(self, post):
        config = _config(chat_models=("xopdeepseekv4flash0731", "spark-x2.6-4b"))
        with patch.object(model_gateway, "load_config", return_value=config):
            post.side_effect = [
                _chat('{"explanation":"只有解释字段"}'),
                _chat('{"explanation":"闭区间要比较到左右相等。","hint":"检查 left 与 right。"}'),
            ]
            result = model_gateway.explain(self._explain_input())
        self.assertEqual(result["model"], "spark-x2.6-4b")
        self.assertEqual(result["hint"], "检查 left 与 right。")
        self.assertEqual(post.call_count, 2)
        self.assertEqual(post.call_args_list[0].args[2]["model"], "xopdeepseekv4flash0731")
        self.assertEqual(post.call_args_list[1].args[2]["model"], "spark-x2.6-4b")

    @patch.object(model_gateway, "_post")
    def test_explain_falls_back_when_primary_model_rejected(self, post):
        config = _config(chat_models=("unordered-model", "spark-x2.6-1.7b"))
        with patch.object(model_gateway, "load_config", return_value=config):
            post.side_effect = [
                GatewayError(502, "provider_rejected"),
                _chat('{"explanation":"换用已订购模型生成解释。","hint":"再核对一次边界。"}'),
            ]
            result = model_gateway.explain(self._explain_input())
        self.assertEqual(result["model"], "spark-x2.6-1.7b")
        self.assertEqual(post.call_count, 2)

    @patch.object(model_gateway, "_post")
    def test_explain_does_not_retry_timeout_or_upstream_rate_limit(self, post):
        config = _config(chat_models=("m-a", "m-b"))
        with patch.object(model_gateway, "load_config", return_value=config):
            post.side_effect = GatewayError(504, "provider_timeout")
            with self.assertRaises(GatewayError) as timeout:
                model_gateway.explain(self._explain_input())
            self.assertEqual(timeout.exception.code, "provider_timeout")
            self.assertEqual(post.call_count, 1)

            post.reset_mock()
            post.side_effect = GatewayError(429, "provider_rejected")
            with self.assertRaises(GatewayError) as limited:
                model_gateway.explain(self._explain_input())
            self.assertEqual(limited.exception.status, 429)
            self.assertEqual(post.call_count, 1)

    def test_json_object_extracts_object_wrapped_in_prose_or_fence(self):
        value = model_gateway._json_object('好的，结果如下：{"explanation":"a","hint":"b"} 请查收')
        self.assertEqual(value, {"explanation": "a", "hint": "b"})
        self.assertEqual(model_gateway._json_object('```json\n{"a": 1}\n```'), {"a": 1})
        with self.assertRaises(GatewayError):
            model_gateway._json_object("{broken")

    @patch.object(model_gateway, "_post")
    def test_embedding_and_rerank_return_validated_shapes(self, post):
        post.return_value = {"data": [{"embedding": [0.1, 0.2, 0.3]}]}
        result = model_gateway.embedding({"text": "二分查找缩小候选区间"})
        self.assertEqual((result["dimensions"], result["model"]), (3, "xop3qwen8bembedding"))

        post.return_value = {"results": [{"index": 0, "relevance_score": 0.2}, {"index": 1, "relevance_score": 0.9}]}
        ranked = model_gateway.rerank({"query": "闭区间二分查找", "documents": ["番茄种植", "二分查找"]})
        self.assertEqual([item["index"] for item in ranked["results"]], [1, 0])

        post.return_value = {"results": [{"index": 5, "relevance_score": 0.9}]}
        with self.assertRaises(GatewayError) as invalid:
            model_gateway.rerank({"query": "q", "documents": ["a"]})
        self.assertEqual(invalid.exception.status, 502)

    @patch.object(model_gateway, "urlopen")
    def test_provider_errors_are_mapped_without_leaking_credentials(self, opened):
        body = b'{"error":{"message":"bad maas-fixture key"}}'
        opened.side_effect = HTTPError("https://provider", 429, "limited", {}, None)
        with self.assertRaises(GatewayError) as limited:
            model_gateway._post(self.config, "/chat/completions", {})
        self.assertEqual((limited.exception.status, limited.exception.code), (429, "provider_rejected"))
        self.assertNotIn("maas-fixture", str(limited.exception))

        opened.side_effect = URLError(TimeoutError())
        with self.assertRaises(GatewayError) as timeout:
            model_gateway._post(self.config, "/chat/completions", {})
        self.assertEqual((timeout.exception.status, timeout.exception.code), (504, "provider_unavailable"))

        opened.side_effect = None
        opened.return_value.__enter__.return_value.read.return_value = body
        with self.assertRaises(GatewayError) as rejected:
            model_gateway._post(self.config, "/chat/completions", {})
        self.assertEqual((rejected.exception.status, rejected.exception.code), (502, "provider_invalid_response"))
        self.assertNotIn("maas-fixture", str(rejected.exception))

    @patch.object(model_gateway, "_post")
    def test_unconfigured_provider_is_rejected_before_network(self, post):
        with patch.object(model_gateway, "load_config", return_value=_config(api_key="")):
            with self.assertRaises(GatewayError) as failure:
                model_gateway.ocr({"image": base64.b64encode(b"x").decode()})
        self.assertEqual((failure.exception.status, failure.exception.code), (503, "model_unconfigured"))
        post.assert_not_called()


class ImageChannelTest(unittest.TestCase):
    def test_signature_uses_image_secret_and_official_host_only(self):
        config = _config()
        url = model_gateway.image_signed_url(config, "Fri, 19 Dec 2026 00:00:00 GMT")
        self.assertTrue(url.startswith("wss://spark-api.cn-huabei-1.xf-yun.com/v2.1/image?"))
        canonical = (
            "host: spark-api.cn-huabei-1.xf-yun.com\n"
            "date: Fri, 19 Dec 2026 00:00:00 GMT\n"
            "GET /v2.1/image HTTP/1.1"
        )
        signature = base64.b64encode(
            hmac.new(b"image-secret-fixture", canonical.encode(), hashlib.sha256).digest()
        ).decode()
        authorization = (
            'api_key="image-key-fixture", algorithm="hmac-sha256", '
            f'headers="host date request-line", signature="{signature}"'
        )
        expected = base64.b64encode(authorization.encode()).decode()
        self.assertIn("authorization=" + expected.replace("+", "%2B").replace("/", "%2F").replace("=", "%3D"), url)
        self.assertNotIn("maas-fixture", url)

    def test_image_channel_cannot_reuse_maas_key(self):
        with self.assertRaises(GatewayError) as failure:
            model_gateway.image_signed_url(_config(image_appid="", image_key="", image_secret=""))
        self.assertEqual((failure.exception.status, failure.exception.code), (503, "image_unconfigured"))
        with self.assertRaises(GatewayError):
            model_gateway.image_signed_url(_config(image_url="wss://example.com/v2.1/image"))

    def test_image_qps_limit_is_two(self):
        window = Window(2)
        self.assertTrue(window.allow())
        self.assertTrue(window.allow())
        self.assertFalse(window.allow())


class _ProviderHandler(BaseHTTPRequestHandler):
    captured = {}

    def do_POST(self):
        length = int(self.headers.get("Content-Length", "0"))
        raw = self.rfile.read(length)
        type(self).captured = {
            "path": self.path, "auth": self.headers.get("Authorization"), "body": json.loads(raw),
        }
        reply = json.dumps({
            "choices": [{"finish_reason": "stop", "message": {"content": "拓扑排序\nif (left <= right)"}}],
        }).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(reply)))
        self.end_headers()
        self.wfile.write(reply)

    def log_message(self, format: str, *args) -> None:
        pass


@contextmanager
def _running(handler):
    with ThreadingHTTPServer(("127.0.0.1", 0), handler) as server:
        thread = Thread(target=server.serve_forever, kwargs={"poll_interval": 0.01})
        thread.start()
        try:
            yield server
        finally:
            server.shutdown()
            thread.join()


class GatewayHttpEndToEndTest(unittest.TestCase):
    def test_ocr_route_reaches_mock_provider_with_isolated_bearer(self):
        _ProviderHandler.captured = {}
        with _running(_ProviderHandler) as provider:
            config = _config(base_url=f"http://127.0.0.1:{provider.server_address[1]}")
            with patch.object(model_gateway, "load_config", return_value=config), \
                    patch.object(model_gateway, "_AI_WINDOW", Window(1_000)), \
                    patch.object(model_gateway, "_OCR_SLOTS", model_gateway.BoundedSemaphore(2)), \
                    _running(HealthHandler) as gateway:
                connection = HTTPConnection(*gateway.server_address, timeout=5)
                try:
                    payload = json.dumps({"image": base64.b64encode(b"jpeg-bytes").decode()})
                    connection.request("POST", "/ai/ocr", payload, {"Content-Type": "application/json"})
                    response = connection.getresponse()
                    data = json.load(response)
                finally:
                    connection.close()
        self.assertEqual(response.status, 200)
        self.assertEqual(data["text"], "拓扑排序\nif (left <= right)")
        captured = _ProviderHandler.captured
        self.assertEqual(captured["path"], "/chat/completions")
        self.assertEqual(captured["auth"], "Bearer maas-fixture")
        self.assertTrue(captured["body"]["messages"][0]["content"][0]["image_url"]["url"]
                        .startswith("data:image/jpeg;base64,"))
        self.assertNotIn("maas-fixture", json.dumps(data))
        self.assertNotIn("image-key-fixture", json.dumps(data))


if __name__ == "__main__":
    unittest.main()
