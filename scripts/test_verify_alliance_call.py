#!/usr/bin/env python3
"""Unit tests for verify_alliance_call.evaluate (no game launch). Exit 0 = all pass."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import verify_alliance_call as va


def good_records():
    r = [{"ev": "header", "selftest": "alliance"}]
    for name, count in va.EXPECTED_CHECKS:
        for i in range(count):
            r.append({"ev": "selftest", "name": name, "pass": True, "expected": "x", "actual": "y"})
    r.append({"ev": "done", "selftest": "alliance", "passed": va.EXPECTED_TOTAL, "failed": 0})
    return r


def check(name, cond):
    print(("PASS " if cond else "FAIL ") + name)
    return bool(cond)


def main():
    ok = True
    res = va.evaluate(good_records())
    ok &= check("good fixture -> MATCH exit 0", res["verdict"] == "MATCH" and res["exitCode"] == 0)

    recs = good_records()
    for x in recs:
        if x.get("name") == "defence_5_attackers_all_members_called" and x.get("pass"):
            x["pass"] = False
            break
    res = va.evaluate(recs)
    ok &= check("one failed member check -> FAIL exit 1", res["exitCode"] == 1 and any(e.startswith("ERR_ALLIANCE_") for e in res["errors"]))

    recs = good_records()[:-1]  # drop done
    res = va.evaluate(recs)
    ok &= check("missing done -> FAIL ERR_ALLIANCE_NO_DONE", "ERR_ALLIANCE_NO_DONE" in res["errors"])

    res = va.evaluate([{"ev": "error", "error": "ERR_SELFTEST_SEED unknown"}])
    ok &= check("error record surfaces ERR code", res["exitCode"] == 1 and res["errors"] == ["ERR_SELFTEST_SEED unknown"])

    res = va.evaluate([])
    ok &= check("empty records -> ERR_ALLIANCE_NO_RECORDS", res["errors"] == ["ERR_ALLIANCE_NO_RECORDS"])

    recs = [r for r in good_records() if r.get("ev") != "header"]
    res = va.evaluate(recs)
    ok &= check("missing header -> ERR_ALLIANCE_NO_HEADER", "ERR_ALLIANCE_NO_HEADER" in res["errors"])

    print("ALL PASS" if ok else "SOME FAILED")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
