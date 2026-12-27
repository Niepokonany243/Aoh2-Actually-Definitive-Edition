#!/usr/bin/env python3
"""Client + scripted batch runner for the game's opt-in local command server.

Game side: -Daoh2.server.enabled=1 [-Daoh2.server.port=8765]
           [-Daoh2.server.lan=1 -Daoh2.server.token=SECRET]  (LAN requires token)
Protocol: newline-delimited JSON requests/responses over TCP.

Usage:
  python scripts/local_command.py ping
  python scripts/local_command.py status
  python scripts/local_command.py console "info"
  python scripts/local_command.py batch scripts/examples/ui_theme_smoke.json
"""
import argparse
import json
import socket
import sys
import time
from pathlib import Path


def snapshot_files(root, rel_paths):
    """R14.32 test isolation: capture exact bytes of mutable user settings files."""
    snap = {}
    for rel in rel_paths:
        fp = Path(root) / rel
        snap[rel] = fp.read_bytes() if fp.exists() else None
    return snap


def restore_files(root, snap):
    """Restore snapshot files; returns True when every guarded file matches its snapshot."""
    ok = True
    for rel, data in (snap or {}).items():
        fp = Path(root) / rel
        try:
            if data is None:
                if fp.exists():
                    fp.unlink()
                current = None
            else:
                current = fp.read_bytes() if fp.exists() else None
                if current != data:
                    fp.write_bytes(data)
                    current = fp.read_bytes()
            if current != data:
                ok = False
        except Exception:
            ok = False
    return ok


def send_one(conn, payload):
    conn.sendall((json.dumps(payload, ensure_ascii=False) + "\n").encode("utf-8"))
    buf = b""
    while b"\n" not in buf:
        chunk = conn.recv(65536)
        if not chunk:
            raise RuntimeError("ERR_LOCAL_SERVER_CLOSED")
        buf += chunk
    line = buf.split(b"\n", 1)[0].decode("utf-8", errors="replace")
    return json.loads(line)


def connect(host, port, timeout=20.0):
    s = socket.create_connection((host, port), timeout=timeout)
    s.settimeout(timeout)
    return s


def request(host, port, cmd, arg="", token="", extra=None, timeout=20.0):
    payload = {"cmd": cmd, "arg": arg, "token": token}
    if extra:
        payload.update(extra)
    with connect(host, port, timeout) as conn:
        return send_one(conn, payload)


def run_batch(host, port, steps, token="", timeout=20.0, fatal=True):
    """Run a list of step dicts over ONE persistent connection (low latency)."""
    results = []
    with connect(host, port, timeout) as conn:
        for idx, step in enumerate(steps):
            payload = {
                "cmd": step.get("cmd", "console"),
                "arg": step.get("arg", ""),
                "token": step.get("token", token),
            }
            if "commands" in step:
                payload["commands"] = step["commands"]
            resp = send_one(conn, payload)
            expect = step.get("expect", "ok")
            ok = resp.get("ok") is True
            if expect == "error":
                ok = resp.get("ok") is False
            elif expect != "ok":
                ok = str(resp.get(expect)) == str(step.get("expect_value"))
            row = {"step": idx, "cmd": payload["cmd"], "expect": expect,
                   "response": resp, "verdict": "MATCH" if ok else "FAIL"}
            results.append(row)
            if not ok and fatal:
                break
            delay = step.get("delay_ms", 0)
            if delay > 0:
                time.sleep(delay / 1000.0)
    return results


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--port", type=int, default=8765)
    ap.add_argument("--token", default="")
    ap.add_argument("--timeout", type=float, default=20.0)
    ap.add_argument("--no-fatal", action="store_true")
    ap.add_argument("action")
    ap.add_argument("payload", nargs="*")
    args = ap.parse_args()

    if args.action == "batch":
        spec = json.loads(Path(args.payload[0]).read_text(encoding="utf-8"))
        steps = spec["steps"] if isinstance(spec, dict) else spec
        rows = run_batch(args.host, args.port, steps, args.token, args.timeout, not args.no_fatal)
        for r in rows:
            print(json.dumps(r, ensure_ascii=False))
        bad = [r for r in rows if r["verdict"] == "FAIL"]
        return 0 if not bad and len(rows) == len(steps) else 1
    resp = request(args.host, args.port, args.action, " ".join(args.payload), args.token, timeout=args.timeout)
    print(json.dumps(resp, ensure_ascii=False))
    return 0 if resp.get("ok") is True else 1


if __name__ == "__main__":
    sys.exit(main())
