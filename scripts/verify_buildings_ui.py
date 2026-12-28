#!/usr/bin/env python3
"""R14.23 zero-touch exhaustive verification of the vanilla-tech Buildings menu,
50 building types, in-flow native dropdowns, real province brush, persistent
retrying queue, budget slider and blind layout balance.

Launches the real game with -Daoh2.server.enabled=1 (no save load), drives
>=50 deterministic scenarios and >=100 real projected-coordinate Touch clicks.
Zero screenshots (AI_RULES.md §6).

Usage: python scripts/verify_buildings_ui.py [--no-build] [--port 18776] [--attach]
Exit: 0 MATCH, 1 FAIL, 2 build error.
"""
import argparse
import json
import math
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import bench_turns as bt
import local_command as lc
import ui_layout_audit as ula

ROOT = Path(__file__).resolve().parent.parent


class Driver:
    def __init__(self, port, timeout_sec=180, attach=False):
        self.port = port
        self.proc = None
        self.log_fh = None
        self.conn = None
        self.timeout_sec = timeout_sec
        self.attach = attach
        self.clicks = 0
        self.drags = 0
        self.controller_clicks = 0
        self.turns = 0
        self.commands = 0
        self.prov = -1
        self.scenarios = []
        self.failures = []
        self.log_path = ROOT / "logs" / "buildings_ui_game.log"
        self.log_path.parent.mkdir(exist_ok=True)
        self.settings_snapshot = None
        self.settings_restored = False
        self._stopped = False
        self.guard_files = ["settings/settingsAoH2DE.txt", "settings/settingsAoH2DE",
                            "game/RankingSettings.properties"]

    def start(self):
        # R14.32: tests must never rewrite the user's real settings files.
        self.settings_snapshot = lc.snapshot_files(ROOT, self.guard_files)
        java = bt.pick_java(ROOT)
        cmd = [java, "-Xms1G", "-Xmx4G", "-Dfile.encoding=UTF-8",
               "-Daoh2.server.enabled=1", "-Daoh2.server.port=%d" % self.port,
               "-Daoh2.smoke=1", "-jar", str(ROOT / "game.jar")]
        if not self.attach:
            self.log_fh = open(self.log_path, "wb")
            self.proc = subprocess.Popen(cmd, cwd=str(ROOT), stdout=self.log_fh, stderr=subprocess.STDOUT)
        deadline = time.time() + self.timeout_sec
        st = None
        while time.time() < deadline:
            try:
                if self.conn is None:
                    self.conn = lc.connect("127.0.0.1", self.port, timeout=30.0)
                st = self.status()
                if st.get("ready") and st.get("playerProvinces", 0) > 0:
                    break
            except Exception:
                if self.conn is not None:
                    try: self.conn.close()
                    except Exception: pass
                    self.conn = None
            time.sleep(0.02)
        if st is None or not st.get("ready"):
            raise RuntimeError("ERR_BUILDINGS_UI_BOOT_TIMEOUT")
        src = (ROOT / "output/age/of/civilizations2/jakowski/lukasz/View.java").read_text(encoding="utf-8")
        enums = [x.strip().rstrip(";") for x in src[src.index("public enum View"):].split("{", 1)[1].split("}", 1)[0].split(",")]
        self.eIngame = enums.index("eINGAME")
        self.send("menu", str(self.eIngame))
        self.send("buildings_pause")
        self.send("buildings_reset")
        # R14.32: deterministic in-memory test baseline; user's real setting/file is preserved & restored.
        self.send("buildings_setup", "infiniteMP=0")
        deadline = time.time() + 5.0
        st = self.status()
        while not st.get("inGameView") and time.time() < deadline:
            time.sleep(0.01)
            st = self.status()
        if not st.get("inGameView"):
            raise RuntimeError("ERR_BUILDINGS_UI_NOT_IN_GAME")
        return st

    def stop(self):
        if self._stopped:
            return
        self._stopped = True
        if self.conn:
            try: self.conn.close()
            except Exception: pass
        if self.proc:
            bt.kill_tree(self.proc)
        if self.log_fh:
            self.log_fh.close()
        if self.settings_snapshot is not None:
            self.settings_restored = lc.restore_files(ROOT, self.settings_snapshot)

    def send(self, cmd, arg=""):
        r = lc.send_one(self.conn, {"cmd": cmd, "arg": arg, "token": ""})
        self.commands += 1
        if not r.get("ok"):
            raise AssertionError("ERR_COMMAND %s %s -> %s" % (cmd, arg, r))
        return r

    def status(self):
        return self.send("buildings_status")

    def setup(self, kv):
        return self.send("buildings_setup", kv)

    def open_menu(self):
        r = self.send("buildings_open", "")
        self.prov = r["province"]
        return r

    def elements(self, menu="province"):
        return self.send("buildings_elements", menu)

    def click_text(self, prefix, menu="province", occurrence=0):
        arg = "%s:%s:%d" % (menu, prefix, occurrence)
        r = lc.send_one(self.conn, {"cmd": "real_click_elem", "arg": arg, "token": ""})
        self.commands += 1
        if r.get("ok") and r.get("realClick") and r.get("dispatched", 0) >= 1:
            self.clicks += 1
            return r
        if menu == "province":
            self.open_menu()
            r = lc.send_one(self.conn, {"cmd": "real_click_elem", "arg": arg, "token": ""})
            self.commands += 1
            if r.get("ok") and r.get("realClick") and r.get("dispatched", 0) >= 1:
                self.clicks += 1
                return r
        raise AssertionError("ERR_CLICK_TEXT '%s' occ=%d in %s -> %s" % (prefix, occurrence, menu, r))

    def click_idx(self, idx, menu="province", requireDispatch=True):
        els = self.elements(menu)
        el = els["elements"][idx]
        cx = el["x"] + els["menuPosX"] + el["w"] // 2
        cy = el["y"] + els["menuPosY"] + el["h"] // 2
        r = self.send("real_click", "%d:%d" % (cx, cy))
        if not r.get("realClick") or (requireDispatch and r.get("dispatched", 0) < 1):
            raise AssertionError("ERR_REAL_CLICK %s:%d -> %s" % (menu, idx, r))
        self.clicks += 1
        return r

    def controller_click(self, idx, menu="province"):
        els = self.elements(menu)
        self.controller_clicks += 1
        return self.send("ui_click", "%d:%d" % (els["slot"], idx))

    def drag(self, x1, y1, x2, y2):
        r = self.send("real_drag", "%d:%d:%d:%d" % (x1, y1, x2, y2))
        self.drags += 1
        return r

    def open_dd(self, prefix, code, menu="province"):
        for _ in range(4):
            if self.status()["dropdown"] != code:
                self.click_text(prefix, menu=menu)
            if self.status()["dropdown"] == code:
                return self.status()
        raise AssertionError("ERR_DROPDOWN_NOT_OPEN %s expected=%d" % (prefix, code))

    def open_options(self, menu="province"):
        st = self.status()
        dd = st["dropdown"]
        counts = {1: 5, 15: 5}
        prefixes = {1: "Category: ", 15: "Category: "}
        if dd not in counts or counts[dd] <= 0:
            return []
        els = self.elements(menu)
        trig = [e["i"] for e in els["elements"] if e["text"].startswith(prefixes[dd])]
        if not trig:
            return []
        idx = trig[-1]
        return els["elements"][idx + 1:idx + 1 + counts[dd]]

    def click_option(self, label, menu="province"):
        opts = self.open_options(menu)
        hits = [e for e in opts if e["text"].lstrip("> ").strip() == label and e["clickable"]]
        if not hits:
            raise AssertionError("ERR_CLICK_OPTION '%s' opts=%s" % (label, [e["text"] for e in opts]))
        return self.click_idx(hits[-1]["i"], menu)

    def select_category(self, name, menu="province"):
        code = 15 if menu == "brush" else 1
        self.open_dd("Category: ", code, menu=menu)
        self.click_option(name, menu=menu)

    def select_building_by_name(self, name):
        """R14.31: building dropdown removed - select by clicking the category list row."""
        self.open_menu()
        if self.status().get("showQueue"):
            try:
                self.click_text("BUILD QUEUE (")
            except Exception:
                pass
        cats = self.category_names()
        for cat in cats:
            self.select_category(cat)
            els = self.elements()
            rows = [e for e in els["elements"] if e["clickable"] and e["text"].startswith(name + "  [")]
            if rows:
                vis = [e for e in rows if e["y"] + e["h"] <= els["heightM"]]
                target = vis[0] if vis else rows[0]
                self.click_idx(target["i"])
                return self.status()
        raise AssertionError("ERR_BUILDING_ROW_NOT_FOUND " + name)

    def open_brush(self, setup=True):
        if setup:
            self.setup("gold=500000;mp=500;tech=3")
        for _ in range(3):
            try:
                self.open_menu()
                self.click_text("BRUSH - Select Provinces")
            except AssertionError:
                continue
            st = self.status()
            if st["brushSelectionMode"] and st["brushToolbarVisible"]:
                return st
        raise AssertionError("ERR_BRUSH_TOOLBAR_HIDDEN %s" % self.status())

    def queue_province(self, building=3, level=2, tech=3, gold=500000, mp=500, category=0):
        self.setup("tech=%d;gold=%d;mp=%d;clearOrders=1;clearConstruction=%d;resetBuilding=%d" % (tech, gold, mp, building, building))
        self.open_brush(setup=False)
        self.send("buildings_action", "17:%d" % category)  # brush category
        self.send("buildings_action", "18:%d" % building)
        self.send("buildings_select_prov", str(self.prov))
        self.click_text("QUEUE & BUILD", menu="brush")
        return self.status()

    def advance_turn(self, reapply=""):
        before = self.status()["turn"]
        r = self.send("buildings_fast_turn")
        if r.get("turn", before) <= before:
            raise AssertionError("ERR_TURN_NOT_ADVANCED from %d" % before)
        self.turns += 1
        if reapply:
            self.setup(reapply)
        return self.status()

    def scenario(self, sid, name, fn):
        c0, t0 = self.clicks, self.turns
        try:
            detail = fn(self) or "ok"
            self.scenarios.append({"id": sid, "name": name, "clicks": self.clicks - c0,
                                   "turns": self.turns - t0, "verdict": "MATCH", "detail": str(detail)[:140]})
        except Exception as ex:
            self.scenarios.append({"id": sid, "name": name, "clicks": self.clicks - c0,
                                   "turns": self.turns - t0, "verdict": "FAIL", "detail": str(ex)[:300]})
            self.failures.append("%s: %s" % (sid, ex))


# ---------------------------- 52 deterministic scenarios ----------------------------

