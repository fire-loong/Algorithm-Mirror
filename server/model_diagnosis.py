"""OpenAI Responses 适配器，只允许模型重排有依据的候选。"""

import json
import os
from dataclasses import replace
from http.client import HTTPException
from threading import BoundedSemaphore
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen

from .diagnosis import Diagnosis


_RESPONSES_URL = "https://api.openai.com/v1/responses"
DEFAULT_MODEL = "gpt-5.4-mini"
_MAX_RESPONSE_BYTES = 65536
_TIMEOUT_SECONDS = 8
_ACTIVE_REQUESTS = BoundedSemaphore(2)
_PROMPT = (
    "依据提供的机器观察，按优先核对顺序提出已有候选，仅引用该候选允许的证据。"
    "一次选择、一个错答或一段示例代码无法说明学生的理解状态。"
    "只返回候选编号与证据编号，不生成新的执行事实、标签、解释或置信评分。"
)
_SCHEMA = {
    "type": "object",
    "properties": {
        "candidate_causes": {
            "type": "array",
            "items": {
                "type": "object",
                "properties": {
                    "id": {"type": "string"},
                    "evidence_refs": {"type": "array", "items": {"type": "string"}},
                },
                "required": ["id", "evidence_refs"],
                "additionalProperties": False,
            },
        },
    },
    "required": ["candidate_causes"],
    "additionalProperties": False,
}


class _ModelFailure(Exception):
    def __init__(self, status: str):
        super().__init__(status)
        self.status = status


def _post(request: Request) -> dict:
    try:
        with urlopen(request, timeout=_TIMEOUT_SECONDS) as response:
            body = response.read(_MAX_RESPONSE_BYTES + 1)
    except HTTPError as error:
        status = error.code
        error.close()
        raise _ModelFailure(f"http_{status}") from None
    except URLError as error:
        status = "timeout" if isinstance(error.reason, TimeoutError) else "unavailable"
        raise _ModelFailure(status) from None
    except TimeoutError:
        raise _ModelFailure("timeout") from None
    except (OSError, HTTPException, ValueError):
        raise _ModelFailure("unavailable") from None
    if len(body) > _MAX_RESPONSE_BYTES:
        raise _ModelFailure("invalid_response")
    try:
        value = json.loads(body)
    except (ValueError, RecursionError):
        raise _ModelFailure("invalid_response") from None
    if not isinstance(value, dict):
        raise _ModelFailure("invalid_response")
    return value


def _response_text(response: dict) -> str:
    if not isinstance(response.get("output"), list):
        raise _ModelFailure("invalid_response")
    text = []
    for message in response["output"]:
        if not isinstance(message, dict):
            raise _ModelFailure("invalid_response")
        if message.get("type") != "message":
            continue
        if not isinstance(message.get("content"), list):
            raise _ModelFailure("invalid_response")
        for item in message["content"]:
            if not isinstance(item, dict):
                raise _ModelFailure("invalid_response")
            if item.get("type") == "refusal":
                raise _ModelFailure("refused")
            if item.get("type") == "output_text" and isinstance(item.get("text"), str):
                text.append(item["text"])
    if response.get("status") != "completed" or len(text) != 1:
        raise _ModelFailure("invalid_response")
    return text[0]


def _ranked_ids(text: str, allowed: dict[str, tuple[str, ...]]) -> list[str]:
    try:
        data = json.loads(text)
    except (ValueError, RecursionError):
        raise _ModelFailure("invalid_response") from None
    if not isinstance(data, dict) or set(data) != {"candidate_causes"}:
        raise _ModelFailure("invalid_response")
    candidates = data["candidate_causes"]
    if not isinstance(candidates, list) or not 1 <= len(candidates) <= len(allowed):
        raise _ModelFailure("invalid_response")
    ranking = []
    for candidate in candidates:
        if not isinstance(candidate, dict) or set(candidate) != {"id", "evidence_refs"}:
            raise _ModelFailure("invalid_response")
        cause, refs = candidate["id"], candidate["evidence_refs"]
        if not isinstance(cause, str) or cause not in allowed or cause in ranking:
            raise _ModelFailure("invalid_response")
        if (
            not isinstance(refs, list) or not refs or len(refs) > len(allowed[cause])
            or any(not isinstance(ref, str) or ref not in allowed[cause] for ref in refs)
            or len(set(refs)) != len(refs)
        ):
            raise _ModelFailure("invalid_response")
        ranking.append(cause)
    return ranking


def with_model(report: Diagnosis) -> Diagnosis:
    if not report.candidate_causes:
        return replace(report, model_status="insufficient_evidence")
    key = os.environ.get("MODEL_API_KEY", "").strip()
    if not key or key == "invalid-placeholder":
        return replace(report, model_status="unconfigured")
    if not _ACTIVE_REQUESTS.acquire(blocking=False):
        return replace(report, model_status="busy")
    try:
        model = os.environ.get("MODEL_NAME", "").strip() or DEFAULT_MODEL
        candidates = {cause.id: cause for cause in report.candidate_causes}
        allowed = {cause.id: cause.evidence_refs for cause in candidates.values()}
        model_input = {
            "facts": [
                {"id": fact.id, "kind": fact.kind, "actual": fact.actual, "expected": fact.expected}
                for fact in report.observed_facts if fact.id in report.evidence_refs
            ],
            "allowed_candidates": allowed,
        }
        body = {
            "model": model,
            "store": False,
            "max_output_tokens": 400,
            "input": [
                {"role": "developer", "content": _PROMPT},
                {"role": "user", "content": json.dumps(model_input, ensure_ascii=False)},
            ],
            "text": {"format": {
                "type": "json_schema", "name": "candidate_diagnosis", "strict": True, "schema": _SCHEMA,
            }},
        }
        request = Request(
            _RESPONSES_URL, data=json.dumps(body).encode("utf-8"),
            headers={"Content-Type": "application/json"}, method="POST",
        )
        request.add_unredirected_header("Authorization", f"Bearer {key}")
        ranking = _ranked_ids(_response_text(_post(request)), allowed)
        prioritized = tuple(candidates[cause] for cause in ranking)
        remaining = tuple(cause for cause in report.candidate_causes if cause.id not in ranking)
        return replace(report, candidate_causes=prioritized + remaining, source="model", model_status="used", model=model)
    except _ModelFailure as error:
        return replace(report, model_status=error.status)
    finally:
        _ACTIVE_REQUESTS.release()
