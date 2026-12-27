#!/usr/bin/env python3
"""Zero-touch verification of AI war/peace/sea-invasion fixes.

Launches the PC game with -Daoh2.bench.enabled=1 -Daoh2.selftest=ai_fixes
(TurnBench.tryAiFixesSelftest): loads Earth14K 1440 and checks:
  * rank avoidance divisors (3x/2x/1.4x for rank diffs 1 / 2-3 / 4-8),
  * suppression roll and non-big exemption,
  * legacy AI declare-war dispatch (new system removed),
  * proxy war offer creation and proxy acceptance (sponsor stays out),
  * sea invasion mission created despite land border and zero gold,
  * poor country sea mission actually moves/regroups its army,
  * peace disband converges to the military spending target.

Usage:
  python scripts/verify_ai_fixes.py [--no-build] [--out DIR] [--timeout-sec S]

Exit codes: 0 MATCH, 1 FAIL (ERR_AI_FIXES_*), 2 setup error.
Outputs logs/runs/<ts>_ai_fixes/{run.json,summary.md,game.log,selftest.jsonl}.
"""
import argparse
import json
import shutil
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import bench_turns as bt
import local_command as lc

ROOT = Path(__file__).resolve().parent.parent
SCENARIO_TAG = bt.MAPS["Earth14K"]
EXPECTED_CHECKS = [
    ("rank_avoid_divisors", 1),
    ("rank_avoid_suppression_roll", 1),
    ("legacy_declare_war_dispatch", 1),
    ("proxy_war_offer_created", 1),
    ("proxy_war_proxy_declares_sponsor_stays_out", 1),
    ("sea_invasion_land_border_low_gold_mission", 1),
    ("sea_invasion_poor_sends_army", 1),
    ("peace_disband_to_military_target", 1),
    ("multi_attacker_survivors_kept", 1),
    ("peace_ends_war_and_cleans_war_object", 1),
    ("click_hold_window", 1),
    ("input_selection_reset_after_turn", 1),
    ("auto_peace_player_guard", 1),
    ("ai_army_spend_cap", 1),
    ("relation_cache_parity", 1),
    ("war_dead_civ_cleaned", 1),
    ("ai_alliance_union_limit_8", 1),
    ("neighborhood_threat_mobilization", 1),
    ("dynamic_peace_research_policy", 1),
    ("hover_text_desc_no_glyph_npe", 1),
    ("defensive_pact_trade_no_crash", 1),
    ("realistic_shared_enemy_relations", 1),
    ("capitulation_setting_works", 1),
    ("alliance_collective_relation_sum", 1),
    ("relations_slow_stable_multi_property", 1),
    ("ai_army_control_war_or_prep_only", 1),
    ("research_economy_driven_stances", 1),
    ("building_cost_and_levels", 1),
    ("building_catalog_research_and_brush", 1),
    ("manual_mobilization_war_guard", 1),
    ("building_count_cache_ownership_refresh", 1),
]
EXPECTED_TOTAL = sum(n for _, n in EXPECTED_CHECKS)