def s01_topology(d):
    st = d.status()
    topo = st["topology"]
    assert all(t in topo for t in ("categories=5", "types=50", "research=VANILLA_TECH",
                                   "dropdowns=1", "brushButtons=1", "effects=1", "buildAll=1",
                                   "turn=", "year=", "actions=20")), topo
    assert str(st["actionsRegistered"]) in ("20", "20/20")
    return topo[:120]


def s02_turn_tech_header(d):
    d.setup("gold=500000;mp=500;tech=3")
    d.open_menu()
    hdr = [e["text"] for e in d.elements()["elements"] if e["text"].startswith("Turn ")]
    assert hdr and "Tech " in hdr[0] and "Year " in hdr[0], hdr
    return hdr[0]


def s03_catalog_50_types(d):
    names = d.category_names()
    assert sum(len(v) for v in names.values()) == 50 and all(len(v) == 10 for v in names.values()), names
    return "5 categories x 10 types"


def s04_vanilla_tech_gate_blocks(d):
    d.setup("tech=0;gold=500000;mp=500;clearConstruction=21")
    d.select_building_by_name("Academy")
    before = d.status()["gold"]
    d.click_text("BUILD  |")
    st = d.status()
    assert st["gold"] == before and st["selectedConstructionTurns"] == 0, st
    return "tech gate blocked Academy at tech=0"


def s05_vanilla_tech_unlocks(d):
    d.setup("tech=3;gold=500000;mp=500;clearConstruction=21")
    d.open_menu()
    d.click_text("BUILD  |")
    st = d.status()
    assert st["selectedConstructionTurns"] > 0 and st["gold"] < 500000, st
    return "construction turns=%d" % st["selectedConstructionTurns"]


def s06_turns_clock_displayed(d):
    d.open_menu()
    els = d.elements()["elements"]
    row = [e["text"] for e in els if "[BUILDING]" in e["text"]]
    assert row, "no [BUILDING] turns clock row"
    return row[0][:60]


def s07_duplicate_build_blocked(d):
    gold = d.status()["gold"]
    d.open_menu()
    d.click_text("BUILD  |")
    assert d.status()["gold"] == gold
    return "no double charge while constructing"


def s08_turn_completes_level(d):
    d.setup("tech=3;gold=500000;mp=500;clearConstruction=21")
    start = d.status()["turn"]
    for _ in range(5):
        d.advance_turn("gold=500000;mp=500;tech=3")
    st = d.status()
    assert st["turn"] >= start + 5 and st["selectedConstructionTurns"] == 0, st
    return "5 real turn pipelines executed"


def s09_zero_gold_blocks(d):
    d.setup("tech=3;gold=0;mp=500;clearConstruction=3")
    d.open_menu()
    d.click_text("BUILD  |")
    assert d.status()["gold"] == 0 and d.status()["selectedConstructionTurns"] == 0
    return "zero gold blocked"


def s10_zero_mp_blocks(d):
    d.setup("tech=3;gold=500000;mp=0;clearConstruction=3")
    d.open_menu()
    d.click_text("BUILD  |")
    assert d.status()["gold"] == 500000 and d.status()["selectedConstructionTurns"] == 0
    return "zero MP blocked"


def s11_legacy_building_selection(d):
    d.setup("tech=3;gold=500000;mp=500")
    st = d.select_building_by_name("Farm")
    assert st["building"] == 3, st
    return "Farm selected (legacy id=3)"


def s12_category_dropdown_all5(d):
    d.open_menu()
    for _ in range(3):
        for cat in ("ECONOMY", "MILITARY", "SCIENCE", "INFRASTRUCTURE", "CIVIC"):
            d.select_category(cat)
    return "5 categories cycled 3x with real clicks"


def s13_category_only_no_building_dropdown(d):
    d.open_menu()
    d.select_category("MILITARY")
    els = d.elements()["elements"]
    assert not any(e["text"].startswith("Building: ") for e in els), "building dropdown still present"
    assert any(e["text"].startswith("Category: ") for e in els), "category dropdown missing"
    rows = [e for e in els if e["clickable"] and "  [" in e["text"] and e["text"].rstrip().endswith("]") or (e["clickable"] and "  [" in e["text"])]
    rows = [e for e in els if e["clickable"] and "  [" in e["text"] and not e["text"].startswith("BUILD")]
    assert len(rows) >= 10, len(rows)
    before = d.status()["building"]
    vis = [e for e in rows if e["y"] + e["h"] <= d.elements()["heightM"]]
    assert vis, "no visible category row"
    target = next((e for e in vis if not e["text"].startswith("> ")), vis[0])
    d.click_idx(target["i"])
    st = d.status()
    assert st["building"] != before or target["text"].startswith(d.category_names()["MILITARY"][0]), (before, st["building"], target["text"])
    return "only Category dropdown; %d native building rows select directly" % len(rows)


def s14_auto_next_level_no_dropdown(d):
    d.open_menu()
    els = d.elements()["elements"]
    assert not any(e["text"].startswith("Target:") for e in els), "level dropdown still present"
    st = d.status()
    assert st["selectedTechReq"] <= 3.0 and st["selectedConstructionTurns"] >= 0
    return "level selection removed; auto next upgrade level"


def s15_dropdown_no_overlap(d):
    """R14.23: in-flow dropdown options must not overlap any sibling control."""
    d.open_menu()
    d.open_dd("Category: ", 1)
    els = d.elements()
    rows = [(e["y"], e["y"] + e["h"], e["i"], e["text"][:30])
            for e in els["elements"][:els["sectionEnd"]] if e["visible"] and e["h"] > 0]
    overlaps = []
    for i in range(len(rows)):
        for j in range(i + 1, len(rows)):
            a, b = rows[i], rows[j]
            if a[0] < b[1] and b[0] < a[1]:
                overlaps.append((a[3], b[3]))
    assert not overlaps, "dropdown overlap: %s" % overlaps[:5]
    return "in-flow dropdown: 0 overlaps across %d rows" % len(rows)


def s16_dropdown_option_click_selects(d):
    d.open_dd("Category: ", 1)
    opts = d.open_options()
    assert len(opts) == 5
    d.click_option("SCIENCE")
    assert d.status()["category"] == 2
    return "in-flow option click changed category"


def s17_brush_button_opens_toolbar(d):
    st = d.open_brush()
    assert not st["provinceMoreVisible"]
    return "real brush toolbar open"


def s18_brush_select_owned_province(d):
    d.setup("grantProvs=3")
    d.open_brush()
    r = d.send("buildings_select_prov", str(d.prov))
    assert r["added"] and r["selected"] >= 1, (d.prov, r)
    return "selected=%d pid=%d" % (r["selected"], d.prov)


def s19_brush_duplicate_dedupe(d):
    n = d.status()["selectedProvinces"]
    r = d.send("buildings_select_prov", str(d.prov))
    assert not r["added"] and r["selected"] == n
    return "dedupe ok"


def s20_brush_reject_foreign(d):
    d.open_brush()
    assert not d.send("buildings_select_prov", "0")["added"]
    return "foreign rejected"


def s21_brush_reject_sea(d):
    d.open_brush()
    assert not d.send("buildings_select_prov", "13891")["added"]
    return "sea/out-of-range rejected"


def s22_brush_clear_selection(d):
    d.open_brush()
    d.send("buildings_select_prov", str(d.prov))
    d.click_text("CLEAR SELECTION", menu="brush")
    assert d.status()["selectedProvinces"] == 0
    return "cleared"


def s23_brush_category_dropdown(d):
    d.open_brush()
    d.open_dd("Category: ", 15, menu="brush")
    d.click_option("MILITARY", menu="brush")
    assert d.status()["dropdown"] == 0
    return "brush category MILITARY"


def s24_brush_building_list_selection(d):
    d.open_brush()
    d.open_dd("Category: ", 15, menu="brush")
    d.click_option("MILITARY", menu="brush")
    els = d.elements("brush")["elements"]
    assert not any(e["text"].startswith("Building: ") for e in els), "brush building dropdown still present"
    rows = [e for e in els if e["clickable"] and "Castle" in e["text"]]
    assert rows, [e["text"] for e in els][:14]
    d.click_idx(rows[0]["i"], "brush")
    st = d.status()
    assert st["brushBuilding"] == 17, st
    return "brush building selected from visible category rows (Castle id=17)"


def s25_brush_auto_next_level(d):
    st = d.open_brush()
    els = d.elements("brush")["elements"]
    assert not any(e["text"].startswith("Target:") for e in els), "brush level dropdown still present"
    assert any("Auto next Lv" in e["text"] for e in els), "auto level hint missing"
    return "brush auto next upgrade level"


def s26_brush_queue_selected(d):
    st = d.queue_province(building=3, level=2)
    assert len(st["orders"]) >= 1 and not st["brushSelectionMode"], st
    return "queued=%d" % len(st["orders"])


def s27_queue_tech_blocked_then_built(d):
    st = d.queue_province(building=22, level=1, tech=0, category=2)
    assert len(st["orders"]) >= 1 and st["orders"][0]["b"] == 22, st["orders"]
    st = d.advance_turn("tech=0;gold=500000;mp=500")
    assert any(o["status"] == "TECH_LEVEL" for o in st["orders"]), st["orders"]
    st = d.advance_turn("tech=3;gold=500000;mp=500")
    for _ in range(6):
        st = d.advance_turn("tech=3;gold=500000;mp=500")
    assert len(st["orders"]) == 0, st["orders"]
    return "TECH_LEVEL retried then built"


def s28_queue_waiting_resources(d):
    st0 = d.queue_province(building=3, level=2, tech=3, gold=0, mp=0)
    assert len(st0["orders"]) >= 1
    st = d.advance_turn("tech=3;gold=0;mp=0")
    assert any(o["status"] == "WAITING_RESOURCES" for o in st["orders"]), st["orders"]
    return "WAITING_RESOURCES retry"


def s29_queue_recovers_after_resources(d):
    for _ in range(5):
        st = d.advance_turn("tech=3;gold=500000;mp=500")
    assert st["turn"] >= 5
    return "orders after recovery=%d" % len(st["orders"])


def s30_queue_cancel_single_order(d):
    st0 = d.queue_province(building=3, level=2)
    n = len(st0["orders"])
    assert n >= 1
    pid = st0["orders"][0]["p"]
    d.open_menu()
    if not d.status()["showQueue"]:
        d.click_text("BUILD QUEUE (")
        d.open_menu()
    d.click_text("P%d ->" % pid)
    assert len(d.status()["orders"]) == n - 1
    return "canceled one queue row"


def s31_queue_toggle_panel(d):
    d.open_menu()
    for _ in range(4):
        d.click_text("BUILD QUEUE (")
        d.open_menu()
    return "queue panel toggled 4 times"


def s32_brush_done(d):
    d.open_brush()
    d.click_text("DONE", menu="brush")
    st = d.status()
    assert not st["brushSelectionMode"] and not st["brushToolbarVisible"]
    return "brush closed"


