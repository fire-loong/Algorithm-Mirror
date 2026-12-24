"""云端模型网关：只在服务端持有 Provider 凭据，向客户端返回受约束的结果。"""

import base64
import binascii
import hashlib
import hmac
import json
import os
import re
from collections import deque
from dataclasses import dataclass
from email.utils import formatdate
from http.client import HTTPException
from pathlib import Path
from threading import BoundedSemaphore, Lock
from time import monotonic
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode, urlsplit
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[1]

MAAS_DEFAULT_URL = "https://maas-api.cn-huabei-1.xf-yun.com/v2"
IMAGE_DEFAULT_URL = "wss://spark-api.cn-huabei-1.xf-yun.com/v2.1/image"
# 2026-12-24 账号订单切换后，默认可用目录以 maas_models.json 为准：
# 讲解/诊断主模型为 xopdeepseekv4flash0731，两个 spark 轻量模型作为白名单备选。
CHAT_MODELS = ("xopdeepseekv4flash0731", "spark-x2.6-4b", "spark-x2.6-1.7b")
OCR_MODELS = ("xopdeepseekocr",)
# 质量排序保留历史中文题面评测结论；实际选择会与当前配置的 OCR 白名单取交集，
# 新账号仅订购 xopdeepseekocr 时即使用它。
OCR_PREFERENCE = ("xophunyuanocr", "xoppaddleocrv16", "xopdeepseekocr")
EMBEDDING_MODELS = ("xop3qwen8bembedding",)
RERANK_MODELS = ("xop3qwen8breranker",)

OCR_IMAGE_BYTES = 3_000_000
OCR_TEXT_CHARS = 20_000
EXPLAIN_TEXT_CHARS = 160
EMBEDDING_INPUT_CHARS = 2_000
RERANK_DOCUMENTS = 20
RERANK_DOCUMENT_CHARS = 500
_PROVIDER_RESPONSE_BYTES = 512_000
_PROVIDER_TIMEOUT = 30
# 2026-12-24 实测（两张合成算法题面图、各 2 次）：xopdeepseekocr 对冗长的转写指令会
# 诱发幻觉扩写，在 temperature=0 下甚至整句复读到 max_tokens；改用最短的“只输出原文”
# 指令后 4/4 完整命中（中文、10^5、<=、代码缩进、O(n log n)），延迟约 0.6-1.0s。
_OCR_PROMPT = "识别图片中的文字，只输出原文。"
_EXPLAIN_PROMPT = (
    "你是算法学习助教。只依据给定的课程、步骤状态与确定性判定，写一段解释和一条下一步提示。"
    "不改变正确答案，不新增题目事实，不输出 Markdown、代码块或英文长句。"
    '只返回 JSON：{"explanation":"不超过 120 个汉字的解释","hint":"不超过 60 个汉字的提示"}。'
)
_OFFICIAL_HOST = "spark-api.cn-huabei-1.xf-yun.com"
_IMAGE_PATH = "/v2.1/image"
_FENCE = re.compile(r"```(?:json)?\s*([\s\S]*?)\s*```", re.IGNORECASE)


class GatewayError(Exception):
    """客户端可见的错误，不含 Provider 原文与凭据。"""

    def __init__(self, status: int, code: str):
        super().__init__(code)
        self.status = status
        self.code = code


@dataclass(frozen=True)
class ModelConfig:
    base_url: str
    api_key: str
    chat_models: tuple[str, ...]
    ocr_models: tuple[str, ...]
    embedding_models: tuple[str, ...]
    rerank_models: tuple[str, ...]
    embedding_path: str
    rerank_path: str
    image_url: str
    image_appid: str
    image_key: str
    image_secret: str
    image_qps: int

    @property
    def configured(self) -> bool:
        return bool(self.api_key and self.chat_models and self.ocr_models)

    @property
    def image_configured(self) -> bool:
        return bool(self.image_appid and self.image_key and self.image_secret)


def _models(entries) -> tuple[str, ...]:
    found = []
    for item in entries if isinstance(entries, list) else ():
        model_id = item.get("id") if isinstance(item, dict) else None
        if isinstance(model_id, str) and model_id and model_id not in found:
            found.append(model_id)
    return tuple(found)


