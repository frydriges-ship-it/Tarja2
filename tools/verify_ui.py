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
                time.sleep(1.0)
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
    tap_label(start, "Коллекция")
    alive()
    shot("02-library")
    library = dump("02-library")
    tap_label(library, "Треки")
    alive()
    shot("03-tracks")
    dump("03-tracks")
    adb("shell", "input", "keyevent", "4")
    time.sleep(1)
    alive()
    shot("04-back")
    current = dump("04-back")
    tap_label(current, "Настройки")
    alive()
    shot("05-settings")
    settings = dump("05-settings")
    tap_label(settings, "Поиск по настройкам")
    alive()
    shot("06-settings-search")
    adb("shell", "input", "keyevent", "4")
    time.sleep(1)
    adb("shell", "am", "start", "-W", "-n", PACKAGE+"/.MainActivity", "--es", "notificationPage", "player")
    time.sleep(1)
    alive()
    shot("07-player")
    player = dump("07-player")
    tap_label(player, "Звук")
    alive()
    shot("08-equalizer")
    dump("08-equalizer")
    print("Signed APK install, launch, collection, back, settings search, player and EQ navigation passed")
finally:
    try:
        log=adb("logcat", "-d", "-v", "threadtime")
        (OUT / "logcat.txt").write_text(log, encoding="utf-8")
        if "FATAL EXCEPTION" in log and "Process: "+PACKAGE in log:
            raise AssertionError("Fatal exception in application")
    except subprocess.CalledProcessError:
        pass