def s33_queue_cancel_all(d):
    st = d.queue_province(building=3, level=2)
    assert len(st["orders"]) >= 1
    d.open_menu()
    d.send("buildings_action", "9:0")  # ACT_CANCEL_ORDERS
    assert len(d.status()["orders"]) == 0
    return "orders cleared"


def s34_budget_slider_real_drag(d):
    """Regression: budget manage slider must respond to real Touch drag."""
    d.setup("gold=500000;mp=500;tech=3")
    d.send("buildings_open_budget")
    els = d.elements("budget")
    sl = [e for e in els["elements"] if e["text"] == "Research"][0]
    x = sl["x"] + els["menuPosX"]
    y = sl["y"] + els["menuPosY"] + sl["h"] // 2
    before = d.status()["spendingResearchB"]
    d.drag(x + 50, y, x + sl["w"] - 50, y)
    after = d.status()["spendingResearchB"]
    assert after > before, (before, after, sl)
    return "spendingResearchB %.2f -> %.2f" % (before, after)


def s35_budget_goods_slider_real_drag(d):
    d.send("buildings_open_budget")
    els = d.elements("budget")
    sl = [e for e in els["elements"] if e["text"] == "Goods"][0]
    x = sl["x"] + els["menuPosX"]
    y = sl["y"] + els["menuPosY"] + sl["h"] // 2
    d.drag(x + 50, y, x + sl["w"] - 50, y)
    return "real drag on Goods slider"


def s36_budget_investments_slider_real_drag(d):
    d.send("buildings_open_budget")
    els = d.elements("budget")
    sl = [e for e in els["elements"] if e["text"] == "Investments"][0]
    x = sl["x"] + els["menuPosX"]
    y = sl["y"] + els["menuPosY"] + sl["h"] // 2
    d.drag(x + 50, y, x + sl["w"] - 50, y)
    return "real drag on Investments slider"


def s37_vanilla_ui_real_click_parity(d):
    d.open_menu()
    els = d.elements()
    target = [e for e in els["elements"] if e["text"].startswith("AUTO") or e["text"].startswith("BUILD")][0]
    r = d.controller_click(target["i"])
    assert r.get("hitTest") and r.get("dispatched", 0) >= 1, r
    return "controller parity on %s" % target["text"][:30]


def s38_geometry_invariants(d):
    d.open_menu()
    els = d.elements()
    for e in els["elements"]:
        assert all(math.isfinite(e[k]) for k in ("x", "y", "w", "h")), e
        assert e["w"] > 0 and e["h"] > 0 and e["x"] >= 0 and e["y"] >= 0, e
    return "elements=%d finite positive bounds" % els["count"]


def s39_no_raw_key_leaks(d):
    bad = [e["text"] for e in d.elements()["elements"] if e["text"].startswith("[") and e["text"].endswith("]")]
    assert not bad, bad
    return "no raw i18n keys"


def s40_assets_manifest(d):
    st = d.status()
    assert st["assetsMissing"] == 0 and st["placeholderFallbacks"] == 0, st
    return "assetsReferenced=%d missing=0" % st["assetsReferenced"]


def s41_action_registry(d):
    for a in range(1, 21):
        assert d.send("buildings_action", "%d:0" % a)["ok"]
    return "20/20 registered actions executed"


def s42_invalid_action_rejected(d):
    r = lc.send_one(d.conn, {"cmd": "buildings_action", "arg": "99:0", "token": ""})
    d.commands += 1
    assert r.get("ok") is False, r
    return "unregistered action 99 rejected"


def s43_invalid_level_rejected(d):
    r = d.send("buildings_action", "19:999")
    assert r["ok"] and r["changed"] == 0, r
    return "nonexistent catalog id rejected"


def s44_blind_layout_balance(d):
    d.open_menu()
    ok, metrics = ula.audit(d.elements("province"))
    assert ok, "LAYOUT_BALANCE_FAIL " + json.dumps(metrics)
    return "comX=%.3f left=%.3f right=%.3f void=%.3f" % (
        metrics["comXRatio"], metrics["leftAreaShare"], metrics["rightAreaShare"], metrics["maxVerticalVoidRatio"])


def s45_blind_layout_balance_with_dropdown(d):
    d.open_menu()
    d.open_dd("Category: ", 1)
    ok, metrics = ula.audit(d.elements("province"))
    assert ok, "LAYOUT_BALANCE_DROPDOWN_FAIL " + json.dumps(metrics)
    return "in-flow dropdown keeps full balance"


def s46_weird_language_topology(d):
    topo = d.status()["topology"]
    assert "Stock Exchange" in topo and "Research Institute" in topo and "World Congress" in topo
    return "long labels intact"


def s47_tech_level_from_setup(d):
    d.setup("tech=3")
    d.open_menu()
    st = d.status()
    tl = st["techLevel"]
    hdr = [e["text"] for e in d.elements()["elements"] if e["text"].startswith("Turn ")][0]
    assert abs(tl - 3.0) < 0.01 and "Tech 3.00" in hdr and "Tech 300" not in hdr, (tl, hdr)
    assert st["selectedTechReq"] <= 3.0, st
    return "balanced tech scale 0..3 (header Tech 3.00, req %.2f)" % st["selectedTechReq"]


def s48_queue_order_attempts(d):
    st = d.queue_province(building=22, level=1, tech=0, category=2)
    st = d.advance_turn("tech=0;gold=500000;mp=500")
    assert st["orders"] and st["orders"][0]["attempts"] >= 1, st["orders"]
    return "retry attempts counted"


def s49_queue_retries_multiple_turns(d):
    st = d.queue_province(building=3, level=2, tech=2, gold=0, mp=0)
    for _ in range(3):
        st = d.advance_turn("tech=2;gold=0;mp=0")
    assert st["orders"] and st["orders"][0]["attempts"] >= 3, st["orders"]
    return "3 turn retries executed"


def s50_stress_multi_seed(d):
    for seed in (1, 7, 42):
        d.setup("tech=%d;gold=500000;mp=500;clearOrders=1" % (seed % 5))
        d.open_menu()
        d.select_category(("ECONOMY", "MILITARY", "SCIENCE", "INFRASTRUCTURE", "CIVIC")[seed % 5])
        d.click_text("BUILD  |")
    return "3 seed replays with real clicks"


def s51_brush_action_registry(d):
    d.open_brush()
    for a in range(15, 19):
        assert d.send("buildings_action", "%d:0" % a)["ok"]
    d.click_text("DONE", menu="brush")
    return "brush 15..18 actions ok"


def s52_geometry_in_flow_options(d):
    d.open_menu()
    d.open_dd("Category: ", 1)
    els = d.elements()
    opts = d.open_options()
    assert len(opts) == 5, len(opts)
    for i in range(1, len(opts)):
        assert opts[i]["y"] > opts[i - 1]["y"], "option rows not ordered"
    return "5 in-flow category options ordered (no building dropdown)"


def d_category_names(self):
    topo = self.status()["topology"]
    out = {}
    for part in topo.split(" | ")[1:]:
        name, items = part.split(":", 1)
        out[name] = items.split(",")
    return out


Driver.category_names = d_category_names



def s53_effects_displayed(d):
    d.setup("tech=3;gold=500000;mp=500")
    d.open_menu()
    els = d.elements()["elements"]
    eff = [e["text"] for e in els if e["text"].startswith("Effect: ")]
    assert eff and "/Lv" in eff[0], eff
    hover = d.status()["selectedHoverSummary"]
    assert "Effect:" in hover and "%" in hover and "Tech " in hover, hover
    list_rows = [e["text"] for e in els if "]/Lv]" in e["text"] or "%/Lv]" in e["text"]]
    assert len(list_rows) >= 10, list_rows[:3]
    return eff[0] + " | %d visible effect rows" % len(list_rows)


def s54_visible_building_list_all_categories(d):
    d.open_menu()
    for cat in ("ECONOMY", "MILITARY", "SCIENCE", "INFRASTRUCTURE", "CIVIC"):
        d.select_category(cat)
        els = d.elements()["elements"]
        rows = [e for e in els[:d.elements()["sectionEnd"]] if "%/Lv" in e["text"]]
        assert len(rows) >= 10, (cat, len(rows))
    # Click the first listed building row (within viewport) and verify selection changes.
    before = d.status()["building"]
    els = d.elements()
    rows = [e for e in els["elements"][:els["sectionEnd"]]
            if e["clickable"] and "%/Lv]" in e["text"] and e["y"] + e["h"] <= els["heightM"]]
    assert rows, "no visible list row in viewport"
    target = rows[1] if len(rows) > 1 else rows[0]
    d.click_idx(target["i"])
    assert d.status()["building"] != before, (before, d.status()["building"])
    return "all 5 categories x 10 visible buildings; list click changed selection"


def s55_build_all_selected_type(d):
    d.setup("tech=3;gold=500000;mp=500;clearOrders=1;resetBuilding=3")
    d.open_menu()
    d.send("buildings_action", "19:3")  # select Farm (inland-buildable)
    d.open_menu()
    before = d.status()["entitiesMutated"]
    r = d.click_text("BUILD ALL -")
    st = d.status()
    assert r["dispatched"] >= 1 and st["entitiesMutated"] > before, (r, before, st["entitiesMutated"])
    return "Build All mutated %d provinces" % (st["entitiesMutated"] - before)


def s56_infinite_mp_all_countries(d):
    original = d.status()["infiniteMP"]
    d.setup("infiniteMP=0")
    st0 = d.status()
    assert st0["infiniteMP"] is False
    d.send("buildings_open_settings")
    els = d.elements("settings")
    chk = [e for e in els["elements"] if "Infinite Movement Points" in e["text"] and e["clickable"]]
    assert len(chk) == 1, [(e["i"], e["text"]) for e in els["elements"] if "Infinite" in e["text"]]
    d.click_idx(chk[0]["i"], "settings", requireDispatch=False)
    st1 = d.status()
    assert st1["infiniteMP"] is True, st1
    assert st1["movementPoints"] == 536870911 and st1["aiSampleMovemPoints"] == 536870911, st1
    # R14.32: reset/setup must not clear the user's chosen setting.
    d.send("buildings_reset")
    assert d.status()["infiniteMP"] is True, "buildings_reset cleared infiniteMP"
    d.send("buildings_open_settings")
    els = d.elements("settings")
    chk = [e for e in els["elements"] if "Infinite Movement Points" in e["text"] and e["clickable"]][0]
    d.click_idx(chk["i"], "settings", requireDispatch=False)
    assert d.status()["infiniteMP"] is False
    # restore the pre-test in-memory value (disk file is snapshot-restored on exit)
    d.setup("infiniteMP=%d" % (1 if original else 0))
    d.send("menu", str(d.eIngame))
    return "general settings checkbox: player + AI MP infinite ON then OFF; reset kept setting; original restored"