def _typed_models(entries, kind: str, capability: str | None = None) -> tuple[str, ...]:
    selected = [
        item for item in (entries if isinstance(entries, list) else ())
        if isinstance(item, dict) and item.get("type") == kind
        and (capability is None or capability in (item.get("cap") or ()))
    ]
    return _models(selected)


def load_config(env=None, config_path: Path | None = None) -> ModelConfig:
    """优先读取本地 model.json，再由环境变量覆盖；文件不存在时只用环境变量。"""
    values = os.environ if env is None else env
    path = config_path or Path(values.get("MODEL_CONFIG_FILE") or ROOT / "model.json")
    data = {}
    if Path(path).is_file():
        try:
            data = json.loads(Path(path).read_text(encoding="utf-8"))
        except (OSError, ValueError):
            data = {}
    maas = data.get("maas") if isinstance(data, dict) else None
    maas = maas if isinstance(maas, dict) else {}
    endpoints = maas.get("endpoints") if isinstance(maas.get("endpoints"), dict) else {}
    chat = endpoints.get("chat") if isinstance(endpoints.get("chat"), dict) else {}
    embedding = endpoints.get("embedding") if isinstance(endpoints.get("embedding"), dict) else {}
    rerank = endpoints.get("rerank") if isinstance(endpoints.get("rerank"), dict) else {}
    image = data.get("spark_image_wss") if isinstance(data, dict) else None
    image = image if isinstance(image, dict) else {}
    image_auth = image.get("auth") if isinstance(image.get("auth"), dict) else {}

    auth = maas.get("auth") if isinstance(maas.get("auth"), str) else ""
    key = auth[7:].strip() if auth[:7].lower() == "bearer " else auth.strip()
    key = (values.get("MAAS_API_KEY") or key).strip()
    base_url = (values.get("MAAS_BASE_URL") or maas.get("base_url") or MAAS_DEFAULT_URL).strip()
    chat_models = _typed_models(chat.get("models"), "llm")
    ocr_models = _typed_models(chat.get("models"), "ocr")
    embedding_models = _models(embedding.get("models")) or EMBEDDING_MODELS
    rerank_models = _models(rerank.get("models")) or RERANK_MODELS
    for name, models in (("MAAS_CHAT_MODEL", chat_models), ("MAAS_OCR_MODEL", ocr_models)):
        override = (values.get(name) or "").strip()
        if override:
            models = (override,)
        if name == "MAAS_CHAT_MODEL":
            chat_models = models or CHAT_MODELS
        else:
            ocr_models = models or OCR_MODELS
    embedding_models = ((values.get("MAAS_EMBEDDING_MODEL") or "").strip(),) if values.get("MAAS_EMBEDDING_MODEL") else embedding_models
    rerank_models = ((values.get("MAAS_RERANK_MODEL") or "").strip(),) if values.get("MAAS_RERANK_MODEL") else rerank_models
    try:
        qps = int(values.get("SPARK_IMAGE_QPS") or image.get("qps") or 2)
    except (TypeError, ValueError):
        qps = 2
    return ModelConfig(
        base_url=base_url if base_url.startswith("https://") else MAAS_DEFAULT_URL,
        api_key=key,
        chat_models=tuple(model for model in chat_models if model) or CHAT_MODELS,
        ocr_models=tuple(model for model in ocr_models if model) or OCR_MODELS,
        embedding_models=tuple(model for model in embedding_models if model) or EMBEDDING_MODELS,
        rerank_models=tuple(model for model in rerank_models if model) or RERANK_MODELS,
        embedding_path=embedding.get("path") if isinstance(embedding.get("path"), str) else "/embeddings",
        rerank_path=rerank.get("path") if isinstance(rerank.get("path"), str) else "/rerank",
        image_url=values.get("SPARK_IMAGE_URL") or image.get("url") or IMAGE_DEFAULT_URL,
        image_appid=(values.get("SPARK_IMAGE_APPID") or image_auth.get("appid") or "").strip(),
        image_key=(values.get("SPARK_IMAGE_API_KEY") or image_auth.get("api_key") or "").strip(),
        image_secret=(values.get("SPARK_IMAGE_API_SECRET") or image_auth.get("api_secret") or "").strip(),
        image_qps=max(1, min(qps, 2)),
    )


