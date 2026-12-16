"""本地终端入口。"""

import argparse
from dataclasses import asdict
import json
import sys

from .binary_case import BinaryCase
from .cpp import Variant, prepared_program


def main() -> int:
    parser = argparse.ArgumentParser(description="算法镜本地 C++ 测试")
    commands = parser.add_subparsers(dest="command", required=True)
    check = commands.add_parser("check", help="测试一个内置实现和输入")
    check.add_argument("variant", type=Variant, choices=list(Variant), metavar="{correct,strict-boundary}")
    check.add_argument("--values", type=int, nargs="*", default=[5], help="严格递增的整数数组")
    check.add_argument("--target", type=int, default=5, help="查找目标")
    args = parser.parse_args()

    try:
        case = BinaryCase(tuple(args.values), args.target)
        with prepared_program(args.variant) as program:
            result = asdict(program.check(case))
    except (OSError, ValueError) as error:
        print(f"错误：{error}", file=sys.stderr)
        return 2
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
