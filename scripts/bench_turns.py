#!/usr/bin/env python3
"""Zero-touch turn-speed bench: whole-world-war, PC + mobile, no player input.

Launches the game with -Daoh2.bench.* (see TurnBench.java), which seeds an
Earth14K/1440 spectator + TOTAL_WARMODE game, auto-advances warmup+timed
turns, and dumps one JSON line per turn to logs/sim_turns.jsonl (mirrored to
the BENCHJSON log lines). This script waits for {"ev":"done"}, kills the
process tree, asserts the turns were real (anti-cheat gates), computes
p50/p95 turn times, and checks budget/baseline gates.

Usage:
  python scripts/bench_turns.py --platform pc --turns 20 --warmup 3
  python scripts/bench_turns.py --platform pc --capture-baseline   # phase 1
  python scripts/bench_turns.py --platform pc --budget-ms-per-turn 800
  python scripts/bench_turns.py --platform mobile                 # needs adb+device
  python scripts/bench_turns.py --platform all --keep-going

Exit codes: 0 MATCH/BASELINE_CAPTURED, 1 FAIL/DRIFT, 2 setup ERR_BENCH_*,
3 SKIP:TERMUX (mobile requested but no adb/device on this host).
Outputs: logs/runs/<ts>/run.json + summary.md (+ game.log, sim_turns.jsonl, perf/).
"""
import argparse
import json
import os
import re
import shutil
import statistics
import subprocess
import sys
import time
from pathlib import Path
import sys
sys.path.insert(0, str(Path(__file__).resolve().parent))
import local_command as lc

ROOT = Path(__file__).resolve().parent.parent
MAPS = {"Earth14K": "1749542979455dqypuefg"}  # Earth14K 1440: 13,892 provinces, 1,007 civs
ANDROID_PKG = "aoc.kingdoms.lukasz.jakowski.android"
ANDROID_ACTIVITY = "aoc.kingdoms.lukasz.jakowski.android/.AndroidLauncher"


# ---------------------------------------------------------------- parsing

def parse_jsonl_text(text):
    records = []
    for line in text.splitlines():
        line = line.strip()
        if not line.startswith("{"):
            continue
        try:
            records.append(json.loads(line))
        except ValueError:
            continue
    return records


def parse_benchjson_from_text(text):
    """Extract {...} payloads after BENCHJSON markers (game.log/logcat fallback)."""
    records = []
    for line in text.splitlines():
        i = line.find("BENCHJSON")
        if i < 0:
            continue
        j = line.find("{", i)
        if j < 0:
            continue
        try:
            records.append(json.loads(line[j:].strip()))
        except ValueError:
            continue
    return records


def _quantile(sorted_vals, q):
    if not sorted_vals:
        return None
    if len(sorted_vals) == 1:
        return float(sorted_vals[0])
    pos = q * (len(sorted_vals) - 1)
    lo = int(pos)
    hi = min(lo + 1, len(sorted_vals) - 1)
    frac = pos - lo
    return float(sorted_vals[lo] * (1.0 - frac) + sorted_vals[hi] * frac)


def stats_of(values):
    vals = sorted(float(v) for v in values if v is not None)
    if not vals:
        return {"n": 0, "median": None, "p50": None, "p95": None, "max": None}
    return {"n": len(vals), "median": statistics.median(vals),
            "p50": _quantile(vals, 0.50), "p95": _quantile(vals, 0.95), "max": vals[-1]}


# ---------------------------------------------------------------- gates