class Window:
    """线程安全的滑动窗口限流器，时钟可注入以便测试。"""

    def __init__(self, limit: int, seconds: float = 1.0, clock=monotonic):
        self.limit = limit
        self.seconds = seconds
        self.clock = clock
        self._marks = deque()
        self._lock = Lock()

    def allow(self) -> bool:
        now = self.clock()
        with self._lock:
            while self._marks and now - self._marks[0] >= self.seconds:
                self._marks.popleft()
            if len(self._marks) >= self.limit:
                return False
            self._marks.append(now)
            return True


_AI_WINDOW = Window(10)
_CHAT_SLOTS = BoundedSemaphore(4)
_OCR_SLOTS = BoundedSemaphore(2)
_MODEL_SLOTS = BoundedSemaphore(4)
_IMAGE_WINDOW = Window(2)


def _guard(window: Window) -> None:
    if not window.allow():
        raise GatewayError(429, "rate_limited")


def _post(config: ModelConfig, path: str, payload: dict) -> dict:
    if not config.api_key:
        raise GatewayError(503, "model_unconfigured")
    request = Request(
        config.base_url.rstrip("/") + path,
        data=json.dumps(payload, ensure_ascii=False).encode("utf-8"),
        headers={"Content-Type": "application/json"}, method="POST",
    )
    request.add_unredirected_header("Authorization", "Bearer " + config.api_key)
    try:
        with urlopen(request, timeout=_PROVIDER_TIMEOUT) as response:
            body = response.read(_PROVIDER_RESPONSE_BYTES + 1)
    except HTTPError as error:
        status = error.code
        error.close()
        raise GatewayError(429 if status == 429 else 502, "provider_rejected") from None
    except URLError as error:
        raise GatewayError(504 if isinstance(error.reason, TimeoutError) else 503, "provider_unavailable") from None
    except TimeoutError:
        raise GatewayError(504, "provider_timeout") from None
    except (OSError, HTTPException, ValueError):
        raise GatewayError(503, "provider_unavailable") from None
    if len(body) > _PROVIDER_RESPONSE_BYTES:
        raise GatewayError(502, "provider_response_too_large")
    try:
        data = json.loads(body)
    except (ValueError, RecursionError):
        raise GatewayError(502, "provider_invalid_response") from None
    if not isinstance(data, dict) or data.get("error"):
        raise GatewayError(502, "provider_invalid_response")
    return data


def _content(data: dict) -> str:
    choices = data.get("choices")
    if not isinstance(choices, list) or not choices or not isinstance(choices[0], dict):
        raise GatewayError(502, "provider_invalid_response")
    message = choices[0].get("message")
    if not isinstance(message, dict) or not isinstance(message.get("content"), str):
        raise GatewayError(502, "provider_invalid_response")
    text = message["content"].strip()
    if not text:
        raise GatewayError(502, "provider_empty_response")
    return text


def _fields(payload, required: dict[str, type], allow_model: bool = False) -> None:
    extra = {"model"} if allow_model else set()
    if not isinstance(payload, dict) or not set(payload) <= set(required) | extra:
        raise GatewayError(400, "invalid_fields")
    for name, kind in required.items():
        value = payload.get(name)
        if kind is int:
            if type(value) is not int:
                raise GatewayError(400, "invalid_" + name)
        elif kind is str:
            if not isinstance(value, str) or not value.strip():
                raise GatewayError(400, "invalid_" + name)
        elif not isinstance(value, kind):
            raise GatewayError(400, "invalid_" + name)


def _limit_text(value: str, limit: int, code: str) -> str:
    value = value.strip()
    if len(value) > limit:
        raise GatewayError(400, code)
    return value


def _lesson_ids() -> frozenset[str]:
    try:
        data = json.loads((ROOT / "shared/course-lessons.json").read_text(encoding="utf-8"))
        return frozenset(item["id"] for item in data["lessons"] if isinstance(item.get("id"), str))
    except (OSError, ValueError, KeyError, TypeError):
        return frozenset()


def _ready(config: ModelConfig) -> None:
    if not config.configured:
        raise GatewayError(503, "model_unconfigured")


