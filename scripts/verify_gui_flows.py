#!/usr/bin/env python3
"""Automated GUI/game-flow checks without screenshots.

Launches the real game (hidden window, -Daoh2.smoke=1) with an existing save and
drives it through the actual menu state machines:

  --mode autoplay : plays N turns as the save's player country, performing AI
                    army actions (move/regroup/recruit) every turn
                    (-Daoh2.autoPlayTurns=N, TurnBench.tickAutoPlay).
  --mode saveload : opens the real save menu, waits for the 26-step save state
                    machine, then reloads the new save through the real load menu
                    (-Daoh2.saveLoadTest=1, TurnBench.tickSaveLoadTest) and
                    compares turn/civ/civs/provinces/gold before vs after.

Usage:
  python scripts/verify_gui_flows.py --mode autoplay --turns 3 [--save-id N] [--no-build]
  python scripts/verify_gui_flows.py --mode saveload [--save-id N]

Exit codes: 0 MATCH, 1 FAIL (ERR_GUI_*), 2 setup error.
Outputs logs/runs/<ts>_gui_<mode>/{run.json,summary.md,game.log,records.jsonl}.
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


def newest_save_id():
    tags = (ROOT / "saves/games/Earth14K/Age_of_Civilizations").read_text(encoding="utf-8", errors="replace")
    return max(0, len([t for t in tags.split(";") if t.strip()]) - 1)


def evaluate(records, mode, turns, require_ai_buildings=0):
    if not records:
        return {"verdict": "FAIL", "exitCode": 1, "errors": ["ERR_GUI_NO_RECORDS"], "checks": []}
    err = next((r for r in records if r.get("ev") == "error"), None)
    if err is not None:
        return {"verdict": "FAIL", "exitCode": 1, "errors": [str(err.get("error", "ERR_GUI_UNKNOWN"))], "checks": []}
    checks = []
    errors = []
    if mode == "autoplay":
        done = next((r for r in records if r.get("ev") == "autoplay"), None)
        ok = done is not None and done.get("advanced") is True and done.get("exceptions") == 0 and done.get("turns") == turns
        if done is None:
            errors.append("ERR_GUI_NO_AUTOPLAY_DONE")
        elif not ok:
            errors.append("ERR_GUI_AUTOPLAY")
        checks.append({"check": "autoplay",
                       "expected": "turns=%d advanced=true exceptions=0" % turns,
                       "reality": ("none" if done is None else
                                   "turns=%s advanced=%s exceptions=%s endTurn=%s" % (
                                       done.get("turns"), done.get("advanced"), done.get("exceptions"), done.get("endTurn"))),
                       "verdict": "MATCH" if ok else "FAIL"})
        if require_ai_buildings > 0:
            built = done.get("aiWorldTypesBuilt", 0) if done else 0
            extra = done.get("aiWorldExtraTypesBuilt", 0) if done else 0
            missing = done.get("aiWorldMissingBuiltIds", "") if done else ""
            okB = done is not None and built >= require_ai_buildings and extra >= max(0, require_ai_buildings - 10) and missing == ""
            if not okB:
                errors.append("ERR_GUI_AI_BUILDINGS")
            checks.append({"check": "AI built every building type in %d turns" % turns,
                           "expected": "aiWorldTypesBuilt>=%d, extra>=%d, missing none" % (require_ai_buildings, max(0, require_ai_buildings - 10)),
                           "reality": "none" if done is None else "aiWorldTypesBuilt=%s extra=%s started=%s missing=[%s]" % (
                               built, extra, done.get("aiWorldTypesStarted", 0), missing),
                           "verdict": "MATCH" if okB else "FAIL"})
    else:
        done = next((r for r in records if r.get("ev") == "saveload"), None)
        ok = done is not None and done.get("pass") is True
        if done is None:
            errors.append("ERR_GUI_NO_SAVELOAD_DONE")
        elif not ok:
            errors.append("ERR_GUI_SAVELOAD")
        checks.append({"check": "save/load round-trip",
                       "expected": "turn/civ/civs/provinces/gold identical before and after",
                       "reality": ("none" if done is None else
                                   "pass=%s before=%s after=%s" % (done.get("pass"), done.get("before"), done.get("after"))),
                       "verdict": "MATCH" if ok else "FAIL"})
    return {"verdict": "MATCH" if not errors else "FAIL", "exitCode": 0 if not errors else 1,
            "errors": errors, "checks": checks}


def main(argv=None):
    ap = argparse.ArgumentParser(description="Automated GUI/game-flow verification.")
    ap.add_argument("--mode", choices=["autoplay", "saveload"], required=True)
    ap.add_argument("--save-id", type=int, default=None, help="save index (default: newest)")
    ap.add_argument("--turns", type=int, default=3, help="autoplay turns")
    ap.add_argument("--require-ai-buildings", type=int, default=0,
                    help="fail unless non-player AI built >= N building types (e.g. 50) by the end")
    ap.add_argument("--no-build", action="store_true")
    ap.add_argument("--timeout-sec", type=float, default=900)
    ap.add_argument("--out", default=None)
    args = ap.parse_args(argv)

    save_id = args.save_id if args.save_id is not None else newest_save_id()
    ts = time.strftime("%Y%m%d_%H%M%S")
    outdir = Path(args.out) if args.out else ROOT / "logs" / "runs" / (ts + "_gui_" + args.mode)
    outdir.mkdir(parents=True, exist_ok=True)
    jar = ROOT / "game.jar"
    if not args.no_build:
        code = bt.run_cmd(bt.gradle_cmd(":desktop:gameJar", "--offline"), ROOT, 900, outdir / "build.log")
        if code != 0:
            return finish(outdir, {"verdict": "FAIL", "exitCode": 2, "errors": ["ERR_GUI_BUILD_FAIL"], "checks": []}, args)
    if not jar.is_file():
        return finish(outdir, {"verdict": "FAIL", "exitCode": 2, "errors": ["ERR_GUI_NO_JAR"], "checks": []}, args)

    jsonl = ROOT / "logs" / "sim_turns.jsonl"
    if jsonl.is_file():
        jsonl.unlink()
    java = bt.pick_java(ROOT)
    cmd = [java, "-Xms1G", "-Xmx4G", "-Dfile.encoding=UTF-8",
           "-Daoh2.bench.enabled=1", "-Daoh2.autoLoad=%d" % save_id, "-Daoh2.smoke=1"]
    if args.mode == "autoplay":
        cmd.append("-Daoh2.autoPlayTurns=%d" % args.turns)
    else:
        cmd.append("-Daoh2.saveLoadTest=1")
    cmd += ["-jar", str(jar)]
    game_log = outdir / "game.log"
    deadline = time.time() + args.timeout_sec
    timed_out = False
    with open(game_log, "wb") as fh:
        settings_guard = lc.snapshot_files(ROOT, ["settings/settingsAoH2DE.txt", "settings/settingsAoH2DE", "game/RankingSettings.properties"])
        proc = subprocess.Popen(cmd, cwd=str(ROOT), stdout=fh, stderr=subprocess.STDOUT)
        try:
            while time.time() < deadline:
                if jsonl.is_file():
                    text = jsonl.read_text(encoding="utf-8", errors="replace")
                    if '"ev":"autoplay"' in text or '"ev":"saveload"' in text or '"ev":"error"' in text:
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
        shutil.copyfile(jsonl, outdir / "records.jsonl")
    res = evaluate(records, args.mode, args.turns, args.require_ai_buildings)
    if res["exitCode"] == 0 and timed_out:
        res.update(verdict="FAIL", exitCode=1, errors=["ERR_GUI_TIMEOUT"])
    return finish(outdir, res, args)


def finish(outdir, res, args):
    payload = {"verdict": res["verdict"], "exitCode": res["exitCode"], "errors": res.get("errors", []),
               "checks": res.get("checks", []), "artifacts": {"runDir": str(outdir)},
               "command": "python scripts/verify_gui_flows.py --mode %s" % args.mode}
    (outdir / "run.json").write_text(json.dumps(payload, indent=2), encoding="utf-8")
    lines = ["# verify_gui_flows (%s) - %s" % (args.mode, outdir.name), "",
             "Verdict: %s  Exit: %d" % (payload["verdict"], payload["exitCode"]), "",
             "| check | expected | reality | verdict |", "|---|---|---|---|"]
    for c in payload["checks"]:
        lines.append("| %s | %s | %s | %s |" % (c["check"], c["expected"], c["reality"], c["verdict"]))
    if payload["errors"]:
        lines += ["", "errors: `%s`" % ", ".join(payload["errors"])]
    (outdir / "summary.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("# verify_gui_flows (%s)" % args.mode)
    print("Verdict: %s  Exit: %d" % (payload["verdict"], payload["exitCode"]))
    if payload["errors"]:
        print("errors: " + ", ".join(payload["errors"]))
    print("summary: %s" % (outdir / "summary.md"))
    return payload["exitCode"]


if __name__ == "__main__":
    sys.exit(main())
