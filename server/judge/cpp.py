"""仅编译和运行仓库内登记的二分查找预置程序。"""

import os
import shutil
from contextlib import contextmanager
from dataclasses import dataclass
from enum import Enum
from hashlib import sha256
from pathlib import Path
from tempfile import TemporaryDirectory
from typing import Iterator

from ._process import Limits, ProcessResult, run_process
from .binary_case import BinaryCase, parse_index


_COMPILE = Limits(seconds=20, cpu_seconds=25, memory_bytes=768 << 20, output_bytes=65536, processes=12)
_EXECUTE = Limits(seconds=2, cpu_seconds=3, memory_bytes=128 << 20, output_bytes=16384, processes=2)


class Variant(str, Enum):
    CORRECT = "correct"
    STRICT_BOUNDARY = "strict-boundary"


class Status(str, Enum):
    PASSED = "passed"
    WRONG_ANSWER = "wrong_answer"
    COMPILE_ERROR = "compile_error"
    RUNTIME_ERROR = "runtime_error"
    TIMEOUT = "timeout"
    OUTPUT_LIMIT = "output_limit"


@dataclass(frozen=True)
class Report:
    status: Status
    phase: str
    exit_code: int
    stdout: str
    stderr: str


@dataclass(frozen=True)
class CaseResult:
    input: BinaryCase
    expected: int
    actual: int | None
    report: Report


@dataclass(frozen=True)
class _PreparedProgram:
    directory: Path
    compilation: Report
    revision: str = ""

    def check(self, case: BinaryCase) -> CaseResult:
        if self.compilation.status is not Status.PASSED:
            return CaseResult(case, case.expected, None, self.compilation)
        run = _run(self.directory, case.stdin())
        status = _process_status(run, Status.RUNTIME_ERROR)
        actual = parse_index(run.stdout) if status is Status.PASSED else None
        if status is Status.PASSED and actual != case.expected:
            status = Status.WRONG_ANSWER
        return CaseResult(case, case.expected, actual, _report(run, status, "run"))


def available_compiler() -> str | None:
    if os.name != "nt" or not os.environ.get("INCLUDE") or not os.environ.get("LIB"):
        return None
    return shutil.which("cl.exe")


def _environment(directory: Path, *, compiler: bool = False) -> dict[str, str]:
    root = os.environ["SystemRoot"]
    env = {"SystemRoot": root, "PATH": str(Path(root) / "System32"), "TEMP": str(directory), "TMP": str(directory)}
    if compiler:
        env.update({name: os.environ[name] for name in ("PATH", "INCLUDE", "LIB", "LIBPATH") if name in os.environ})
    return env


def _process_status(result: ProcessResult, failure: Status) -> Status:
    if result.output_exceeded:
        return Status.OUTPUT_LIMIT
    if result.timed_out:
        return Status.TIMEOUT
    return failure if result.exit_code else Status.PASSED


def _report(result: ProcessResult, status: Status, phase: str) -> Report:
    return Report(
        status, phase, result.exit_code, result.stdout.decode("utf-8", errors="replace"),
        result.stderr.decode("utf-8", errors="replace"),
    )


def _compile(compiler: str, directory: Path, source: bytes, *, strict_boundary: bool = False) -> Report:
    (directory / "main.cpp").write_bytes(source)
    command = [compiler, "/nologo", "/std:c++17", "/utf-8", "/EHsc", "/MT", "/O2", "/Fe:program.exe"]
    if strict_boundary:
        command.append("/DMIRROR_STRICT_BOUNDARY")
    command.append("main.cpp")
    result = run_process(command, cwd=directory, env=_environment(directory, compiler=True), limits=_COMPILE)
    status = _process_status(result, Status.COMPILE_ERROR)
    if status is Status.PASSED and not (directory / "program.exe").is_file():
        status = Status.COMPILE_ERROR
    return _report(result, status, "compile")


def _run(directory: Path, stdin: bytes) -> ProcessResult:
    return run_process(
        [str(directory / "program.exe")], cwd=directory, env=_environment(directory), limits=_EXECUTE, stdin=stdin,
    )


@contextmanager
def prepared_program(variant: Variant, *, expected_revision: str | None = None) -> Iterator[_PreparedProgram]:
    if not isinstance(variant, Variant):
        raise ValueError("仅支持登记的 C++ 预置程序")
    preset = Path(__file__).with_name("presets") / "binary_search.cpp"
    source = preset.read_text(encoding="utf-8").encode("utf-8")
    revision = sha256(variant.value.encode("ascii") + b"\x00" + source).hexdigest()
    if expected_revision is not None and revision != expected_revision:
        raise ValueError("重放标识对应的预置源码版本与当前版本不同")
    compiler = available_compiler()
    if compiler is None:
        raise OSError("请在已配置 C++ 工具链的 x64 Native Tools 命令提示符中运行")
    with TemporaryDirectory(prefix="algorithm-mirror-") as path:
        directory = Path(path)
        compilation = _compile(
            compiler, directory, source, strict_boundary=variant is Variant.STRICT_BOUNDARY,
        )
        yield _PreparedProgram(directory, compilation, revision)
