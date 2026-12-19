"""Audit assembled APKs and the reports produced by the README Gradle command."""
import hashlib
import json
import os
import re
import subprocess
import xml.etree.ElementTree as ET
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
BUILD = ROOT / "app/build"
SDK = Path(os.environ.get("ANDROID_HOME", ROOT / ".local/sdk"))
TOOLS = SDK / "build-tools/34.0.0"
if not TOOLS.is_dir() and (ROOT / ".local/sdk/build-tools/34.0.0").is_dir():
    TOOLS = ROOT / ".local/sdk/build-tools/34.0.0"


def sha(data):
    return hashlib.sha256(data).hexdigest()


def inspect(variant):
    apk = BUILD / f"outputs/apk/{variant}/app-{variant}.apk"
    debug = variant == "debug"
    aapt = TOOLS / ("aapt.exe" if os.name == "nt" else "aapt")
    signer = TOOLS / ("apksigner.bat" if os.name == "nt" else "apksigner")
    subprocess.run([str(signer), "verify", str(apk)], check=True)
    manifest = subprocess.check_output([str(aapt), "dump", "xmltree", str(apk), "AndroidManifest.xml"]).decode()
    permissions = subprocess.check_output([str(aapt), "dump", "permissions", str(apk)]).decode()
    package = "com.algorithmmirror" + ("" if debug else ".trial")
    assert f'package="{package}"' in manifest
    badging = subprocess.check_output([str(aapt), "dump", "badging", str(apk)]).decode()
    version = "0.1.0" if debug else "0.1.0-trial"
    assert f"versionCode='1' versionName='{version}'" in badging
    assert ("android:networkSecurityConfig" in manifest) == debug
    assert ("android:debuggable" in manifest) == debug
    requested = set(re.findall(r"uses-permission: name='([^']+)'", permissions))
    expected = {"android.permission.RECEIVE_BOOT_COMPLETED", "android.permission.POST_NOTIFICATIONS",
                f"{package}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"}
    if debug:
        expected.add("android.permission.INTERNET")
    assert requested == expected, requested
    with ZipFile(apk) as archive:
        assert archive.testzip() is None
        content = archive.read("assets/course-lessons.json")
        assert content == (ROOT / "shared/course-lessons.json").read_bytes()
        lessons = json.loads(content)["lessons"]
        assert len({item["id"] for item in lessons}) == len(lessons) == 16
        assert all(item["version"] > 0 and item["license"] and item["source"] and
                   item["reviewStatus"] == "reviewed" for item in lessons)
        for file in (ROOT / "app/src/main/assets").rglob("*"):
            if file.is_file():
                assert file.read_bytes() == archive.read(file.relative_to(ROOT / "app/src/main").as_posix())
        for abi in ["arm64-v8a", "armeabi-v7a", "x86_64", "x86"]:
            assert f"lib/{abi}/libtesseract.so" in archive.namelist()
        if not debug:
            assert not any("version-control-info" in name for name in archive.namelist())
    suites = [ET.parse(f).getroot() for f in (BUILD / f"test-results/test{variant.title()}UnitTest").glob("TEST-*.xml")]
    assert suites and all(all(s.get(k) == "0" for k in ("skipped", "errors", "failures")) for s in suites)
    lint = (BUILD / f"reports/lint-results-{variant}.txt").read_text(encoding="utf8")
    assert "0 errors," in lint or "No issues found" in lint
    print(variant, sha(apk.read_bytes()), apk.stat().st_size, "bytes", sum(int(s.get("tests")) for s in suites),
          "tests", lint.count("Warning:"), "warnings", len(lessons), "lessons")


if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Run without -O to enable assertions")
    artifacts = {
        "libs/tesseract4android-4.9.0.aar": "bce5d6413a1a5ae3d7240033fbbc851ba3217d0a08d9769400e17a077f42cb2a",
        "src/main/assets/ocr/chi_sim.traineddata": "a5fcb6f0db1e1d6d8522f39db4e848f05984669172e584e8d76b6b3141e1f730",
        "src/main/assets/ocr/eng.traineddata": "7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2",
    }
    for relative, expected in artifacts.items():
        assert sha((ROOT / "app" / relative).read_bytes()) == expected, relative
    for name in ("debug", "trial"):
        inspect(name)
