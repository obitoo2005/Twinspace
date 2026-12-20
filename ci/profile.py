"""Android 12 disposable emulator only. Exercise actual provisioning and verify isolation."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.check_output(["adb", "shell", *args], text=True, timeout=30).strip()


def click(*names):
    adb("uiautomator", "dump", "/sdcard/work.xml")
    root = ET.fromstring(adb("cat", "/sdcard/work.xml"))
    labels = [node.get("text") for node in root.iter("node") if node.get("text")]
    print(labels, flush=True)
    for node in root.iter("node"):
        if node.get("text", "").lower() in names and node.get("enabled") == "true":
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
            adb("input", "tap", str((x1+x2)//2), str((y1+y2)//2))
            return True
    return False


app = "dev.twinspace.app/.MainActivity"
adb("am", "force-stop", "--user", "0", "dev.twinspace.app")
adb("am", "start", "--user", "0", "-W", "-n", app)
time.sleep(2)
assert click("work profile")
time.sleep(1)
assert click("set up")
for _ in range(22):
    time.sleep(3)
    users = adb("pm", "list", "users")
    print(users, flush=True)
    match = re.search(r"UserInfo\{([1-9]\d*):Twinspace:", users)
    if match:
        break
    try:
        click("accept & continue", "accept and continue", "continue", "next", "accept", "agree", "done", "more", "agree & continue")
    except ET.ParseError:
        pass
else:
    print(adb("logcat", "-d", "-s", "ManagedProvisioning", "DevicePolicyManager", "AndroidRuntime")[-3000:])
    raise AssertionError("Work profile was not initialized")
user = match.group(1)
time.sleep(3)
assert "dev.twinspace.app/.ProfileAdmin" in adb("dumpsys", "device_policy")
adb("am", "start-user", "-w", user)
print(adb("am", "start", "--user", user, "-W", "-n", app))
time.sleep(2)
assert click("install chatgpt from google play")
# No shell installation in Work. Drive the personal app's transfer and work confirmation.
sample = "dev.twinspace.sample"
adb("am", "force-stop", "--user", "0", "dev.twinspace.app")
adb("am", "start", "--user", "0", "-W", "-n", app)
time.sleep(2)
assert click("search apps or packages")
adb("input", "text", "Sample")
time.sleep(1)
if "mInputShown=true" in adb("dumpsys", "input_method"):
    adb("input", "keyevent", "BACK")
time.sleep(1)
assert click(sample)
time.sleep(1)
assert click("copy to work")
for _ in range(12):
    time.sleep(2)
    if re.search(r"^package:dev\.twinspace\.sample$", adb("pm","list","packages","--user",user,sample), re.M):
        break
    if click("allow from this source"):
        time.sleep(1)
        adb("input","keyevent","BACK")
    else:
        click("work settings","copy to work", "install", "continue", "open", "allow")
else:
    raise AssertionError("Work copy did not install")
def path(uid):
    return adb("pm", "path", "--user", uid, sample)
def identity(uid):
    line = adb("pm", "list", "packages", "--user", uid, "-U", sample)
    return re.search(r"package:dev\.twinspace\.sample uid:(\d+)", line).group(1)
assert path("0").startswith("package:") and path("0") == path(user)
assert identity("0") != identity(user)
print(adb("am", "start", "--user", user, "-W", "-n", sample+"/.Home"))
time.sleep(2)
assert re.search(r"Resumed.*u"+user+r" dev\.twinspace\.sample/", adb("dumpsys", "activity", "activities"))
print("Shared original APK, independent Android UIDs, work launch passed")
