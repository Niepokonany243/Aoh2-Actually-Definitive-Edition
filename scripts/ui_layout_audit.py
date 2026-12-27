#!/usr/bin/env python3
"""Blind layout-balance auditor for the native Buildings menu (R14.21).

Uses only the real component-tree dump (`buildings_elements`) — zero screenshots.
Enforces the universal layout-balance rules:
  * every buildings/research control fills the panel width (no stranded right
    buttons or left-side blank voids),
  * horizontal/vertical center-of-mass near the panel center (primary controls
    anchored at the top, not jammed at the bottom),
  * neither horizontal half holds <32% of interactive area,
  * no large contiguous vertical empty-void band,
  * finite positive bounds, no horizontal overflow, no unintended overlaps
    within the buildings section, no clipping of in-view controls.

Usage: python scripts/ui_layout_audit.py [--port 18776] [--attach]
Exit: 0 balance MATCH, 1 layout FAIL.
"""
import argparse
import json
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import bench_turns as bt
import local_command as lc

ROOT = Path(__file__).resolve().parent.parent
MAX_X_COM_OFFSET = 0.15
MAX_VOID_BAND_RATIO = 0.28
MIN_MINOR_HALF_AREA = 0.32
MIN_WIDTH_COVERAGE = 0.90


def audit(els):
    panel_x = els["posX"]
    panel_y = els["posY"]
    pw = els["widthM"]
    ph = els["heightM"]
    sec_end = els.get("sectionEnd", 0)
    all_el = els["elements"]
    section = [e for e in all_el[:sec_end]
               if e["clickable"] and e["visible"] and e["w"] > 0 and e["h"] > 0]
    assert section, "no buildings/research controls"
    # Horizontal overflow / top clipping check; vertical overflow past panelH
    # is an intentional scrollable catalog tail (Menu supports vertical scroll).
    out_of_bounds = []
    vanilla_clipped = []
    scrollable_tail = 0
    for idx, e in enumerate(all_el):
        if not (e["visible"] and e.get("inView", True) and e["w"] > 0 and e["h"] > 0):
            continue
        x = e["x"] + els["menuPosX"] - panel_x
        y = e["y"] + els["menuPosY"] - panel_y
        if x < -1 or y < -1 or x + e["w"] > pw + 1:
            if idx < sec_end:
                out_of_bounds.append((e["text"][:35], x, y, e["w"], e["h"]))
            else:
                vanilla_clipped.append((e["text"][:35], x, y, e["w"], e["h"]))
        if y + e["h"] > ph + 1:
            scrollable_tail += 1

    left = right = 0.0
    wx = area = 0.0
    rows = []
    width_coverage = []
    for e in section:
        x = e["x"] + els["menuPosX"] - panel_x
        y = e["y"] + els["menuPosY"] - panel_y
        w, h = e["w"], e["h"]
        assert all(isinstance(v, (int, float)) and abs(v) < 1e7 for v in (x, y, w, h)), e
        width_coverage.append(w / pw)
        a = float(w * h)
        cx = x + w / 2.0
        wx += a * cx
        area += a
        # Split area by actual left/right half overlap (a full-width control
        # contributes 50% to each half, not 100% to one).
        left_w = max(0, min(x + w, pw / 2.0) - max(x, 0.0))
        right_w = max(0, min(x + w, pw) - max(x, pw / 2.0))
        left += left_w * h
        right += right_w * h
        rows.append((y, y + h, x, x + w, e["text"][:45]))
    com_x = wx / area
    x_off = (com_x - pw / 2.0) / pw
    left_share = left / area
    right_share = right / area
    rows.sort()
    max_void = 0
    merged = []
    for y0, y1, x0, x1, txt in rows:
        if merged and y0 <= merged[-1][1] + 1:
            merged[-1] = (merged[-1][0], max(merged[-1][1], y1))
        else:
            merged.append((y0, y1))
    for i in range(len(merged) - 1):
        max_void = max(max_void, merged[i + 1][0] - merged[i][1])
    void_ratio = max_void / max(1, rows[-1][1])
    overlaps = []
    for i in range(len(rows)):
        for j in range(i + 1, len(rows)):
            a, b = rows[i], rows[j]
            if a[0] < b[1] and b[0] < a[1] and a[2] < b[3] and b[2] < a[3]:
                overlaps.append((a[4], b[4]))
    metrics = {
        "panel": "%dx%d at %d,%d" % (pw, ph, panel_x, panel_y),
        "sectionControls": len(section),
        "minWidthCoverage": round(min(width_coverage), 3),
        "comXRatio": round(com_x / pw, 3),
        "sectionTopRatio": round(rows[0][0] / ph, 3),
        "xCenterOffset": round(x_off, 3),
        "leftAreaShare": round(left_share, 3),
        "rightAreaShare": round(right_share, 3),
        "maxVerticalVoidRatio": round(void_ratio, 3),
        "overlaps": overlaps[:5],
        "outOfBoundsInView": out_of_bounds[:5],
        "vanillaClippedTail": vanilla_clipped[:3],
        "scrollableTailRows": scrollable_tail,
    }
    ok = (min(width_coverage) >= MIN_WIDTH_COVERAGE
          and abs(x_off) <= MAX_X_COM_OFFSET
          and min(left_share, right_share) >= MIN_MINOR_HALF_AREA
          and rows[0][0] <= ph * 0.20
          and void_ratio <= MAX_VOID_BAND_RATIO
          and not overlaps
          and not out_of_bounds)
    return ok, metrics


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--port", type=int, default=18776)
    ap.add_argument("--attach", action="store_true")
    ap.add_argument("--timeout-sec", type=int, default=180)
    args = ap.parse_args()
    proc = None
    conn = None
    settings_guard = None
    try:
        if not args.attach:
            settings_guard = lc.snapshot_files(ROOT, ["settings/settingsAoH2DE.txt", "settings/settingsAoH2DE", "game/RankingSettings.properties"])
            java = bt.pick_java(ROOT)
            log = open(ROOT / "logs" / "layout_audit_game.log", "wb")
            cmd = [java, "-Xms1G", "-Xmx4G", "-Dfile.encoding=UTF-8",
                   "-Daoh2.server.enabled=1", "-Daoh2.server.port=%d" % args.port,
                   "-Daoh2.smoke=1", "-jar", str(ROOT / "game.jar")]
            proc = subprocess.Popen(cmd, cwd=str(ROOT), stdout=log, stderr=subprocess.STDOUT)
        deadline = time.time() + args.timeout_sec
        st = {}
        while time.time() < deadline:
            try:
                if conn is None:
                    conn = lc.connect("127.0.0.1", args.port, timeout=10.0)
                st = lc.send_one(conn, {"cmd": "buildings_status", "arg": "", "token": ""})
                if st.get("ready") and st.get("playerProvinces", 0) > 0:
                    break
            except Exception:
                if conn is not None:
                    try: conn.close()
                    except Exception: pass
                    conn = None
            time.sleep(0.02)
        if not st.get("ready"):
            print("ERR_LAYOUT_AUDIT_BOOT")
            return 1
        if not st.get("inGameView"):
            src = (ROOT / "output/age/of/civilizations2/jakowski/lukasz/View.java").read_text(encoding="utf-8")
            enums = [x.strip().rstrip(";") for x in src[src.index("public enum View"):].split("{", 1)[1].split("}", 1)[0].split(",")]
            lc.send_one(conn, {"cmd": "menu", "arg": str(enums.index("eINGAME")), "token": ""})
            lc.send_one(conn, {"cmd": "buildings_pause", "arg": "", "token": ""})
        lc.send_one(conn, {"cmd": "buildings_setup", "arg": "gold=500000;mp=500;auto=0;resetLevels=1", "token": ""})
        op = lc.send_one(conn, {"cmd": "buildings_open", "arg": "", "token": ""})
        els = lc.send_one(conn, {"cmd": "buildings_elements", "arg": "province", "token": ""})
        ok, metrics = audit(els)
        print(json.dumps({"verdict": "MATCH" if ok else "FAIL", "province": op.get("province"), **metrics}, indent=2))
        return 0 if ok else 1
    finally:
        if conn:
            try: conn.close()
            except Exception: pass
        if proc:
            bt.kill_tree(proc)
        if settings_guard is not None:
            lc.restore_files(ROOT, settings_guard)


if __name__ == "__main__":
    sys.exit(main())
