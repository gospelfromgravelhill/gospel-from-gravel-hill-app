#!/usr/bin/env python3
"""
Takes the pictures and the short video that Google Play asks for, from the real app.

The Gospel from Gravel Hill - built and maintained by From Gravel Hill Enterprises
https://fromgravelhill.ca/

The "Google Play pictures" workflow runs this on a simulated Android phone
(Actions > Google Play pictures > Run workflow). It opens the app, goes to each
screen and saves:

    phone/        1080 x 1920 pictures
    tablet-7/     1080 x 1920 pictures, laid out for a 7-inch tablet
    tablet-10/    1440 x 2560 pictures, laid out for a 10-inch tablet
    background-audio.mp4    a message started by hand and playing on after leaving the app

If one screen can't be reached, it is skipped and the rest are still taken.

Usage: python3 play-store/take_pictures.py OUTPUT_FOLDER
"""

import io
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image

APP = "ca.fromgravelhill.gospel"
OUT = Path(sys.argv[1] if len(sys.argv) > 1 else "pictures")

# Android shows a bar with other apps' icons along the bottom of a tablet. The simulated tablet is
# made this much taller, and the bar is cut off the picture.
TABLET_BAR = 113

# folder, width, height, density. The density decides whether the app thinks it is on a phone or a tablet.
DEVICES = [
    ("phone", 1080, 1920, 420),
    ("tablet-7", 1080, 1920, 288),
    ("tablet-10", 1440, 2560, 288),
]

TRACT = "Four Steps to Life"
TOPIC = "Assurance"
SPEAKER = "John Meekin"
SERIES = "John Meekin - The Life of Joseph"
RECORDING = "The Life of Joseph 001"


def adb(*args, check=False, timeout=90):
    done = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    if check and done.returncode:
        raise RuntimeError(done.stderr.decode(errors="replace").strip() or f"adb {args[0]} failed")
    return done.stdout


def shell(*args, **kw):
    return adb("shell", *args, **kw).decode(errors="replace")


def screen():
    """Everything on the screen that has words: [(words, (left, top, right, bottom))]."""
    for _ in range(4):
        if "dumped to" in shell("uiautomator", "dump", "/sdcard/screen.xml"):
            found = []
            for node in ET.fromstring(adb("exec-out", "cat", "/sdcard/screen.xml")).iter("node"):
                box = tuple(int(n) for n in re.findall(r"-?\d+", node.get("bounds", "")))
                for words in (node.get("text"), node.get("content-desc")):
                    if words and len(box) == 4 and box[2] > box[0] and box[3] > box[1]:
                        found.append((words.strip(), box))
            return found
        time.sleep(1)
    return []


def find(words, wait=20, lowest=False, exact=False):
    """Where these words are on the screen: an exact match first, then one that starts with
    them (unless exact). "lowest" takes the one furthest down, for words that are also in a search box."""
    end = time.time() + wait
    while True:
        items = screen()
        for test in (lambda t: t == words, lambda t: not exact and t.startswith(words)):
            hits = [box for text, box in items if test(text)]
            if hits:
                return max(hits, key=lambda box: box[1]) if lowest else hits[0]
        if time.time() > end:
            return None
        time.sleep(1)