def source_checks(root=ROOT):
    """Static checks: the new AI declare-war system is gone and legacy is the only entry."""
    ai = root / "output/age/of/civilizations2/jakowski/lukasz/AI/AI_Playstyle/AIPlaystyle.java"
    cfg = root / "output/age/of/civilizations2/jakowski/lukasz/CFG.java"
    options = root / "output/age/of/civilizations2/jakowski/lukasz/Menus/Options/Menu_CreateNewGame_Options2.java"
    try:
        ai_text = ai.read_text(encoding="utf-8", errors="replace")
        cfg_text = cfg.read_text(encoding="utf-8", errors="replace")
        options_text = options.read_text(encoding="utf-8", errors="replace")
    except OSError as exc:
        return [{"check": "source_new_declare_war_removed", "expected": "readable sources",
                 "reality": "ERR_AI_FIXES_SOURCE_IO %s" % exc, "verdict": "FAIL"}]
    no_new_method = "public final void diplomacyActions_DeclareWar(int nCivID)" not in ai_text
    no_new_flags = ("USE_NEW_DECLARE_WAR_SYSTEM" not in cfg_text
                    and "USE_OLD_DECLARE_WAR_CHANGE_100" not in cfg_text)
    legacy_only = ("this.diplomacyActions_DeclareWar_Old(nCivID);" in ai_text
                   and "this.diplomacyActions_DeclareWar(nCivID);" not in ai_text)
    ok = no_new_method and no_new_flags and legacy_only
    rows = [{"check": "source_new_declare_war_removed",
             "expected": "no new declare-war method/flags; dispatch calls Old",
             "reality": "noNewMethod=%s noNewFlags=%s legacyOnly=%s" % (no_new_method, no_new_flags, legacy_only),
             "verdict": "MATCH" if ok else "FAIL"}]

    # New Game options: constructor text setters must target each element at most
    # once and stay in range; duplicates mean labels were shifted onto the wrong row.
    import re
    build = options_text[:options_text.index("public void actionEL")]
    element_count = len(re.findall(r"menuElements\.add\(new ", build))
    text_targets = [int(x) for x in re.findall(r"this\.getMenuElem\((\d+)\)\.setTextE", build)]
    duplicates = sorted({x for x in text_targets if text_targets.count(x) > 1})
    in_range = all(0 <= x < element_count for x in text_targets)
    no_removed_keys = ("UseNewAIWarDeclarationSystem" not in build and "OldAIWar" not in build)
    options_ok = element_count > 0 and not duplicates and in_range and no_removed_keys
    rows.append({"check": "source_new_game_options_aligned",
                 "expected": "unique in-range text targets, no removed war rows",
                 "reality": "elements=%d targets=%d duplicates=%s inRange=%s noRemovedKeys=%s"
                            % (element_count, len(text_targets), duplicates, in_range, no_removed_keys),
                 "verdict": "MATCH" if options_ok else "FAIL"})

    # Auto peace is gone and a new turn clears stale selection state.
    ai_main = root / "output/age/of/civilizations2/jakowski/lukasz/AI/AI.java"
    action = root / "output/age/of/civilizations2/jakowski/lukasz/GameAction.java"
    try:
        ai_main_text = ai_main.read_text(encoding="utf-8", errors="replace")
        action_text = action.read_text(encoding="utf-8", errors="replace")
    except OSError as exc:
        rows.append({"check": "source_auto_peace_removed_and_input_reset",
                     "expected": "readable sources",
                     "reality": "ERR_AI_FIXES_SOURCE_IO %s" % exc, "verdict": "FAIL"})
        return rows
    no_auto_peace = ("checkWarsLookingForPeace" not in ai_main_text
                     and "case WE_CAN_SIGN_PEACE" not in ai_text)
    turn_reset = "resetInputSelectionState();" in action_text and "public static void resetInputSelectionState()" in action_text
    auto_ok = no_auto_peace and turn_reset
    rows.append({"check": "source_auto_peace_removed_and_input_reset",
                 "expected": "no auto-peace generator/response; turn start resets selection",
                 "reality": "noAutoPeace=%s turnReset=%s" % (no_auto_peace, turn_reset),
                 "verdict": "MATCH" if auto_ok else "FAIL"})

    # One-step regroup routes must not be passed to addRegroupArmy after
    # removeRoute(0) (getRoute(0) would throw IndexOutOfBoundsException).
    naval = root / "output/age/of/civilizations2/jakowski/lukasz/Civilizations/CivArmy_Mission/CivArmyMission_NavalInvasion.java"
    naval_text = naval.read_text(encoding="utf-8", errors="replace")
    staging_guard = "route.getRouteSize() == 1" in ai_text and "route.getRouteSize() == 1" in naval_text
    rows.append({"check": "source_one_step_staging_guard",
                 "expected": "both staging/summon paths guard 1-step routes before addRegroupArmy",
                 "reality": "aiGuard=%s navalGuard=%s" % ("route.getRouteSize() == 1" in ai_text,
                                                           "route.getRouteSize() == 1" in naval_text),
                 "verdict": "MATCH" if staging_guard else "FAIL"})

    # AI-controlled player army must never regroup or act during peace (R13.86).
    army_gate = ("AIPlaystyle.isAiArmyControlActive(" in ai_main_text
                 and "regroupArmy_AtPeace(" not in ai_main_text)
    rows.append({"check": "source_ai_army_control_war_or_prep_only",
                 "expected": "AI.java gates player army control on isAiArmyControlActive and never calls regroupArmy_AtPeace",
                 "reality": "gate=%s noPeaceRegroup=%s" % ("AIPlaystyle.isAiArmyControlActive(" in ai_main_text,
                                                          "regroupArmy_AtPeace(" not in ai_main_text),
                 "verdict": "MATCH" if army_gate else "FAIL"})
    return rows