def _default_ocr(config: ModelConfig) -> str:
    """按中文算法题实测质量排序，而不是沿用配置文件里的枚举顺序。"""
    return next((model for model in OCR_PREFERENCE if model in config.ocr_models), config.ocr_models[0])


def _degenerate_ocr(text: str) -> bool:
    """检测 OCR 模型偶发的整句复读（同一句循环到输出上限）。

    按句读/换行切分并统计长度不短的相同片段；代码里的短括号、分号行不足 8 字，不会误判。
    """
    counts: dict[str, int] = {}
    for chunk in re.split(r"[\r\n。！？!?；;]+", text):
        segment = re.sub(r"\s+", "", chunk)
        if len(segment) < 8:
            continue
        counts[segment] = counts.get(segment, 0) + 1
        if counts[segment] >= 5:
            return True
    return False


def ocr(payload: dict) -> dict:
    _fields(payload, {"image": str}, allow_model=True)
    encoded = payload["image"].strip()
    try:
        raw = base64.b64decode(encoded, validate=True)
    except (binascii.Error, ValueError):
        raise GatewayError(400, "invalid_image") from None
    if not raw or len(raw) > OCR_IMAGE_BYTES:
        raise GatewayError(413 if raw else 400, "invalid_image")
    config = load_config()
    _ready(config)
    model = payload.get("model") or _default_ocr(config)
    if model not in config.ocr_models:
        raise GatewayError(400, "unsupported_model")
    _guard(_AI_WINDOW)
    if not _OCR_SLOTS.acquire(blocking=False):
        raise GatewayError(429, "busy")
    try:
        data = _post(config, "/chat/completions", {
            # xopdeepseekocr 实测接受 4096（8192 会返回 code=10012 / HTTP 500）；
            # 给长题面/代码留足预算，命中 length 时下方仍会按截断显式报错。
            # temperature=0 配合最短转写指令最稳定（见 _OCR_PROMPT 实测记录）。
            "model": model, "stream": False, "temperature": 0, "max_tokens": 4096,
            "messages": [{"role": "user", "content": [
                {"type": "image_url", "image_url": {"url": "data:image/jpeg;base64," + encoded}},
                {"type": "text", "text": _OCR_PROMPT},
            ]}],
        })
    finally:
        _OCR_SLOTS.release()
    choices = data.get("choices")
    if (isinstance(choices, list) and choices and isinstance(choices[0], dict)
            and choices[0].get("finish_reason") == "length"):
        raise GatewayError(502, "provider_truncated")
    text = _content(data)
    if _degenerate_ocr(text):
        raise GatewayError(502, "provider_invalid_response")
    if len(text) > OCR_TEXT_CHARS:
        raise GatewayError(502, "provider_result_too_long")
    return {"status": "ok", "text": text, "model": model}


def _json_object(text: str) -> dict:
    fenced = _FENCE.fullmatch(text)
    candidate = fenced[1] if fenced else text
    try:
        value = json.loads(candidate)
    except (ValueError, RecursionError):
        # 兼容模型在 JSON 外夹带一句开场白/结束语：截取最外层花括号再解析一次。
        start, end = candidate.find("{"), candidate.rfind("}")
        if start == -1 or end <= start:
            raise GatewayError(502, "provider_invalid_response") from None
        try:
            value = json.loads(candidate[start:end + 1])
        except (ValueError, RecursionError):
            raise GatewayError(502, "provider_invalid_response") from None
    if not isinstance(value, dict):
        raise GatewayError(502, "provider_invalid_response")
    return value


# 仅对“返回内容不可用/模型方拒绝（如该模型未订购 403）”换备选模型重试；
# 限流(429)、超时(504)、连接(503)多为端点级问题，换模型同样要等待，
# 还会耗尽 Android 端 12s 读预算，因此直接抛出。
_EXPLAIN_FALLBACK_CODES = frozenset({
    "provider_invalid_response", "provider_empty_response", "provider_rejected",
})