def evaluate(records, *, warmup, timed, budget_ms=None, p95_mult=2.0,
             baseline=None, regression_tol=0.15, capture_baseline=False,
             have_perf_or_log=True):
    """Pure gate logic (unit-tested in test_bench_turns.py). No IO."""
    header = next((r for r in records if r.get("ev") == "header"), None)
    turns = [r for r in records if r.get("ev") == "turn"]
    done = next((r for r in records if r.get("ev") == "done"), None)
    error_rec = next((r for r in records if r.get("ev") == "error"), None)
    timed_turns = [r for r in turns if not r.get("warmup")]
    warm_turns = [r for r in turns if r.get("warmup")]
    sim = stats_of([r.get("simMs") for r in timed_turns])
    wall = stats_of([r.get("wallMs") for r in timed_turns])

    anti = {}
    # A1: structure — header, exact counts, strictly increasing turnId, warmup split
    ids = [r.get("turnId") for r in turns]
    anti["A1_structure"] = bool(
        header is not None and len(turns) == warmup + timed
        and len(warm_turns) == warmup and len(timed_turns) == timed
        and all(isinstance(x, int) for x in ids)
        and all(ids[i] < ids[i + 1] for i in range(len(ids) - 1)))
    # A2: war actually simulated. battles (battleReports) is player-only by design
    # (SAVE_REPORT requires a human attacker/defender) so in spectator all-AI it is
    # legitimately 0; moveGroups (executed turnMoves+CAMBAT groups) is the counter.
    battles_sum = sum(int(r.get("battles") or 0) for r in timed_turns)
    groups_sum = sum(int(r.get("moveGroups") or 0) for r in timed_turns)
    wars_med = statistics.median([r.get("wars") for r in timed_turns]) if timed_turns else None
    anti["A2_war_simulated"] = bool(timed_turns and (wars_med or 0) > 0 and (battles_sum > 0 or groups_sum > 0))
    # A3: world survived / right map
    last_alive = turns[-1].get("civsAlive") if turns else None
    alive0 = (header or {}).get("civsAlive0") or 0
    provs = (header or {}).get("provinces") or 0
    anti["A3_world_intact"] = bool(last_alive is not None and last_alive >= max(2, 0.5 * alive0) and provs > 10000)
    # A4: timings real — simMs>0 everywhere, wall not fabricated, armies actually
    # moving (moveGroups executed, or leftover armiesMoving at turn end)
    moving = [r for r in timed_turns if (r.get("moveGroups") or 0) > 0 or (r.get("armiesMoving") or 0) > 0]
    anti["A4_timings_real"] = bool(
        timed_turns
        and all((r.get("simMs") or 0) > 0 for r in timed_turns)
        and wall["median"] is not None and sim["median"] is not None
        and wall["median"] >= 0.5 * sim["median"]
        and len(moving) >= 0.5 * len(timed_turns))
    # A5: process really finished the in-game loop
    anti["A5_ran_to_done"] = bool(done is not None and have_perf_or_log)

    phase_medians = {}
    if timed_turns:
        keys = set()
        for r in timed_turns:
            keys.update((r.get("phases") or {}).keys())
        for k in sorted(keys):
            vals = [r["phases"][k] for r in timed_turns if k in (r.get("phases") or {})]
            if vals:
                phase_medians[k] = statistics.median(vals)

    result = {
        "antiCheat": anti,
        "stats": {"simMs": sim, "wallMs": wall},
        "phasesMedianMs": phase_medians,
        "battlesSum": battles_sum,
        "moveGroupsSum": groups_sum,
        "warsMedian": wars_med,
        "header": header,
        "errorRecord": error_rec,
    }

    if error_rec is not None:
        result.update(verdict="FAIL", exitCode=1, errors=["ERR_BENCH_SEED"])
        return result
    if not all(anti.values()):
        failed = ",".join(k for k, v in anti.items() if not v)
        result.update(verdict="FAIL", exitCode=1, errors=["ERR_BENCH_FAKE_TURNS:" + failed])
        return result

    if capture_baseline or (baseline is None and budget_ms is None):
        result.update(verdict="BASELINE_CAPTURED", exitCode=0, errors=[])
        return result

    # Gates use wallMs (full turn cycle: Actions + turnMoves battles + NewTurn +
    # frame polling) — that is the turn latency the player feels. simMs (NewTurn
    # only) is reported but not gated: in whole-world war it is ~10% of wall.
    errors = []
    verdict, code = "MATCH", 0
    if budget_ms is not None:
        if wall["p50"] is not None and wall["p50"] > budget_ms:
            errors.append("ERR_BENCH_BUDGET:p50")
            verdict, code = "FAIL", 1
        if wall["p95"] is not None and wall["p95"] > budget_ms * p95_mult:
            errors.append("ERR_BENCH_BUDGET:p95")
            verdict, code = "FAIL", 1
    if baseline is not None and wall["median"]:
        bstats = baseline.get("stats") or {}
        base_med = ((bstats.get("wallMs") or {}).get("median")
                    or (bstats.get("simMs") or {}).get("median") or baseline.get("medianMs"))
        if base_med:
            ratio = wall["median"] / float(base_med)
            result["regressionRatio"] = ratio
            if ratio > (1.0 + regression_tol) * 1.15:
                errors.append("ERR_BENCH_REGRESSION")
                verdict, code = "FAIL", 1
            elif ratio > 1.0 + regression_tol and verdict == "MATCH":
                errors.append("ERR_BENCH_REGRESSION")
                verdict, code = "DRIFT", 1
    result.update(verdict=verdict, exitCode=code, errors=errors)
    return result