def evaluate(records):
    if not records:
        return {"verdict": "FAIL", "exitCode": 1, "errors": ["ERR_AI_FIXES_NO_RECORDS"], "checks": []}
    err = next((r for r in records if r.get("ev") == "error"), None)
    if err is not None:
        return {"verdict": "FAIL", "exitCode": 1,
                "errors": [str(err.get("error", "ERR_AI_FIXES_UNKNOWN"))], "checks": []}
    checks = [r for r in records if r.get("ev") == "selftest"]
    done = next((r for r in records if r.get("ev") == "done"), None)
    header = next((r for r in records if r.get("ev") == "header"), None)
    rows = []
    errors = []
    total = failed = 0
    for name, expected_count in EXPECTED_CHECKS:
        group = [c for c in checks if c.get("name") == name]
        passed = sum(1 for c in group if c.get("pass") is True)
        total += len(group)
        failed += len(group) - passed
        ok = len(group) == expected_count and passed == expected_count
        if not ok:
            errors.append("ERR_AI_FIXES_" + name.upper())
        reality = "%d/%d passed" % (passed, len(group))
        if group:
            reality += " (%s)" % "; ".join(
                "expected=%s actual=%s" % (c.get("expected", ""), c.get("actual", "")) for c in group)
        rows.append({"check": name, "expected": "%d passed" % expected_count,
                     "reality": reality, "verdict": "MATCH" if ok else "FAIL"})
    done_ok = done is not None and done.get("failed") == 0 and done.get("passed") == len(checks) and len(checks) > 0
    if done is None:
        errors.append("ERR_AI_FIXES_NO_DONE")
    elif not done_ok:
        errors.append("ERR_AI_FIXES_CHECKS_FAILED")
    if header is None or header.get("selftest") != "ai_fixes":
        errors.append("ERR_AI_FIXES_NO_HEADER")
    rows.append({"check": "selftest records complete",
                 "expected": "%d checks + header + done(failed=0)" % EXPECTED_TOTAL,
                 "reality": "checks=%d header=%s done=%s" % (len(checks), header is not None, done is not None),
                 "verdict": "MATCH" if (done_ok and header is not None and len(checks) == EXPECTED_TOTAL) else "FAIL"})
    ok_all = not errors
    return {"verdict": "MATCH" if ok_all else "FAIL", "exitCode": 0 if ok_all else 1,
            "errors": errors, "checks": rows, "passed": total - failed, "failed": failed}