def _explain_once(config: ModelConfig, model: str, lesson_id: str, step: int,
                  state: str, chosen: str, answer: str, cause: str) -> dict[str, str]:
    data = _post(config, "/chat/completions", {
        "model": model, "stream": False, "temperature": 0.3,
        "max_completion_tokens": 600, "thinking": {"type": "disabled"},
        "messages": [
            {"role": "system", "content": _EXPLAIN_PROMPT},
            {"role": "user", "content": json.dumps({
                "lesson_id": lesson_id, "step": step, "state": state,
                "chosen": chosen, "answer": answer, "cause": cause,
            }, ensure_ascii=False)},
        ],
    })
    value = _json_object(_content(data))
    # 客户端契约要求恰好两个字段，多余字段同样视为无效，交给备选模型重试。
    if set(value) != {"explanation", "hint"}:
        raise GatewayError(502, "provider_invalid_response")
    texts = {}
    for name in ("explanation", "hint"):
        text = value[name]
        if not isinstance(text, str) or not text.strip() or len(text.strip()) > EXPLAIN_TEXT_CHARS or "```" in text:
            raise GatewayError(502, "provider_invalid_response")
        texts[name] = text.strip()
    return texts


def explain(payload: dict) -> dict:
    _fields(payload, {"lesson_id": str, "step": int, "state": str, "chosen": str, "answer": str, "cause": str})
    lesson_id = payload["lesson_id"].strip()
    if lesson_id not in _lesson_ids() or not 1 <= payload["step"] <= 200:
        raise GatewayError(400, "invalid_lesson_step")
    state = _limit_text(payload["state"], 400, "state_too_long")
    chosen = _limit_text(payload["chosen"], 120, "choice_too_long")
    answer = _limit_text(payload["answer"], 120, "choice_too_long")
    cause = _limit_text(payload["cause"], 120, "cause_too_long")
    config = load_config()
    _ready(config)
    _guard(_AI_WINDOW)
    if not _CHAT_SLOTS.acquire(blocking=False):
        raise GatewayError(429, "busy")
    last_error: GatewayError | None = None
    try:
        for model in config.chat_models:
            try:
                texts = _explain_once(
                    config, model, lesson_id, payload["step"], state, chosen, answer, cause)
            except GatewayError as error:
                last_error = error
                if error.status == 429 or error.code not in _EXPLAIN_FALLBACK_CODES:
                    raise
                continue
            return {"status": "ok", **texts, "model": model}
    finally:
        _CHAT_SLOTS.release()
    assert last_error is not None
    raise last_error


def embedding(payload: dict) -> dict:
    _fields(payload, {"text": str})
    text = _limit_text(payload["text"], EMBEDDING_INPUT_CHARS, "text_too_long")
    config = load_config()
    _ready(config)
    _guard(_AI_WINDOW)
    if not _MODEL_SLOTS.acquire(blocking=False):
        raise GatewayError(429, "busy")
    try:
        data = _post(config, config.embedding_path, {"model": config.embedding_models[0], "input": text})
    finally:
        _MODEL_SLOTS.release()
    items = data.get("data")
    vector = items[0].get("embedding") if isinstance(items, list) and items and isinstance(items[0], dict) else None
    if (not isinstance(vector, list) or not vector
            or any(type(value) not in (int, float) for value in vector)):
        raise GatewayError(502, "provider_invalid_response")
    return {"status": "ok", "vector": vector, "dimensions": len(vector), "model": config.embedding_models[0]}


def rerank(payload: dict) -> dict:
    _fields(payload, {"query": str, "documents": list})
    query = _limit_text(payload["query"], RERANK_DOCUMENT_CHARS, "query_too_long")
    documents = payload["documents"]
    if not 1 <= len(documents) <= RERANK_DOCUMENTS or not all(
            isinstance(item, str) and item.strip() and len(item) <= RERANK_DOCUMENT_CHARS for item in documents):
        raise GatewayError(400, "invalid_documents")
    config = load_config()
    _ready(config)
    _guard(_AI_WINDOW)
    if not _MODEL_SLOTS.acquire(blocking=False):
        raise GatewayError(429, "busy")
    try:
        data = _post(config, config.rerank_path, {
            "model": config.rerank_models[0], "query": query, "documents": documents,
        })
    finally:
        _MODEL_SLOTS.release()
    results = data.get("results")
    if not isinstance(results, list) or not results:
        raise GatewayError(502, "provider_invalid_response")
    ranked = []
    for item in results:
        if (not isinstance(item, dict) or type(item.get("index")) is not int
                or not 0 <= item["index"] < len(documents)
                or type(item.get("relevance_score")) not in (int, float)):
            raise GatewayError(502, "provider_invalid_response")
        ranked.append({"index": item["index"], "score": float(item["relevance_score"])})
    if len({item["index"] for item in ranked}) != len(ranked):
        raise GatewayError(502, "provider_invalid_response")
    return {"status": "ok", "results": sorted(ranked, key=lambda item: item["score"], reverse=True),
            "model": config.rerank_models[0]}


