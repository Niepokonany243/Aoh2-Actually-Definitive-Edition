# Expected vs Reality — latest verification (2026-12-22 session 3)

Task: fix AI overseas attacks with low money, peace-time disband to military target,
sea invasion bugs/rarity, remove the new AI war-declaration system and add rank
avoidance + proxy wars to the legacy system.

Host: Windows, JDK 17.0.11, Python 3.12.6, adb present, **no device attached**.

| # | Check | Expected | Reality (Actual) | Command | Exit | Verdict |
|---|---|---|---|---|---|---|
| 1 | AI fixes parser/source unit tests | all pass | `ALL PASS` (8 cases incl. repo source check) | `python scripts/test_verify_ai_fixes.py` | 0 | MATCH |
| 2 | Bench gate/parser unit tests | all pass | `ALL PASS` | `python scripts/test_bench_turns.py` | 0 | MATCH |
| 3 | Alliance selftest parser unit tests | all pass | `ALL PASS` | `python scripts/test_verify_alliance_call.py` | 0 | MATCH |
| 4 | PC + mobile-core build | success | `BUILD SUCCESSFUL in 13s` (incremental; full `48s` on previous edit) | `gradlew.bat :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| 5 | New AI declaration system removed | no new method/flags; dispatch calls Old | `noNewMethod=True noNewFlags=True legacyOnly=True`; `legacy_declare_war_dispatch before=0 after=1` | `python scripts/verify_ai_fixes.py --no-build` | 0 | MATCH |
| 6 | Rank avoidance divisors | diff 0–1 `/3`; 2–3 `/2`; 4–8 `/1.4`; >8 `/1`; non-big `/1`; reverse diff `/3`; relation -100 relaxed (1..3) | `d1=3.0 d2=2.0 d3=2.0 d4=1.4 d8=1.4 d9=1.0 nonBig=1.0 rev=3.0 rel=1.53`; suppression roll: `0.5 high=true, 0.2 low=false, nonBig 0.99=false` | same | 0 | MATCH |
| 7 | Proxy war offer + acceptance | offer has `proxyWar=true`, target, gold>0, gold=0 rejected; proxy at war, sponsor stays out, sponsor pays bribe | `acceptRule=true spawned=true offer=true gold=219 req=219`; `proxyAtWar=true sponsorAtWar=false paid=219/219` | same | 0 | MATCH |
| 8 | Sea invasion: land border + zero gold | mission created despite land war and 0 gold; mission moves/regroups army | `landBorders=1 gold=0 missions=1 moveUnits=1 regroup=1` (both checks) | same | 0 | MATCH |
| 9 | Peace disband to military target | over-target peace army disbands to <= target units/upkeep, not wiped, idempotent | `before=4500 after=371 targetUnits=1000 aboveBefore=true stillAbove=false idempotent=true upkeep=143/143 budget=1425` | same | 0 | MATCH |
| 10 | Alliance call-to-arms regression (8 checks) | all members × 5 attackers, dedupe, join-war propagation, grid parity 200/200 | 8/8 MATCH | `python scripts/verify_alliance_call.py --no-build --timeout-sec 300` | 0 | MATCH |
| 11 | PC benchmark gate vs baseline | MATCH, wall p50 ≤ 1500 ms, ratio ≤ 1.25, anti-cheat A1–A5 | `MATCH`; wall p50 **569 ms**, p95 710 ms, sim p50 120 ms, moveGroups 339, warsMedian 2101, ratio **1.11**, A1–A5 true | `python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --budget-ms-per-turn 1500 --no-build --timeout-sec 600` | 0 | MATCH |
| 12 | Cross-module logs after new selftest/bench | no exceptions/ERR in game logs | no `Exception`/`ERROR`/`FATAL` matches in run logs | `Select-String game.log` on runs `194445/194511/194537` | — | MATCH |
| 13 | Mobile lane without device | `SKIP:TERMUX` exit 3 + desktop command | `SKIP:TERMUX`, exit 3 | `python scripts/bench_turns.py --platform mobile --turns 1 --warmup 0 --no-build` | 3 | SKIP:TERMUX |
| 14 | Mobile on-device bench / APK rebuild | p50 on Android / APK compiles | not run: no device attached; APK not rebuilt (shared source compiled in `:mobile-core`) | `python scripts/bench_turns.py --platform mobile --emulator` | — | SKIP:TERMUX / PARTIAL |
| 15 | GUI click E2E, save/load smoke | baseline smoke pack | not run this session (no GUI interaction) | — | — | PARTIAL |

## What changed (minimal diff)

- **New AI declaration removed:** deleted `AIPlaystyle.diplomacyActions_DeclareWar(int)` (new system) and its unused helpers; `diplomacyActions` / `diplomacyActions_diplomacyActions_DeclareWar` call `diplomacyActions_DeclareWar_Old` only; removed `USE_NEW_DECLARE_WAR_SYSTEM` / `USE_OLD_DECLARE_WAR_CHANGE_100` from `CFG`, save/copy, new-game resets, console toggle, New Game options rows (renumbered cases/rows) and stats display. Old saves keep loading (fixed `serialVersionUID = 0L` ignores removed fields).
- **Rank avoidance in legacy declaration:** `GV_AI_DeclareWar` fields + `AIPlaystyle.rankProximityDivisor` / `rankWarChanceDivisor` / `isRankWarSuppressed`; big countries (`rankPos <= 10`) divide direct-war probability by 3 (`diff 0–1`), 2 (`2–3`), 1.4 (`4–8`); relations -50..-100 erode up to 75%; suppressed checks add 20 extra retry turns; old path logs `RANK_AVOID`.
- **Proxy wars:** `TradeRequest_List.proxyWar` flag; `AIPlaystyle.trySpawnProxyWar` (picks independent proxy preferring target neighbour/hostile rival, sends gold offer) and `willAcceptProxyWarOffer`; wired into `respondToMessages` (TRADE_REQUEST) and `tradeDealAI_ResponseInfo`; on accept proxy declares war on target, sponsor pays gold and stays out.
- **Sea invasions:** `moveAtWar` resolves sea missions before land orders; removed `bordersWithEnemy != 0` / `== 0` blocks in new and old sea routines; `hasExistingOrBuildablePort` + source filter prefers existing port provinces; sea scoring no longer ignores low gold (`n7 = max(0,gold)/cost`); `CivArmyMission_NavalInvasion` (new+old) skips enemy-army recruit waits and sends the existing army when the civ cannot afford recruits; land-war mission share capped (new 45–60%, old 35–50%).
- **Peace disband:** fixed `GameAction.disbandArmy` own-province guard (`provinceOwnerCivID != nCivID && puppetOfCiv == provinceOwner`) which blocked all independent AI disbanding in its own provinces; `updateMilitarySpending` reflects linear base upkeep at peace for `iMilitaryUpkeep_PERC`; `getPeaceTargetUnits` + `isPeaceArmyAboveDisbandTarget` check both upkeep and target units consistently; `armyOverBudget_Disband_ForcedPeace` removes minimal units by actual upkeep delta (binary search per province) until upkeep <= target and units <= target, no overshoot, idempotent.
- **Harness:** `TurnBench` selftest `-Daoh2.selftest=ai_fixes`; `scripts/verify_ai_fixes.py`; `scripts/test_verify_ai_fixes.py`; `modsExamples/gameValues_AllFiles/gvAiDeclareWar.json` updated with new tunables.

## Rules & Git state

- `AI_RULES.md` §13 rules R13.20–R13.24 added; `RULES_CHANGELOG.jsonl` ledger entries appended.
- Docs updated: `docs/ENV_CAPS.md` (verification commands), `scripts/README.md` (`verify_ai_fixes.py`), `docs/LAST_RUN.md` (this report).
- `settings/settingsAoH2DE.txt` untouched; run artifacts under gitignored `logs/`; `game.jar` remains untracked build output (not committed).
- Known unverified neighbors: GUI click E2E (`scripts/verify_army_click.py`), save/load round-trip, APK rebuild/on-device bench (no adb device) — marked PARTIAL / SKIP:TERMUX above.
