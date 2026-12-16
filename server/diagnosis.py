"""复算实验事实、校验验证任务，并生成待核对的候选原因。"""

import json
from dataclasses import dataclass
from pathlib import Path

from .judge.binary_case import BinaryCase


MAX_OPERATIONS = 6
_CONDITIONS = {"inclusive", "strict"}
_CHOICES = {"left": "保留左侧", "match": "命中中点", "right": "保留右侧"}
_TITLES = {
    "boundary_condition": "闭区间边界条件需要核对",
    "comparison_direction": "比较后的区间方向需要核对",
    "possible_slip": "这次选择可能是偶发操作",
}
_TASK_SOURCE = Path(__file__).resolve().parent.parent / "shared" / "binary-verification-tasks.json"


@dataclass(frozen=True)
class Task:
    id: str
    title: str
    prompt: str
    case: BinaryCase
    kind: str
    options: dict[str, str]
    hypotheses: dict[str, str]

    @property
    def answer(self) -> str:
        if self.kind == "enter_loop":
            return "compare" if self.case.values else "stop"
        _, predictions = _simulate(self.case, "inclusive")
        return predictions[3]

    def public(self) -> dict:
        return {"id": self.id, "title": self.title, "prompt": self.prompt, "options": self.options}


def _load_tasks() -> dict[str, Task]:
    tasks = {}
    for item in json.loads(_TASK_SOURCE.read_text(encoding="utf-8")):
        task = Task(
            item["id"], item["title"], item["prompt"], BinaryCase(tuple(item["values"]), item["target"]),
            item["kind"], item["options"], item["hypotheses"],
        )
        if (
            task.id in tasks or task.kind not in {"enter_loop", "comparison"} or task.answer not in task.options
            or set(task.hypotheses) != set(_TITLES) or not set(task.hypotheses.values()) <= task.options.keys()
        ):
            raise ValueError("验证任务配置无效")
        tasks[task.id] = task
    return tasks


@dataclass(frozen=True)
class Fact:
    id: str
    kind: str
    text: str
    actual: int | str
    expected: int | str

    @property
    def matches(self) -> bool:
        return self.actual == self.expected


@dataclass(frozen=True)
class Candidate:
    id: str
    label: str
    evidence_refs: tuple[str, ...]
    verification: str


@dataclass(frozen=True)
class Diagnosis:
    observed_facts: tuple[Fact, ...]
    candidate_causes: tuple[Candidate, ...]
    evidence_refs: tuple[str, ...]
    next_question: dict | None
    confidence: str
    unresolved: bool
    source: str = "rules"
    model_status: str = "not_requested"
    model: str | None = None


def _simulate(case: BinaryCase, condition: str) -> tuple[int, dict[int, str]]:
    """与 Android 的初始化、检查、中点、比较和区间更新事件对齐。"""
    left, right = 0, len(case.values) - 1
    step = 3
    predictions = {}
    while left < right or (left == right and condition == "inclusive"):
        mid = left + (right - left) // 2
        value = case.values[mid]
        if value == case.target:
            predictions[step] = "match"
            return mid, predictions
        if value < case.target:
            predictions[step] = "right"
            left = mid + 1
        else:
            predictions[step] = "left"
            right = mid - 1
        step += 4
    return -1, predictions


TASKS = _load_tasks()


