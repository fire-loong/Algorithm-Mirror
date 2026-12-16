"""内置实现、编译失败和 Windows 资源限制的测试。"""

import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from server.judge.binary_case import BinaryCase, INT_MAX, INT_MIN, parse_index
from server.judge.cpp import (
    Status, Variant, _PreparedProgram, _compile, available_compiler, prepared_program,
)


RESOURCE_PROBE = br"""
#include <chrono>
#include <iostream>
#include <thread>
#include <windows.h>

int main() {
    int mode;
    std::cin >> mode;
    if (mode == 0) {
        std::this_thread::sleep_for(std::chrono::seconds(10));
        return 0;
    }
    if (mode == 1) {
        for (int i = 0; i < 4000; ++i) {
            std::cout << "0123456789" << std::endl;
        }
        return 0;
    }
    if (mode == 2) {
        void* memory = VirtualAlloc(nullptr, 256ULL << 20, MEM_RESERVE | MEM_COMMIT, PAGE_READWRITE);
        if (memory == nullptr) {
            std::cout << "-1\n";
            return 0;
        }
        VirtualFree(memory, 0, MEM_RELEASE);
        return 3;
    }
    return 7;
}
"""


class BinaryCaseTest(unittest.TestCase):
    def test_accepts_extreme_int32_and_empty_arrays(self):
        case = BinaryCase((INT_MIN, 0, INT_MAX), INT_MAX)
        self.assertEqual(case.expected, 2)
        self.assertEqual(case.stdin(), b"3 2147483647 -2147483648 0 2147483647\n")
        self.assertEqual(BinaryCase((), 5).expected, -1)

    def test_rejects_invalid_arrays(self):
        for values, target in (
            ((5, 2), 0), ((5, 5), 0), ((INT_MAX + 1,), 0),
            ((0,), INT_MIN - 1), ((True,), 0), (tuple(range(65)), 0),
        ):
            with self.subTest(values=values, target=target), self.assertRaises(ValueError):
                BinaryCase(values, target)

    def test_requires_one_integer_in_stdout(self):
        self.assertEqual(parse_index(b" \t-1\r\n"), -1)
        self.assertEqual(parse_index(b"0"), 0)
        for output in (b"", b"1 2", b"result: 0", b"0\n\x00", b"99999999999"):
            with self.subTest(output=output):
                self.assertIsNone(parse_index(output))

    def test_rejects_free_form_source_and_paths(self):
        for supplied in ("correct", "../program.cpp", "int main() {}"):
            with self.subTest(supplied=supplied), self.assertRaisesRegex(ValueError, "仅支持登记"):
                with prepared_program(supplied):
                    self.fail("不应启动任何编译器")


@unittest.skipUnless(available_compiler(), "需要可以运行 cl.exe 的 x64 Native Tools 环境")
class WindowsCompilerIntegrationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        work = TemporaryDirectory(prefix="algorithm-mirror-test-")
        cls.addClassCleanup(work.cleanup)
        directory = Path(work.name)
        compilation = _compile(available_compiler(), directory, RESOURCE_PROBE)
        if compilation.status is not Status.PASSED:
            raise AssertionError(compilation)
        cls.probe = _PreparedProgram(directory, compilation)

    def test_correct_preset_passes_empty_and_int32_edges(self):
        with prepared_program(Variant.CORRECT) as program:
            for case in (BinaryCase((), 5), BinaryCase((5,), 5), BinaryCase((INT_MIN, INT_MAX), INT_MAX)):
                with self.subTest(case=case):
                    result = program.check(case)
                    self.assertIs(result.report.status, Status.PASSED)
                    self.assertEqual(result.actual, case.expected)

    def test_wrong_answer_contains_expected_and_actual(self):
        with prepared_program(Variant.STRICT_BOUNDARY) as program:
            result = program.check(BinaryCase((5,), 5))
        self.assertIs(result.report.status, Status.WRONG_ANSWER)
        self.assertEqual((result.expected, result.actual), (0, -1))

    def test_invalid_fixture_returns_compile_error(self):
        with TemporaryDirectory(prefix="algorithm-mirror-broken-") as path:
            report = _compile(available_compiler(), Path(path), b"int main( {")
        self.assertIs(report.status, Status.COMPILE_ERROR)
        self.assertEqual(report.phase, "compile")
        self.assertTrue(report.stdout or report.stderr)

    def test_invalid_exit_returns_runtime_error(self):
        result = self.probe.check(BinaryCase((0, 1, 2), 0))
        self.assertIs(result.report.status, Status.RUNTIME_ERROR)
        self.assertEqual(result.report.exit_code, 7)

    def test_timeout_and_output_quota(self):
        timeout = self.probe.check(BinaryCase((), 0))
        self.assertIs(timeout.report.status, Status.TIMEOUT)
        output = self.probe.check(BinaryCase((0,), 0))
        self.assertIs(output.report.status, Status.OUTPUT_LIMIT)
        self.assertLessEqual(len(output.report.stdout) + len(output.report.stderr), 16384)

    def test_job_rejects_allocation_over_128_mib(self):
        result = self.probe.check(BinaryCase((0, 1), -1))
        self.assertIs(result.report.status, Status.PASSED)
        self.assertEqual(result.actual, -1)
