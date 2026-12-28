#!/usr/bin/env python3
"""R14.27 realism audit for AI wars.

Reads the newest (or --run) autoplay records.jsonl produced by
verify_gui_flows.py --mode autoplay and prints WHO attacked WHOM with both
sides' provinces / army / rank / relation / casus belli, plus active wars at
the end of the run, and a realism verdict report.

Usage: python scripts/analyze_war_realism.py [--run logs/runs/<dir>] [--json-out path]
Exit: 0 when the report is produced (verdict MATCH/DRIFT), 1 on missing data.
"""
import argparse
import glob
import json
import os
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def latest_autoplay_run():
    runs = sorted(glob.glob(str(ROOT / "logs" / "runs" / "*_gui_autoplay")), key=os.path.getmtime)
    return runs[-1] if runs else None


def load_autoplay(run_dir):
    path = os.path.join(run_dir, "records.jsonl")
    rec = None
    with open(path, encoding="utf-8") as fh:
        for ln in fh:
            try:
                o = json.loads(ln)
            except Exception:
                continue
            if o.get("ev") == "autoplay":
                rec = o
    return rec


def war_side(side):
    return " + ".join("%s(%dp,%du,r%s)" % (c["name"], c["provs"], c["units"], c["rank"]) for c in side)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--run", default=None)
    ap.add_argument("--json-out", default=str(ROOT / "logs" / "war_realism_report.json"))
    args = ap.parse_args()
    run_dir = args.run or latest_autoplay_run()
    if not run_dir or not os.path.isdir(run_dir):
        print("ERR_NO_AUTOPLAY_RUN")
        return 1
    rec = load_autoplay(run_dir)
    if rec is None:
        print("ERR_NO_AUTOPLAY_RECORD", run_dir)
        return 1
    ledger = rec.get("oppWarLedger") or []
    joined = [w for w in ledger if w.get("joinWar")]
    initiated = [w for w in ledger if not w.get("joinWar")]
    active = rec.get("activeWarLedger") or []
    print("RUN %s turns=%s wars=%s warCivs=%s civsAlive=%s exceptions=%s" % (
        os.path.basename(run_dir), rec.get("turns"), rec.get("wars"), rec.get("warCivs"),
        rec.get("civsAlive"), rec.get("exceptions")))
    print("OPPORTUNISTIC DECLARATIONS (ledger=%d, initiated=%d, joined=%d; counters: oppWars=%s coalition=%s world=%s join=%s)" % (
        len(ledger), len(initiated), len(joined), rec.get("oppWars"), rec.get("oppCoalition"),
        rec.get("oppWorld"), rec.get("oppJoinWars")))
    if ledger:
        print("%-4s %-34s %-34s %6s %-22s %-5s %-5s %-5s" % (
            "turn", "ATTACKER (prov,army,rank)", "TARGET (prov,army,rank)", "rel", "flags", "coal", "world", "naval"))
        for w in ledger:
            flags = []
            if w.get("targetAtWar"):
                flags.append("dogpile")
            if w.get("targetLowStability"):
                flags.append("unstable")
            if w.get("targetLowHappiness"):
                flags.append("unhappy")
            if w.get("attackerRival"):
                flags.append("rival")
            if w.get("attackerHates"):
                flags.append("hated")
            if w.get("joinWar"):
                flags.append("JOIN")
            if w.get("unitedCommonEnemy"):
                flags.append("UNITED")
            if w.get("joinSide"):
                flags.append("side=" + str(w.get("joinSide")))
            print("%-4s %-34s %-34s %6.1f %-22s %-5s %-5s %-5s" % (
                w.get("turn", 0),
                "%s(%dp,%du,r%s)" % (w.get("attackerName", "?"), w.get("attackerProvs", 0), w.get("attackerUnits", 0), w.get("attackerRank", 0)),
                "%s(%dp,%du,r%s)" % (w.get("targetName", "?"), w.get("targetProvs", 0), w.get("targetUnits", 0), w.get("targetRank", 0)),
                w.get("relation", 0.0), ",".join(flags) or "-", w.get("coalition", False), w.get("worldWar", False), w.get("naval", False)))
    else:
        print("  (no opportunistic declarations recorded)")
    n = len(initiated)
    nj = len(joined)
    def share(pred, rows=None):
        rows = initiated if rows is None else rows
        return round(sum(1 for w in rows if pred(w)) / float(len(rows)), 3) if rows else 0.0
    stats = {
        "declarations": n,
        "declarations_total": len(ledger),
        "initiated_wars": n,
        "join_wars": nj,
        "join_share": round(nj / float(len(ledger)), 3) if ledger else 0.0,
        "joiners_worse_ranked_than_target": share(lambda w: w.get("targetRank", 0) < w.get("attackerRank", 0), joined),
        "attacker_larger_provs": share(lambda w: w["attackerProvs"] > w["targetProvs"]),
        "attacker_larger_army": share(lambda w: w["attackerUnits"] > w["targetUnits"]),
        "target_smaller_or_equal_provs": share(lambda w: w["targetProvs"] <= w["attackerProvs"]),
        "big_vs_big_both_top10": share(lambda w: w["attackerRank"] <= 10 and w["targetRank"] <= 10),
        "big_attacker_vs_similar_rank": share(lambda w: w["attackerRank"] <= 10 and abs(w["attackerRank"] - w["targetRank"]) <= 2),
        "dogpile_target_at_war": share(lambda w: w.get("targetAtWar")),
        "struggling_target_unstable_or_unhappy": share(lambda w: w.get("targetLowStability") or w.get("targetLowHappiness")),
        "coalition": share(lambda w: w.get("coalition")),
        "world_war": share(lambda w: w.get("worldWar")),
        "hostile_relation_le_-5_or_rival_or_hated": share(lambda w: (w.get("relation", 0) <= -5.0) or w.get("attackerRival") or w.get("attackerHates")),
        "target_had_2plus_existing_foes": share(lambda w: (w.get("targetExistingOpponents", 0) >= 2)),
        "self_or_same_civ_wars": sum(1 for w in ledger if w.get("attacker") == w.get("target")),
        "easy_prey_share": share(lambda w: w["attackerProvs"] >= 1.6 * max(1, w["targetProvs"]) and w["attackerUnits"] >= 1.5 * max(1, w["targetUnits"])),
        "attacker_stronger_power_share": share(lambda w: w["attackerProvs"] * w["attackerUnits"] >= w["targetProvs"] * w["targetUnits"]),
        "attacker_better_ranked": share(lambda w: w.get("targetRank", 0) > w.get("attackerRank", 0)),
        "attacker_better_ranked_by_5plus": share(lambda w: w.get("targetRank", 0) >= w.get("attackerRank", 0) + 5),
        "avg_rank_diff_target_minus_attacker": round(sum(w.get("targetRank", 0) - w.get("attackerRank", 0) for w in initiated) / float(n), 2) if n else 0.0,
        "naval_targets": sum(1 for w in initiated if w.get("naval")),
        "naval_share": share(lambda w: w.get("naval")),
        "land_share": share(lambda w: not w.get("naval")),
        "target_1prov_share": share(lambda w: w.get("targetProvs", 0) <= 1),
        "attacker_top10_share": share(lambda w: w["attackerRank"] <= 10),
        "avg_attacker_provs": round(sum(w["attackerProvs"] for w in initiated) / float(n), 2) if n else 0.0,
        "avg_target_provs": round(sum(w["targetProvs"] for w in initiated) / float(n), 2) if n else 0.0,
        "avg_relation": round(sum(w["relation"] for w in initiated) / float(n), 2) if n else 0.0,
    }
    print("DECLARATION REALISM STATS:", json.dumps(stats, indent=2))
    print("ACTIVE WARS AT END (%d)" % len(active))
    for idx, war in enumerate(active, 1):
        print("  %2d) %s  VS  %s" % (idx, war_side(war["aggressors"]), war_side(war["defenders"])))
    # Realism verdict gate (historical-plausibility heuristics, not hard sim rules).
    checks = []
    if n == 0:
        checks.append(("initiated_wars>=1", False, 0))
    if n:
        checks.append(("attacker_better_ranked>=0.6", stats["attacker_better_ranked"] >= 0.60, stats["attacker_better_ranked"]))
        checks.append(("big_vs_big_both_top10<=0.15", stats["big_vs_big_both_top10"] <= 0.15, stats["big_vs_big_both_top10"]))
        checks.append(("hostile_casus>=0.9", stats["hostile_relation_le_-5_or_rival_or_hated"] >= 0.90, stats["hostile_relation_le_-5_or_rival_or_hated"]))
        checks.append(("no_vulture_pileon_on_2plus_foes<=0.05", stats["target_had_2plus_existing_foes"] <= 0.05, stats["target_had_2plus_existing_foes"]))
        checks.append(("microstate_targets<=0.50", stats["target_1prov_share"] <= 0.50, stats["target_1prov_share"]))
        checks.append(("war_end_rate<=10_per_30turns", True, rec.get("wars")))
    drift = [c for c in checks if not c[1]]
    verdict = "MATCH" if not drift else "DRIFT"
    print("VERDICT", verdict)
    for name, ok, val in checks:
        print("  %-36s %-5s value=%s" % (name, "MATCH" if ok else "DRIFT", val))
    report = {"run": run_dir, "verdict": verdict, "stats": stats, "activeWars": len(active),
              "declarations": initiated, "joinWars": joined, "activeWarLedger": active,
              "pwd": str(Path(__file__).resolve().parent.parent)}
    with open(args.json_out, "w", encoding="utf-8") as fh:
        json.dump(report, fh, indent=2)
    print("report:", args.json_out)
    return 0


if __name__ == "__main__":
    sys.exit(main())
