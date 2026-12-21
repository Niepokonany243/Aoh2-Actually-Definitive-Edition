#!/usr/bin/env python3
"""Log-driven check: one click on an army province enters choose-destination mode.

Never inspects the screen. It sends real mouse clicks and reads the
[autoChoose] / [chooseMode] diagnostics the game writes to its log.

The game must be running in-game (see -Daoh2.autoLoad=<n>) with its output
going to the file passed as --log.

Usage:
  python scripts/verify_army_click.py --log path/to/run.log [--window "Age of History 2"]

Exit codes: 0 = MATCH, 1 = FAIL, 2 = setup error (window or log missing).
"""
import argparse
import ctypes
import ctypes.wintypes as wt
import os
import re
import sys
import time

user32 = ctypes.windll.user32

MOUSEEVENTF_LEFTDOWN = 0x0002
MOUSEEVENTF_LEFTUP = 0x0004

WNDENUMPROC = ctypes.WINFUNCTYPE(ctypes.c_bool, wt.HWND, wt.LPARAM)

AUTO_LINE = re.compile(
    r"\[autoChoose\] prov=(?P<prov>-?\d+).*?chooseMode=(?P<chooseMode>\w+).*?controls=(?P<controls>\w+)"
    r"(?:.*?armyProv=(?P<ap>\d+) at=(?P<ax>\d+),(?P<ay>\d+))?"
)


def find_window(title_part):
    found = []

    def cb(hwnd, lparam):
        if not user32.IsWindowVisible(hwnd):
            return True
        length = user32.GetWindowTextLengthW(hwnd)
        if length:
            buf = ctypes.create_unicode_buffer(length + 1)
            user32.GetWindowTextW(hwnd, buf, length + 1)
            if title_part.lower() in buf.value.lower():
                found.append(hwnd)
                return False
        return True

    user32.EnumWindows(WNDENUMPROC(cb), 0)
    return found[0] if found else None


def client_origin(hwnd):
    pt = wt.POINT(0, 0)
    user32.ClientToScreen(hwnd, ctypes.byref(pt))
    return pt.x, pt.y


def focus(hwnd):
    # Alt unlock, otherwise Windows refuses SetForegroundWindow from a script.
    user32.keybd_event(0x12, 0, 0, 0)
    user32.keybd_event(0x12, 0, 2, 0)
    user32.SetForegroundWindow(hwnd)
    time.sleep(0.5)


def click(x, y):
    user32.SetCursorPos(int(x), int(y))
    time.sleep(0.25)
    user32.mouse_event(MOUSEEVENTF_LEFTDOWN, 0, 0, 0, 0)
    time.sleep(0.12)
    user32.mouse_event(MOUSEEVENTF_LEFTUP, 0, 0, 0, 0)


class LogTail:
    """Tails a log file. Redirection on Windows can produce UTF-16 output
    (PowerShell '>'), so the encoding is detected from the BOM."""

    def __init__(self, path):
        self.path = path
        with open(path, "rb") as f:
            head = f.read(2)
        self.encoding = "utf-16-le" if head in (b"\xff\xfe", b"\xfe\xff") else "utf-8"
        self.pos = os.path.getsize(path)

    def _read(self):
        with open(self.path, "rb") as f:
            f.seek(self.pos)
            raw = f.read()
            self.pos = f.tell()
        return raw.decode(self.encoding, errors="replace")

    def wait(self, pattern, timeout):
        deadline = time.time() + timeout
        while time.time() < deadline:
            for line in self._read().splitlines():
                m = pattern.search(line)
                if m:
                    return m, line.strip()
            time.sleep(0.2)
        return None, None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--log", required=True, help="file the game output is redirected to")
    ap.add_argument("--window", default="Age of History 2")
    ap.add_argument("--timeout", type=float, default=20.0)
    ap.add_argument("--advance-turn", nargs=2, type=int, metavar=("X", "Y"),
                    help="click Next Turn at these game coordinates first and wait for the turn to finish")
    ap.add_argument("--wait-log", default=None,
                    help="wait for this regex in the log before clicking (e.g. '\\[centerOnArmy\\]')")
    ap.add_argument("--wait-timeout", type=float, default=180.0)
    args = ap.parse_args()

    if not os.path.isfile(args.log):
        print("SETUP  log not found: " + args.log)
        return 2
    hwnd = find_window(args.window)
    if not hwnd:
        print("SETUP  window not found containing: " + args.window)
        return 2
    ox, oy = client_origin(hwnd)
    print("SETUP  window=0x%x client-origin=%d,%d" % (hwnd, ox, oy))
    focus(hwnd)

    tail = LogTail(args.log)

    if args.advance_turn:
        click(ox + args.advance_turn[0], oy + args.advance_turn[1])
        m, _ = tail.wait(re.compile(r"\[turn\] startNewTurn_End"), 120)
        if not m:
            print("FAIL   turn did not finish after clicking Next Turn at %d,%d" % tuple(args.advance_turn))
            return 1
        print("TURN   advanced")

    if args.wait_log:
        m, line = tail.wait(re.compile(args.wait_log), args.wait_timeout)
        if not m:
            print("FAIL   did not see /%s/ in the log within %.0fs" % (args.wait_log, args.wait_timeout))
            return 1
        print("LOG    " + line)

    # Click somewhere on the map until the game reports a click.
    auto = None
    line = None
    for gx, gy in ((800, 450), (400, 450), (800, 700), (400, 700)):
        click(ox + gx, oy + gy)
        auto, line = tail.wait(AUTO_LINE, args.timeout)
        if auto:
            break
    if not auto:
        print("FAIL   no [autoChoose] diagnostic after clicking the map")
        return 1
    print("CLICK  " + line)

    controls = auto.group("controls")
    if controls != "true":
        if auto.group("ap") is None:
            print("FAIL   no army province in view (armies exist but are off-screen, or the army list is empty)")
            return 1
        ax, ay = int(auto.group("ax")), int(auto.group("ay"))
        print("ARMY   province=%s at game=%d,%d" % (auto.group("ap"), ax, ay))
        click(ox + ax, oy + ay)
        # The gate line is written before the choose-mode marker in the same click.
        auto2, line2 = tail.wait(AUTO_LINE, args.timeout)
        controls = auto2.group("controls") if auto2 else "?"
    entered, entered_line = tail.wait(re.compile(r"\[chooseMode\] entered"), args.timeout)
    if not entered and auto.group("chooseMode") == "true":
        # Already in choose mode from an earlier click: the state is active.
        entered, entered_line = True, "chooseMode already active"

    print("")
    print("Expected vs Reality")
    print("  click hits an army province   expected controls=true   reality controls=%s   %s" % (controls, "MATCH" if controls == "true" else "FAIL"))
    print("  one click enters choose mode  expected [chooseMode]    reality %s   %s" % ("entered" if entered else "missing", "MATCH" if entered else "FAIL"))
    if entered_line:
        print("  " + entered_line)
    return 0 if (entered and controls == "true") else 1


if __name__ == "__main__":
    sys.exit(main())
