"""Preserve the actual UI test exit status in the emulator runner."""
import os
from pathlib import Path
import subprocess
import sys

apks = list(Path("apk").glob("Tsuna-*.apk"))
assert len(apks) == 1, apks
extra = ["--de11", str(next(Path("previous-apk").glob("Tsuna-*.apk")))] if os.environ.get("GITHUB_REF", "").endswith("/tsuna-de-1.1") else []
status = subprocess.run([sys.executable, "tools/verify_ui.py", str(apks[0]), *extra]).returncode
out = Path("ui-smoke")
out.mkdir(exist_ok=True)
for name, arguments in [
    ("frame-timing.txt", ["shell", "dumpsys", "gfxinfo", "com.tarjamp.music", "framestats"]),
    ("jank-stats.txt", ["logcat", "-d", "-s", "TsunaFrame:I"]),
]:
    try:
        with (out / name).open("w") as stream:
            subprocess.run(["adb", *arguments], stdout=stream, timeout=30, check=False)
    except (OSError, subprocess.TimeoutExpired) as exc:
        print("Optional telemetry:", exc, file=sys.stderr)
sys.exit(status)
