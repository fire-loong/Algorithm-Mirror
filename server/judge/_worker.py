"""等父进程设置作业限制之后，再启动受信任的子进程。"""

import os
import subprocess
import sys


if __name__ == "__main__":
    if os.read(0, 1) != b"\x01":
        sys.exit(1)
    try:
        sys.exit(subprocess.call(sys.argv[1:], close_fds=True))
    except OSError as error:
        print(f"进程启动失败：{error}", file=sys.stderr)
        sys.exit(125)
