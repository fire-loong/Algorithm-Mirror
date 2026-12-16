"""二分查找的确定性边界枚举、随机搜索、缩减和重放。"""

import base64
import binascii
import json
import re
from dataclasses import dataclass, replace
from itertools import chain, combinations, islice
from random import Random
from typing import Callable, Iterator

from .binary_case import BinaryCase, INT_MAX, INT_MIN
from .cpp import CaseResult, Report, Status, Variant, prepared_program


_BOUNDARY_DOMAIN = (-2, -1, 0, 1, 2)
_BOUNDARY_TARGETS = range(-3, 4)
_BOUNDARY_MAX_LENGTH = 2
_RANDOM_DOMAIN = range(-64, 65)
_RANDOM_TARGETS = range(-65, 66)
_RANDOM_MAX_LENGTH = 12
_REPLAY_PREFIX = "am1."
_REPLAY_REVISION = re.compile(r"[0-9a-f]{64}")


@dataclass(frozen=True)
class SearchBudget:
    seed: int = 2026
    max_cases: int = 32
    max_shrink_checks: int = 16

    def __post_init__(self) -> None:
        for value, lower, upper, label in (
            (self.seed, 0, 2**32 - 1, "随机种子"),
            (self.max_cases, 1, 128, "搜索次数"),
            (self.max_shrink_checks, 0, 32, "缩减次数"),
        ):
            if type(value) is not int or not lower <= value <= upper:
                raise ValueError(f"{label}须在 {lower} 至 {upper} 之间")


@dataclass(frozen=True)
class SearchResult:
    variant: Variant
    revision: str
    budget: SearchBudget
    compilation: Report
    status: str = "not_found"
    message: str = "在实际执行的测试范围内未找到反例"
    boundary_checked: int = 0
    random_checked: int = 0
    initial_failure: CaseResult | None = None
    counterexample: CaseResult | None = None
    shrink_checked: int = 0
    reductions: tuple[BinaryCase, ...] = ()
    replay_id: str | None = None


@dataclass(frozen=True)
class _Shrink:
    result: CaseResult
    checked: int
    reductions: tuple[BinaryCase, ...]


def search_scope() -> dict:
    return {
        "strategy": "boundary-random-v1",
        "boundary": {
            "order": "先测试常规、空数组、单元素、端点及 Int32 极值，再按长度枚举",
            "enumeration_lengths": [0, _BOUNDARY_MAX_LENGTH],
            "enumeration_values": _BOUNDARY_DOMAIN,
            "enumeration_target_range": [_BOUNDARY_TARGETS.start, _BOUNDARY_TARGETS.stop - 1],
        },
        "random": {
            "lengths": [0, _RANDOM_MAX_LENGTH],
            "value_range": [_RANDOM_DOMAIN.start, _RANDOM_DOMAIN.stop - 1],
            "target_range": [_RANDOM_TARGETS.start, _RANDOM_TARGETS.stop - 1],
            "sampling": "每个数组内无重复，跨次抽样可重复",
        },
        "shrink": "在独立预算内删除连续片段并保留能复现错答的输入，目标不变",
    }


def _boundary_cases() -> Iterator[BinaryCase]:
    known = (
        BinaryCase((2, 5, 8), 5),
        BinaryCase((), 5),
        BinaryCase((5,), 5),
        BinaryCase((5,), 4),
        BinaryCase((5,), 6),
        BinaryCase((2, 5, 8, 11), 2),
        BinaryCase((2, 5, 8, 11), 11),
        BinaryCase((INT_MIN, 0, INT_MAX), INT_MIN),
        BinaryCase((INT_MIN, 0, INT_MAX), INT_MAX),
    )
    enumerated = (
        BinaryCase(values, target)
        for size in range(_BOUNDARY_MAX_LENGTH + 1)
        for values in combinations(_BOUNDARY_DOMAIN, size)
        for target in _BOUNDARY_TARGETS
    )
    seen: set[BinaryCase] = set()
    for case in chain(known, enumerated):
        if case not in seen:
            seen.add(case)
            yield case


