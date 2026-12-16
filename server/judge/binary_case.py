"""二分查找的输入约束、标准输入格式和参考判定器。"""

from dataclasses import dataclass
import re


MAX_VALUES = 64
INT_MIN = -(1 << 31)
INT_MAX = (1 << 31) - 1
_INTEGER_OUTPUT = re.compile(rb"[ \t\r\n]*([+-]?[0-9]{1,10})[ \t\r\n]*")


@dataclass(frozen=True)
class BinaryCase:
    values: tuple[int, ...]
    target: int

    def __post_init__(self) -> None:
        if len(self.values) > MAX_VALUES:
            raise ValueError(f"数组最多包含 {MAX_VALUES} 个整数")
        if any(type(value) is not int or not INT_MIN <= value <= INT_MAX for value in (*self.values, self.target)):
            raise ValueError("数组元素和目标必须为有符号 32 位整数")
        if any(left >= right for left, right in zip(self.values, self.values[1:])):
            raise ValueError("数组必须严格递增")

    @property
    def expected(self) -> int:
        return next((index for index, value in enumerate(self.values) if value == self.target), -1)

    def stdin(self) -> bytes:
        return (" ".join(map(str, (len(self.values), self.target, *self.values))) + "\n").encode("ascii")


def parse_index(output: bytes) -> int | None:
    match = _INTEGER_OUTPUT.fullmatch(output)
    return int(match[1]) if match else None
