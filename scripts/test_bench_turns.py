#!/usr/bin/env python3
"""Unit tests for bench_turns gates (no game launch). Exit 0 = all pass."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import bench_turns as bt


def good_records(warmup=1, timed=3, sim=500, wall=700):
    recs = [{"ev": "header", "seed": 1337, "provinces": 13892, "civsAlive0": 900, "wars0": 3000}]
    tid = 1
    for i in range(warmup + timed):
        recs.append({"ev": "turn", "turn": i + 1, "turnId": tid, "warmup": i < warmup,
                     "wallMs": wall, "simMs": sim, "phases": {"Actions.turnOrders": 300},
                     "battles": 0, "moveGroups": 1200, "wars": 2900, "civsAlive": 890 - i, "armiesMoving": 3})
        tid += 1
    recs.append({"ev": "done", "turns": warmup + timed})
    return recs


def check(name, cond):
    print(("PASS " if cond else "FAIL ") + name)
    return bool(cond)


def main():
    ok = True
    # happy path, capture baseline mode
    r = bt.evaluate(good_records(), warmup=1, timed=3, capture_baseline=True)
    ok &= check("good run -> BASELINE_CAPTURED exit0", r["verdict"] == "BASELINE_CAPTURED" and r["exitCode"] == 0)

    # fake turns: no move groups executed -> FAIL, never a pass
    recs = good_records()
    for rcd in recs:
        if rcd.get("ev") == "turn":
            rcd["moveGroups"] = 0
            rcd["armiesMoving"] = 0
    r = bt.evaluate(recs, warmup=1, timed=3, capture_baseline=True)
    ok &= check("zero battles -> FAIL ERR_BENCH_FAKE_TURNS", r["exitCode"] == 1 and r["errors"][0].startswith("ERR_BENCH_FAKE_TURNS"))

    # missing turn -> FAIL
    recs = good_records()[:-2] + [good_records()[-1]]  # drop one turn, keep done
    r = bt.evaluate(recs, warmup=1, timed=3, capture_baseline=True)
    ok &= check("missing turn -> FAIL", r["exitCode"] == 1)

    # budget gate (wallMs p50)
    r = bt.evaluate(good_records(wall=900), warmup=1, timed=3, budget_ms=800)
    ok &= check("wall p50 over budget -> FAIL ERR_BENCH_BUDGET", r["exitCode"] == 1 and "ERR_BENCH_BUDGET:p50" in r["errors"])

    # regression vs baseline on wallMs: +18% tol15 -> DRIFT, +40% -> FAIL
    base = {"stats": {"wallMs": {"median": 700.0}}}
    r = bt.evaluate(good_records(wall=826), warmup=1, timed=3, baseline=base, regression_tol=0.15)
    ok &= check("+18% vs baseline -> DRIFT exit1", r["verdict"] == "DRIFT" and r["exitCode"] == 1)
    r = bt.evaluate(good_records(wall=980), warmup=1, timed=3, baseline=base, regression_tol=0.15)
    ok &= check("+40% vs baseline -> FAIL exit1", r["verdict"] == "FAIL" and r["exitCode"] == 1)
    r = bt.evaluate(good_records(wall=714), warmup=1, timed=3, baseline=base, regression_tol=0.15)
    ok &= check("+2% vs baseline -> MATCH exit0", r["verdict"] == "MATCH" and r["exitCode"] == 0)

    # baseline comparability: config must match exactly
    base_cfg = {"platform": "pc", "map": "Earth14K", "seed": 1337, "turns": 5, "warmup": 2}
    ok &= check("baseline config match", bt.baseline_matches(base_cfg, platform="pc", map_name="Earth14K", seed=1337, turns=5, warmup=2))
    ok &= check("baseline turns mismatch rejected", not bt.baseline_matches(base_cfg, platform="pc", map_name="Earth14K", seed=1337, turns=10, warmup=2))
    ok &= check("baseline warmup mismatch rejected", not bt.baseline_matches(base_cfg, platform="pc", map_name="Earth14K", seed=1337, turns=5, warmup=3))
    ok &= check("baseline seed mismatch rejected", not bt.baseline_matches(base_cfg, platform="pc", map_name="Earth14K", seed=7, turns=5, warmup=2))
    ok &= check("baseline platform mismatch rejected", not bt.baseline_matches(base_cfg, platform="mobile", map_name="Earth14K", seed=1337, turns=5, warmup=2))

    # seed error record -> FAIL ERR_BENCH_SEED
    r = bt.evaluate([{"ev": "error", "error": "ERR_BENCH_SEED x"}], warmup=1, timed=3)
    ok &= check("error record -> FAIL ERR_BENCH_SEED", r["exitCode"] == 1 and r["errors"] == ["ERR_BENCH_SEED"])

    # parsers
    txt = 'noise BENCHJSON {"ev":"turn","turn":1}\n{"ev":"done"}\nnot json\n'
    ok &= check("logcat BENCHJSON parse", len(bt.parse_benchjson_from_text(txt)) == 1)
    ok &= check("jsonl parse", len(bt.parse_jsonl_text('{"ev":"header"}\nbad\n{"ev":"done"}\n')) == 2)
    s = bt.stats_of([100, 200, 300, 400])
    ok &= check("stats median/p95", s["median"] == 250.0 and s["p95"] > 300)

    print("ALL PASS" if ok else "SOME FAILED")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
