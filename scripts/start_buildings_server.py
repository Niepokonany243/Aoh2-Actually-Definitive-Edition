#!/usr/bin/env python3
"""Keeps one real game process alive with the local command server for fast
repeat iterations of scripts/verify_buildings_ui.py --attach.

Boot once (~20s JVM/libGDX floor), then each 56-scenario / 107-real-click run
executes in ~10s with zero save load and zero polling waits.

Usage:
  python scripts/start_buildings_server.py [--port 18776]
  python scripts/verify_buildings_ui.py --no-build --attach --port 18776
"""
import argparse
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
    ap.add_argument("--port", type=int, default=18776)
    args = ap.parse_args()
    java = bt.pick_java(ROOT)
    log_path = ROOT / "logs" / "buildings_server.log"
    log_path.parent.mkdir(exist_ok=True)
    cmd = [java, "-Xms1G", "-Xmx4G", "-Dfile.encoding=UTF-8",
           "-Daoh2.server.enabled=1", "-Daoh2.server.port=%d" % args.port,
           "-Daoh2.smoke=1", "-jar", str(ROOT / "game.jar")]
    t0 = time.time()
    with open(log_path, "wb") as fh:
        proc = subprocess.Popen(cmd, cwd=str(ROOT), stdout=fh, stderr=subprocess.STDOUT)
        try:
            while time.time() - t0 < 180:
                try:
                    st = lc.request("127.0.0.1", args.port, "status", timeout=2)
                    if st.get("ok"):
                        print("READY port=%d boot_sec=%.1f" % (args.port, time.time() - t0), flush=True)
                        break
                except Exception:
                    pass
                time.sleep(0.05)
            else:
                print("ERR_BUILDINGS_SERVER_BOOT", flush=True)
                return 1
            proc.wait()
        except KeyboardInterrupt:
            pass
        finally:
            proc.terminate()
            try: proc.wait(timeout=10)
            except subprocess.TimeoutExpired: proc.kill()
    return 0


if __name__ == "__main__":
    sys.exit(main())
