"""本地终端入口。"""

import argparse
from dataclasses import asdict
import json
import sys

from .binary_case import BinaryCase
from .counterexample import SearchBudget, replay, search, search_scope
from .cpp import Variant, prepared_program


def main() -> int:
    parser = argparse.ArgumentParser(description="算法镜本地 C++ 测试")
    commands = parser.add_subparsers(dest="command", required=True)
    check = commands.add_parser("check", help="测试一个内置实现和输入")
    check.add_argument("variant", type=Variant, choices=list(Variant), metavar="{correct,strict-boundary}")
    check.add_argument("--values", type=int, nargs="*", default=[5], help="严格递增的整数数组")
    check.add_argument("--target", type=int, default=5, help="查找目标")
    find = commands.add_parser("find", help="搜索并缩减二分查找反例")
    find.add_argument("variant", type=Variant, choices=list(Variant), metavar="{correct,strict-boundary}")
    find.add_argument("--seed", type=int, default=2026, help="可复现的随机种子")
    find.add_argument("--max-cases", type=int, default=32, help="最多测试的输入数量")
    find.add_argument("--max-shrink-checks", type=int, default=16, help="最多测试的缩减候选数量")
    rerun = commands.add_parser("replay", help="重放报告中的精确反例")
    rerun.add_argument("replay_id", help="搜索结果中的重放标识")
    args = parser.parse_args()

    try:
        if args.command == "find":
            budget = SearchBudget(args.seed, args.max_cases, args.max_shrink_checks)
            result = {**asdict(search(args.variant, budget)), "scope": search_scope()}
        elif args.command == "replay":
            variant, revision, checked = replay(args.replay_id)
            result = {
                "variant": variant,
                "revision": revision,
                "replay_id": args.replay_id,
                "result": asdict(checked),
            }
        else:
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