CATALOG_NAMES = [
    "Port", "Watchtower", "Fort", "Farm", "Library", "Armoury", "Workshop", "Supply Camp", "Market", "Air Defense",
    "Granary", "Bank", "Plantation", "Mine", "Factory", "Stock Exchange",
    "Barracks", "Castle", "Bastion", "Tank Factory", "Air Base",
    "Academy", "University", "Observatory", "Laboratory", "Research Institute", "Archive", "Think Tank", "Cyber Lab", "Space Center",
    "Road", "Bridge", "Railway", "Aqueduct", "Dam", "Power Plant", "Telegraph", "Airport", "Highway", "Maglev",
    "Town Hall", "Hospital", "School", "Temple", "Monument", "Court", "Press", "Theatre", "Stadium", "World Congress",
]


def age_catalog_name(d, tid):
    # Legacy per-level name at level 1 for vanilla types is resolved by the
    # MoreAll row text itself; only exact-match on the row text is needed.
    return CATALOG_NAMES[tid]


def s57_more_all_unified_50_vanilla_rows(d):
    d.setup("tech=3;gold=500000;mp=500;clearOrders=1;resetBuilding=3")
    d.open_menu()
    d.click_idx(0, "province", requireDispatch=False)  # vanilla "More: All Provinces"
    els = d.elements("moreall")
    texts = [e["text"] for e in els["elements"]]
    # 50 type rows + 1 Build All Buildings row, all in the vanilla
    # ButtonN_ActionAll format ("<name>: All Provinces"), no separate
    # text-only "BUILD ALL -" block anymore.
    rows = [e for e in els["elements"] if e["clickable"] and ": All Provinces" in e["text"]]
    assert not any(t.startswith("BUILD ALL - ") for t in texts), "separate extra Build All block still present"
    assert len(rows) >= 51, (len(rows), els["count"])
    cats = [t for t in texts if t in ("ECONOMY", "MILITARY", "SCIENCE", "INFRASTRUCTURE", "CIVIC")]
    assert len(cats) >= 5, cats
    arrows = [e for e in els["elements"] if e["clickable"] and e["text"].strip() == ">>"]
    assert len(arrows) >= 50, len(arrows)
    # Pick a visible extra-type row (Granary or Bank) and click its ">>" execute button.
    visible_rows = [e for e in rows if e["y"] + e["h"] <= els["heightM"] and e["x"] < els["widthM"] - 80]
    assert visible_rows, "no visible unified Build All row in viewport"
    target = None
    for e in visible_rows:
        if any(n in e["text"] for n in ("Granary", "Bank", "Plantation", "Mine", "Factory")):
            target = e
            break
    assert target is not None, [e["text"] for e in visible_rows[:6]]
    row_y = target["y"]
    mates = [e for e in els["elements"] if e["y"] == row_y and e["clickable"]]
    assert len(mates) >= 2, mates
    # Identify the type clicked, execute via the row's ">>" button, then
    # verify real construction turns were started for that type.
    clicked_name = target["text"].split(": All Provinces")[0]
    type_id = None
    for tid in range(50):
        nm = age_catalog_name(d, tid)
        if nm == clicked_name:
            type_id = tid
            break
    assert type_id is not None, clicked_name
    d.click_idx(mates[-1]["i"], "moreall", requireDispatch=False)  # ">>" on the row
    d.send("buildings_action", "19:%d" % type_id)  # select that type to read its TurnsX
    st = d.status()
    assert st["selectedConstructionTurns"] > 0, (clicked_name, type_id, st["selectedConstructionTurns"])
    return "50 unified vanilla BuildAll rows + Build All Buildings + 5 categories; clicked %s -> Turns%d" % (
        clicked_name, st["selectedConstructionTurns"])


def s58_province_built_types_visible(d):
    d.setup("tech=3;gold=500000;mp=500;clearOrders=1;resetBuilding=22")
    d.select_building_by_name("Academy")
    d.click_text("BUILD  |")
    for _ in range(6):
        d.advance_turn("tech=3;gold=500000;mp=500")
    st = d.status()
    assert st["provinceExtraBuiltTypes"] >= 1, st
    return "province extra built types=%d, total levels=%d (all 50 shown in province info)" % (
        st["provinceExtraBuiltTypes"], st["provinceTotalBuiltLevels"])


def s59_build_all_buildings_button(d):
    d.setup("tech=3;gold=500000;mp=500;clearOrders=1;resetBuilding=0")
    d.open_menu()
    els = d.elements()["elements"]
    btns = [e for e in els if "BUILD ALL BUILDINGS" in e["text"] and e["clickable"]]
    assert len(btns) == 1, [e["text"] for e in els if "BUILD ALL" in e["text"]]
    # Use the real projected coordinates of the vanilla-styled button.
    d.click_idx(btns[0]["i"], "province", requireDispatch=False)
    st = d.status()
    assert st["entitiesMutated"] > 0, st
    # Multi-type construction in progress: catalog levels/constructions after turns.
    for _ in range(4):
        d.advance_turn("tech=3;gold=500000;mp=500")
    st2 = d.status()
    assert st2["provinceTotalBuiltLevels"] > 0, st2
    return "Build All Buildings mutated %d (extra-mp=%s) -> total built levels %d after 4 turns" % (
        st["entitiesMutated"], st["infiniteMP"], st2["provinceTotalBuiltLevels"])


def s60_war_ai_opportunistic_rounds(d):
    d.setup("tech=2;gold=1000;mp=100;hostileNeighbours=80")
    st0 = d.status()
    r1 = d.send("buildings_war_rounds", "4")
    st1 = d.status()
    assert r1["declaredThisRun"] >= 1, r1
    assert r1["opportunisticWars"] >= 1 and r1["activeWarsAfter"] >= r1["activeWarsBefore"], r1
    r2 = d.send("buildings_war_rounds", "2")
    st2 = d.status()
    assert st2["civsAtWar"] >= st0["civsAtWar"], (st0["civsAtWar"], st2["civsAtWar"])
    return "rounds=%s declared=%d opp=%d coalition=%d worldWars=%d activeWars %d->%d civsAtWar %d/%d -> %d/%d" % (
        r1["rounds"], r1["declaredThisRun"], r1["opportunisticWars"], r1["coalitionWars"], r1["worldWars"],
        st0["activeWars"], st2["activeWars"], st0["civsAtWar"], st0["civsAlive"], st2["civsAtWar"], st2["civsAlive"])


def s61_war_ai_repeat_no_duplicate_wars(d):
    d.setup("tech=2;gold=1000;mp=100;hostileNeighbours=80")
    r = d.send("buildings_war_rounds", "5")
    st = d.status()
    # All declared pairs must be distinct active wars; world still consistent.
    assert st["activeWars"] == r["activeWarsAfter"], (st["activeWars"], r["activeWarsAfter"])
    assert st["civsAtWar"] <= st["civsAlive"], st
    assert st["opportunisticWars"] >= r["declaredThisRun"], (st["opportunisticWars"], r["declaredThisRun"])
    return "5 rounds: declared=%d oppTotal=%d coalition=%d world=%d activeWars=%d" % (
        r["declaredThisRun"], r["opportunisticWars"], r["coalitionWars"], r["worldWars"], st["activeWars"])


def s62_rank_rebuilt_every_turn(d):
    d.setup("tech=0;gold=1000;mp=100")
    d.advance_turn("tech=0;gold=1000;mp=100")
    st0 = d.status()
    assert st0["rankPositionsOk"] and st0["rankedCivs"] == st0["rankAliveCivs"] > 0, st0
    assert st0["rankScoresValid"], st0
    s0 = st0["playerRankScore"]
    d.setup("tech=3;gold=1000;mp=100")
    stA = d.status()
    assert stA["playerRankScore"] == s0, ("rank rebuilt without a turn", s0, stA["playerRankScore"])
    d.advance_turn("tech=3;gold=1000;mp=100")
    stB = d.status()
    assert stB["playerRankScore"] > s0, (s0, stB["playerRankScore"])
    assert stB["rankPositionsOk"] and stB["rankScoresValid"], stB
    return "rank rebuilt on the very next turn: score %d->%d, ranked=%d/%d alive, contiguous ranks" % (
        s0, stB["playerRankScore"], stB["rankedCivs"], stB["rankAliveCivs"])


def s63_admin_not_in_attack_defense_bonus(d):
    d.setup("tech=3;gold=1000;mp=100")
    d.advance_turn("tech=3;gold=1000;mp=100")
    st = d.status()
    assert st["adminInAttackBonus"] is False, st
    assert st["adminInDefenseBonus"] is False, st
    assert abs(st["playerAttackBonus"] - st["attackBonusNoAdmin"]) < 0.01, st
    assert abs(st["playerDefenseBonus"] - st["defenseBonusNoAdmin"]) < 0.01, st
    return "adminEff=%.3f excluded from bonuses: attack=%.2f%% (no-admin formula=%.2f%%), defense=%.2f%% (no-admin formula=%.2f%%)" % (
        st["playerAdminEff"], st["playerAttackBonus"], st["attackBonusNoAdmin"],
        st["playerDefenseBonus"], st["defenseBonusNoAdmin"])


def s64_ranking_settings_component_toggle(d):
    d.setup("tech=1;gold=1000;mp=100")
    d.advance_turn("tech=1;gold=1000;mp=100")
    st = d.status()
    if st["rankSettings"]["population"]:
        d.send("buildings_rank_toggle", "2")
    if not st["rankSettings"]["military"]:
        d.send("buildings_rank_toggle", "0")
    if not st["rankSettings"]["prestige"]:
        d.send("buildings_rank_toggle", "1")
    for idx, key in ((3, "economy"), (4, "happiness")):
        if d.status()["rankSettings"][key]:
            d.send("buildings_rank_toggle", str(idx))
    s0 = d.status()["playerRankScore"]
    r = d.send("buildings_rank_toggle", "2")  # Population ON
    assert r["changed"] is True and r["enabled"] == 3, r
    st1 = d.status()
    assert st1["rankSettings"]["population"] is True, st1["rankSettings"]
    assert st1["playerRankScore"] > s0, (s0, st1["playerRankScore"])
    r2 = d.send("buildings_rank_toggle", "2")  # Population OFF
    assert r2["changed"] is True and r2["enabled"] == 2, r2
    st2 = d.status()
    assert st2["playerRankScore"] == s0 and st2["rankSettings"]["population"] is False
    return "Population component ON changed score %d->%d; OFF restored %d" % (
        s0, st1["playerRankScore"], st2["playerRankScore"])