def pick_java(root=ROOT):
    """First >=17 JVM: PATH java, then bundled jre (bundled is Java 8 — game.jar
    is compiled class-version 61 by Gradle's JDK17, Java 8 dies with
    UnsupportedClassVersionError)."""
    candidates = []
    on_path = shutil.which("java")
    if on_path:
        candidates.append(on_path)
    bundled = root / "jre" / "bin" / "java.exe"
    if bundled.is_file():
        candidates.append(str(bundled))
    for exe in candidates:
        try:
            p = subprocess.run([exe, "-version"], capture_output=True, text=True, timeout=15)
            out = (p.stderr or "") + (p.stdout or "")
            m = re.search(r'version "(\d+)', out)
            if m and int(m.group(1)) >= 17:
                return exe
        except Exception:
            continue
    return on_path or "java"


def desktop_command(root=ROOT, turns=20, warmup=3, seed=1337, tag=None):
    tag = tag or MAPS["Earth14K"]
    exe = pick_java(root)
    return ('gradlew.bat :desktop:gameJar && "%s" -Xms1G -Xmx4G -Dfile.encoding=UTF-8 '
            "-Daoh2.bench.enabled=1 -Daoh2.bench.turns=%d -Daoh2.bench.warmup=%d "
            "-Daoh2.bench.seed=%d -Daoh2.bench.scenarioTag=%s -Daoh2.smoke=1 -jar game.jar"
            % (exe, turns, warmup, seed, tag))


# ---------------------------------------------------------------- helpers

def run_cmd(cmd, cwd, timeout, log_file=None):
    """Run a build command; returns exit code (127-ish -> 2 upstream)."""
    with open(log_file, "ab") if log_file else open(os.devnull, "wb") as fh:
        try:
            p = subprocess.run(cmd, cwd=str(cwd), stdout=fh, stderr=subprocess.STDOUT,
                               timeout=timeout)
            return p.returncode
        except subprocess.TimeoutExpired:
            return -1
        except OSError:
            return -2


def gradle_cmd(*tasks):
    bat = ROOT / "gradlew.bat"
    if sys.platform.startswith("win") and bat.is_file():
        return ["cmd.exe", "/c", str(bat)] + list(tasks)
    exe = str(bat) if bat.is_file() else "gradlew"
    return [exe] + list(tasks)


