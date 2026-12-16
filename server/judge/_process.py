"""启动本地受信任的工具，限制进程树和捕获的输出。"""

import os
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path
from threading import Event, Lock, Thread
from time import monotonic
from typing import BinaryIO

from ._windows_job import WindowsJob


@dataclass(frozen=True)
class Limits:
    seconds: float
    cpu_seconds: int
    memory_bytes: int
    output_bytes: int
    processes: int


@dataclass(frozen=True)
class ProcessResult:
    exit_code: int
    stdout: bytes
    stderr: bytes
    timed_out: bool
    output_exceeded: bool


class _Output:
    def __init__(self, limit: int):
        self.limit = limit
        self.lock = Lock()
        self.exceeded = Event()
        self.stdout = bytearray()
        self.stderr = bytearray()

    def read(self, stream: BinaryIO, destination: bytearray) -> None:
        while chunk := stream.read1(4096):
            with self.lock:
                remaining = self.limit - len(self.stdout) - len(self.stderr)
                destination.extend(chunk[:remaining])
                if len(chunk) > remaining:
                    self.exceeded.set()
                    break


def _feed(stream: BinaryIO, stdin: bytes) -> None:
    try:
        with stream:
            stream.write(b"\x01" + stdin)
    except BrokenPipeError:
        pass


def run_process(
    command: list[str], *, cwd: Path, env: dict[str, str], limits: Limits, stdin: bytes = b"",
) -> ProcessResult:
    if len(stdin) > 2048:
        raise ValueError("本地程序的标准输入超过 2048 字节")
    output = _Output(limits.output_bytes)
    job = WindowsJob(
        cpu_seconds=limits.cpu_seconds, memory_bytes=limits.memory_bytes, processes=limits.processes,
    )
    worker = Path(__file__).with_name("_worker.py").resolve()
    timed_out = False
    try:
        with subprocess.Popen(
            [sys.executable, "-I", "-S", "-u", str(worker), *command],
            cwd=cwd, env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
            creationflags=subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0,
        ) as process:
            assert process.stdin is not None and process.stdout is not None and process.stderr is not None
            threads = []
            assigned = False
            try:
                job.assign(process.pid)
                assigned = True
                threads = [
                    Thread(target=output.read, args=(process.stdout, output.stdout)),
                    Thread(target=output.read, args=(process.stderr, output.stderr)),
                    Thread(target=_feed, args=(process.stdin, stdin)),
                ]
                deadline = monotonic() + limits.seconds
                for thread in threads:
                    thread.start()
                while process.poll() is None and not output.exceeded.is_set():
                    remaining = deadline - monotonic()
                    if remaining <= 0:
                        timed_out = True
                        break
                    output.exceeded.wait(min(remaining, 0.01))
            finally:
                job.close()
                if not assigned and process.poll() is None:
                    process.kill()
                exit_code = process.wait()
                for thread in threads:
                    if thread.ident is not None:
                        thread.join()
    finally:
        job.close()

    return ProcessResult(
        exit_code, bytes(output.stdout), bytes(output.stderr), timed_out, output.exceeded.is_set(),
    )