def s65_ranking_settings_last_component_guard(d):
    st = d.status()
    for idx, key in ((2, "population"), (3, "economy"), (4, "happiness")):
        if d.status()["rankSettings"][key]:
            d.send("buildings_rank_toggle", str(idx))
    if not d.status()["rankSettings"]["military"]:
        d.send("buildings_rank_toggle", "0")
    if not d.status()["rankSettings"]["prestige"]:
        d.send("buildings_rank_toggle", "1")
    r = d.send("buildings_rank_toggle", "1")  # turn Prestige OFF -> only Military left
    assert r["changed"] is True and r["enabled"] == 1, r
    r2 = d.send("buildings_rank_toggle", "0")  # refuse disabling last one
    assert r2["changed"] is False and r2["enabled"] == 1, r2
    assert d.status()["rankSettings"]["military"] is True
    r3 = d.send("buildings_rank_toggle", "1")  # restore Prestige
    assert r3["changed"] is True and r3["enabled"] == 2, r3
    return "last enabled component cannot be disabled; state restored (military+prestige)"


def s66_rank_totals_valid_and_ordered(d):
    d.setup("tech=3;gold=1000;mp=100")
    d.advance_turn("tech=3;gold=1000;mp=100")
    st = d.status()
    assert st["rankScoresValid"] and st["rankPositionsOk"], st
    assert st["rankTopScore"] >= st["playerRankScore"] >= 0, st
    assert st["rankedCivs"] == st["rankAliveCivs"], st
    return "rank #%d/%d score=%d, top score=%d, contiguous alive-only ranks, no overflow/negative" % (
        st["playerRank"], st["rankedCivs"], st["playerRankScore"], st["rankTopScore"])


def s67_prepare_for_war_default_turns(d):
    st = d.status()
    assert st["tradePrepareForWarDefault"] == 10, st
    return "trade request PrepareForWar default turns = %d" % st["tradePrepareForWarDefault"]


def s68_weak_countries_join_losing_wars(d):
    # R14.36: joins require real war progress (war score), not pre-war strength.
    # Countries still join against a losing side regardless of their own size/rank.
    d.setup("tech=2;gold=1000;mp=100")
    d.setup("hostileNeighbours=80")
    before = d.status()["opportunisticJoinWars"]
    sh = d.send("buildings_join_fixture", "defender")
    assert sh.get("ok") and sh.get("passed") and sh.get("joined"), sh
    assert sh["losingSide"] == 1 and sh["warScore"] < 0, sh
    st = d.status()
    assert st["opportunisticJoinWars"] >= before + 1, (before, st["opportunisticJoinWars"])
    return "small/weak country joined losing side after real progress: warScore=%d side=%d joined=%s" % (
        sh["warScore"], sh["losingSide"], sh["joined"])


def s69_ai_builds_new_building_types(d):
    d.setup("tech=3;gold=1000;mp=100;aiBoost=5")
    before = d.status()["aiExtraBuildingsStarted"]
    r1 = d.send("buildings_ai_build_round")
    assert r1["started"] >= 1, r1
    r2 = d.send("buildings_ai_build_round")
    st = d.status()
    assert st["aiExtraBuildingsStarted"] >= before + 1, (before, st["aiExtraBuildingsStarted"])
    return "AI started %d then %d new-type buildings (total=%d)" % (
        r1["started"], r2["started"], st["aiExtraBuildingsStarted"])


def s70_unique_effects_and_boosted_levels(d):
    st = d.status()
    assert st["extraUniqueEffectPairs"] == 40, st["extraUniqueEffectPairs"]
    assert st["allUniqueEffectPairs"] >= 49, st["allUniqueEffectPairs"]
    assert st["farmMaxLevel"] == 20, st["farmMaxLevel"]
    assert st["farmGrowthTotalAtMax"] >= 400, st["farmGrowthTotalAtMax"]
    assert st["workshopMaxLevel"] == 20, st["workshopMaxLevel"]
    assert st["workshopProductionAtMax"] >= 300, st["workshopProductionAtMax"]
    return "40/40 unique extra effect pairs; Farm Lv20 total growth +%d%%; Workshop Lv20 production +%d%%" % (
        st["farmGrowthTotalAtMax"], st["workshopProductionAtMax"])


def s71_brush_category_only_and_rows(d):
    d.open_brush()
    els = d.elements("brush")["elements"]
    assert not any(e["text"].startswith("Building: ") for e in els), "brush building dropdown present"
    assert any(e["text"].startswith("Category: ") for e in els), "brush category dropdown missing"
    rows = [e for e in els if e["clickable"] and "  [" in e["text"]]
    assert len(rows) >= 10, len(rows)
    return "brush toolbar: Category dropdown + %d native building rows, no Building dropdown" % len(rows)


def s72_custom_icons_unique_all_present(d):
    st = d.status()
    assert st["extraIconsDistinct"] == 40, st["extraIconsDistinct"]
    assert st["extraIconsMissing"] == 0, st["extraIconsMissing"]
    assert st["assetsMissing"] == 0 and st["placeholderFallbacks"] == 0, st
    assert st["assetsReferenced"] >= 56, st["assetsReferenced"]
    return "40/40 unique custom extra icons present (assetsReferenced=%d missing=0)" % st["assetsReferenced"]


def s73_unique_effect_hooks_aggregate(d):
    # Granary (id 10): Growth +7%/Lv, Stability +3%/Lv. Lv5 adds +35% growth, +15% stability.
    d.setup("tech=3;gold=500000;mp=500;clearOrders=1;resetBuilding=10;setBuildingLevel=10:0")
    d.open_menu()
    base = d.status()
    d.setup("setBuildingLevel=10:5")
    st = d.status()
    pe, bpe = st["provinceBuildingEffects"], base["provinceBuildingEffects"]
    assert abs((pe[2] - bpe[2]) - 0.35) < 0.01, ("growth delta", bpe, pe)
    assert abs((pe[8] - bpe[8]) - 0.15) < 0.01, ("stability delta", bpe, pe)
    # Bridge (id 31): Production +5%/Lv, Movement +5%/Lv. Lv4 adds +20% production, +20% movement civ-wide.
    d.setup("setBuildingLevel=31:0")
    st2 = d.status()
    d.setup("setBuildingLevel=31:4")
    st3 = d.status()
    ce2, ce3 = st2["civBuildingEffects"], st3["civBuildingEffects"]
    assert abs((ce3[1] - ce2[1]) - 0.20) < 0.01, ("production delta", ce2, ce3)
    assert abs((ce3[9] - ce2[9]) - 0.20) < 0.01, ("movement delta", ce2, ce3)
    return "Granary Lv5 delta Growth +35%%/Stability +15%%; Bridge Lv4 delta Production +20%%/Movement +20%% (real hooks)"




def s74_tech_requirements_realistic_scale(d):
    st = d.status()
    assert st["maxBuildingTechRequirement"] <= 1.20, st["maxBuildingTechRequirement"]
    assert 0.30 <= st["techReqCastleLv1"] <= 0.50, st["techReqCastleLv1"]
    assert 0.85 <= st["techReqCastleMax"] <= 1.05, st["techReqCastleMax"]
    assert st["techReqFarmMax"] <= 1.15, st["techReqFarmMax"]
    assert st["techReqSpaceCenterMax"] <= 1.15, st["techReqSpaceCenterMax"]
    # Castle (id 17): now builds at tech 0.40, blocked at tech 0.30.
    d.setup("tech=0.30;gold=500000;mp=500;clearOrders=1;resetBuilding=17;clearConstruction=17")
    d.open_menu()
    d.send("buildings_action", "19:17")
    d.open_menu()
    d.click_text("BUILD  |")
    assert d.status()["selectedConstructionTurns"] == 0, "Castle started below new tech gate"
    d.setup("tech=0.40;gold=500000;mp=500;clearOrders=1;resetBuilding=17;clearConstruction=17")
    d.open_menu()
    d.send("buildings_action", "19:17")
    d.open_menu()
    d.click_text("BUILD  |")
    st2 = d.status()
    assert st2["selectedConstructionTurns"] > 0, st2["selectedConstructionTurns"]
    return "max tech req %.2f; Castle Lv1 %.2f (was 1.80) Lv12 %.2f; builds at tech 0.40" % (
        st["maxBuildingTechRequirement"], st["techReqCastleLv1"], st["techReqCastleMax"])


def s75_research_no_free_big_pop_progress(d):
    d.setup("tech=1;gold=500000;mp=500;clearOrders=1;resetBuilding=4;setBuildingLevel=4:20;spendingResearch=0")
    st = d.status()
    assert st["libraryLevelFirstProv"] == 20, st["libraryLevelFirstProv"]
    r0 = d.send("buildings_research_tick")
    assert r0["finite"] and r0["gain"] == 0 and abs(r0["delta"]) < 0.001, r0
    d.setup("spendingResearch=0.10")
    st1 = d.status()
    r1 = d.send("buildings_research_tick")
    assert r1["finite"] and r1["gain"] > 0 and abs(r1["delta"] - r1["gain"]) < 0.01, r1
    cap = r1["budgetRaw"] + r1["nextReq"] * 0.30 * r1["speed"] + 0.01
    assert r1["gain"] <= cap, (r1, cap)
    return "Library Lv20: 0 spending -> gain 0 (no free/Infinity); 10%% share -> gain %.1f <= cap %.1f (nextReq=%.0f)" % (
        r1["gain"], cap, r1["nextReq"])


def s76_build_all_skips_inland_ports(d):
    d.setup("tech=2;gold=500000000;mp=1000000;clearOrders=1;grantPortProvinces=1;clearPortsOnOwned=1")
    st = d.status()
    assert st["portCoastalCandidates"] >= 1 and st["portInlandCandidates"] >= 1, (
        st["portCoastalCandidates"], st["portInlandCandidates"])
    d.open_menu()
    d.click_text("BUILD ALL BUILDINGS")
    st = d.status()
    assert st["portConstructingInland"] == 0 and st["portsBuiltInland"] == 0, (
        st["portConstructingInland"], st["portsBuiltInland"])
    assert (st["portConstructingCoastal"] + st["portsBuiltCoastal"]) >= 1, (
        st["portConstructingCoastal"], st["portsBuiltCoastal"])
    for _ in range(10):
        if st["portsBuiltCoastal"] >= 1:
            break
        d.send("buildings_fast_turn")
        d.turns += 1
        st = d.status()
    assert st["portsBuiltCoastal"] >= 1 and st["portsBuiltInland"] == 0, (
        st["portsBuiltCoastal"], st["portsBuiltInland"])
    return "Build All Buildings: coastal ports built=%d, inland ports built=%d constructing=%d (inland skipped)" % (
        st["portsBuiltCoastal"], st["portsBuiltInland"], st["portConstructingInland"])


