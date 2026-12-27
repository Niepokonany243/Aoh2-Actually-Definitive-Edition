#!/usr/bin/env python3
"""Zero-touch verification of the UI Design Studio and mass-delete saves button.

Launches the real game with -Daoh2.bench.enabled=1 -Daoh2.selftest=ui_design
(TurnBench.tryUiDesignSelftest): asserts 6 distinct full designs, modular
per-element mixing, 17-element studio menu, and mass-delete dialog buttons
(no save files are deleted by the selftest).

Usage: python scripts/verify_ui_design.py [--no-build] [--timeout-sec 300]
Exit codes: 0 MATCH, 1 FAIL (ERR_UI_DESIGN_*), 2 setup error.
"""
import argparse
import json
import shutil
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import bench_turns as bt
import local_command as lc

ROOT = Path(__file__).resolve().parent.parent
EXPECTED_CHECKS = [
    "six_distinct_ui_designs",
    "modular_ui_mixing",
    "ui_design_studio_menu",
    "mass_delete_saves_button",
    "ui_theme_persistence_roundtrip",
]


def evaluate(records):
    if not records:
        return {"verdict": "FAIL", "exitCode": 1, "errors": ["ERR_UI_DESIGN_NO_RECORDS"], "checks": []}
    err = next((r for r in records if r.get("ev") == "error"), None)
    if err is not None:
        return {"verdict": "FAIL", "exitCode": 1, "errors": [str(err.get("error", "ERR_UI_DESIGN_UNKNOWN"))], "checks": []}
    checks = [r for r in records if r.get("ev") == "selftest"]
    done = next((r for r in records if r.get("ev") == "done"), None)
    header = next((r for r in records if r.get("ev") == "header"), None)
    rows = []
    errors = []
    for name in EXPECTED_CHECKS:
        group = [c for c in checks if c.get("name") == name and c.get("pass") is True]
        ok = len(group) == 1
        if not ok:
            errors.append("ERR_UI_DESIGN_" + name.upper())
        rows.append({"check": name, "expected": "1 passed",
                     "reality": "%d passed" % len(group),
                     "verdict": "MATCH" if ok else "FAIL"})
    done_ok = done is not None and done.get("failed") == 0 and done.get("passed") == len(checks) == len(EXPECTED_CHECKS)
    header_ok = header is not None and header.get("selftest") == "ui_design"
    if done is None: errors.append("ERR_UI_DESIGN_NO_DONE")
    elif not done_ok: errors.append("ERR_UI_DESIGN_CHECKS_FAILED")
    if not header_ok: errors.append("ERR_UI_DESIGN_NO_HEADER")
    return {"verdict": "MATCH" if not errors else "FAIL", "exitCode": 0 if not errors else 1,
            "errors": errors, "checks": rows}


def finish(outdir, res):
    (outdir / "summary.md").write_text(
        "# verify_ui_design\n\nVerdict: %s  Exit: %d\n\n%s\n" % (
            res["verdict"], res["exitCode"],
            "\n".join("- %s: %s (%s) -> %s" % (c["check"], c["expected"], c["reality"], c["verdict"])
                      for c in res.get("checks", []))), encoding="utf-8")
    (outdir / "run.json").write_text(json.dumps(res, indent=2), encoding="utf-8")
    print("# verify_ui_design")
    print("Verdict: %s  Exit: %d" % (res["verdict"], res["exitCode"]))
    for e in res.get("errors", []):
        print("errors: " + ", ".join(res["errors"]))
    return res["exitCode"]


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-build", action="store_true")
    ap.add_argument("--timeout-sec", type=float, default=300)
    ap.add_argument("--out", default=None)
    args = ap.parse_args(argv)
    ts = time.strftime("%Y%m%d_%H%M%S")
    outdir = Path(args.out) if args.out else ROOT / "logs" / "runs" / (ts + "_ui_design")
    outdir.mkdir(parents=True, exist_ok=True)
    jar = ROOT / "game.jar"
    if not args.no_build:
        if bt.run_cmd(bt.gradle_cmd(":desktop:gameJar", "--offline"), ROOT, 900, outdir / "build.log") != 0:
            return finish(outdir, {"verdict": "FAIL", "exitCode": 2, "errors": ["ERR_UI_DESIGN_BUILD_FAIL"], "checks": []})
    jsonl = ROOT / "logs" / "sim_turns.jsonl"
    if jsonl.is_file(): jsonl.unlink()
    java = bt.pick_java(ROOT)
    cmd = [java, "-Xms1G", "-Xmx4G", "-Dfile.encoding=UTF-8",
           "-Daoh2.bench.enabled=1", "-Daoh2.selftest=ui_design", "-Daoh2.smoke=1", "-jar", str(jar)]
    game_log = outdir / "game.log"
    deadline = time.time() + args.timeout_sec
    timed_out = False
    with open(game_log, "wb") as fh:
        settings_guard = lc.snapshot_files(ROOT, ["settings/settingsAoH2DE.txt", "settings/settingsAoH2DE", "game/RankingSettings.properties"])
        proc = subprocess.Popen(cmd, cwd=str(ROOT), stdout=fh, stderr=subprocess.STDOUT)
        try:
            while time.time() < deadline:
                if jsonl.is_file() and ('"ev":"done"' in jsonl.read_text(encoding="utf-8", errors="replace")
                                        or '"ev":"error"' in jsonl.read_text(encoding="utf-8", errors="replace")):
                    break
                if proc.poll() is not None:
                    break
                time.sleep(0.5)
            else:
                timed_out = True
        finally:
            bt.kill_tree(proc)
            lc.restore_files(ROOT, settings_guard)
    records = []
    if jsonl.is_file():
        records = bt.parse_jsonl_text(jsonl.read_text(encoding="utf-8", errors="replace"))
        shutil.copyfile(jsonl, outdir / "selftest.jsonl")
    if not records and game_log.is_file():
        records = bt.parse_benchjson_from_text(game_log.read_text(encoding="utf-8", errors="replace"))
    res = evaluate(records)
    if res["exitCode"] == 0 and timed_out:
        res.update(verdict="FAIL", exitCode=1, errors=["ERR_UI_DESIGN_TIMEOUT"])
    return finish(outdir, res)


if __name__ == "__main__":
    sys.exit(main())