def _facts(payload: dict) -> tuple[list[Fact], dict[str, str]]:
    fields = {"values", "target", "condition", "operations", "tested_condition", "answers"}
    if not isinstance(payload, dict) or set(payload) != fields:
        raise ValueError("实验记录字段不完整或含有未支持的字段")
    values = payload["values"]
    condition = payload["condition"]
    tested = payload["tested_condition"]
    operations = payload["operations"]
    answers = payload["answers"]
    if not isinstance(values, list):
        raise ValueError("数组应为整数列表")
    if not isinstance(condition, str) or condition not in _CONDITIONS:
        raise ValueError("循环条件无效")
    if tested is not None and (not isinstance(tested, str) or tested not in _CONDITIONS):
        raise ValueError("测试记录的循环条件无效")
    if not isinstance(operations, list) or len(operations) > MAX_OPERATIONS:
        raise ValueError(f"最多接收 {MAX_OPERATIONS} 条区间预测")
    if not isinstance(answers, dict) or not answers.keys() <= TASKS.keys():
        raise ValueError("验证任务编号无效")

    case = BinaryCase(tuple(values), payload["target"])
    _, predictions = _simulate(case, condition)
    facts = []
    if tested is not None:
        singleton = TASKS["boundary_single"].case
        actual, _ = _simulate(singleton, tested)
        operator = "<=" if tested == "inclusive" else "<"
        facts.append(Fact(
            "test-singleton", "test",
            f"按记录中的 left {operator} right 复算单元素测试，参考 {singleton.expected}，实际 {actual}。",
            actual, singleton.expected,
        ))
    for index, operation in enumerate(operations, start=1):
        if not isinstance(operation, dict) or set(operation) != {"step", "choice"}:
            raise ValueError("区间预测记录无效")
        step, choice = operation["step"], operation["choice"]
        if type(step) is not int or step not in predictions or not isinstance(choice, str) or choice not in _CHOICES:
            raise ValueError("区间预测必须对应有效的比较步骤")
        expected = predictions[step]
        facts.append(Fact(
            f"operation-{index}", "operation",
            f"第 {step + 1} 步选择「{_CHOICES[choice]}」，该步可选择「{_CHOICES[expected]}」。",
            choice, expected,
        ))
    for task_id, task in TASKS.items():
        if task_id not in answers:
            continue
        choice = answers[task_id]
        if not isinstance(choice, str) or choice not in task.options:
            raise ValueError("验证任务的选项无效")
        facts.append(Fact(
            f"answer-{task_id}", "answer",
            f"「{task.title}」选择「{task.options[choice]}」，参考选项为「{task.options[task.answer]}」。",
            choice, task.answer,
        ))
    return facts, answers


def _candidates(facts: list[Fact], answers: dict[str, str]) -> tuple[Candidate, ...]:
    boundary_ids = {"test-singleton", "answer-boundary_single"}
    direction_ids = {"answer-direction_right", "answer-recheck_left"}
    mismatches = [fact for fact in facts if not fact.matches]
    sources = {
        "boundary_condition": [fact.id for fact in mismatches if fact.id in boundary_ids],
        "comparison_direction": [fact.id for fact in mismatches if fact.kind == "operation" or fact.id in direction_ids],
        "possible_slip": [fact.id for fact in mismatches if fact.kind == "operation"],
    }
    candidates = []
    for cause_id, refs in sources.items():
        if refs:
            verified = [
                task for task in TASKS.values()
                if task.hypotheses[cause_id] != task.answer and answers.get(task.id) == task.answer
            ]
            if cause_id == "possible_slip" and answers.get("recheck_left") == TASKS["recheck_left"].answer:
                verified = [TASKS["recheck_left"]]
            candidates.append(Candidate(
                cause_id, _TITLES[cause_id], tuple(refs + [f"answer-{task.id}" for task in verified]),
                "相关核对已作答，结论待确认" if verified else "待确认",
            ))
    return tuple(candidates)


def assess(payload: dict) -> Diagnosis:
    facts, answers = _facts(payload)
    candidates = _candidates(facts, answers)
    unanswered = [task for task in TASKS.values() if task.id not in answers]
    question = max(
        unanswered,
        key=lambda task: len({task.hypotheses[cause.id] for cause in candidates}),
        default=None,
    )
    evidence_refs = tuple(dict.fromkeys(ref for cause in candidates for ref in cause.evidence_refs))
    return Diagnosis(
        tuple(facts), candidates, evidence_refs, question.public() if question else None,
        "有限" if candidates else "证据不足", unresolved=True,
    )