def s77_settings_fixture_keeps_user_files(d):
    guard = ["settings/settingsAoH2DE.txt", "settings/settingsAoH2DE", "game/RankingSettings.properties"]
    snap = lc.snapshot_files(ROOT, guard)
    orig = d.status()["infiniteMP"]
    d.setup("infiniteMP=%d" % (0 if orig else 1))
    d.send("buildings_reset")
    assert d.status()["infiniteMP"] != orig, "buildings_reset rewrote infiniteMP"
    d.setup("infiniteMP=%d" % (1 if orig else 0))
    assert d.status()["infiniteMP"] == orig
    after = lc.snapshot_files(ROOT, guard)
    assert after == snap, "fixture/reset rewrote settings files on disk"
    return "infiniteMP fixture + reset kept setting; settings files byte-identical"


def s78_government_intensity_effects(d):
    st0 = d.status()
    orig_gov, orig_int = st0["governmentID"], st0["governmentIntensity"]
    d.setup("setGovernment=4:20")
    low = d.status()
    assert low["governmentName"] == "Fascism" and low["governmentIntensity"] == 20, (
        low["governmentName"], low["governmentIntensity"])
    d.setup("setGovernment=4:100")
    ext = d.status()
    assert ext["governmentIntensity"] == 100 and ext["governmentTier"] == "Extreme", ext["governmentTier"]
    assert ext["attackBonusPercent"] > low["attackBonusPercent"], (
        low["attackBonusPercent"], ext["attackBonusPercent"])
    assert ext["defenseBonusPercent"] > low["defenseBonusPercent"], (
        low["defenseBonusPercent"], ext["defenseBonusPercent"])
    assert ext["stabilityBonus"] > low["stabilityBonus"], (low["stabilityBonus"], ext["stabilityBonus"])
    assert ext["researchSpeed"] < low["researchSpeed"], (low["researchSpeed"], ext["researchSpeed"])
    assert ext["buildingCostMult"] < low["buildingCostMult"], (low["buildingCostMult"], ext["buildingCostMult"])
    assert ext["constructionSpeed"] > low["constructionSpeed"], (low["constructionSpeed"], ext["constructionSpeed"])
    needle = "Attack Bonus: +%d%%" % ext["attackBonusPercent"]
    assert needle in ext["governmentEffects"], (needle, ext["governmentEffects"])
    d.setup("setGovernment=%d:%d" % (orig_gov, orig_int))
    return "Fascism intensity 20->100: atk %d->%d, def %d->%d, stability %.2f->%.2f, research %.2fx->%.2fx, cost %.2fx->%.2fx" % (
        low["attackBonusPercent"], ext["attackBonusPercent"], low["defenseBonusPercent"], ext["defenseBonusPercent"],
        low["stabilityBonus"], ext["stabilityBonus"], low["researchSpeed"], ext["researchSpeed"],
        low["buildingCostMult"], ext["buildingCostMult"])


def s79_government_picker_modern_ui_confirm(d):
    st_orig = d.status()
    orig_gov, orig_int = st_orig["governmentID"], st_orig["governmentIntensity"]
    d.setup("setGovernment=1:50;tech=1;gold=5000000;mp=1000")
    d.send("menu", str(d.eIngame))
    r = d.send("government_open")
    assert r["visible"] and r["elements"] >= 20, r
    els = d.elements("gov")
    names = [e["text"] for e in els["elements"]]
    for gov_name in ("Democracy", "Monarchy", "Fascism", "Communism"):
        assert gov_name in names, (gov_name, names[:12])
    clickable = [e for e in els["elements"]
                 if e["clickable"] and e["visible"] and e.get("inView", True) and e["w"] > 0 and e["h"] > 0]
    clickable_names = [e["text"] for e in clickable]
    assert len(clickable) >= 12, len(clickable)
    assert "Democracy" in clickable_names, clickable_names
    overlaps = []
    for i in range(len(clickable)):
        a = clickable[i]
        ax = a["x"] + els["menuPosX"] - els["posX"]
        ay = a["y"] + els["menuPosY"] - els["posY"]
        assert ax >= -1 and ay >= -1 and ax + a["w"] <= els["widthM"] + 1 and ay + a["h"] <= els["heightM"] + 1, (
            a["text"], ax, ay, a["w"], a["h"], els["widthM"], els["heightM"])
        for j in range(i + 1, len(clickable)):
            b = clickable[j]
            bx = b["x"] + els["menuPosX"] - els["posX"]
            by = b["y"] + els["menuPosY"] - els["posY"]
            if ax < bx + b["w"] and bx < ax + a["w"] and ay < by + b["h"] and by < ay + a["h"]:
                overlaps.append((a["text"], b["text"]))
    assert not overlaps, overlaps[:5]
    # left rows and right detail controls must both carry interactive area
    left_area = right_area = 0.0
    half = els["widthM"] / 2.0
    for e in clickable:
        x = e["x"] + els["menuPosX"] - els["posX"]
        w = e["w"]
        left_area += max(0.0, min(x + w, half) - max(x, 0.0)) * e["h"]
        right_area += max(0.0, min(x + w, els["widthM"]) - max(x, half)) * e["h"]
    total = left_area + right_area
    assert total > 0 and min(left_area, right_area) / total >= 0.15, (left_area, right_area)
    # click Democracy card -> picker rebuilds; drag Intensity slider -> Confirm applies both
    d.click_text("Democracy", menu="gov")
    els2 = d.elements("gov")
    sl = [e for e in els2["elements"] if e["text"] == "Intensity"]
    assert len(sl) == 1, [(e["text"], e["i"]) for e in els2["elements"] if e["text"]]
    x = sl[0]["x"] + els2["menuPosX"]
    y = sl[0]["y"] + els2["menuPosY"] + sl[0]["h"] // 2
    d.drag(x + 50, y, x + sl[0]["w"] - 12, y)
    assert d.status()["governmentID"] == 1, "confirm should still be required"
    d.click_text("Confirm", menu="gov")
    st = d.status()
    assert st["governmentID"] == 0 and st["governmentName"] == "Democracy", (st["governmentID"], st["governmentName"])
    assert st["governmentIntensity"] >= 85, st["governmentIntensity"]
    assert st["gold"] < 5000000, st["gold"]
    assert st["attackBonusPercent"] < 0, st["attackBonusPercent"]
    d.setup("setGovernment=%d:%d" % (orig_gov, orig_int))
    return "picker rows=%d clickable=%d no-overlap; clicked Democracy + dragged intensity to %d + Confirm -> gov=Democracy, gold=%d" % (
        len(names), len(clickable), st["governmentIntensity"], st["gold"])


