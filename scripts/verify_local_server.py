#!/usr/bin/env python3
"""End-to-end zero-touch verification of the opt-in local command server.

Launches the real game with -Daoh2.server.enabled=1 on a dedicated port,
runs an example automation batch over TCP, asserts state parity (ui_theme
changes reflected in status), restores settings, and exits cleanly.

Usage: python scripts/verify_local_server.py [--no-build] [--port 18765]
Exit codes: 0 MATCH, 1 FAIL.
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


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-build", action="store_true")
    ap.add_argument("--port", type=int, default=18765)
    ap.add_argument("--timeout-sec", type=int, default=180)
    args = ap.parse_args()
    if not args.no_build:
        r = subprocess.run([str(ROOT / "gradlew.bat"), ":desktop:gameJar", "--offline"],
                           cwd=str(ROOT), stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        if r.returncode != 0:
            print("ERR_LOCAL_SERVER_BUILD")
            return 2
    jar = ROOT / "game.jar"
    java = bt.pick_java(ROOT)
    log_path = ROOT / "logs" / "local_server_game.log"
    log_path.parent.mkdir(exist_ok=True)
    cmd = [java, "-Xms1G", "-Xmx4G", "-Dfile.encoding=UTF-8",
           "-Daoh2.server.enabled=1", "-Daoh2.server.port=%d" % args.port,
           "-Daoh2.smoke=1", "-jar", str(jar)]
    guard = lc.snapshot_files(ROOT, ["settings/settingsAoH2DE.txt", "settings/settingsAoH2DE",
                                     "game/RankingSettings.properties"])
    with open(log_path, "wb") as fh:
        proc = subprocess.Popen(cmd, cwd=str(ROOT), stdout=fh, stderr=subprocess.STDOUT)
        try:
            deadline = time.time() + args.timeout_sec
            status = None
            while time.time() < deadline:
                try:
                    status = lc.request("127.0.0.1", args.port, "status", timeout=2.0)
                    if status.get("ok"):
                        break
                except Exception:
                    time.sleep(0.5)
            if not status or not status.get("ok"):
                print("ERR_LOCAL_SERVER_NO_STATUS")
                return 1
            spec = json.loads((ROOT / "scripts/examples/local_server_smoke.json").read_text(encoding="utf-8"))
            rows = lc.run_batch("127.0.0.1", args.port, spec["steps"], timeout=10.0)
            for r in rows:
                print(json.dumps(r, ensure_ascii=False))
            ok = len(rows) == len(spec["steps"]) and all(r["verdict"] == "MATCH" for r in rows)
            log = log_path.read_text(encoding="utf-8", errors="replace")
            listening = "[LOCAL_SERVER] listening on 127.0.0.1:%d" % args.port in log
            print("listening=%s startTurn=%s" % (listening, status.get("turn")))
            print("MATCH" if ok and listening else "FAIL")
            return 0 if ok and listening else 1
        finally:
            proc.terminate()
            try:
                proc.wait(timeout=10)
            except subprocess.TimeoutExpired:
                proc.kill()
            lc.restore_files(ROOT, guard)


if __name__ == "__main__":
    sys.exit(main())
