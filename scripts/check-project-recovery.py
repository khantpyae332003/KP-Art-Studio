import re
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.kp.artstudio"
ACTIVITY = PACKAGE + "/.MainActivity"
DUMP = "/data/local/tmp/kp-recovery.xml"


def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, timeout=35)


def await_label(text):
    for _ in range(8):
        adb("shell", "uiautomator", "dump", DUMP)
        xml = ET.fromstring(adb("shell", "cat", DUMP))
        for node in xml.iter("node"):
            if node.get("package") == PACKAGE and node.get("text") == text:
                return node
        time.sleep(0.5)
    raise RuntimeError("Expected editor label did not appear: " + text)


def current_project():
    xml = adb("shell", "run-as", PACKAGE, "cat", "shared_prefs/MainActivity.xml")
    project = ET.fromstring(xml).findtext("./string[@name='project']")
    if not project:
        raise RuntimeError("Editor did not save an active project")
    return project


blank = await_label("Blank canvas")
left, top, right, bottom = map(int, re.findall(r"\d+", blank.attrib["bounds"]))
adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))
await_label("1080 × 1080")
before = current_project()
adb("shell", "am", "force-stop", PACKAGE)
adb("shell", "am", "start", "-W", "-n", ACTIVITY)
await_label("1080 × 1080")
if current_project() != before:
    raise RuntimeError("Editor opened a different project after process death")
print("PASS: the same 1080 × 1080 local project reopened after a force-stop")