def s80_government_picker_cancel_and_intensity_only(d):
    st_orig = d.status()
    orig_gov, orig_int = st_orig["governmentID"], st_orig["governmentIntensity"]
    d.setup("setGovernment=1:50;tech=1;gold=5000000;mp=1000")
    d.send("menu", str(d.eIngame))
    d.send("government_open")
    d.click_text("Monarchy", menu="gov")
    d.click_text("Cancel", menu="gov")
    assert d.status()["governmentID"] == 1 and d.status()["governmentIntensity"] == 50, d.status()["governmentIntensity"]
    d.send("government_open")
    els = d.elements("gov")
    sl = [e for e in els["elements"] if e["text"] == "Intensity"][0]
    x = sl["x"] + els["menuPosX"]
    y = sl["y"] + els["menuPosY"] + sl["h"] // 2
    d.drag(x + 50, y, x + sl["w"] // 3, y)
    before_gold = d.status()["gold"]
    d.click_text("Confirm", menu="gov")
    st = d.status()
    assert st["governmentID"] == 1, st["governmentID"]
    assert st["governmentIntensity"] < 45, st["governmentIntensity"]
    assert st["gold"] == before_gold, (before_gold, st["gold"])
    d.setup("setGovernment=%d:%d" % (orig_gov, orig_int))
    return "Cancel kept Monarchy 50; intensity-only change -> %d with no gold cost" % st["governmentIntensity"]




def s81_addciv_government_pickers_probe(d):
    r = d.send("government_picker_probe")
    assert r.get("newGameElements", 0) >= 20 and r.get("inGameAddElements", 0) >= 20, r
    assert r.get("newGameWidth", 0) > 0 and r.get("inGameAddWidth", 0) > 0, r
    return "add-civ pickers build cleanly: new-game %d elems (w=%d), in-game add %d elems (w=%d)" % (
        r["newGameElements"], r["newGameWidth"], r["inGameAddElements"], r["inGameAddWidth"])




def s82_ai_builds_every_single_building_type(d):
    d.setup("aiBoostSmallCoastal=1;clearAllConstruction=1;gold=500000000;mp=1000000;tech=3")
    d.send("buildings_reset")
    last = None
    extra_target = ((1 << 40) - 1) << 10
    for i in range(55):
        last = d.send("buildings_ai_build_round")
        mask_val = int(last.get("aiBuildingTypeMask", "0") or "0", 2)
        if (mask_val & extra_target) == extra_target:
            break
    assert last, "no result"
    mask_val = int(last.get("aiBuildingTypeMask", "0") or "0", 2)
    assert (mask_val & extra_target) == extra_target, ("not all 40 extra types built via vanilla list", last)
    assert last.get("aiBuildingTypesCovered", 0) >= 40, last
    assert last["aiExtraBuildingsStarted"] >= 40, last
    return "vanilla AI_Build_Option list built all 40 extra building types; covered=%d starts=%d" % (
        last["aiBuildingTypesCovered"], last["aiExtraBuildingsStarted"])


def s83_government_category_intensity_and_ai(d):
    st0 = d.status()
    orig_gov = st0["governmentID"]
    orig_int = st0["governmentIntensity"]
    orig_cats = st0["governmentCategoryIntensities"]
    d.setup("setGovernmentCategories=4:50:10,20,95,40,70")
    st = d.status()
    assert st["governmentCategoryIntensities"] == [10, 20, 95, 40, 70], st["governmentCategoryIntensities"]
    factors = st["governmentCategoryFactors"]
    expect = [0.4 + 1.2 * (v / 100.0) for v in (10, 20, 95, 40, 70)]
    for a, b in zip(factors, expect):
        assert abs(a - b) < 0.002, (factors, expect)
    # MILITARY factor 1.54 scales attack/defense only; RESEARCH 0.64 scales research speed.
    assert st["attackBonusPercent"] == round(12 * 1.54), st["attackBonusPercent"]
    assert st["defenseBonusPercent"] == round(14 * 1.54), st["defenseBonusPercent"]
    assert abs(st["researchSpeed"] - (1.0 + (0.84 - 1.0) * 0.64)) < 0.005, st["researchSpeed"]
    assert abs(st["stabilityBonus"] - round(8 * (0.4 + 1.2 * 0.40)) * 0.01) < 0.005, st["stabilityBonus"]
    d.setup("setGovernmentCategories=4:50:100,20,0,40,70")
    st2 = d.status()
    assert st2["governmentCategoryIntensities"] == [100, 20, 0, 40, 70], st2["governmentCategoryIntensities"]
    assert st2["attackBonusPercent"] == round(12 * 0.4), st2["attackBonusPercent"]
    assert st2["attackBonusPercent"] < st["attackBonusPercent"], (st["attackBonusPercent"], st2["attackBonusPercent"])
    assert abs(st2["researchSpeed"] - (1.0 + (0.84 - 1.0) * 0.64)) < 0.005, st2["researchSpeed"]
    # AI chooses its own profile with extremes in some categories and mild in others.
    r = d.send("ai_government_intensity_round")
    assert r.get("ok") and r["inRange"] > 50, r
    assert r["distinct"] >= 2, r
    assert r["maxCategory"] >= 80 and r["minCategory"] <= 50, r
    assert r["totalUpdates"] >= 1, r
    if r["warCivs"] > 0 and r["peaceCivs"] > 0:
        assert r["warMilAvg"] > r["peaceMilAvg"], r
    # Force real AI wars and prove AI pushes Military intensity above peaceful AIs.
    d.setup("tech=2;gold=1000;mp=100;hostileNeighbours=400")
    wr = d.send("buildings_war_rounds", "4")
    r2 = d.send("ai_government_intensity_round")
    assert r2.get("ok") and r2["warCivs"] >= 1 and r2["peaceCivs"] >= 1, (wr, r2)
    assert r2["warMilAvg"] > r2["peaceMilAvg"], (wr, r2)
    d.setup("setGovernmentCategories=%d:%d:%s" % (orig_gov, orig_int, ",".join(str(x) for x in orig_cats)))
    return "categories [10,20,95,40,70] -> atk %d def %d research %.3f; AI updated=%d distinct=%d range %d..%d warMil=%.1f > peaceMil=%.1f (war=%d peace=%d)" % (
        st["attackBonusPercent"], st["defenseBonusPercent"], st["researchSpeed"],
        r["updated"], r["distinct"], r["minCategory"], r["maxCategory"], r2["warMilAvg"], r2["peaceMilAvg"],
        r2["warCivs"], r2["peaceCivs"])


def s84_government_category_sliders_independent(d):
    st_orig = d.status()
    orig_gov, orig_int, orig_cats = st_orig["governmentID"], st_orig["governmentIntensity"], st_orig["governmentCategoryIntensities"]
    d.setup("setGovernmentCategories=1:50:50,50,50,50,50;tech=1;gold=5000000;mp=1000")
    d.send("menu", str(d.eIngame))
    d.send("government_open")
    els = d.elements("gov")
    texts = [e["text"] for e in els["elements"]]
    for cat in ("Intensity", "Economy", "Research", "Military", "Civic", "Infrastructure"):
        assert cat in texts, (cat, [t for t in texts if t in ("Intensity", "Economy", "Research", "Military", "Civic", "Infrastructure")])
    by_text = {e["text"]: e for e in els["elements"] if e["clickable"] and e["text"] in ("Military", "Research")}
    mil = by_text["Military"]
    x = mil["x"] + els["menuPosX"]
    y = mil["y"] + els["menuPosY"] + mil["h"] // 2
    d.drag(x + 40, y, x + mil["w"] - 10, y)
    els2 = d.elements("gov")
    res = [e for e in els2["elements"] if e["clickable"] and e["text"] == "Research"][0]
    x = res["x"] + els2["menuPosX"]
    y = res["y"] + els2["menuPosY"] + res["h"] // 2
    d.drag(x + res["w"] // 2, y, x + 6, y)
    before_gold = d.status()["gold"]
    d.click_text("Confirm", menu="gov")
    st = d.status()
    cats = st["governmentCategoryIntensities"]
    assert st["governmentID"] == 1 and st["gold"] == before_gold, (st["governmentID"], before_gold, st["gold"])
    assert cats[2] >= 85, cats
    assert cats[1] <= 15, cats
    assert 43 <= cats[0] <= 57 and 43 <= cats[3] <= 57 and 43 <= cats[4] <= 57, cats
    d.setup("setGovernmentCategories=%d:%d:%s" % (orig_gov, orig_int, ",".join(str(x) for x in orig_cats)))
    return "category sliders independent: Military->%d, Research->%d, Economy/Civic/Infra ~50; same-gov change free" % (cats[2], cats[1])



def s85_ai_normal_turn_builds_other_types(d):
    d.setup("aiBoostSmallCoastal=4;clearAllConstruction=1;gold=500000000;mp=1000000;tech=3")
    d.send("buildings_reset")
    r = d.send("buildings_ai_turn_round", "4")
    assert r.get("ok") and r["ran"] >= 1, r
    assert r["started"] >= 1, r
    mask_val = int(r.get("aiBuildingTypeMask", "0") or "0", 2)
    assert mask_val >> 10 != 0, ("normal turn path built no additional type", r)
    assert r["aiBuildingTypesCovered"] >= 1, r
    return "normal turnOrders path: AIs=%d starts=%d types=%d (extras bits=%s)" % (
        r["ran"], r["started"], r["aiBuildingTypesCovered"], bin(mask_val >> 10).count("1"))


def s86_ui_gold_updates_immediately_extra_building(d):
    d.setup("tech=2;gold=100000;mp=500;resetBuilding=10;clearConstruction=10;clearOrders=1")
    d.select_building_by_name("Granary")
    st0 = d.status()
    assert st0["building"] == 10, st0["building"]
    before_gold = st0["gold"]
    before_top = st0["topTreasuryText"]
    before_count = st0["viewProvinceBuildingCount"]
    before_icons = st0["mapBuildingIconCount"]
    before_extra = st0["provinceExtraBuiltTypes"]
    rows = [e for e in d.elements()["elements"] if e["clickable"] and e["text"].startswith("BUILD  |  Granary")]
    assert rows, "Granary BUILD row missing"
    d.click_text("BUILD  |  Granary")
    st1 = d.status()
    assert st1["gold"] < before_gold, (before_gold, st1["gold"])
    assert st1["topTreasuryText"] != before_top and st1["topTreasuryText"], (before_top, st1["topTreasuryText"])
    assert st1["selectedConstructionTurns"] >= 1, st1["selectedConstructionTurns"]
    after_gold = st1["gold"]
    after_top = st1["topTreasuryText"]
    for _ in range(8):
        if st1["provinceExtraBuiltTypes"] > before_extra:
            break
        st1 = d.advance_turn("tech=2;gold=100000;mp=500")
    assert st1["provinceExtraBuiltTypes"] > before_extra, (before_extra, st1["provinceExtraBuiltTypes"])
    assert st1["viewProvinceBuildingCount"] > before_count, (before_count, st1["viewProvinceBuildingCount"])
    assert st1["mapBuildingIconCount"] > before_icons, (before_icons, st1["mapBuildingIconCount"])
    return "extra build: gold %d->%d, top bar '%s'->'%s'; built extras=%d viewCount=%d icons=%d" % (
        before_gold, after_gold, before_top, after_top,
        st1["provinceExtraBuiltTypes"], st1["viewProvinceBuildingCount"], st1["mapBuildingIconCount"])


def s87_viewing_integrates_all_50_building_types(d):
    setup_keys = ";".join("setBuildingLevel=%d:1" % bid for bid in range(10, 50))
    st_before = d.status()
    d.setup(setup_keys + ";tech=3;gold=500000;mp=500")
    d.open_menu()
    st = d.status()
    assert st["provinceExtraBuiltTypes"] == 40, st["provinceExtraBuiltTypes"]
    assert st["viewProvinceBuildingCount"] >= 40, st["viewProvinceBuildingCount"]
    assert st["mapBuildingIconCount"] >= 40, st["mapBuildingIconCount"]
    probe = d.send("buildings_view_top_probe")
    assert probe.get("ok") and probe["match"], probe
    assert probe["expectedTypes"] >= 40 and probe["listedTypes"] == probe["expectedTypes"], probe
    # source check: old administration attack/defense hover text is gone.
    src = (ROOT / "output/age/of/civilizations2/jakowski/lukasz/Menus/Info/Menu_InGame_ProvInfo.java").read_text(encoding="utf-8", errors="replace")
    assert "nAttackMod" not in src and "nDefenseMod" not in src, "old administration combat hover still present"
    return "40 extras -> viewCount=%d icons=%d; top view lists %d/%d types match=%s; admin combat text removed" % (
        st["viewProvinceBuildingCount"], st["mapBuildingIconCount"],
        probe["listedTypes"], probe["expectedTypes"], probe["match"])


def s88_join_only_when_side_actually_losing(d):
    zero = d.send("buildings_join_fixture", "zero")
    assert zero.get("ok") and zero.get("passed"), zero
    assert zero["warScore"] == 0 and zero["losingSide"] == -1 and not zero["joinedOurWar"], zero
    dfn = d.send("buildings_join_fixture", "defender")
    assert dfn.get("ok") and dfn.get("passed"), dfn
    assert dfn["losingSide"] == 1 and dfn["warScore"] < 0 and dfn["joined"], dfn
    att = d.send("buildings_join_fixture", "attacker")
    assert att.get("ok") and att.get("passed"), att
    assert att["losingSide"] == 0 and att["warScore"] > 0 and att["joined"], att
    return "0%% strong-vs-weak: score=0 side=-1 no join; defender losing: score=%d side=%d joined=%s; attacker losing: score=%d side=%d joined=%s" % (
        dfn["warScore"], dfn["losingSide"], dfn["joined"], att["warScore"], att["losingSide"], att["joined"])


def s89_shared_enemy_no_fight_unite(d):
    sh = d.send("buildings_join_fixture", "shared")
    assert sh.get("ok") and sh.get("passed"), sh
    assert sh["beforeAllowed"] and sh["sharedEnemy"] and not sh["afterAllowed"] and sh["united"], sh
    src = (ROOT / "output/age/of/civilizations2/jakowski/lukasz/AI/AI_Playstyle/AIPlaystyle.java").read_text(encoding="utf-8", errors="replace")
    assert src.count("DiplomacyCompat.hasSharedWarEnemy") >= 4, "shared enemy guard missing in AI war paths"
    return "shared enemy: targetAllowed before=%s -> after=%s, shared=%s, united same war=%s" % (
        sh["beforeAllowed"], sh["afterAllowed"], sh["sharedEnemy"], sh["united"])


def s90_ai_building_never_touches_player_hud(d):
    d.setup("aiBoostSmallCoastal=4;clearAllConstruction=1;gold=12345;mp=50;tech=2")
    d.send("buildings_reset")
    # One real turn so the HUD is populated with the human player's own values.
    d.advance_turn("gold=12345;mp=50;tech=2")
    keys = ("topTreasuryText", "topBarMoneyText", "topBarMoveText", "topBarDiploText",
            "topBarRankText", "topBarCivNameText", "topBarCivNameVisible")
    st0 = d.status()
    before = {k: st0[k] for k in keys}
    assert before["topBarMoneyText"] and before["topTreasuryText"] == before["topBarMoneyText"], before
    # Force real AI peace building (BuildingBrush.startConstruction for AI civs):
    # this used to call updateInGameTopAll(aiCivId) and replace/hide player HUD texts.
    r = d.send("buildings_ai_turn_round", "4")
    assert r.get("ok") and r.get("started", 0) >= 1, r
    st1 = d.status()
    after = {k: st1[k] for k in keys}
    assert after == before, ("AI construction modified the player HUD", before, after, r)
    src = (ROOT / "output/age/of/civilizations2/jakowski/lukasz/BuildingBrush.java").read_text(encoding="utf-8", errors="replace")
    assert "if (civ == null || !civ.getIsPlayer()) return;" in src, "notifyUiChanged missing player-only guard"
    return "AI built %d starts without touching player HUD: money='%s' move='%s' diplo='%s' rank='%s' nameVisible=%s" % (
        r.get("started", 0), after["topBarMoneyText"], after["topBarMoveText"], after["topBarDiploText"],
        after["topBarRankText"], after["topBarCivNameVisible"])


SCENARIOS = [
    (1, "topology_vanilla_tech", s01_topology),
    (2, "turn_tech_header", s02_turn_tech_header),
    (3, "catalog_50_types", s03_catalog_50_types),
    (4, "vanilla_tech_gate_blocks", s04_vanilla_tech_gate_blocks),
    (5, "vanilla_tech_unlocks", s05_vanilla_tech_unlocks),
    (6, "turns_clock_displayed", s06_turns_clock_displayed),
    (7, "duplicate_build_blocked", s07_duplicate_build_blocked),
    (8, "turn_completes_level", s08_turn_completes_level),
    (9, "zero_gold_blocks", s09_zero_gold_blocks),
    (10, "zero_mp_blocks", s10_zero_mp_blocks),
    (11, "legacy_building_selection", s11_legacy_building_selection),
    (12, "category_dropdown_all5", s12_category_dropdown_all5),
    (13, "category_only_no_building_dropdown", s13_category_only_no_building_dropdown),
    (14, "auto_next_level_no_dropdown", s14_auto_next_level_no_dropdown),
    (15, "dropdown_no_overlap", s15_dropdown_no_overlap),
    (16, "dropdown_option_click_selects", s16_dropdown_option_click_selects),
    (17, "brush_button_opens_toolbar", s17_brush_button_opens_toolbar),
    (18, "brush_select_owned_province", s18_brush_select_owned_province),
    (19, "brush_duplicate_dedupe", s19_brush_duplicate_dedupe),
    (20, "brush_reject_foreign", s20_brush_reject_foreign),
    (21, "brush_reject_sea", s21_brush_reject_sea),
    (22, "brush_clear_selection", s22_brush_clear_selection),
    (23, "brush_category_dropdown", s23_brush_category_dropdown),
    (24, "brush_building_list_selection", s24_brush_building_list_selection),
    (25, "brush_auto_next_level", s25_brush_auto_next_level),
    (26, "brush_queue_selected", s26_brush_queue_selected),
    (27, "queue_tech_blocked_then_built", s27_queue_tech_blocked_then_built),
    (28, "queue_waiting_resources", s28_queue_waiting_resources),
    (29, "queue_recovers_after_resources", s29_queue_recovers_after_resources),
    (30, "queue_cancel_single_order", s30_queue_cancel_single_order),
    (31, "queue_toggle_panel", s31_queue_toggle_panel),
    (32, "brush_done", s32_brush_done),
    (33, "queue_cancel_all", s33_queue_cancel_all),
    (34, "budget_slider_real_drag", s34_budget_slider_real_drag),
    (35, "budget_goods_slider_real_drag", s35_budget_goods_slider_real_drag),
    (36, "budget_investments_slider_real_drag", s36_budget_investments_slider_real_drag),
    (37, "vanilla_ui_real_click_parity", s37_vanilla_ui_real_click_parity),
    (38, "geometry_invariants", s38_geometry_invariants),
    (39, "no_raw_key_leaks", s39_no_raw_key_leaks),
    (40, "assets_manifest", s40_assets_manifest),
    (41, "action_registry", s41_action_registry),
    (42, "invalid_action_rejected", s42_invalid_action_rejected),
    (43, "invalid_level_rejected", s43_invalid_level_rejected),
    (44, "blind_layout_balance", s44_blind_layout_balance),
    (45, "blind_layout_balance_with_dropdown", s45_blind_layout_balance_with_dropdown),
    (46, "weird_language_topology", s46_weird_language_topology),
    (47, "tech_level_from_setup", s47_tech_level_from_setup),
    (48, "queue_order_attempts", s48_queue_order_attempts),
    (49, "queue_retries_multiple_turns", s49_queue_retries_multiple_turns),
    (50, "stress_multi_seed", s50_stress_multi_seed),
    (51, "brush_action_registry", s51_brush_action_registry),
    (52, "geometry_in_flow_options", s52_geometry_in_flow_options),
    (53, "effects_displayed", s53_effects_displayed),
    (54, "visible_building_list_all_categories", s54_visible_building_list_all_categories),
    (55, "build_all_selected_type", s55_build_all_selected_type),
    (56, "infinite_mp_all_countries", s56_infinite_mp_all_countries),
    (57, "more_all_unified_50_vanilla_rows", s57_more_all_unified_50_vanilla_rows),
    (58, "province_built_types_visible", s58_province_built_types_visible),
    (59, "build_all_buildings_button", s59_build_all_buildings_button),
    (60, "war_ai_opportunistic_rounds", s60_war_ai_opportunistic_rounds),
    (61, "war_ai_repeat_no_duplicate_wars", s61_war_ai_repeat_no_duplicate_wars),
    (62, "rank_rebuilt_every_turn", s62_rank_rebuilt_every_turn),
    (63, "admin_not_in_attack_defense_bonus", s63_admin_not_in_attack_defense_bonus),
    (64, "ranking_settings_component_toggle", s64_ranking_settings_component_toggle),
    (65, "ranking_settings_last_component_guard", s65_ranking_settings_last_component_guard),
    (66, "rank_totals_valid_and_ordered", s66_rank_totals_valid_and_ordered),
    (67, "prepare_for_war_default_turns", s67_prepare_for_war_default_turns),
    (68, "weak_countries_join_losing_wars", s68_weak_countries_join_losing_wars),
    (69, "ai_builds_new_building_types", s69_ai_builds_new_building_types),
    (70, "unique_effects_and_boosted_levels", s70_unique_effects_and_boosted_levels),
    (71, "brush_category_only_and_rows", s71_brush_category_only_and_rows),
    (72, "custom_icons_unique_all_present", s72_custom_icons_unique_all_present),
    (73, "unique_effect_hooks_aggregate", s73_unique_effect_hooks_aggregate),
    (74, "tech_requirements_realistic_scale", s74_tech_requirements_realistic_scale),
    (75, "research_no_free_big_pop_progress", s75_research_no_free_big_pop_progress),
    (76, "build_all_skips_inland_ports", s76_build_all_skips_inland_ports),
    (77, "settings_fixture_keeps_user_files", s77_settings_fixture_keeps_user_files),
    (78, "government_intensity_effects", s78_government_intensity_effects),
    (79, "government_picker_modern_ui_confirm", s79_government_picker_modern_ui_confirm),
    (80, "government_picker_cancel_intensity_only", s80_government_picker_cancel_and_intensity_only),
    (81, "addciv_government_pickers_probe", s81_addciv_government_pickers_probe),
    (82, "ai_builds_every_single_building_type", s82_ai_builds_every_single_building_type),
    (83, "government_category_intensity_and_ai", s83_government_category_intensity_and_ai),
    (84, "government_category_sliders_independent", s84_government_category_sliders_independent),
    (85, "ai_normal_turn_builds_other_types", s85_ai_normal_turn_builds_other_types),
    (86, "ui_gold_updates_immediately_extra_building", s86_ui_gold_updates_immediately_extra_building),
    (87, "viewing_integrates_all_50_building_types", s87_viewing_integrates_all_50_building_types),
    (88, "join_only_when_side_actually_losing", s88_join_only_when_side_actually_losing),
    (89, "shared_enemy_no_fight_unite", s89_shared_enemy_no_fight_unite),
    (90, "ai_building_never_touches_player_hud", s90_ai_building_never_touches_player_hud),
]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-build", action="store_true")
    ap.add_argument("--port", type=int, default=18776)
    ap.add_argument("--timeout-sec", type=int, default=180)
    ap.add_argument("--attach", action="store_true")
    args = ap.parse_args()
    if not args.no_build:
        r = subprocess.run([str(ROOT / "gradlew.bat"), ":desktop:gameJar", "--offline"],
                           cwd=str(ROOT), stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        if r.returncode != 0:
            print("ERR_BUILDINGS_UI_BUILD")
            return 2
    d = Driver(args.port, args.timeout_sec, attach=args.attach)
    try:
        d.start()
        for sid, name, fn in SCENARIOS:
            d.scenario(sid, name, fn)
        st = d.status()
        game_log = d.log_path.read_text(encoding="utf-8", errors="replace") if d.log_path.exists() else ""
        exceptions = game_log.count("[EXCEPTION]") + game_log.count("NullPointerException")
        d.stop()
        assert d.settings_restored, "ERR_SETTINGS_FILES_NOT_RESTORED"
        passed = sum(1 for s in d.scenarios if s["verdict"] == "MATCH")
        receipt = {
            "scenarios_run": len(d.scenarios),
            "scenarios_passed": passed,
            "commands_executed": d.commands,
            "real_clicks_executed": d.clicks,
            "real_slider_drags": d.drags,
            "controller_parity_clicks": d.controller_clicks,
            "ui_transitions_verified": st["uiTransitionsVerified"],
            "entities_mutated": st["entitiesMutated"],
            "turns_advanced": d.turns,
            "assets_referenced": st["assetsReferenced"],
            "assets_missing": st["assetsMissing"],
            "placeholder_fallbacks": st["placeholderFallbacks"],
            "actions_registered": st["actionsRegistered"],
            "researchMode": st["researchMode"],
            "settings_files_preserved": d.settings_restored,
            "government_interactions": st.get("governmentInteractions", 0),
            "game_exceptions": exceptions,
            "failures": d.failures,
        }
        print(json.dumps(receipt, ensure_ascii=False, indent=2))
        for s in d.scenarios:
            print("%02d %-38s %-5s clicks=%d turns=%d %s" %
                  (s["id"], s["name"], s["verdict"], s["clicks"], s["turns"], s["detail"]))
        ok = (passed == len(d.scenarios) and len(d.scenarios) >= 50
              and d.clicks >= 100 and exceptions == 0 and st["assetsMissing"] == 0
              and d.settings_restored)
        print("MATCH" if ok else "FAIL")
        return 0 if ok else 1
    finally:
        d.stop()


if __name__ == "__main__":
    sys.exit(main())