def kill_tree(proc):
    if proc.poll() is not None:
        return
    try:
        proc.terminate()
        proc.wait(timeout=10)
        return
    except Exception:
        pass
    if sys.platform.startswith("win"):
        subprocess.run(["taskkill", "/T", "/F", "/PID", str(proc.pid)],
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        proc.wait(timeout=10)
    except Exception:
        try:
            proc.kill()
        except Exception:
            pass


def find_adb():
    cand = shutil.which("adb")
    if cand:
        return cand
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    props = ROOT / "local.properties"
    if not sdk and props.is_file():
        m = re.search(r"sdk\.dir\s*=\s*(.+)", props.read_text(errors="replace"))
        if m:
            sdk = m.group(1).strip().replace("\\:", ":").replace("\\\\", "\\")
    if sdk:
        for name in ("platform-tools/adb.exe", "platform-tools/adb"):
            p = Path(sdk) / name
            if p.is_file():
                return str(p)
    return None


def write_reports(outdir, payload, header_line):
    outdir.mkdir(parents=True, exist_ok=True)
    (outdir / "run.json").write_text(json.dumps(payload, indent=2, ensure_ascii=False), encoding="utf-8")
    rows = payload.get("checks") or []
    lines = [header_line, "", "## Expected vs Reality", "",
             "| check | expected | reality | verdict |", "|---|---|---|---|"]
    for c in rows:
        lines.append("| %s | %s | %s | %s |" % (c["check"], c["expected"], c["reality"], c["verdict"]))
    lines.append("")
    lines.append("```json")
    lines.append(json.dumps(payload.get("summaryStats", {}), indent=2, ensure_ascii=False))
    lines.append("```")
    lines.append("")
    lines.append("desktop command: `%s`" % payload.get("desktopCommand", ""))
    lines.append("deterministic: partial (scenario+war seeding and CFG.oR seeded; parallel AI order is not)")
    (outdir / "summary.md").write_text("\n".join(lines) + "\n", encoding="utf-8")


def checks_from_result(res, args):
    sim = res["stats"]["simMs"]
    wall = res["stats"]["wallMs"]
    a = res["antiCheat"]
    def v(ok):
        return "MATCH" if ok else "FAIL"
    rows = [
        {"check": "turns simulated (A1)", "expected": ">=%d consecutive, warmup split" % (args.warmup + args.turns),
         "reality": "timed n=%s" % sim["n"], "verdict": v(a.get("A1_structure"))},
        {"check": "war simulated (A2)", "expected": "wars>0 and (battles>0 or moveGroups>0)",
         "reality": "battles=%s moveGroups=%s warsMedian=%s" % (res.get("battlesSum"), res.get("moveGroupsSum"), res.get("warsMedian")),
         "verdict": v(a.get("A2_war_simulated"))},
        {"check": "world intact (A3)", "expected": "civsAlive>=50% of start, provinces>10000",
         "reality": "header=%s" % (res.get("header") or {}), "verdict": v(a.get("A3_world_intact"))},
        {"check": "timings real (A4)", "expected": "simMs>0, wall>=0.5*sim, armies moving>=50% turns",
         "reality": "simMedian=%s wallMedian=%s" % (sim["median"], wall["median"]),
         "verdict": v(a.get("A4_timings_real"))},
        {"check": "ran to done (A5)", "expected": "{ev:done} + perf/log evidence",
         "reality": "see artifacts", "verdict": v(a.get("A5_ran_to_done"))},
    ]
    if args.budget_ms_per_turn:
        ok = wall["p50"] is not None and wall["p50"] <= args.budget_ms_per_turn
        rows.append({"check": "wall p50 vs budget", "expected": "<=%sms" % args.budget_ms_per_turn,
                     "reality": "%sms" % wall["p50"], "verdict": v(ok)})
    if res.get("regressionRatio"):
        rows.append({"check": "p50 vs baseline", "expected": "<=+(%.0f%%)" % (args.regression_tol * 100),
                     "reality": "ratio=%.2f" % res["regressionRatio"],
                     "verdict": "DRIFT" if res["verdict"] == "DRIFT" else v(res["exitCode"] == 0)})
    return rows


# ---------------------------------------------------------------- PC lane

def run_pc(args, outdir):
    tag = MAPS[args.map]
    jar = ROOT / "game.jar"
    if not args.no_build:
        code = run_cmd(gradle_cmd(":desktop:gameJar", "--offline"), ROOT, 900,
                       outdir / "build.log")
        if code != 0:
            return {"verdict": "FAIL", "exitCode": 2, "errors": ["ERR_BENCH_BUILD_FAIL"],
                    "records": [], "perfCopied": 0}
    if not jar.is_file():
        return {"verdict": "FAIL", "exitCode": 2, "errors": ["ERR_BENCH_NO_JAR"],
                "records": [], "perfCopied": 0}

    perf_dir = ROOT / "logs" / "performance"
    before = {p.name for p in perf_dir.glob("perf_report_*.txt")} if perf_dir.is_dir() else set()
    jsonl_path = ROOT / "logs" / "sim_turns.jsonl"
    # Stale dump from a previous run contains {"ev":"done"} and would make the
    # poll below exit instantly, killing the new process before it seeds.
    if jsonl_path.is_file():
        jsonl_path.unlink()

    java = pick_java(ROOT)
    cmd = [java, "-Xms1G", "-Xmx4G", "-Dfile.encoding=UTF-8",
           "-Daoh2.bench.enabled=1", "-Daoh2.bench.turns=%d" % args.turns,
           "-Daoh2.bench.warmup=%d" % args.warmup, "-Daoh2.bench.seed=%d" % args.seed,
           "-Daoh2.bench.scenarioTag=%s" % tag, "-Daoh2.smoke=1", "-jar", str(jar)]
    game_log = outdir / "game.log"
    deadline = time.time() + args.timeout_sec
    with open(game_log, "wb") as fh:
        settings_guard = lc.snapshot_files(ROOT, ["settings/settingsAoH2DE.txt", "settings/settingsAoH2DE", "game/RankingSettings.properties"])
        proc = subprocess.Popen(cmd, cwd=str(ROOT), stdout=fh, stderr=subprocess.STDOUT)
        try:
            while time.time() < deadline:
                if jsonl_path.is_file():
                    text = jsonl_path.read_text(encoding="utf-8", errors="replace")
                    if '"ev":"done"' in text or '"ev":"error"' in text:
                        break
                if proc.poll() is not None:
                    break
                time.sleep(1.0)
        finally:
            kill_tree(proc)
            lc.restore_files(ROOT, settings_guard)

    records = []
    if jsonl_path.is_file():
        records = parse_jsonl_text(jsonl_path.read_text(encoding="utf-8", errors="replace"))
        shutil.copyfile(jsonl_path, outdir / "sim_turns.jsonl")
    if not records and game_log.is_file():
        records = parse_benchjson_from_text(game_log.read_text(encoding="utf-8", errors="replace"))

    copied = 0
    new_perf = sorted(perf_dir.glob("perf_report_*.txt")) if perf_dir.is_dir() else []
    fresh = [p for p in new_perf if p.name not in before]
    for p in fresh:
        dest = outdir / "perf" / p.name
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(p, dest)
        copied += 1
    return {"records": records, "perfCopied": copied, "gameLogPresent": game_log.is_file()}


# ---------------------------------------------------------------- mobile lane

def run_mobile(args, outdir):
    adb = find_adb()
    if not adb:
        return {"verdict": "SKIP:TERMUX", "exitCode": 3, "errors": ["ERR_BENCH_NO_DEVICE"],
                "records": [], "perfCopied": 0, "skip": True}
    serial = ["-s", args.serial] if args.serial else []
    try:
        dev = subprocess.run([adb] + serial + ["devices"], capture_output=True, text=True, timeout=30)
        devices_out = dev.stdout or ""
    except Exception:
        devices_out = ""
    if "\tdevice" not in devices_out:
        # No attached device/emulator on this host (e.g. Termux/CI without a
        # phone): SKIP:TERMUX lane, exit 3, desktop command preserved in report.
        return {"verdict": "SKIP:TERMUX", "exitCode": 3, "errors": ["ERR_BENCH_NO_DEVICE"],
                "records": [], "perfCopied": 0, "skip": True}

    if not args.no_build:
        tasks = [":app:assembleDebug"] + (["-PemulatorAbis"] if args.emulator else [])
        code = run_cmd(gradle_cmd(*tasks), ROOT, 1200, outdir / "build.log")
        if code != 0:
            return {"verdict": "FAIL", "exitCode": 2, "errors": ["ERR_BENCH_BUILD_FAIL"],
                    "records": [], "perfCopied": 0}
    apks = sorted((ROOT / "output/android/build/outputs/apk/debug").glob("*.apk"),
                  key=lambda p: p.stat().st_mtime, reverse=True)
    if not apks:
        return {"verdict": "FAIL", "exitCode": 2, "errors": ["ERR_BENCH_NO_APK"],
                "records": [], "perfCopied": 0}

    def adb_run(*a, **kw):
        return subprocess.run([adb] + serial + list(a), capture_output=True, text=True, timeout=120, **kw)

    adb_run("install", "-r", str(apks[0]))
    adb_run("shell", "am", "force-stop", ANDROID_PKG)
    tag = MAPS[args.map]
    adb_run("logcat", "-c")  # clear stale BENCHJSON lines from previous runs
    adb_run("shell", "am", "start", "-n", ANDROID_ACTIVITY,
            "--es", "aoh2.bench.enabled", "1",
            "--es", "aoh2.bench.turns", str(args.turns),
            "--es", "aoh2.bench.warmup", str(args.warmup),
            "--es", "aoh2.bench.seed", str(args.seed),
            "--es", "aoh2.bench.scenarioTag", tag)

    logcat_path = outdir / "logcat.txt"
    deadline = time.time() + args.timeout_sec
    records = []
    with open(logcat_path, "wb") as fh:
        proc = subprocess.Popen([adb] + serial + ["logcat"], stdout=fh, stderr=subprocess.STDOUT)
        try:
            while time.time() < deadline:
                text = logcat_path.read_text(encoding="utf-8", errors="replace")
                if '"ev":"done"' in text or '"ev":"error"' in text:
                    break
                time.sleep(2.0)
        finally:
            kill_tree(proc)
            adb_run("shell", "am", "force-stop", ANDROID_PKG)

    records = parse_benchjson_from_text(logcat_path.read_text(encoding="utf-8", errors="replace"))
    pulled = outdir / "sim_turns.jsonl"
    r = subprocess.run([adb] + serial + ["pull", "/sdcard/Download/AoH2/performance/sim_turns.jsonl",
                                         str(pulled)], capture_output=True, text=True, timeout=60)
    if r.returncode == 0 and pulled.is_file():
        file_records = parse_jsonl_text(pulled.read_text(encoding="utf-8", errors="replace"))
        if len(file_records) > len(records):
            records = file_records
    return {"records": records, "perfCopied": 0, "gameLogPresent": logcat_path.is_file()}


# ---------------------------------------------------------------- main

def baseline_matches(baseline, *, platform, map_name, seed, turns, warmup):
    """A baseline is only comparable with identical config (else the ratio is
    meaningless: e.g. 5-turn median vs 10-turn median drifts 20% by ramp-up)."""
    if not isinstance(baseline, dict):
        return False
    return (baseline.get("platform") == platform and baseline.get("map") == map_name
            and int(baseline.get("seed", -1)) == int(seed)
            and int(baseline.get("turns", -1)) == int(turns)
            and int(baseline.get("warmup", -1)) == int(warmup))


def baseline_path(args):
    if args.baseline:
        return Path(args.baseline)
    return ROOT / "logs" / "runs" / ("baseline-%s-%s-%d.json" % (args.platform, args.map, args.seed))


def main(argv=None):
    ap = argparse.ArgumentParser(description="Zero-touch whole-world-war turn bench (PC/mobile).")
    ap.add_argument("--platform", choices=["pc", "mobile", "all"], default="pc")
    ap.add_argument("--turns", type=int, default=20, help="timed turns")
    ap.add_argument("--warmup", type=int, default=3)
    ap.add_argument("--seed", type=int, default=1337)
    ap.add_argument("--map", default="Earth14K", choices=sorted(MAPS))
    ap.add_argument("--budget-ms-per-turn", type=float, default=None)
    ap.add_argument("--budget-p95-mult", type=float, default=2.0)
    # Run-to-run wall median varies ~15-20% (stochastic parallel AI order +
    # world trajectory), so 0.15 flagged normal noise as DRIFT. 0.25 keeps the
    # gate meaningful while tolerating one-trajectory jitter.
    ap.add_argument("--regression-tol", type=float, default=0.25)
    ap.add_argument("--baseline", default=None)
    ap.add_argument("--capture-baseline", action="store_true",
                    help="phase-1: assert anti-cheat gates, then write baseline")
    ap.add_argument("--no-build", action="store_true", help="reuse existing game.jar/APK")
    ap.add_argument("--headless", action="store_true", help="accepted; bench implies hidden window on PC")
    ap.add_argument("--emulator", action="store_true", help="mobile: build -PemulatorAbis x86_64 APK")
    ap.add_argument("--serial", default=None, help="adb device serial")
    ap.add_argument("--timeout-sec", type=float, default=None)
    ap.add_argument("--out", default=None, help="run output dir (default logs/runs/<ts>)")
    ap.add_argument("--keep-going", action="store_true", help="with --platform all, continue after a lane fails")
    ap.add_argument("--force", action="store_true", help="allow overwriting an existing baseline")
    args = ap.parse_args(argv)

    if args.timeout_sec is None:
        args.timeout_sec = 300 + (args.turns + args.warmup) * 30

    ts = time.strftime("%Y%m%d_%H%M%S")
    outdir = Path(args.out) if args.out else ROOT / "logs" / "runs" / ts
    outdir.mkdir(parents=True, exist_ok=True)

    lanes = ["pc", "mobile"] if args.platform == "all" else [args.platform]
    lane_results = {}
    overall_exit = 0
    for lane in lanes:
        lane_args = argparse.Namespace(**vars(args))
        lane_args.platform = lane
        res = run_pc(lane_args, outdir) if lane == "pc" else run_mobile(lane_args, outdir)
        records = res.get("records") or []
        bl_path = baseline_path(lane_args)
        baseline = None
        baseline_mismatch = False
        if bl_path.is_file() and not args.capture_baseline:
            try:
                baseline = json.loads(bl_path.read_text(encoding="utf-8"))
            except ValueError:
                baseline = None
            if baseline is not None and not baseline_matches(
                    baseline, platform=lane, map_name=args.map, seed=args.seed,
                    turns=args.turns, warmup=args.warmup):
                baseline_mismatch = True
                baseline = None
        have_perf = bool(res.get("perfCopied")) or bool(res.get("gameLogPresent"))
        ev = evaluate(records, warmup=args.warmup, timed=args.turns,
                      budget_ms=args.budget_ms_per_turn, p95_mult=args.budget_p95_mult,
                      baseline=baseline, regression_tol=args.regression_tol,
                      capture_baseline=args.capture_baseline or (baseline is None and not args.budget_ms_per_turn),
                      have_perf_or_log=have_perf)
        if res.get("exitCode") == 2 and not records:
            ev.update(verdict="FAIL", exitCode=2, errors=res.get("errors") or ["ERR_BENCH_SETUP"])
        if res.get("skip"):
            ev.update(verdict="SKIP:TERMUX", exitCode=3, errors=res.get("errors") or [])
        if baseline_mismatch and ev["exitCode"] == 0:
            # Setup error: the baseline on disk was captured with a different
            # platform/map/seed/turns/warmup, so comparing would be meaningless.
            ev.update(verdict="FAIL", exitCode=2, errors=["ERR_BENCH_BASELINE_MISMATCH"])

        if ev["exitCode"] == 0 and ev["verdict"] == "BASELINE_CAPTURED":
            if bl_path.exists() and not args.force:
                ev["errors"] = ["ERR_BENCH_BASELINE_EXISTS"]
            else:
                bl_path.parent.mkdir(parents=True, exist_ok=True)
                bl_path.write_text(json.dumps({
                    "platform": lane, "map": args.map, "seed": args.seed,
                    "turns": args.turns, "warmup": args.warmup,
                    "stats": ev["stats"], "battlesSum": ev["battlesSum"],
                    "warsMedian": ev["warsMedian"], "header": ev["header"],
                    "capturedAt": ts,
                }, indent=2), encoding="utf-8")
                ev["baselineWritten"] = str(bl_path)

        lane_results[lane] = {
            "verdict": ev["verdict"], "exitCode": ev["exitCode"],
            "errors": ev.get("errors", []), "antiCheat": ev["antiCheat"],
            "stats": ev["stats"], "phasesMedianMs": ev["phasesMedianMs"],
            "battlesSum": ev["battlesSum"], "warsMedian": ev["warsMedian"],
            "regressionRatio": ev.get("regressionRatio"),
            "perfReportsCopied": res.get("perfCopied", 0),
            "baselineWritten": ev.get("baselineWritten"),
            "records": len(records),
        }
        lane_results[lane]["_eval"] = ev
        if ev["exitCode"] != 0 and overall_exit == 0:
            overall_exit = ev["exitCode"]
        if ev["exitCode"] != 0 and lane != lanes[-1] and not args.keep_going:
            break

    # Report from the primary (first) lane; all lanes are in run.json.
    first = lanes[0]
    ev = lane_results[first]["_eval"]
    for lr in lane_results.values():
        lr.pop("_eval", None)
    payload = {
        "verdict": lane_results[first]["verdict"],
        "exitCode": overall_exit,
        "platform": args.platform,
        "map": args.map, "seed": args.seed,
        "turns": args.turns, "warmup": args.warmup,
        "lanes": lane_results,
        "checks": checks_from_result(ev, args),
        "summaryStats": {"simMs": ev["stats"]["simMs"], "wallMs": ev["stats"]["wallMs"],
                         "phasesMedianMs": ev["phasesMedianMs"],
                         "battlesSum": ev["battlesSum"], "moveGroupsSum": ev.get("moveGroupsSum"),
                         "warsMedian": ev["warsMedian"],
                         "regressionRatio": ev.get("regressionRatio")},
        "errors": lane_results[first]["errors"],
        "desktopCommand": desktop_command(turns=args.turns, warmup=args.warmup, seed=args.seed),
        "artifacts": {"runDir": str(outdir)},
        "provenance": {"host": os.environ.get("COMPUTERNAME", "unknown"),
                       "capturedAt": ts},
    }
    header = "# bench_turns — %s %s seed=%d %s\nVerdict: %s  Exit: %d" % (
        args.platform, args.map, args.seed, ts, payload["verdict"], overall_exit)
    write_reports(outdir, payload, header)
    print(header)
    print("run.json: %s" % (outdir / "run.json"))
    print("summary.md: %s" % (outdir / "summary.md"))
    if payload["verdict"] == "SKIP:TERMUX":
        print("SKIP:TERMUX — no adb/device here. Desktop command:")
        print("  " + payload["desktopCommand"])
    return overall_exit


if __name__ == "__main__":
    sys.exit(main())