def main(argv=None):
    ap = argparse.ArgumentParser(description="Zero-touch AI war/peace/sea-invasion verification.")
    ap.add_argument("--no-build", action="store_true")
    ap.add_argument("--seed", type=int, default=1337)
    ap.add_argument("--timeout-sec", type=float, default=300)
    ap.add_argument("--out", default=None)
    args = ap.parse_args(argv)

    ts = time.strftime("%Y%m%d_%H%M%S")
    outdir = Path(args.out) if args.out else ROOT / "logs" / "runs" / (ts + "_ai_fixes")
    outdir.mkdir(parents=True, exist_ok=True)
    jar = ROOT / "game.jar"
    if not args.no_build:
        code = bt.run_cmd(bt.gradle_cmd(":desktop:gameJar", "--offline"), ROOT, 900, outdir / "build.log")
        if code != 0:
            return finish(outdir, {"verdict": "FAIL", "exitCode": 2, "errors": ["ERR_AI_FIXES_BUILD_FAIL"], "checks": []})
    if not jar.is_file():
        return finish(outdir, {"verdict": "FAIL", "exitCode": 2, "errors": ["ERR_AI_FIXES_NO_JAR"], "checks": []})

    jsonl = ROOT / "logs" / "sim_turns.jsonl"
    if jsonl.is_file():
        jsonl.unlink()
    java = bt.pick_java(ROOT)
    cmd = [java, "-Xms1G", "-Xmx4G", "-Dfile.encoding=UTF-8",
           "-Daoh2.bench.enabled=1", "-Daoh2.selftest=ai_fixes",
           "-Daoh2.bench.seed=%d" % args.seed, "-Daoh2.bench.scenarioTag=%s" % SCENARIO_TAG,
           "-Daoh2.smoke=1", "-jar", str(jar)]
    game_log = outdir / "game.log"
    deadline = time.time() + args.timeout_sec
    timed_out = False
    with open(game_log, "wb") as fh:
        settings_guard = lc.snapshot_files(ROOT, ["settings/settingsAoH2DE.txt", "settings/settingsAoH2DE", "game/RankingSettings.properties"])
        proc = subprocess.Popen(cmd, cwd=str(ROOT), stdout=fh, stderr=subprocess.STDOUT)
        try:
            while time.time() < deadline:
                if jsonl.is_file():
                    text = jsonl.read_text(encoding="utf-8", errors="replace")
                    if '"ev":"done"' in text or '"ev":"error"' in text:
                        break
                if proc.poll() is not None:
                    break
                time.sleep(0.5)
            else:
                timed_out = True
        finally:
            bt.kill_tree(proc)
            lc.restore_files(ROOT, settings_guard)

    records = []
    if jsonl.is_file():
        records = bt.parse_jsonl_text(jsonl.read_text(encoding="utf-8", errors="replace"))
        shutil.copyfile(jsonl, outdir / "selftest.jsonl")
    if not records and game_log.is_file():
        records = bt.parse_benchjson_from_text(game_log.read_text(encoding="utf-8", errors="replace"))
    res = evaluate(records)
    if res["exitCode"] == 0 and timed_out:
        res.update(verdict="FAIL", exitCode=1, errors=["ERR_AI_FIXES_TIMEOUT"])
    src = source_checks()
    res["checks"] = src + res.get("checks", [])
    if any(row["verdict"] != "MATCH" for row in src):
        res.update(verdict="FAIL", exitCode=1)
        res.setdefault("errors", []).extend(["ERR_AI_FIXES_SOURCE_NEW_SYSTEM"])
    return finish(outdir, res)


def finish(outdir, res):
    payload = {
        "verdict": res["verdict"], "exitCode": res["exitCode"], "errors": res.get("errors", []),
        "checks": res.get("checks", []), "passed": res.get("passed"),
        "failed": res.get("failed"), "artifacts": {"runDir": str(outdir)},
        "command": "python scripts/verify_ai_fixes.py",
    }
    (outdir / "run.json").write_text(json.dumps(payload, indent=2), encoding="utf-8")
    lines = ["# verify_ai_fixes - %s" % outdir.name, "",
             "Verdict: %s  Exit: %d" % (payload["verdict"], payload["exitCode"]), "",
             "| check | expected | reality | verdict |", "|---|---|---|---|"]
    for c in payload["checks"]:
        lines.append("| %s | %s | %s | %s |" % (c["check"], c["expected"], c["reality"], c["verdict"]))
    if payload["errors"]:
        lines.append("")
        lines.append("errors: `%s`" % ", ".join(payload["errors"]))
    (outdir / "summary.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("# verify_ai_fixes")
    print("Verdict: %s  Exit: %d" % (payload["verdict"], payload["exitCode"]))
    if payload["errors"]:
        print("errors: " + ", ".join(payload["errors"]))
    print("summary: %s" % (outdir / "summary.md"))
    return payload["exitCode"]


if __name__ == "__main__":
    sys.exit(main())
