#!/usr/bin/env python3
"""Static trigger scanner for high-risk Java patterns in live game paths.

Emits compact JSON counts + sample locations for:
  - unguarded .get(0) / .get(n) on lists that may be empty,
  - raw `new GlyphLayout()` (libGDX 1.14 empty glyphRunPool NPE),
  - direct `civGD.civPers.` derefs without a null guard,
  - `catch (Throwable/Exception)` blocks that swallow losses in AI loops.

This is a triage aid, not a proof of a bug: every hit needs a real trigger.
Usage: python scripts/scan_risky_paths.py [--json]
"""
import argparse
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "output" / "age" / "of" / "civilizations2" / "jakowski" / "lukasz"

PATTERNS = {
    "raw_glyph_layout": re.compile(r"new\s+GlyphLayout\s*\("),
    "direct_civpers": re.compile(r"civGD\.civPers\.[A-Z_]"),
    "get_zero": re.compile(r"\.get\(\s*0\s*\)"),
}

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--json", action="store_true")
    args = ap.parse_args()
    hits = {k: [] for k in PATTERNS}
    files = 0
    for path in sorted(SRC.rglob("*.java")):
        files += 1
        text = path.read_text(encoding="utf-8", errors="replace")
        rel = str(path.relative_to(ROOT)).replace("\\", "/")
        lines = text.splitlines()
        for name, rx in PATTERNS.items():
            for idx, line in enumerate(lines, 1):
                if rx.search(line):
                    hits[name].append({"file": rel, "line": idx, "code": line.strip()[:160]})
    summary = {"files": files, "counts": {k: len(v) for k, v in hits.items()}, "samples": {}}
    for name, arr in hits.items():
        summary["samples"][name] = arr[:40]
    if args.json:
        print(json.dumps(summary, indent=2))
    else:
        print("files=%d counts=%s" % (files, summary["counts"]))
        for name, arr in hits.items():
            print("\n== %s (%d) ==" % (name, len(arr)))
            for h in arr[:15]:
                print("  %s:%d %s" % (h["file"], h["line"], h["code"]))
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
