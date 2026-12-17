"""基于客户端选出的核对方向，从预置面试题中选择下一条追问。"""

from dataclasses import dataclass
import json
from pathlib import Path

from .model_diagnosis import request_model_object


_QUESTIONS_PATH = Path(__file__).resolve().parent.parent / "shared" / "interview-questions.json"
_QUESTIONS = {
    item["id"]: item["follow_ups"]
    for item in json.loads(_QUESTIONS_PATH.read_text(encoding="utf-8"))
}


@dataclass(frozen=True)
class FollowUp:
    question_id: str
    source: str = "rules"
    model_status: str = "not_requested"


def recommend_followup(payload: dict) -> FollowUp:
    if not isinstance(payload, dict) or set(payload) != {"stage", "local_question"}:
        raise ValueError("面试请求只接收阶段及本地题号")
    stage, local = payload["stage"], payload["local_question"]
    if not isinstance(stage, str) or stage not in _QUESTIONS:
        raise ValueError("面试阶段无效")
    choices = _QUESTIONS[stage]
    if not isinstance(local, str) or local not in choices:
        raise ValueError("追问编号无效")

    result = request_model_object(
        {"stage": stage, "local_question": local, "allowed_questions": choices},
        prompt="根据当前面试阶段及本地建议，从给定的预置追问编号中选一项。不得生成新题或评价学生。",
        schema_name="interview_followup",
        schema={
            "type": "object",
            "properties": {"question_id": {"type": "string", "enum": list(choices)}},
            "required": ["question_id"],
            "additionalProperties": False,
        },
        example='{"question_id":"所选的预置编号"}',
    )
    if result.value is None:
        return FollowUp(local, model_status=result.status)
    selected = result.value.get("question_id")
    if set(result.value) != {"question_id"} or not isinstance(selected, str) or selected not in choices:
        return FollowUp(local, model_status="invalid_response")
    return FollowUp(selected, source="model", model_status="used")
