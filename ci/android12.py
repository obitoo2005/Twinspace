"""Exercise the launcher and Android 12 package installer on the disposable CI device."""
import re
import subprocess
import time
import xml.etree.ElementTree as xml


def shell(*args):
    return subprocess.check_output(["adb", "shell", *args], text=True, timeout=25).strip()


def tap(text):
    labels = []
    for _ in range(10):
        time.sleep(1)
        shell("uiautomator", "dump", "/sdcard/screen.xml")
        try:
            nodes = list(xml.fromstring(shell("cat", "/sdcard/screen.xml")).iter("node"))
        except xml.ParseError:
            continue
        labels = [node.get("text", "") for node in nodes]
        for node in nodes:
            if node.get("text", "").casefold() == text.casefold() and node.get("enabled") == "true":
                left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
                shell("input", "tap", str((left + right)//2), str((top + bottom)//2))
                print("Tapped", text, flush=True)
                return
    raise AssertionError((text, labels))


shell("appops", "set", "dev.twinspace.app", "REQUEST_INSTALL_PACKAGES", "allow")
shell("am", "start", "-W", "-n", "dev.twinspace.app/.MainActivity")
tap("Search apps or packages")
shell("input", "text", "Sample")
time.sleep(1)
if "mInputShown=true" in shell("dumpsys", "input_method"):
    shell("input", "keyevent", "BACK")
tap("dev.twinspace.sample")
tap("Continue")
tap("Install")
for _ in range(30):
    if "package:dev.twinspace.sample.twin3" in shell("pm", "list", "packages", "dev.twinspace.sample.twin3"):
        break
    time.sleep(1)
else:
    raise AssertionError("Android did not install the third copy")
print("Android 12 interactive installation passed")
