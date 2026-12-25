#!/usr/bin/env python3
"""Unit tests for verify_ai_fixes.evaluate/source_checks (no game launch). Exit 0 = all pass."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import verify_ai_fixes as vf


def good_records():
    r = [{"ev": "header", "selftest": "ai_fixes"}]
    for name, count in vf.EXPECTED_CHECKS:
        for i in range(count):
            r.append({"ev": "selftest", "name": name, "pass": True, "expected": "x", "actual": "y"})
    r.append({"ev": "done", "selftest": "ai_fixes", "passed": vf.EXPECTED_TOTAL, "failed": 0})
    return r


def check(name, cond):
    print(("PASS " if cond else "FAIL ") + name)
    return bool(cond)


def main():
    ok = True
    res = vf.evaluate(good_records())
    ok &= check("good fixture -> MATCH exit 0", res["verdict"] == "MATCH" and res["exitCode"] == 0)

    recs = good_records()
    for x in recs:
        if x.get("name") == "rank_avoid_divisors" and x.get("pass"):
            x["pass"] = False
            break
    res = vf.evaluate(recs)
    ok &= check("one failed check -> FAIL exit 1",
                res["exitCode"] == 1 and any(e.startswith("ERR_AI_FIXES_") for e in res["errors"]))

    recs = good_records()[:-1]
    res = vf.evaluate(recs)
    ok &= check("missing done -> FAIL ERR_AI_FIXES_NO_DONE", "ERR_AI_FIXES_NO_DONE" in res["errors"])

    res = vf.evaluate([{"ev": "error", "error": "ERR_SELFTEST_SEED unknown"}])
    ok &= check("error record surfaces ERR code",
                res["exitCode"] == 1 and res["errors"] == ["ERR_SELFTEST_SEED unknown"])

    res = vf.evaluate([])
    ok &= check("empty records -> ERR_AI_FIXES_NO_RECORDS", res["errors"] == ["ERR_AI_FIXES_NO_RECORDS"])

    recs = [r for r in good_records() if r.get("ev") != "header"]
    res = vf.evaluate(recs)
    ok &= check("missing header -> ERR_AI_FIXES_NO_HEADER", "ERR_AI_FIXES_NO_HEADER" in res["errors"])

    recs = good_records()[:-1] + [{"ev": "done", "selftest": "ai_fixes", "passed": 7, "failed": 1}]
    res = vf.evaluate(recs)
    ok &= check("done failed=1 -> ERR_AI_FIXES_CHECKS_FAILED", "ERR_AI_FIXES_CHECKS_FAILED" in res["errors"])

    src = vf.source_checks()
    ok &= check("repo sources: new declare-war system removed",
                len(src) == 5 and src[0]["verdict"] == "MATCH")
    ok &= check("repo sources: New Game options aligned", len(src) == 5 and src[1]["verdict"] == "MATCH")
    ok &= check("repo sources: one-step staging guard", len(src) == 5 and src[3]["verdict"] == "MATCH")
    ok &= check("repo sources: auto peace removed, turn resets selection",
                len(src) == 5 and src[2]["verdict"] == "MATCH")
    ok &= check("repo sources: AI army control war/prep only",
                len(src) == 5 and src[4]["verdict"] == "MATCH")

    print("ALL PASS" if ok else "SOME FAILED")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
