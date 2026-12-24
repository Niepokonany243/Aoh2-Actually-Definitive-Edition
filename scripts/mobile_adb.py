"""Zero-touch wireless ADB helper: scan the changing port on a fixed phone IP,
connect, and optionally build/install + run the mobile bench.

Usage:
  python scripts/mobile_adb.py                 # connect (scan ports), show device
  python scripts/mobile_adb.py --install       # connect + build APK + adb install -r
  python scripts/mobile_adb.py --bench 3       # connect + install + mobile bench 3 turns
  python scripts/mobile_adb.py --ip 192.168.8.6 --ports 40000-45000

Android Wireless debugging assigns a new connect port every time it is toggled;
the phone IP stays the same on the home LAN. Only the port is scanned.
"""
import argparse
import concurrent.futures
import json
import socket
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bench_turns as bt


def probe(port, ip, timeout=0.25):
    try:
        with socket.create_connection((ip, port), timeout=timeout):
            return port
    except OSError:
        return None


def scan_ports(ip, lo, hi, workers=2048):
    ports = range(lo, hi + 1)
    with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as pool:
        found = [p for p in pool.map(lambda p: probe(p, ip), range(lo, hi + 1)) if p is not None]
    return sorted(found)


def adb(adb_path, *args, serial=None, timeout=120):
    cmd = [adb_path] + (["-s", serial] if serial else []) + list(args)
    return subprocess.run(cmd, capture_output=True, text=True, timeout=timeout, errors="replace")


def connected_adb_device(adb_path, ip):
    out = adb(adb_path, "devices")
    for line in out.stdout.splitlines():
        parts = line.split()
        if len(parts) >= 2 and parts[1] == "device" and parts[0].startswith(ip + ":"):
            return parts[0]
    return None


def connect(ip, lo, hi, adb_path=None, workers=2048):
    adb_path = adb_path or bt.find_adb()
    if not adb_path:
        raise RuntimeError("ERR_NO_ADB")
    adb(adb_path, "start-server", timeout=30)
    # Drop stale offline entries for this phone so they don't shadow the live port.
    stale = adb(adb_path, "devices", timeout=15)
    for line in stale.stdout.splitlines():
        parts = line.split()
        if len(parts) >= 2 and parts[0].startswith(ip + ":") and parts[1] == "offline":
            adb(adb_path, "disconnect", parts[0], timeout=5)
    existing = connected_adb_device(adb_path, ip)
    if existing:
        return {"serial": existing, "ip": ip, "port": int(existing.split(":")[-1]), "adb": adb_path, "cached": True}
    # Ask adb's own mDNS discovery first (fast, no port scan).
    mdns = adb(adb_path, "devices", timeout=15)
    for line in mdns.stdout.splitlines():
        parts = line.split()
        if len(parts) >= 2 and parts[1] == "device" and parts[0].startswith(ip + ":"):
            return {"serial": parts[0], "ip": ip, "port": int(parts[0].split(":")[-1]), "adb": adb_path, "cached": True}
    candidates = scan_ports(ip, lo, hi, workers)
    if not candidates:
        raise RuntimeError("ERR_NO_OPEN_PORT scanned %s:%d-%d (enable Wireless debugging on the phone)" % (ip, lo, hi))
    for port in candidates[:16]:
        try:
            res = adb(adb_path, "connect", "%s:%d" % (ip, port), timeout=3)
        except subprocess.TimeoutExpired:
            continue
        text = (res.stdout + res.stderr).lower()
        if "connected to" in text or "already connected to" in text:
            dev = connected_adb_device(adb_path, ip)
            if dev:
                return {"serial": dev, "ip": ip, "port": int(dev.split(":")[-1]), "adb": adb_path, "cached": False,
                        "scanned": len(candidates)}
    raise RuntimeError("ERR_ADB_CONNECT failed candidates=%s" % candidates[:8])


def main():
    ap = argparse.ArgumentParser(description="Auto-connect wireless ADB by scanning the rotating port on a fixed phone IP")
    ap.add_argument("--ip", default="192.168.8.6")
    ap.add_argument("--ports", default="30000-65535", help="connect port range (default 30000-65535)")
    ap.add_argument("--workers", type=int, default=2048, help="parallel TCP probes")
    ap.add_argument("--install", action="store_true", help="build :app:assembleDebug and install over Wi-Fi")
    ap.add_argument("--bench", type=int, default=0, help="run mobile bench for N turns after install")
    ap.add_argument("--ui", action="store_true", help="launch in-app dummy-finger touch driver and gate its JSON")
    args = ap.parse_args()
    lo, hi = (int(x) for x in args.ports.split("-", 1))
    info = connect(args.ip, lo, hi, workers=args.workers)
    print("ADB_CONNECTED " + json.dumps(info), flush=True)

    if args.install or args.bench > 0:
        code = bt.run_cmd(bt.gradle_cmd(":app:assembleDebug", "--offline"), ROOT, 1200,
                          ROOT / "logs" / "mobile_adb_build.log")
        if code != 0:
            print("ERR_APK_BUILD", flush=True)
            return 2
        apks = sorted((ROOT / "output/android/build/outputs/apk/debug").glob("*.apk"),
                      key=lambda p: p.stat().st_mtime, reverse=True)
        if not apks:
            print("ERR_NO_APK", flush=True)
            return 2
        res = adb(info["adb"], "install", "-r", str(apks[0]), serial=info["serial"], timeout=600)
        print("ADB_INSTALL " + res.stdout.strip() + res.stderr.strip(), flush=True)
        if "Success" not in res.stdout:
            return 2

    if args.ui:
        adb(info["adb"], "shell", "am", "force-stop", bt.ANDROID_PKG, serial=info["serial"], timeout=60)
        adb(info["adb"], "logcat", "-c", serial=info["serial"], timeout=60)
        adb(info["adb"], "shell", "am", "start", "-n", bt.ANDROID_ACTIVITY,
            "--es", "aoh2.uiAutoTest", "1", serial=info["serial"], timeout=60)
        deadline = time.time() + 60
        lines = []
        while time.time() < deadline:
            out = adb(info["adb"], "logcat", "-d", "-s", "BENCHJSON:I", serial=info["serial"], timeout=30)
            lines = [l for l in out.stdout.splitlines() if '"ev":"ui_' in l and '"ev":"ui_before_inst"' not in l and '"ev":"ui_step0_enter"' not in l]
            if any('"ev":"ui_auto_test"' in l for l in lines):
                break
            time.sleep(1.0)
        for l in lines:
            print(l.strip(), flush=True)
        if not lines or not any('"ev":"ui_auto_test","pass":true' in l for l in lines):
            print("ERR_MOBILE_UI_TEST", flush=True)
            return 1
        print("MOBILE_UI_TEST MATCH", flush=True)
        return 0

    if args.bench > 0:
        cmd = [sys.executable, str(ROOT / "scripts" / "bench_turns.py"),
               "--platform", "mobile", "--serial", info["serial"],
               "--turns", str(args.bench), "--warmup", "0", "--no-build", "--timeout-sec", "900"]
        return subprocess.run(cmd, cwd=str(ROOT)).returncode
    return 0


if __name__ == "__main__":
    sys.exit(main())
