#!/usr/bin/env python3
"""Unit tests for verify_gui_flows.evaluate (no game launch). Exit 0 = all pass."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import verify_gui_flows as vg


def check(name, cond):
    print(("PASS " if cond else "FAIL ") + name)
    return bool(cond)


def main():
    ok = True
    res = vg.evaluate([{"ev": "autoplay", "turns": 3, "advanced": True, "exceptions": 0, "endTurn": 10}], "autoplay", 3)
    ok &= check("autoplay good -> MATCH", res["verdict"] == "MATCH" and res["exitCode"] == 0)

    res = vg.evaluate([{"ev": "autoplay", "turns": 3, "advanced": True, "exceptions": 2, "endTurn": 10}], "autoplay", 3)
    ok &= check("autoplay exceptions -> FAIL ERR_GUI_AUTOPLAY", "ERR_GUI_AUTOPLAY" in res["errors"])

    res = vg.evaluate([{"ev": "autoplay", "turns": 2, "advanced": True, "exceptions": 0}], "autoplay", 3)
    ok &= check("autoplay wrong turn count -> FAIL", res["exitCode"] == 1)

    res = vg.evaluate([{"ev": "saveload", "pass": True,
                        "before": {"turn": 5}, "after": {"turn": 5}}], "saveload", 0)
    ok &= check("saveload good -> MATCH", res["verdict"] == "MATCH")

    res = vg.evaluate([{"ev": "saveload", "pass": False}], "saveload", 0)
    ok &= check("saveload mismatch -> FAIL ERR_GUI_SAVELOAD", "ERR_GUI_SAVELOAD" in res["errors"])

    res = vg.evaluate([], "saveload", 0)
    ok &= check("empty -> ERR_GUI_NO_RECORDS", res["errors"] == ["ERR_GUI_NO_RECORDS"])

    res = vg.evaluate([{"ev": "error", "error": "ERR_AUTOPLAY_STUCK"}], "autoplay", 3)
    ok &= check("error record surfaces ERR code", res["errors"] == ["ERR_AUTOPLAY_STUCK"])

    print("ALL PASS" if ok else "SOME FAILED")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
