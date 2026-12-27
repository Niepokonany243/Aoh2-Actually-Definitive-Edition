#!/usr/bin/env python3
"""Zero-touch verification of alliance call-to-arms / war-join requests.

Launches the PC game with -Daoh2.bench.enabled=1 -Daoh2.selftest=alliance
(TurnBench.tryAllianceSelftest): loads Earth14K 1440, builds a controlled
4-member defender alliance attacked by 5 countries at once, and a 4-member
alliance whose member joins an existing war. Asserts every alliance member
received a call-to-arms for EVERY attacker (5 each) and for the war join.

Usage:
  python scripts/verify_alliance_call.py [--no-build] [--out DIR] [--timeout-sec S]

Exit codes: 0 MATCH, 1 FAIL (ERR_ALLIANCE_*), 2 setup error.
Outputs logs/runs/<ts>_alliance/{run.json,summary.md,game.log,selftest.jsonl}.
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
SCENARIO_TAG = bt.MAPS["Earth14K"]
EXPECTED_CHECKS = [
    ("defence_5_attackers_all_members_called", 3),
    ("defence_repeat_notify_deduped", 1),
    ("join_war_all_alliance_members_called", 3),
    ("provi_point_grid_parity", 1),
]
EXPECTED_TOTAL = sum(n for _, n in EXPECTED_CHECKS)


def evaluate(records):
    if not records:
        return {"verdict": "FAIL", "exitCode": 1, "errors": ["ERR_ALLIANCE_NO_RECORDS"], "checks": []}
    err = next((r for r in records if r.get("ev") == "error"), None)
    if err is not None:
        return {"verdict": "FAIL", "exitCode": 1,
                "errors": [str(err.get("error", "ERR_ALLIANCE_UNKNOWN"))], "checks": []}
    checks = [r for r in records if r.get("ev") == "selftest"]
    done = next((r for r in records if r.get("ev") == "done"), None)
    header = next((r for r in records if r.get("ev") == "header"), None)
    rows = []
    errors = []
    total = failed = 0
    for name, expected_count in EXPECTED_CHECKS:
        group = [c for c in checks if c.get("name") == name]
        passed = sum(1 for c in group if c.get("pass") is True)
        total += len(group)
        failed += len(group) - passed
        ok = len(group) == expected_count and passed == expected_count
        if not ok:
            errors.append("ERR_ALLIANCE_" + name.upper())
        rows.append({"check": name, "expected": "%d passed" % expected_count,
                     "reality": "%d/%d passed" % (passed, len(group)),
                     "verdict": "MATCH" if ok else "FAIL"})
    done_ok = done is not None and done.get("failed") == 0 and done.get("passed") == len(checks) and len(checks) > 0
    if done is None:
        errors.append("ERR_ALLIANCE_NO_DONE")
    elif not done_ok:
        errors.append("ERR_ALLIANCE_CHECKS_FAILED")
    if header is None or header.get("selftest") != "alliance":
        errors.append("ERR_ALLIANCE_NO_HEADER")
    rows.append({"check": "selftest records complete", "expected": "%d checks + header + done(failed=0)" % EXPECTED_TOTAL,
                 "reality": "checks=%d header=%s done=%s" % (len(checks), header is not None, done is not None),
                 "verdict": "MATCH" if (done_ok and header is not None and len(checks) == EXPECTED_TOTAL) else "FAIL"})
    ok_all = not errors
    return {"verdict": "MATCH" if ok_all else "FAIL", "exitCode": 0 if ok_all else 1,
            "errors": errors, "checks": rows, "passed": total - failed, "failed": failed}


def main(argv=None):
    ap = argparse.ArgumentParser(description="Zero-touch alliance call-to-arms verification.")
    ap.add_argument("--no-build", action="store_true")
    ap.add_argument("--seed", type=int, default=1337)
    ap.add_argument("--timeout-sec", type=float, default=300)
    ap.add_argument("--out", default=None)
    args = ap.parse_args(argv)

    ts = time.strftime("%Y%m%d_%H%M%S")
    outdir = Path(args.out) if args.out else ROOT / "logs" / "runs" / (ts + "_alliance")
    outdir.mkdir(parents=True, exist_ok=True)
    jar = ROOT / "game.jar"
    if not args.no_build:
        code = bt.run_cmd(bt.gradle_cmd(":desktop:gameJar", "--offline"), ROOT, 900, outdir / "build.log")
        if code != 0:
            return finish(outdir, {"verdict": "FAIL", "exitCode": 2, "errors": ["ERR_ALLIANCE_BUILD_FAIL"], "checks": []})
    if not jar.is_file():
        return finish(outdir, {"verdict": "FAIL", "exitCode": 2, "errors": ["ERR_ALLIANCE_NO_JAR"], "checks": []})

    jsonl = ROOT / "logs" / "sim_turns.jsonl"
    if jsonl.is_file():
        jsonl.unlink()
    java = bt.pick_java(ROOT)
    cmd = [java, "-Xms1G", "-Xmx4G", "-Dfile.encoding=UTF-8",
           "-Daoh2.bench.enabled=1", "-Daoh2.selftest=alliance",
           "-Daoh2.bench.seed=%d" % args.seed, "-Daoh2.bench.scenarioTag=%s" % SCENARIO_TAG,
           "-Daoh2.smoke=1", "-jar", str(jar)]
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
                    if '"ev":"done"' in text or '"ev":"error"' in text:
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
        res.update(verdict="FAIL", exitCode=1, errors=["ERR_ALLIANCE_TIMEOUT"])
    return finish(outdir, res)


def finish(outdir, res):
    payload = {
        "verdict": res["verdict"], "exitCode": res["exitCode"], "errors": res.get("errors", []),
        "checks": res.get("checks", []), "passed": res.get("passed"),
        "failed": res.get("failed"), "artifacts": {"runDir": str(outdir)},
        "command": "python scripts/verify_alliance_call.py",
    }
    (outdir / "run.json").write_text(json.dumps(payload, indent=2), encoding="utf-8")
    lines = ["# verify_alliance_call — %s" % outdir.name, "",
             "Verdict: %s  Exit: %d" % (payload["verdict"], payload["exitCode"]), "",
             "| check | expected | reality | verdict |", "|---|---|---|---|"]
    for c in payload["checks"]:
        lines.append("| %s | %s | %s | %s |" % (c["check"], c["expected"], c["reality"], c["verdict"]))
    if payload["errors"]:
        lines.append("")
        lines.append("errors: `%s`" % ", ".join(payload["errors"]))
    (outdir / "summary.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("# verify_alliance_call")
    print("Verdict: %s  Exit: %d" % (payload["verdict"], payload["exitCode"]))
    if payload["errors"]:
        print("errors: " + ", ".join(payload["errors"]))
    print("summary: %s" % (outdir / "summary.md"))
    return payload["exitCode"]


if __name__ == "__main__":
    sys.exit(main())
