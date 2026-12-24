"""安装 APK 并自动确认系统安装弹窗。

用法：python -X utf8 tools/install_apk.py [apk 路径]
未传路径时使用 Debug 产物。设备序列号优先读 ANDROID_SERIAL，否则取唯一在线设备。

处理 vivo 安装器的三类拦截：同版本「重新安装」、风险提示勾选「已了解应用的风险检测结果」、
「正在安装」卡住时重新发起一次。安装前临时关闭 adb 安装校验，结束后恢复原值。
"""
import os
import re
import subprocess
import sys
import time

CONFIRM_BUTTONS = ['重新安装', '继续安装', '仍要安装', '安装', '确定', '允许', '完成']
ADB_CANDIDATES = [
    os.path.join(os.environ.get('ANDROID_HOME', ''), 'platform-tools', 'adb'),
    os.path.join(os.environ.get('ANDROID_SDK_ROOT', ''), 'platform-tools', 'adb'),
    os.path.join('.local', 'sdk', 'platform-tools', 'adb'),
]


def resolve_adb() -> str:
    for candidate in ADB_CANDIDATES:
        base = candidate if not candidate.startswith('.') else os.path.abspath(candidate)
        for path in (base, base + '.exe'):
            if base and os.path.isfile(path):
                return path
    return 'adb'


ADB = resolve_adb()


def adb(*args: str, serial: str) -> subprocess.CompletedProcess:
    return subprocess.run(
        [ADB, '-s', serial, *args],
        capture_output=True, text=True, encoding='utf-8', errors='ignore',
    )


def pick_serial() -> str:
    env = os.environ.get('ANDROID_SERIAL')
    if env:
        return env
    output = subprocess.run([ADB, 'devices'], capture_output=True, text=True).stdout
    online = [line.split()[0] for line in output.splitlines()[1:] if line.strip().endswith('device')]
    if len(online) != 1:
        raise SystemExit(f'需要唯一在线设备，当前为 {online or "无"}')
    return online[0]


def dump_ui(serial: str) -> str:
    adb('shell', 'uiautomator', 'dump', '/sdcard/install-ui.xml', serial=serial)
    return adb('shell', 'cat', '/sdcard/install-ui.xml', serial=serial).stdout


def tap_text(xml: str, serial: str, label: str) -> bool:
    match = re.search(r'text="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % re.escape(label), xml)
    if not match:
        return False
    x1, y1, x2, y2 = map(int, match.groups())
    adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2), serial=serial)
    return True


def confirm_dialogs(serial: str) -> bool:
    """自动处理当前可见的安装确认界面，返回是否点击了某个控件。"""
    xml = dump_ui(serial)
    tapped = False
    checkboxes = re.findall(
        r'<node[^>]*class="android\.widget\.CheckBox"[^>]*checked="(true|false)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',
        xml,
    )
    for checked, x1, y1, x2, y2 in checkboxes:
        if checked == 'false':
            adb('shell', 'input', 'tap',
                str((int(x1) + int(x2)) // 2), str((int(y1) + int(y2)) // 2), serial=serial)
            print('已勾选安装风险确认', flush=True)
            tapped = True
            time.sleep(0.8)
            xml = dump_ui(serial)
            break
    for label in CONFIRM_BUTTONS:
        if tap_text(xml, serial, label):
            print(f'已自动点击「{label}」', flush=True)
            tapped = True
            time.sleep(1.2)
            break
    return tapped


def installed(serial: str, package: str) -> bool:
    return 'package:' in adb('shell', 'pm', 'path', package, serial=serial).stdout


def read_setting(serial: str, namespace: str, key: str) -> str:
    return adb('shell', 'settings', 'get', namespace, key, serial=serial).stdout.strip()


def run_install(serial: str, apk: str) -> str:
    process = subprocess.Popen(
        [ADB, '-s', serial, 'install', '-r', apk],
        stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding='utf-8', errors='ignore',
    )
    deadline = time.time() + 240
    idle_since = time.time()
    while process.poll() is None and time.time() < deadline:
        if confirm_dialogs(serial):
            idle_since = time.time()
        else:
            time.sleep(1.2)
            if time.time() - idle_since > 25:
                break
    if process.poll() is None:
        process.kill()
        return 'timeout'
    return process.stdout.read() if process.stdout else ''


def main() -> int:
    apk = sys.argv[1] if len(sys.argv) > 1 else 'app/build/outputs/apk/debug/app-debug.apk'
    serial = pick_serial()
    verifier = read_setting(serial, 'global', 'verifier_verify_adb_installs')
    adb('shell', 'settings', 'put', 'global', 'verifier_verify_adb_installs', '0', serial=serial)
    try:
        output = run_install(serial, apk)
        if 'Success' not in output and '正在安装' in dump_ui(serial):
            print('首次安装未完成，重新发起一次', flush=True)
            output = run_install(serial, apk)
    finally:
        adb('shell', 'settings', 'put', 'global', 'verifier_verify_adb_installs',
            '1' if verifier in ('', 'null') else verifier, serial=serial)
        adb('shell', 'rm', '-f', '/sdcard/install-ui.xml', serial=serial)
    print(output.strip(), flush=True)
    ok = 'Success' in output
    package = 'com.algorithmmirror'
    if ok:
        ok = installed(serial, package)
    print('安装结果：' + ('成功' if ok else '失败'), flush=True)
    return 0 if ok else 1


if __name__ == '__main__':
    sys.exit(main())
