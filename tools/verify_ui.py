"""Install the signed APK and exercise the real app process. Save screenshots and logs."""
import pathlib
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

OUT = pathlib.Path("ui-smoke")
OUT.mkdir(exist_ok=True)
PACKAGE = "com.tarjamp.music"

def adb(*args, binary=False):
    return subprocess.check_output(["adb", *args], stderr=subprocess.STDOUT, text=not binary)

def shot(name):
    (OUT / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p", binary=True))

def dump(name):
    adb("shell", "uiautomator", "dump", "/sdcard/window.xml")
    data = adb("shell", "cat", "/sdcard/window.xml")
    (OUT / (name + ".xml")).write_text(data, encoding="utf-8")
    return ET.fromstring(data)

def tap_label(root, label):
    for node in root.iter("node"):
        if node.attrib.get("content-desc") == label or node.attrib.get("text") == label:
            bounds = [int(x) for x in re.findall(r"\d+", node.attrib["bounds"])]
            if len(bounds) == 4 and bounds[2] > bounds[0] and bounds[3] > bounds[1]:
                adb("shell", "input", "tap", str((bounds[0]+bounds[2])//2), str((bounds[1]+bounds[3])//2))
                time.sleep(1.5)
                return
    raise AssertionError("Missing navigation control: " + label)

def alive():
    if not adb("shell", "pidof", PACKAGE).strip():
        raise AssertionError("Player process stopped")
    activities = adb("shell", "dumpsys", "activity", "activities")
    if PACKAGE not in activities:
        raise AssertionError("Player activity not found")

try:
    result = adb("install", "-r", "-g", sys.argv[1])
    print(result)
    if "Success" not in result:
        raise AssertionError("APK installation failed")
    adb("logcat", "-c")
    print(adb("shell", "am", "start", "-W", "-n", PACKAGE+"/.MainActivity"))
    time.sleep(3)
    alive()
    shot("01-start")
    start = dump("01-start")
    tap_label(start, "Медиатека")
    alive()
    shot("02-library")
    library = dump("02-library")
    tap_label(library, "Треки")
    alive()
    shot("03-tracks")
    dump("03-tracks")
    adb("shell", "input", "keyevent", "4")
    time.sleep(1.3)
    alive()
    current = dump("04-back")
    tap_label(current, "Открыть плеер")
    alive()
    shot("05-player")
    player = dump("05-player")
    tap_label(player, "eq")
    alive()
    shot("06-equalizer")
    dump("06-equalizer")
    adb("shell", "input", "keyevent", "4")
    time.sleep(1.3)
    alive()
    adb("shell", "input", "keyevent", "4")
    time.sleep(1.3)
    alive()
    shot("07-return")
    returned = dump("07-return")
    tap_label(returned, "Настройки")
    alive()
    shot("08-settings-menu")
    dump("08-settings-menu")
    frames = adb("logcat", "-d", "-s", "TarjaMotion:I", "*:S")
    (OUT / "motion-frame-metrics.txt").write_text(frames, encoding="utf-8")
    if "overBudget=" not in frames:
        raise AssertionError("Compose motion timing not recorded")
    print("Classic signed APK install and navigation smoke checks passed")

finally:
    try:
        log=adb("logcat", "-d", "-v", "threadtime")
        (OUT / "logcat.txt").write_text(log, encoding="utf-8")
        if "FATAL EXCEPTION" in log and "Process: "+PACKAGE in log:
            raise AssertionError("Fatal exception in application")
    except subprocess.CalledProcessError:
        pass
