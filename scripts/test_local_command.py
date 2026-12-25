#!/usr/bin/env python3
"""Unit tests for scripts/local_command.py protocol handling (no game launch). Exit 0 = all pass."""
import json
import socket
import sys
import threading
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import local_command as lc


def mock_server(sock, token="secret"):
    while True:
        try:
            conn, _ = sock.accept()
        except OSError:
            return
        with conn:
            f = conn.makefile("rwb", buffering=0)
            for raw in f:
                req = json.loads(raw.decode("utf-8"))
                if req.get("token") != token:
                    resp = {"ok": False, "error": "ERR_SERVER_UNAUTHORIZED"}
                elif req["cmd"] == "ping":
                    resp = {"ok": True, "pong": True}
                elif req["cmd"] == "batch":
                    resp = {"ok": True, "executed": len(req.get("commands", []))}
                elif req["cmd"] == "status":
                    resp = {"ok": True, "turn": 42, "uiTheme": 3}
                else:
                    resp = {"ok": False, "error": "ERR_SERVER_UNKNOWN_CMD"}
                f.write((json.dumps(resp) + "\n").encode("utf-8"))


def main():
    ok = True
    srv = socket.socket()
    srv.bind(("127.0.0.1", 0))
    srv.listen(2)
    port = srv.getsockname()[1]
    t = threading.Thread(target=mock_server, args=(srv,), daemon=True)
    t.start()
    try:
        r = lc.request("127.0.0.1", port, "ping", token="secret")
        ok &= r == {"ok": True, "pong": True}
        r = lc.request("127.0.0.1", port, "ping", token="wrong")
        ok &= r.get("error") == "ERR_SERVER_UNAUTHORIZED"
        steps = [
            {"cmd": "status", "expect": "turn", "expect_value": 42},
            {"cmd": "batch", "commands": ["console info", "ui_theme 3"]},
        ]
        rows = lc.run_batch("127.0.0.1", port, steps, "secret")
        ok &= len(rows) == 2 and all(x["verdict"] == "MATCH" for x in rows)
    finally:
        srv.close()
    print("ALL PASS" if ok else "SOME FAILED")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