def tap(words, wait=20, lowest=False, exact=False, pause=2.0):
    box = find(words, wait, lowest, exact)
    if not box:
        raise LookupError(f'"{words}" was not on the screen')
    shell("input", "tap", str((box[0] + box[2]) // 2), str((box[1] + box[3]) // 2))
    time.sleep(pause)


def scroll_to(words, tries=8):
    for _ in range(tries):
        if find(words, wait=1):
            return
        w, h = size
        shell("input", "swipe", str(w // 2), str(h * 7 // 10), str(w // 2), str(h * 4 // 10), "400")
        time.sleep(1)


def open_app():
    shell("am", "force-stop", APP)
    shell("monkey", "-p", APP, "-c", "android.intent.category.LAUNCHER", "1")
    if not find("Library", wait=60):
        raise LookupError("the app did not open")
    time.sleep(2)


def save(folder, name):
    image = Image.open(io.BytesIO(adb("exec-out", "screencap", "-p", check=True))).convert("RGB")
    w, h = size
    if image.size != size:      # keep Google Play's 9:16 shape whatever the simulated phone gives back
        high = min(image.height, image.width * h // w)
        wide = high * w // h
        x = (image.width - wide) // 2
        image = image.crop((x, 0, x + wide, high)).resize(size, Image.LANCZOS)
    path = OUT / folder
    path.mkdir(parents=True, exist_ok=True)
    image.save(path / f"{name}.png")
    print(f"  saved {folder}/{name}.png")


# --- One function for each picture ------------------------------------------------------------

def home(folder):
    time.sleep(8)       # let the covers load
    save(folder, "1-home")


def library(folder):
    tap("Library")
    time.sleep(8)
    save(folder, "2-library")


def topics(folder):
    tap("Library")
    tap("Topic")
    tap(TOPIC)
    time.sleep(8)
    save(folder, "3-topics")


def open_tract():
    tap("Library")
    tap("Search")
    shell("input", "text", TRACT.replace(" ", "%s"))
    if not find("Reading (", wait=20):
        raise LookupError(f"search did not find {TRACT}")
    tap(TRACT, lowest=True, exact=True)
    if not find("Read", wait=20, exact=True):
        raise LookupError(f"{TRACT} did not open")


def tract(folder):
    open_tract()
    time.sleep(6)
    save(folder, "4-tract")


def reader(folder):
    open_tract()
    tap("Read", exact=True)
    if not find("Page 1", wait=60):      # the PDF comes from the Internet Archive
        raise LookupError("the reader did not open")
    time.sleep(8)
    save(folder, "5-reader")


def audio(folder):
    tap("Audio")
    time.sleep(2)
    save(folder, "6-audio")


def start_message():
    tap("Audio")
    scroll_to(SPEAKER)
    tap(SPEAKER)
    scroll_to(SERIES)
    tap(SERIES)
    scroll_to(RECORDING)
    tap(RECORDING)


def player(folder):
    start_message()
    time.sleep(20)      # let it load and play
    tap(RECORDING)      # tapping the message that is playing opens the player
    time.sleep(3)
    save(folder, "7-player")


def dark(folder):
    shell("cmd", "uimode", "night", "yes")
    try:
        open_app()
        time.sleep(8)
        save(folder, "8-dark-mode")
    finally:
        shell("cmd", "uimode", "night", "no")


def attempt(name, action):
    for turn in (1, 2):
        try:
            open_app()
            action()
            return True
        except (LookupError, RuntimeError, subprocess.TimeoutExpired, ET.ParseError) as problem:
            print(f"  {name}, try {turn}: {problem}")
    print(f"::warning::{name} was skipped")
    return False


def video():
    """What Google asks to see for background audio: started by hand, then playing on outside the app."""
    recorder = subprocess.Popen(["adb", "shell", "screenrecord", "--time-limit", "175", "/sdcard/audio.mp4"])
    try:
        time.sleep(2)
        start_message()
        time.sleep(12)
        shell("input", "keyevent", "KEYCODE_HOME")
        time.sleep(4)
        shell("cmd", "statusbar", "expand-notifications")
        time.sleep(8)
        shell("cmd", "statusbar", "collapse")
        time.sleep(2)
    finally:
        shell("pkill", "-INT", "screenrecord")
        recorder.wait(timeout=60)
        time.sleep(3)
    adb("pull", "/sdcard/audio.mp4", str(OUT / "background-audio.mp4"), check=True)
    print("  saved background-audio.mp4")


def tidy_status_bar():
    shell("settings", "put", "global", "sysui_demo_allowed", "1")
    demo = ["am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command"]
    shell(*demo, "enter")
    shell(*demo, "clock", "-e", "hhmm", "1000")
    shell(*demo, "battery", "-e", "level", "100", "-e", "plugged", "false")
    shell(*demo, "network", "-e", "wifi", "show", "-e", "level", "4")
    shell(*demo, "notifications", "-e", "visible", "false")


def main():
    global size
    OUT.mkdir(parents=True, exist_ok=True)
    shell("cmd", "uimode", "night", "no")
    shell("settings", "put", "secure", "show_ime_with_hard_keyboard", "0")
    shell("pm", "grant", APP, "android.permission.POST_NOTIFICATIONS")

    taken = 0
    for number, (folder, w, h, density) in enumerate(DEVICES):
        print(folder)
        size = (w, h)
        shell("wm", "size", f"{w}x{h + (TABLET_BAR if folder != 'phone' else 0)}")
        shell("wm", "density", str(density))
        time.sleep(4)
        tidy_status_bar()       # changing the size brings the real clock and notices back
        if number == 0:     # close the two first-day hints on Home
            for _ in range(2):
                attempt("the first-day hints", lambda: tap("Close", wait=8))
        for action in (home, library, topics, tract, reader, audio, player, dark):
            taken += attempt(f"{folder}: {action.__name__}", lambda: action(folder))
        shell("am", "force-stop", APP)

    size = DEVICES[0][1:3]
    shell("wm", "size", "1080x1920")
    shell("wm", "density", "420")
    shell("am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "exit")
    time.sleep(4)
    attempt("the background audio video", video)
    print(f"{taken} of {len(DEVICES) * 8} pictures taken.")
    return 0 if taken else 1


if __name__ == "__main__":
    size = DEVICES[0][1:3]
    sys.exit(main())
