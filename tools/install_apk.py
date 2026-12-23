"""安装 APK 并自动确认系统安装弹窗。

用法：python -X utf8 tools/install_apk.py [apk 路径]
未传路径时使用 Debug 产物。设备序列号优先读 ANDROID_SERIAL，否则取唯一在线设备。
"""
import os
import re
import subprocess
import sys
import time

CONFIRM_BUTTONS = ['继续安装', '仍要安装', '安装', '确定', '允许', '完成']


def adb(*args: str, serial: str) -> subprocess.CompletedProcess:
    return subprocess.run(
        ['adb', '-s', serial, *args],
        capture_output=True, text=True, encoding='utf-8', errors='ignore',
    )


def pick_serial() -> str:
    env = os.environ.get('ANDROID_SERIAL')
    if env:
        return env
    output = subprocess.run(['adb', 'devices'], capture_output=True, text=True).stdout
    online = [line.split()[0] for line in output.splitlines()[1:] if line.strip().endswith('device')]
    if len(online) != 1:
        raise SystemExit(f'需要唯一在线设备，当前为 {online or "无"}')
    return online[0]


def tap_if_present(serial: str, label: str) -> bool:
    adb('shell', 'uiautomator', 'dump', '/sdcard/install-ui.xml', serial=serial)
    xml = adb('shell', 'cat', '/sdcard/install-ui.xml', serial=serial).stdout
    match = re.search(r'text="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % re.escape(label), xml)
    if not match:
        return False
    x1, y1, x2, y2 = map(int, match.groups())
    adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2), serial=serial)
    print(f'已自动点击「{label}」', flush=True)
    return True


def main() -> int:
    apk = sys.argv[1] if len(sys.argv) > 1 else 'app/build/outputs/apk/debug/app-debug.apk'
    serial = pick_serial()
    adb('shell', 'settings', 'put', 'global', 'verifier_verify_adb_installs', '0', serial=serial)
    process = subprocess.Popen(
        ['adb', '-s', serial, 'install', '-r', apk],
        stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding='utf-8', errors='ignore',
    )
    deadline = time.time() + 240
    while process.poll() is None and time.time() < deadline:
        for label in CONFIRM_BUTTONS:
            if tap_if_present(serial, label):
                time.sleep(1.2)
                break
        else:
            time.sleep(1.5)
    output = process.stdout.read() if process.stdout else ''
    adb('shell', 'rm', '-f', '/sdcard/install-ui.xml', serial=serial)
    print(output.strip(), flush=True)
    return 0 if 'Success' in output else 1


if __name__ == '__main__':
    sys.exit(main())