def image_signed_url(config: ModelConfig, date: str | None = None) -> str:
    """按星火图像通道的 HMAC 规则生成握手地址，与 MaaS Bearer 完全隔离。"""
    if not config.image_configured:
        raise GatewayError(503, "image_unconfigured")
    parts = urlsplit(config.image_url)
    host = parts.hostname or _OFFICIAL_HOST
    path = parts.path or _IMAGE_PATH
    if host != _OFFICIAL_HOST or path != _IMAGE_PATH:
        raise GatewayError(503, "image_unconfigured")
    date = date or formatdate(usegmt=True, localtime=False)
    canonical = f"host: {host}\ndate: {date}\nGET {path} HTTP/1.1"
    signed = hmac.new(config.image_secret.encode("utf-8"), canonical.encode("utf-8"), hashlib.sha256).digest()
    authorization = (
        f'api_key="{config.image_key}", algorithm="hmac-sha256", '
        f'headers="host date request-line", signature="{base64.b64encode(signed).decode()}"'
    )
    query = urlencode({
        "authorization": base64.b64encode(authorization.encode("utf-8")).decode(),
        "date": date, "host": host,
    })
    return f"wss://{host}{path}?{query}"


def image_recognize(payload: dict) -> dict:
    _fields(payload, {"image": str, "prompt": str})
    encoded = payload["image"].strip()
    prompt = _limit_text(payload["prompt"], 200, "prompt_too_long")
    try:
        raw = base64.b64decode(encoded, validate=True)
    except (binascii.Error, ValueError):
        raise GatewayError(400, "invalid_image") from None
    if not raw or len(raw) > OCR_IMAGE_BYTES:
        raise GatewayError(413 if raw else 400, "invalid_image")
    config = load_config()
    if not config.image_configured:
        raise GatewayError(503, "image_unconfigured")
    _guard(_IMAGE_WINDOW)
    try:
        import websocket
    except ImportError:
        raise GatewayError(503, "image_channel_unavailable") from None
    socket = None
    try:
        socket = websocket.create_connection(image_signed_url(config), timeout=30, suppress_origin=True)
        socket.send(json.dumps({
            "header": {"app_id": config.image_appid, "uid": "algorithm-mirror"},
            "parameter": {"chat": {"domain": "imagev3", "temperature": 0.1, "max_tokens": 512}},
            "payload": {"message": {"text": [
                {"role": "user", "content": encoded, "content_type": "image"},
                {"role": "user", "content": prompt, "content_type": "text"},
            ]}},
        }, ensure_ascii=False))
        parts = []
        for _ in range(120):
            response = json.loads(socket.recv())
            header = response.get("header") if isinstance(response, dict) else None
            if not isinstance(header, dict) or header.get("code"):
                raise GatewayError(502, "provider_rejected")
            choices = response.get("payload", {}).get("choices", {})
            parts.extend(item.get("content", "") for item in choices.get("text", []) if isinstance(item, dict))
            if header.get("status") == 2 or choices.get("status") == 2:
                break
        text = "".join(parts).strip()
        if not text:
            raise GatewayError(502, "provider_empty_response")
        return {"status": "ok", "text": text[:OCR_TEXT_CHARS], "model": "imagev3"}
    except GatewayError:
        raise
    except (OSError, ValueError, KeyError, TypeError, websocket.WebSocketException):
        raise GatewayError(503, "provider_unavailable") from None
    finally:
        if socket is not None:
            socket.close()


_ROUTES = {
    "/ai/ocr": ocr,
    "/ai/explain": explain,
    "/ai/embedding": embedding,
    "/ai/rerank": rerank,
    "/ai/image": image_recognize,
}


def dispatch(path: str, payload: dict) -> dict:
    route = _ROUTES.get(path)
    if route is None:
        raise GatewayError(404, "unknown_route")
    return route(payload)