def _random_cases(seed: int, count: int) -> Iterator[BinaryCase]:
    rng = Random(seed)
    for _ in range(count):
        length = rng.randint(0, _RANDOM_MAX_LENGTH)
        values = tuple(sorted(rng.sample(_RANDOM_DOMAIN, length)))
        target = rng.choice(values) if values and rng.randrange(2) else rng.choice(_RANDOM_TARGETS)
        yield BinaryCase(values, target)


def _deletions(case: BinaryCase) -> Iterator[BinaryCase]:
    length = len(case.values)
    while length:
        for start in range(len(case.values) - length + 1):
            yield BinaryCase(case.values[:start] + case.values[start + length:], case.target)
        length //= 2


def _shrink(failure: CaseResult, check: Callable[[BinaryCase], CaseResult], budget: int) -> _Shrink:
    checks = 0
    current = failure
    seen = {current.input}
    reductions = []
    while checks < budget:
        for candidate in _deletions(current.input):
            if candidate in seen:
                continue
            if checks == budget:
                return _Shrink(current, checks, tuple(reductions))
            seen.add(candidate)
            checks += 1
            result = check(candidate)
            if result.report.status is Status.WRONG_ANSWER:
                current = result
                reductions.append(candidate)
                break
        else:
            break
    return _Shrink(current, checks, tuple(reductions))


def _replay_id(variant: Variant, revision: str, case: BinaryCase) -> str:
    payload = json.dumps([variant.value, revision, case.values, case.target], separators=(",", ":"))
    return _REPLAY_PREFIX + base64.urlsafe_b64encode(payload.encode("ascii")).decode("ascii").rstrip("=")


def _parse_replay_id(token: str) -> tuple[Variant, str, BinaryCase]:
    if not token.startswith(_REPLAY_PREFIX) or len(token) > 2048:
        raise ValueError("无效的重放标识")
    encoded = token[len(_REPLAY_PREFIX):]
    try:
        payload = base64.b64decode(encoded + "=" * (-len(encoded) % 4), altchars=b"-_", validate=True)
        fields = json.loads(payload)
        if not isinstance(fields, list) or len(fields) != 4:
            raise ValueError("无效的重放字段")
        variant, revision, values, target = fields
        if not isinstance(revision, str) or not _REPLAY_REVISION.fullmatch(revision) or not isinstance(values, list):
            raise ValueError("无效的重放字段")
        return Variant(variant), revision, BinaryCase(tuple(values), target)
    except (ValueError, TypeError, binascii.Error, RecursionError) as error:
        raise ValueError("无效的重放标识") from error


def search(variant: Variant, budget: SearchBudget) -> SearchResult:
    with prepared_program(variant) as program:
        result = SearchResult(variant, program.revision, budget, program.compilation)
        if program.compilation.status is not Status.PASSED:
            return replace(result, status="execution_error", message="编译阶段未通过，搜索未开始")

        boundary = tuple(islice(_boundary_cases(), (budget.max_cases + 1) // 2))
        random = _random_cases(budget.seed, budget.max_cases - len(boundary))
        candidates = chain(((True, case) for case in boundary), ((False, case) for case in random))
        for from_boundary, candidate in candidates:
            result = replace(
                result, boundary_checked=result.boundary_checked + int(from_boundary),
                random_checked=result.random_checked + int(not from_boundary),
            )
            checked = program.check(candidate)
            if checked.report.status is Status.PASSED:
                continue
            if checked.report.status is not Status.WRONG_ANSWER:
                return replace(result, status="execution_error", message="执行异常，搜索已停止", initial_failure=checked)
            reduced = _shrink(checked, program.check, budget.max_shrink_checks)
            return replace(
                result,
                status="found",
                message="找到可重放的反例",
                initial_failure=checked,
                counterexample=reduced.result,
                shrink_checked=reduced.checked,
                reductions=reduced.reductions,
                replay_id=_replay_id(variant, program.revision, reduced.result.input),
            )
        return result


def replay(token: str) -> tuple[Variant, str, CaseResult]:
    variant, revision, case = _parse_replay_id(token)
    with prepared_program(variant, expected_revision=revision) as program:
        return variant, revision, program.check(case)
