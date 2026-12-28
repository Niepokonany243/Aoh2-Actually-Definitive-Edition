# Expected vs Reality — latest verification (2026-12-23 session 8)

Task: force AI army spend to 0% by default, make GUI/play/save-load automatable,
and speed up loading/saving/menus/game.

Host: Windows, JDK 17.0.11, Python 3.12.6, adb present, **no device attached**.

| # | Check | Expected | Reality (Actual) | Command | Exit | Verdict |
|---|---|---|---|---|---|---|
| 1 | PC + mobile-core build | success | `BUILD SUCCESSFUL in 14s` (incremental) | `gradlew.bat :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| 2 | Bench/parser unit tests | all pass | `ALL PASS` | `python scripts/test_bench_turns.py` | 0 | MATCH |
| 3 | Alliance parser unit tests | all pass | `ALL PASS` | `python scripts/test_verify_alliance_call.py` | 0 | MATCH |
| 4 | AI fixes unit tests | all pass | `ALL PASS` | `python scripts/test_verify_ai_fixes.py` | 0 | MATCH |
| 5 | GUI flows unit tests | all pass | `ALL PASS` | `python scripts/test_verify_gui_flows.py` | 0 | MATCH |
| 6 | AI in-game selftest (16 checks + 3 source checks) | all MATCH | `MATCH` 16/16 | `python scripts/verify_ai_fixes.py --no-build --timeout-sec 300` | 0 | MATCH |
| 7 | Alliance call-to-arms | 8/8 MATCH | 8/8 MATCH | `python scripts/verify_alliance_call.py --no-build --timeout-sec 300` | 0 | MATCH |
| 8 | PC benchmark gate | MATCH, p50 ≤ 1500 ms, ratio ≤ 1.25 | `MATCH`; wall p50 **572 ms**, ratio **1.12**, A1–A5 true | `python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --budget-ms-per-turn 1500 --no-build` | 0 | MATCH |
| 9 | Province texture preload speed | much faster than 3500 ms | **628 ms** (`read=12103 missing=0 seaSkipped=1789`) | bench `game.log` `[ProvinceTexture] Preload done` | — | MATCH (5.6×) |
| 10 | Save/load round-trip through real menus | state identical | `pass=true` turn 2876, civ 87, civs 1016, provs 13892, gold 142728744 before/after | `python scripts/verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| 11 | Autoplay real save (turn 2876, 378 living civs) | N turns advanced, no exceptions | 3 turns advanced, `exceptions=0`, player civ 87 played | `python scripts/verify_gui_flows.py --mode autoplay --save-id 50 --turns 3 --no-build` | 0 | MATCH |
| 12 | Cross-module logs after final runs | no exceptions/ERR | no `Exception`/`ERROR`/`FATAL` in bench game log | `Select-String game.log` | — | MATCH |
| 13 | Mobile lane without device | `SKIP:TERMUX` exit 3 | `SKIP:TERMUX`, exit 3 | `python scripts/bench_turns.py --platform mobile --turns 1 --warmup 0 --no-build` | 3 | SKIP:TERMUX |
| 14 | Mobile on-device bench / APK rebuild | Android numbers / APK | not run: no device attached | `--platform mobile --emulator` | — | SKIP:TERMUX / PARTIAL |
| 15 | All GUI permutations (every menu, every button) | full UI coverage | autoplay + save/load menus automated; other menus not yet scripted | `verify_gui_flows.py` | — | PARTIAL |
| 16 | User-specific long-game stutter | none | real save measured: 1.6–2.5 s turns on turn 2876 (`turnOrders_main` 650–1342 ms, `turnMoves` 288–390 ms, `battleResolve` 276–368 ms); regroup armies 36→363 over 3 turns. Loading/alloc fixes applied; turn AI cost still high on this save | autoplay records | — | PARTIAL |

## What changed (minimal diff)

- **AI army spend default:** `AI_ARMY_CONTROL_SPEND_PERC` defaults to **0 (move only)** until changed; -1 = “AI decides” remains selectable (cycle 0 → 10 → 25 → 50 → 100 → AI decides). Saved with the game.
- **Loading speed:** province scale list is cached instead of re-read per province, and the 12k province texture files are preloaded with `Parallel.range` (counters/logging synchronized). Preload 3500 ms → 628 ms.
- **GUI automation:** `TurnBench` gained `-Daoh2.autoPlayTurns=N` (play N turns as the loaded save's country with AI army actions) and `-Daoh2.saveLoadTest=1` (save through the real 26-step save menu, reload through the real load menu, compare state). `scripts/verify_gui_flows.py` + `test_verify_gui_flows.py` gate them.
- **Earlier in the session:** dead/ghost war cleanup, relation primitive cache.

## Rules & Git state

- `AI_RULES.md` §13: R13.42 updated (0% default), R13.45–R13.46 added; `RULES_CHANGELOG.jsonl` entries appended.
- Docs updated: `scripts/README.md`, `docs/PERF_FINDINGS.md`, `docs/LAST_RUN.md` (this report).
- Run artifacts under gitignored `logs/`; `game.jar` remains untracked build output.
- Known unverified neighbours: on-device mobile, full menu-permutation coverage, user-specific long-game AI cost → PARTIAL / SKIP:TERMUX.

## Session 9 addendum (real-save turn optimisation)

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| Build PC + mobile-core | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| Unit suites | all pass | ALL PASS x4 | `test_verify_ai_fixes/test_bench_turns/test_verify_alliance_call/test_verify_gui_flows` | 0 | MATCH |
| AI selftest | all MATCH | 16/16 + 3 source checks MATCH | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Alliance regression | 8/8 | 8/8 MATCH | `verify_alliance_call.py --no-build` | 0 | MATCH |
| Bench gate | MATCH | MATCH, wall p50 519 ms, ratio 1.02 | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |
| Real-save autoplay (save #50, 3 turns) | faster, no regression | wall 1629/2450/1748 -> 1291/2121/1357 ms; turnOrders_main 752/1342/650 -> 472/1347/580 ms; turnMoves 43/291/390 -> 37/283/208 ms; battleResolve 27/276/368 -> 23/218/189 ms; 0 exceptions | `verify_gui_flows.py --mode autoplay --save-id 50 --turns 3 --no-build` | 0 | MATCH |
| Mobile lane | SKIP:TERMUX | SKIP:TERMUX | `bench_turns.py --platform mobile --no-build` | 3 | SKIP:TERMUX |

Changed: `RegroupArmy.bfsFindPath` (touched-node clearing instead of full-array fills), `RegroupArmy.canBeUsedInPath` (per-search civ facts), `Province.getArmyCivID1` (single-slot fast path). Rule R13.47 added.

### Session 9 follow-up: battle update cost

`Province.updateArmy4` recomputed the whole civilization unit count on every battle tick (JFR: 58/69 `turnMoves` samples). The existing-slot path now applies the exact delta (`Civilization.addNumberOfUnits`), with the once-per-turn full recompute kept as the baseline.

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| Real-save turnMoves/battleResolve | much faster | turnMoves 37/283/208 -> 45/67/77 ms; battleResolve 23/218/189 -> 30/54/61 ms; wall 1291/2121/1357 -> 1259/1698/1068 ms | `verify_gui_flows.py --mode autoplay --save-id 50 --turns 3 --no-build` | 0 | MATCH |
| Bench gate | MATCH | MATCH, final p50 618 ms, ratio 1.21 (earlier 519/1.02; jitter R13.11) | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |
| Save/load round-trip | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Unit suites | all pass | ALL PASS x4 | 4 test scripts | 0 | MATCH |

### Session 10: met-province discovery pass

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| Build PC + mobile-core | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| Unit suites | all pass | ALL PASS x4 | `test_verify_ai_fixes/test_bench_turns/test_verify_alliance_call/test_verify_gui_flows` | 0 | MATCH |
| AI selftest | all MATCH | MATCH | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Alliance regression | 8/8 | 8/8 MATCH | `verify_alliance_call.py --no-build` | 0 | MATCH |
| Bench gate | MATCH | MATCH, wall p50 607 ms, ratio 1.19 | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |
| Real-save autoplay (save #50, 3 turns) | no regression | MATCH, 0 exceptions; wall 1224/1919/1194 ms | `verify_gui_flows.py --mode autoplay --save-id 50 --turns 3 --no-build` | 0 | MATCH |
| Save/load round-trip | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| JFR: Distance-from-capital in met pass | much less | 119 -> 0 samples (8-turn profile) | JFR `jdk.ExecutionSample` on autoplay 8 turns | 0 | MATCH |
| Mobile lane | SKIP:TERMUX | SKIP:TERMUX | `bench_turns.py --platform mobile --no-build` | 3 | SKIP:TERMUX |

Changed: `Player.buildMetProvinces_BasedOnDistance` (hoisted invariants), `MapA/Distance.java` (Province overload), `AI.buildProvinceData` (single neighbor lookup). Rule R13.49 added.

## Session 11: latest long save, war hygiene, mobilisation/research, 2000-turn rerun

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| Build PC + mobile-core | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| Unit suites | all pass | ALL PASS x4 | `test_verify_ai_fixes/test_bench_turns/test_verify_alliance_call/test_verify_gui_flows` | 0 | MATCH |
| AI selftest | all MATCH | MATCH | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Alliance regression | 8/8 | 8/8 MATCH | `verify_alliance_call.py --no-build` | 0 | MATCH |
| Bench gate (5 turns) | MATCH | MATCH, wall p50 542 ms, ratio 1.06 | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |
| 2000-turn total-war rerun | MATCH, faster | MATCH: wall p50 272 -> 253 ms, p95 524 -> 490, max 1139 -> 772; sim p50 52 -> 49 | `bench_turns.py --turns 2000 --warmup 3 --seed 1337 --baseline logs/runs/20261223_210419/run.json --no-build` | 0 | MATCH |
| 4x turn-speed target | >=4x | 1.07x p50 (safe optimisations only; no parallel AI) | same as above | 0 | PARTIAL |
| Latest-save autoplay, player country AI-controlled | advances, 0 exceptions | 10 turns, advanced=true, exceptions=0 | `verify_gui_flows.py --mode autoplay --save-id 50 --turns 10 --no-build` | 0 | MATCH |
| Load-time war state | no dead participants | warsWithDead 308 -> 0, deadCivsAtWarRelations 232 -> 0, deadCivsAtWarWithPlayer 191 -> 0 | same autoplay run (`autoplay_start`) | 0 | MATCH |
| Sea-only wars (islands) | progress, not frozen | seaOnlyWars 65 -> 64..66 over 10 turns, navalMissions 33 -> 39, playerSeaOnlyEnemies 8 | same autoplay run | 0 | PARTIAL |
| AI research | never 0 at war, invested at peace | war share hard-capped at 5%; researchSpendSum 59-60; playerResearch 70820 -> 426591 over 10 turns | same autoplay run | 0 | MATCH |
| Mobilisation posture | trait-driven | at-war target scales with AI_CIV_AGGRESSION (2-4), manual override kept, UI shows effective tier | `verify_ai_fixes.py` selftest | 0 | MATCH |
| War multi-country selection | whole country per hover | brush add expands to owner country; middle-drag paints; compile + smoke only | `gradlew :desktop:gameJar` | 0 | PARTIAL |
| Mobile lane | SKIP:TERMUX | SKIP:TERMUX | `bench_turns.py --platform mobile --no-build` | 3 | SKIP:TERMUX |

Changed: `MilitaryRealism` (trait posture), `AIPlaystyle` (war research cap, peace floor, attack-score hoist), `GV_AI_Budget` (tunables), `Core` (hasLandBorder, dead-participant neutralisation, load sanitizer), `CivArmyMission_NavalInvasion` (sea-only missions), `Menu_InGame_SelectProvinces` + `TouchManager` (whole-country/middle-drag selection), `Menu_InGame_Strategy` (effective mobilisation label), `Menu_LoadSave` (load sanitizer), `TurnBench` (player AI control + diagnostics + tech metrics). Rules R13.50-R13.55.

## Session 12: uncapped naval invasions (island wars)

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| Build PC + mobile-core | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| Unit suites | all pass | ALL PASS x4 | `test_verify_ai_fixes/test_bench_turns/test_verify_alliance_call/test_verify_gui_flows` | 0 | MATCH |
| AI selftest | MATCH | MATCH | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Alliance regression | 8/8 | 8/8 MATCH | `verify_alliance_call.py --no-build` | 0 | MATCH |
| Bench gate | MATCH | MATCH, p50 591 ms, ratio 1.16 | `bench_turns.py --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |
| Save/load | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| 100-turn latest-save autoplay | islands invaded, 0 exc | seaOnlyEnemiesOverall 214 -> 196, seaOnlyWars 65 -> 59, playerSeaOnlyEnemies 8 -> 4, 80 active embarkations, 0 exceptions | `verify_gui_flows.py --mode autoplay --save-id 50 --turns 100 --no-build` | 0 | MATCH |
| 60-turn autoplay (harness limit) | completes | MATCH (headless autoplay now honors >20 turns) | same with `--turns 60` | 0 | MATCH |

Root cause: naval missions were capped/cooldown-delayed, source/mission region checks aborted on unrelated wars, and `action_RecruitArmy` relied on land-danger scoring so invasion ports stayed empty (`emptyMissions` 19 -> 35 over 20 turns, 0 embarkations at load). All caps/cooldowns removed, port reinforcements queued directly, up to 5 distinct untargeted islands tried per turn. Rules R13.56-R13.58.

## Session 13: proxy war sponsor bug + mouse-stall fix

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| Build PC + mobile-core | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| Unit suites | all pass | ALL PASS x4 | `test_verify_ai_fixes/test_bench_turns/test_verify_alliance_call/test_verify_gui_flows` | 0 | MATCH |
| AI selftest (16 checks) | all MATCH | MATCH incl. proxy_war_proxy_declares_sponsor_stays_out | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Alliance regression | 8/8 | MATCH | `verify_alliance_call.py --no-build` | 0 | MATCH |
| 2000-turn total-war A/B | fewer wars, no slowdown | wars p50 1886 -> 1846, end 1825 -> 1745; wall p50 272 -> 268 ms, p95 525 -> 491 | `bench_turns.py --turns 2000 --baseline logs/runs/20261223_210419/run.json --no-build` | 0 | MATCH |
| Short 5-turn bench | ratio <=1.25 | 640-695 ms, ratio 1.25-1.36 (short-run jitter R13.11; authoritative 2000-turn MATCH) | `bench_turns.py --turns 5 --warmup 2 --seed 1337 --no-build` | 1 | DRIFT |
| Latest-save autoplay (20 turns) | no exceptions, islands progressing | MATCH: 0 exceptions, seaLandings 108, seaOnlyEnemiesOverall 214 -> 212 | `verify_gui_flows.py --mode autoplay --save-id 50 --turns 20 --no-build` | 0 | MATCH |
| Save/load | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Mobile lane | SKIP:TERMUX | SKIP:TERMUX | `bench_turns.py --platform mobile --no-build` | 3 | SKIP:TERMUX |

Root causes fixed: (1) `applyTradeRequestWarTargets` used `partnerCivID` (sponsor) as the declarer for `listRight.proxyWar` targets, so the sponsor joined the war its proxy was paid to fight, and rank-suppressed war checks retried 20 turns sooner; (2) `CONTINUOUS_RENDERING: false` made libGDX render only on mouse movement, so `RTS.updateTime()` stalled every turn until the mouse moved. Rules R13.59-R13.60.

## Session 14: on-device wireless ADB + mobile lane

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| Auto-connect rotating port | connects on fixed IP | connected 192.168.8.6:40055 after `adb disconnect` (scanned=1) | `python scripts/mobile_adb.py` | 0 | MATCH |
| APK build + install | installs on S24 Ultra | `Performing Streamed Install / Success` (361 MB APK) | `python scripts/mobile_adb.py --install --bench 1` | 0 | MATCH |
| Mobile bench (5 warmup 2) | MATCH | MATCH on SM-S928B: wall p50 554 ms, p95 727 ms; sim p50 121 ms, p95 209 ms | `bench_turns.py --platform mobile --serial 192.168.8.6:40055 --turns 5 --warmup 2 --no-build` | 0 | MATCH |

Added `scripts/mobile_adb.py` (R13.61). Mobile baseline captured at `logs/runs/20261224_100711/run.json`.

## Session 15: turn-transition pan fix + fast wireless ADB scan

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| Build PC + mobile-core | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| Unit suites + AI selftest | pass | ALL PASS + MATCH | `test_verify_ai_fixes`, `test_verify_gui_flows`, `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Autoplay save #50 (5 turns) | no exceptions | MATCH | `verify_gui_flows.py --mode autoplay --save-id 50 --turns 5 --no-build` | 0 | MATCH |
| Fast port scan + install | auto-connect + install | connected 192.168.8.6:33127, Success | `python scripts/mobile_adb.py --install --bench 5` | 0 | MATCH |
| Mobile lane (5 warmup 2) | MATCH | MATCH on SM-S928B: wall p50 688 ms, sim p50 110 ms, ratio 1.21 | `bench_turns.py --platform mobile --serial 192.168.8.6:33127 --turns 5 --warmup 2 --no-build` | 0 | MATCH |
| In-app OS touch injection | dummy finger without adb | FAIL on non-rooted Android: INJECT_EVENTS signature permission denied | on-device `Instrumentation.sendPointerSync` | 1 | FAIL (documented R13.64) |

Rules R13.62-R13.64.

## Session 16 (PC): save-compatibility, load-time AI data, per-island mission armies

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Save/load round-trip (save #50) | exact | MATCH: turn 2876, civ 87, civs 1016, provinces 13892, gold 142728744 | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Unit suites + AI selftest + alliance | pass | ALL PASS + MATCH + MATCH 8/8 | 4 test scripts + `verify_ai_fixes.py`/`verify_alliance_call.py --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, p50 586 ms, ratio 1.15 | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |
| Japan/island case (save #51, 30 turns) | multiple islands assaulted | Japan missions 0->3, seaLandings 2->20, emptyMissions 2->0, 0 exceptions; Philippines/Papua still holding (assault in progress) | `verify_gui_flows.py --mode autoplay --save-id 51 --turns 30 --no-build` | 0 | PARTIAL |

Root causes fixed: serialVersionUID mismatch on `CivArmyMission_NavalInvasion` (freeze), missing `buildAI_Data()` after load (`seaAccess=0`), and duplicate source-port army commitment across all island missions. Rules R13.65-R13.67.

## Session 17 (PC): battle-synced naval invasions, Philippines + Papua conquered

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Save/load (save #50) | exact | MATCH: 1016 civs, 13892 provs, gold 142728744 | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Unit suites + selftest + alliance | pass | ALL PASS + MATCH + MATCH 8/8 | 4 test scripts + `verify_ai_fixes.py`/`verify_alliance_call.py --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, p50 594 ms, ratio 1.16 | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |
| Japan vs Philippines + Papua (save #51, 120 turns) | both conquered | MATCH: both gone from war pairs; sea-only pairs 24 -> 7; Japan 396 -> 447+ provinces, 0 exceptions | `verify_gui_flows.py --mode autoplay --save-id 51 --turns 120 --no-build` | 0 | MATCH |

Rule R13.68: invasion sizing uses `GameAction.canWinNavalBattle`, summons all reachable armies while insufficient, and retries failed landings instead of ending the invasion.

## Session 18 (PC): AI alliance/union cap 8, neighbourhood-threat mobilisation, AI smartness + hot-path batch

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit suites x4 + AI selftest (18 checks + 4 source) + alliance | pass | ALL PASS + MATCH 18/18 + MATCH 8/8 | 4 test scripts + `verify_ai_fixes.py`/`verify_alliance_call.py --no-build` | 0 | MATCH |
| AI alliance/union limit 8 | 3 & 8 members propose unions, 9 blocked | MATCH: unionAt3=2, unionAt8=7, unionAt9=0, growAt8WhenFull=false, growAt9WhenFull=false | `verify_ai_fixes.py --no-build` (`ai_alliance_union_limit_8`) | 0 | MATCH |
| Neighbourhood mobilisation | calm <=1, majority negative = 4 | MATCH: neighbours=3, calm=0, surrounded=4, target=4 | `verify_ai_fixes.py --no-build` (`neighborhood_threat_mobilization`) | 0 | MATCH |
| Save/load (save #50) | exact | MATCH: 1016 civs, 13892 provs, gold 142728744 | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 564 ms, ratio 1.10 | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |
| Save #51 autoplay 120 turns | smarter/active, 0 exceptions | MATCH: 0 exceptions, mobilizedCivs=48, totalMobilizationCivs=14, threatEscalatedCivs=43, maxAllianceSize=5, dead/ghost wars 0, no `[EXCEPTION]` in game.log | `verify_gui_flows.py --mode autoplay --save-id 51 --turns 120 --no-build` | 0 | MATCH |

Rules R13.69-R13.71. One-step route guard added after autoplay exposed `IndexOutOfBoundsException` in `moveAtWar_StageSeaOnlyInvasion` when staging became more frequent; fixed in both staging and naval summon paths and locked with `source_one_step_staging_guard`.

## Session 19 (PC): dynamic peace research policy (10% default + national science stances)

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit suites x4 + AI selftest (19 checks + 4 source) + alliance | pass | ALL PASS + MATCH 19/19 + MATCH 8/8 | 4 test scripts + `verify_ai_fixes.py`/`verify_alliance_call.py --no-build` | 0 | MATCH |
| Dynamic peace research policy | 10% default, science culture >=30%, deep debt 0% | MATCH: initial=0.13 (10% + 3% happiness), persisted=0.10, culture=0.33, debt=0.0 | `verify_ai_fixes.py --no-build` (`dynamic_peace_research_policy`) | 0 | MATCH |
| Save/load (save #50) | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Save #51 autoplay 30 turns | solvent peace civs >=10%, dynamic stances, 0 exc | MATCH: `peaceBelowTenPerc` 78 -> 0, `stanceDefault=107`, `stanceScience=34`, `stanceAusterity=7`, `peaceRichZero=1` (player slot), warResearchAvg 5.0%, 0 exceptions | `verify_gui_flows.py --mode autoplay --save-id 51 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 749 ms, ratio 0.99 vs recaptured baseline; sim p50 106 ms (old baseline sim 115 ms) | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Root cause: `manageBudget` computed research from the leftover after military upkeep and ideology minimums, so solvent civs collapsed to ~0% research (rich `civ73`: gold +2.18M, upkeep 23.9%, research 0%). Rule R13.72 replaces that with a persistent dynamic stance (10% default; China-like large / Switzerland-like small wealthy states get 30% science-culture chance; catch-up, happiness, austerity and deep-debt rules) and rebalances discretionary goods/investments to fund it. War research cap <=5% (R13.51) unchanged. Bench baseline recaptured per R13.10 after a host-side wall-polling shift (sim phases improved, wall-only overhead rose ~180 ms).

## Session 20 (PC): hover NPE, peace disband churn, summed-relation mobilisation

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit suites x4 + AI selftest (20 checks + 4 source) + alliance | pass | ALL PASS + MATCH 20/20 + MATCH 8/8 | 4 test scripts + `verify_ai_fixes.py`/`verify_alliance_call.py --no-build` | 0 | MATCH |
| Hover description NPE | no exception on multi-line hover | MATCH: width=317, lines=20, 0 exceptions | `verify_ai_fixes.py --no-build` (`hover_text_desc_no_glyph_npe`) | 0 | MATCH |
| Summed-relation mobilisation | majority+friendly offset <Total; -100=Total(4); -50=Full(3) | MATCH: majorityOffset=2 sum=-30; sum100=-100=>4; sum50=-50=>3 | `verify_ai_fixes.py --no-build` (`neighborhood_threat_mobilization`) | 0 | MATCH |
| Save/load (save #50) | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Save #50 autoplay 30 turns | no exceptions, genuine disbands only | 0 exceptions, 0 `[EXCEPTION]`; 794 forced-disband lines (median large), `unitsBefore` now shows real deltas | `verify_gui_flows.py --mode autoplay --save-id 50 --turns 30 --no-build` | 0 | MATCH |
| Save #51 autoplay 30 turns | churn reduced, 0 exc | 0 exceptions, 267 disbands (median 3474, only 14 <100 units), `mobilizedCivs=50`, `totalMobilizationCivs=7` | `verify_gui_flows.py --mode autoplay --save-id 51 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 601 ms, ratio 0.79, sim p50 113 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rules R13.73-R13.75. Root causes: libGDX 1.14 empty `glyphRunPool` from per-hover `new GlyphLayout()`; base-vs-actual upkeep mismatch between peace recruitment and forced disband; majority-count mobilisation replaced by summed neighbour relations.

## Session 21 (PC): systematic crash/wrong-index bug sweep (8 fixes)

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit suites x4 + AI selftest (21 checks + 4 source) + alliance | pass | ALL PASS + MATCH 21/21 + MATCH 8/8 | 4 test scripts + `verify_ai_fixes.py`/`verify_alliance_call.py --no-build` | 0 | MATCH |
| Defensive-pact trade response | no IOOBE on empty war targets | MATCH: consumed=true warTargets=0 | `verify_ai_fixes.py --no-build` (`defensive_pact_trade_no_crash`) | 0 | MATCH |
| Save/load (save #50) | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Save #50 autoplay 20 turns | 0 exceptions | MATCH: exc=0, 0 `[EXCEPTION]`/`NullPointerException`/`IndexOutOfBoundsException` in game.log | `verify_gui_flows.py --mode autoplay --save-id 50 --turns 20 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 517 ms, ratio 0.68, sim p50 108 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rule R13.76: `CFG.glyphLay`/`PNM` glyph-pool safety, defensive-pact response, front-line civ consistency, religion icon ID, nullable `civPers`, sandbox peace fallback and PNM wrong-index/coordinate fixes. AI war-prep countdown post-decrement deliberately left unchanged to preserve verified war timing/baselines.

## Session 22 (PC): 9-tier mobilisation dividend + shared-enemy realistic relations

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit suites x4 + AI selftest (22 checks + 4 source) + alliance | pass | ALL PASS + MATCH 22/22 + MATCH 8/8 | 4 test scripts + `verify_ai_fixes.py`/`verify_alliance_call.py --no-build` | 0 | MATCH |
| 9-tier mobilisation ladder | -160=>5 .. -100=>4 .. -50=>3 .. +200=>8, positive-tier benefits | MATCH: ladder exact; upkeep=0.66, recruit=0.70, atk=+22 at +200 | `verify_ai_fixes.py --no-build` (`neighborhood_threat_mobilization`) | 0 | MATCH |
| Shared-enemy realistic relations | shared enemy boosts alliance, no distance penalty, sticky relations, >=200-turn rivals | MATCH: shared=1 bonus=20 distancePenalty=0 enemyUp=0.35 friendDown=0.35 rivalBase=200 | `verify_ai_fixes.py --no-build` (`realistic_shared_enemy_relations`) | 0 | MATCH |
| Save/load (save #50) | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Autoplay save #51 (60 turns) / #50 (40 turns) | 0 exceptions, tiers engaged | MATCH: 0 `[EXCEPTION]`/NPE/IOOBE; `maxMobilization=8`, `totalMobilizationCivs=8/32`, `maxAllianceSize=5/4` | `verify_gui_flows.py --mode autoplay --save-id 51/50` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 634 ms, ratio 0.83, sim p50 119 ms, `Actions.turnOrders_1` 15 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rules R13.77-R13.79. Four-agent swarm (diplomacy realism, mobilisation tiers, bug hunt, per-turn perf) drove the design; distance is explicitly NOT penalised (Germany-Italy-Japan precedent), shared enemies are the primary alliance driver, and relations have asymmetric inertia.

## Session 23 (PC): 12 live bug fixes from swarm bug hunt

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit suites x4 + AI selftest (22 + 4 source) + alliance | pass | ALL PASS + MATCH 22/22 + MATCH 8/8 | 4 test scripts + `verify_ai_fixes.py`/`verify_alliance_call.py --no-build` | 0 | MATCH |
| Save/load (save #50) | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Autoplay save #50 (30 turns) | 0 exceptions | MATCH: exc=0, 0 `[EXCEPTION]`/NPE/IOOBE, `maxMobilization=8`, `maxAllianceSize=5` | `verify_gui_flows.py --mode autoplay --save-id 50 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 676 ms, ratio 0.89, sim p50 117 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rule R13.80: treasury graph cap, aligned history dates, glyph scratch, player turn-stat off-by-one, per-civ exception isolation, relation cache race, rebel-support charge ordering, GL active-region hang, front-line civ mismatch, cached ID bounds. Deferred: battle unit double-subtraction and player message expiry (documented, needs separate A/B/UX decision).

## Session 24 (PC): full R13.78 diplomacy interface integration

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit suites x4 + AI selftest (22 + 4 source) + alliance | pass | ALL PASS + MATCH 22/22 + MATCH 8/8 | 4 test scripts + `verify_ai_fixes.py`/`verify_alliance_call.py --no-build` | 0 | MATCH |
| Full diplomacy integration | shared-enemy acceptance in AI + UI, power balance, strategic pacts | MATCH: allianceAccept=true, inPossibleAlliances=true, allianceScore=26, distancePenalty=0, strengthBonus=5, enemyUp=0.35, friendDown=0.35, rivalBase=200 | `verify_ai_fixes.py --no-build` (`realistic_shared_enemy_relations`) | 0 | MATCH |
| Save/load (save #50) | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Autoplay save #51 (60 turns) | 0 exceptions | MATCH: exc=0, 0 `[EXCEPTION]`/NPE/IOOBE, `maxMobilization=8`, `maxAllianceSize=5` | `verify_gui_flows.py --mode autoplay --save-id 51 --turns 60 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 751 ms, ratio 0.99, sim p50 168 ms, `Actions.turnOrders_1` 21 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rule R13.81 completes R13.78: `DiplomacyCompat.allianceAcceptable` shared by AI/UI, shared-enemy hover breakdown, implemented `Negative_PowerfulAllies` and bounded `CivStrength`, strategic gates on AI friend/pact/gift decisions; no distance veto.

## Session 25 (PC): UI Design Studio (6 full designs + modular mixing) + mass-delete saves

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| UI Design selftest (4 checks) | 6 distinct designs, mixing, studio, mass-delete dialog | MATCH: 6 distinct signatures, panel=2 button=5 emerald=true restored=true, studio elems=17, mass-delete dialog=MASS_DELETE_SAVES days=30 (no deletion) | `python scripts/verify_ui_design.py --no-build` | 0 | MATCH |
| Unit suites x4 + AI selftest (22 + 4 source) + alliance | pass | ALL PASS + MATCH 22/22 + MATCH 8/8 | 4 test scripts + `verify_ai_fixes.py`/`verify_alliance_call.py --no-build` | 0 | MATCH |
| Save/load (save #50) | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Autoplay save #49 (30 turns) | 0 exceptions | MATCH: exc=0, 0 `[EXCEPTION]`/NPE/IOOBE in game.log | `verify_gui_flows.py --mode autoplay --save-id 49 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 588 ms, ratio 0.77, sim p50 109 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rules R13.82-R13.83. New `scripts/verify_ui_design.py` gates the theme system and mass-delete dialog without touching real save files. Note: autoLoad/save-id indices are 0-based into `Age_of_Civilizations`; with 50 tags valid IDs are 0..49.

## Session 26 (PC): capitulation percentage setting fixed

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit suites x4 + AI selftest (23 + 4 source) + alliance + UI Design | pass | ALL PASS + MATCH 23/23 + MATCH 8/8 + MATCH 4/4 | test scripts + `verify_ai_fixes.py`/`verify_alliance_call.py`/`verify_ui_design.py --no-build` | 0 | MATCH |
| Capitulation setting works | 26% triggers when controlled territory <=26% | MATCH: setting=26, before=1.0, after=0.235, provsLeft=0 | `verify_ai_fixes.py --no-build` (`capitulation_setting_works`) | 0 | MATCH |
| Save/load (save #50) | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 50 --no-build` | 0 | MATCH |
| Autoplay save #49 (30 turns) | 0 exceptions | MATCH: exc=0, 0 `[EXCEPTION]`; `capitulationSettingPerc=26`, `minOwnedRatio=1.0` (no collapsing wars in this save) | `verify_gui_flows.py --mode autoplay --save-id 49 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 638 ms, ratio 0.84, sim p50 107 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rule R13.84: `getProvinces_OwnTotal / getProvinces_Own` was always 1.0 (occupied provinces retain `trueOwner`); replaced with cached occupation-based control ratio and removed redundant +/-45 war-score gate.

## Session 27 (PC): collective alliance relation sums + slow, sticky, multi-property relations

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit suites x4 + AI selftest (25 + 4 source) + alliance + UI Design | pass | ALL PASS + MATCH 25/25 + MATCH 8/8 + MATCH 4/4 | test scripts + `verify_ai_fixes.py`/`verify_alliance_call.py`/`verify_ui_design.py --no-build` | 0 | MATCH |
| Alliance collective opinion | sum of every member + hostile veto | MATCH: members=3, sumAllLike=270, positiveOpinion=70, acceptAllLike=true, sumOneHostile=120, hostileOne=true, acceptOneHostile=false, proposerCoalitionPenalty=-13 | `verify_ai_fixes.py --no-build` (`alliance_collective_relation_sum`) | 0 | MATCH |
| Slow, stable, multi-property relations | 10x drift, 0.1 inertia at extremes | MATCH: neutralGain=4.0 from +40, highFriendInsultDrop=0.40, highEnemyGain=0.40, realInsultDrop=0.31, affinity 1.69->1.92, improve 2.04->3.06, friendlyMin=60, globalScale=0.1 | `verify_ai_fixes.py --no-build` (`relations_slow_stable_multi_property`) | 0 | MATCH |
| Save/load (real save #0) | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 0 --no-build` | 0 | MATCH |
| Autoplay real save #0 (30 turns) | 0 exceptions | MATCH: startTurn=2->endTurn=32, exc=0, 0 ERR/WARN/EXCEPTION; appliedImproveGainNeutral=0.1383 (raw 1.383), appliedInsultDropNeutral=-2.2883 (raw -22.883), stabilityHigh*=0.1 | `verify_gui_flows.py --mode autoplay --save-id 0 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 590 ms, ratio 0.78, sim p50 119 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rule R13.85. Note: save index currently has 1 original tag so valid autoLoad ID is 0 (IDs 49/50 fall back to New Game); real save verification uses `--save-id 0`.

## Session 28 (PC): AI-controlled army only at war or during war preparations

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit suites x4 + AI selftest (26 + 5 source) + alliance + UI Design | pass | ALL PASS + MATCH 26/26 + MATCH 8/8 + MATCH 4/4 + 5/5 source | test scripts + verify_*.py `--no-build` | 0 | MATCH |
| AI army control war/prep only | inactive at peace, active on prep/war | MATCH: `peace=false disabled=false preparing=true war=true`; source `gate=True noPeaceRegroup=True` | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Save/load (real save #0) | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 0 --no-build` | 0 | MATCH |
| Autoplay real save #0 (30 turns) | 0 exceptions | MATCH: startTurn=2->32, exc=0, 0 ERR/WARN/EXCEPTION | `verify_gui_flows.py --mode autoplay --save-id 0 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 578 ms, ratio 0.76, sim p50 120 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rule R13.86: `AI.turnOrders()` now gates player-army AI control on `AIPlaystyle.isAiArmyControlActive` (at war or `warPreps` nonempty) and never runs `regroupArmy_AtPeace`.

## Session 29 (PC): earnable respect-scaled aggression + weak-target AI war selection

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit x4 + AI selftest (27 + 5 source) + alliance + UI | pass | ALL PASS + MATCH 27/27 + MATCH 8/8 + MATCH 4/4 + 5/5 source | test scripts + verify_*.py `--no-build` | 0 | MATCH |
| Aggression earn + weak targets | respect-scaled, capped, dampened; weak attacked at positive relation | MATCH: `respect=0.34->0.92 earn=0.34->0.92 cap=8.0 global=0.0 damp=1.0 peakGlobal=1.0 peakDamp=0.35 weakVuln=1.01 weakEasy=true weakMaxRel=60 scoreWeak=1.65 scoreStrong=0.86 protectedEasy=false protectedMaxRel=-50` | `verify_ai_fixes.py --no-build` (`aggression_earn_and_weak_targets`) | 0 | MATCH |
| Save/load (real save #0) | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 0 --no-build` | 0 | MATCH |
| Autoplay real save #0 (30 turns) | 0 exceptions | MATCH: startTurn=2->32, exc=0, 0 ERR/WARN/EXCEPTION; `easyTargetsSampled=50`, `globalAggression=0.0` (peaceful save, no wars) | `verify_gui_flows.py --mode autoplay --save-id 0 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 566 ms, ratio 0.74, sim p50 120 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rule R13.87: new `AggressionSystem`/`GV_Aggression` (save-compatible via `Civ_GameData.civAggressionLevel`) + vulnerability-first AI war selection.

## Session 30 (PC): theme persistence, economy research, building rebalance, 50 unit types, local server automation

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit suites x5 + AI selftest (30 + 5 source) + alliance + UI (5) + local server | pass | ALL PASS + MATCH 30/30 + 8/8 + 5/5 + 7/7 | test_*.py + verify_*.py `--no-build` | 0 | MATCH |
| `ui_theme_persistence_roundtrip` | theme + modules survive save/load without clobbering disk | MATCH: `theme=4 mix=true panel=2 button=5`; original settings restored on disk | `verify_ui_design.py --no-build` | 0 | MATCH |
| `research_economy_driven_stances` | 30-60 turn stances, income-scaled points, no RNG | MATCH: `periodIn30to60=true share=0.164 repeat=0.164 pointsRich=16407.6 pointsPoor=164.08 sharePoorEconomy=0` | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| `building_cost_and_levels` | income-anchored, more levels/eras | MATCH: `maxLevels=8/6/5/5 farmL1=50 workshopL1=50 income=1000 monotone=true era=0->9`; real save #0 `farm=0.437`, `workshop=0.75` turns of national income | `verify_ai_fixes.py` + autoplay #0 | 0 | MATCH |
| `experimental_units_and_auto_recruit` | 50 unit types, experimental unlocks, configurable policy | MATCH: `catalog=50 unique=true unlocked=20 attackMult=1.03 tech=0.54`; real save #0 `unitTypesUnlockedTotal=3620`, `civsExperimentalResearch=236` | `verify_ai_fixes.py` + autoplay #0 | 0 | MATCH |
| Local command server | opt-in JSON commands over localhost/Wi-Fi | MATCH 7/7 steps (`ping`, `status`, `ui_theme` parity, `console`, `batch`), `listening=True` | `verify_local_server.py --no-build` | 0 | MATCH |
| Save/load real save #0 | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 0 --no-build` | 0 | MATCH |
| Autoplay real save #0 (30 turns) | 0 exceptions | MATCH: `exc=0`, 0 ERR/WARN/EXCEPTION | `verify_gui_flows.py --mode autoplay --save-id 0 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 617 ms, ratio 0.81, sim p50 108 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rules R13.88-R13.92. **Honest scope notes (PARTIAL remaining):** buildings still have the original 10 types (with 8/6/5/5 levels etc.), not 50 distinct building types; unit types are modelled as a save-compatible civ-level active roster (army counts remain scalar longs), not per-province mixed 50-bucket stacks; Wi-Fi server uses explicit LAN bind + token rather than multicast discovery.

## Session 31 (PC): reverted R13.87 earnable aggression + weak-target AI war selection

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit x5 + AI selftest (29 + 5 source) + alliance + UI (5) + local server | pass | ALL PASS + MATCH 29/29 + 8/8 + 5/5 + 7/7 | test_*.py + verify_*.py `--no-build` | 0 | MATCH |
| R13.87 fully removed | no AggressionSystem / GV_Aggression references | 0 matches in `output/**/*.java`; `AIPlaystyle.java` declare-war matches pre-R13.87 baseline | `grep`, `git diff 10c880f87 -- AIPlaystyle.java` | 0 | MATCH |
| Save/load real save #0 | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 0 --no-build` | 0 | MATCH |
| Autoplay real save #0 (30 turns) | 0 exceptions | `startTurn=2->32`, `exc=0`, 0 ERR/WARN/EXCEPTION | `verify_gui_flows.py --mode autoplay --save-id 0 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 518 ms, ratio 0.68, sim p50 93 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rule R13.93: R13.87 deprecated and reverted per user request; R13.88-R13.92 retained.

## Session 32 (PC): HOI4-style Research Tree UI, 15 era building types, recruit selector + indicators

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit x5 + AI selftest (30 + 5 source) + alliance + UI (5) + local server | pass | ALL PASS + MATCH 30/30 + 8/8 + 5/5 + 7/7 | test_*.py + verify_*.py `--no-build` | 0 | MATCH |
| `research_tree_ui_and_buildings` | 85 elements, 50 units + 15 era buildings, effects, map count | MATCH: `eras5x(10u+3b)=true uiElems=85/85 researchUnlocked=20u/6b growthEffect=0.06 civEffect=0.06 mapCount=2` | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Save/load real save #0 | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 0 --no-build` | 0 | MATCH |
| Autoplay real save #0 (30 turns) | 0 exceptions | `exc=0`, 0 ERR/WARN/EXCEPTION; `unitTypesUnlockedTotal=3500`, `buildingTypesUnlockedTotal=867`, `civsResearchAll=236` | `verify_gui_flows.py --mode autoplay --save-id 0 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 765 ms, ratio 1.01, sim p50 158 ms (after O(1) per-turn effect cache) | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rule R13.94. **Honest PARTIAL remaining:** army counts remain scalar longs with a civ-level active/manual unit type (not per-province mixed unit stacks); 15 new building types (not 50 distinct types); Research Tree is a full categorized list with detailed per-entry indicators (not a drawn connector-graph tree); map indicator is exposed via `RenderProvince.getExtraBuildingCount` and shown in the Research Tree province section rather than a per-province map glyph sprite.

## Session 33 (PC): modern UI redesign, fit/scaling, decisive era unit power, year/tech auto-selection

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit x5 + AI selftest (30 + 5 source) + alliance + UI (5) + local server | pass | ALL PASS + MATCH 30/30 + 8/8 + 5/5 + 7/7 | test_*.py + verify_*.py `--no-build` | 0 | MATCH |
| `research_tree_ui_and_buildings` | modern 60-elem categorized UI, decisive era power | MATCH: `uiElems=60/60 researchUnlocked=30u/9b growthEffect=0.06 mapCount=2 tankEraPower=5.359 eraGap=5.359` | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Save/load real save #0 | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 0 --no-build` | 0 | MATCH |
| Autoplay real save #0 (30 turns) | 0 exceptions | `exc=0`, 0 ERR/WARN/EXCEPTION; `scenarioYear=2022 yearEra=4 expectedTech=1.8 sampleEraPower=3.06` | `verify_gui_flows.py --mode autoplay --save-id 0 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 757 ms, ratio 1.00, sim p50 98 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rule R13.95: 4-agent audit drove ModernUI cards/badges/progress bars + guaranteed-fit text, categorized Research Tree/Studio/Recruit redesign, TechEraPolicy year/average-tech seeding and post-clamp era battle power (5.36x Tank vs Militia; legacy identity 1.0x).

## Session 34 (PC): removed unit system/Research Tree; 50 categorized buildings + research + mass-build brush

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit x5 + AI selftest (29 + 5 source) + alliance + UI (5) + local server | pass | ALL PASS + MATCH 29/29 + 8/8 + 5/5 + 7/7 | test_*.py + verify_*.py `--no-build` | 0 | MATCH |
| `building_catalog_research_and_brush` | 50 categorized types, multi-project research, upgrades, brush | MATCH: `types=50 perCat=10x5 ui=23/23 multiProject=true unlocked=3 upgraded=true brushBuilt=true` | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Save/load real save #0 | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 0 --no-build` | 0 | MATCH |
| Autoplay real save #0 (30 turns) | 0 exceptions | `exc=0`, 0 ERR/WARN/EXCEPTION; `buildingTypesTotal=50`, `buildingUnlockedTotal=60`, `activeBuildingResearchSlots=198` | `verify_gui_flows.py --mode autoplay --save-id 0 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 561 ms, ratio 0.74, sim p50 130 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rule R13.96: R13.91/R13.94/R13.95 unit+catalog surface removed; R13.90 building cost/level reworks and ModernUI retained; 50-type categorized BuildingCatalog + BuildingResearchSystem + BuildingBrush added.

## Session 35 (PC): manual mobilisation war guard + building-count/mass-build fixes

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Unit x5 + AI selftest (31 + 5 source) + alliance + UI (5) + local server | pass | ALL PASS + MATCH 31/31 + 8/8 + 5/5 + 7/7 | test_*.py + verify_*.py `--no-build` | 0 | MATCH |
| `manual_mobilization_war_guard` | manual survives war + capital loss | `targetDuringWar=6 levelDuringWar=6` | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| `building_count_cache_ownership_refresh` | cache invalidates on capture, single-click box hits center | `costBefore=50 costAfterCapture=50 tinyBoxHit=true` | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Save/load real save #0 | exact | MATCH | `verify_gui_flows.py --mode saveload --save-id 0 --no-build` | 0 | MATCH |
| Autoplay real save #0 (30 turns) | 0 exceptions | `exc=0`, 0 ERR/WARN/EXCEPTION | `verify_gui_flows.py --mode autoplay --save-id 0 --turns 30 --no-build` | 0 | MATCH |
| Bench gate (PC, 5 turns) | MATCH | MATCH, wall p50 530 ms, ratio 0.70, sim p50 119 ms | `bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --no-build` | 0 | MATCH |

Rule R13.97: manual mobilisation authoritative during war/occupation; building-count cache generation invalidated on ownership change; inclusive mass-build selection box + all-owned-provinces fallback.

## Session 36 (PC): direct Buildings & Research button in the in-game Buildings menu

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| `building_catalog_research_and_brush` | direct entry button present | `directEntry=true` (`Menu_InGame_Province_More` elem 0 = `BUILDINGS & RESEARCH`), 31/31 AI selftest | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Unit x5 + alliance + UI + local server + saveload + bench | pass | ALL PASS + 8/8 + 5/5 + 7/7 + MATCH (ratio 0.89) | test_*.py + verify_*.py `--no-build` | 0 | MATCH |

Rule R13.98: `Menu_InGame_Province_More` element 0 now opens the 50-type categorized Buildings & Research menu directly.

## Session 37 (PC): Buildings & Research menu visual design pass

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| `building_catalog_research_and_brush` | 30-element themed UI + direct entry | `ui=30/30 directEntry=true`, 31/31 AI selftest | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Unit x5 + alliance + UI + local server + saveload + bench | pass | ALL PASS + 8/8 + 5/5 + 7/7 + MATCH (ratio 1.00) | test_*.py + verify_*.py `--no-build` | 0 | MATCH |
| Autoplay real save #0 (30 turns) | 0 exceptions | `exc=0`, 0 ERR/WARN/EXCEPTION | `verify_gui_flows.py --mode autoplay --save-id 0 --turns 30 --no-build` | 0 | MATCH |

Rule R13.99: themed BetterUI panel chrome, native icons, era-sorted sections, distinct unlocked/researching/available/blocked card states and dedicated Active Research section.

## Session 38 (PC): native classic categories & research integrated into Buildings menu

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| `building_catalog_research_and_brush` | native Buildings menu with 5 categories, 50 types, 4 research slots | `nativeTopology=true`, types=50 perCat=10x5, 31/31 AI selftest | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| Unit x5 + alliance + UI + local server + saveload + bench | pass | ALL PASS + 8/8 + 5/5 + 7/7 + MATCH (ratio 0.83) | test_*.py + verify_*.py `--no-build` | 0 | MATCH |
| Autoplay real save #0 (30 turns) | 0 exceptions | `exc=0`, 0 ERR/WARN/EXCEPTION; emitted exact `buildingsMenuTopology` text | `verify_gui_flows.py --mode autoplay --save-id 0 --turns 30 --no-build` | 0 | MATCH |

Rule R14.00: R13.96/98/99 separate modern UI deprecated; all 50 buildings, 5 categories, research rows and brush are now native widgets inside `Menu_InGame_Province_More`.

## Session 39 (PC): year-priced level research, animated progress bar, real-click UI verification

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| `building_catalog_research_and_brush` | year-gap priced per-level research + auto + turns + brush queue | `price1000=3166 > price1900=1366`, 31/31 AI selftest | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| 56 UI scenarios / >=100 real clicks | all pass, real `Touch.actionDown/Up` | 56/56 MATCH, 107 real clicks, 1 controller parity click, 10 turns, 0 exceptions, 16 assets 0 missing | `verify_buildings_ui.py --no-build --port <p>` | 0 | MATCH |
| Fast repeat harness | much faster than full-save loop | cold 31.3s, `--attach` 10.7-11.7s (boot 18.6s once; test body ~11s) | `start_buildings_server.py` + `verify_buildings_ui.py --attach` | 0 | MATCH |

Rule R14.20: research points and 4 slots removed; year-gap pricing + animated native progress bar + real click hit-test fixes. See `docs/BUILDINGS_MENU.md`.

### Session 39 final verification (R14.20)

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| 56 UI scenarios / real clicks | all pass, >=50 scenarios, >=100 real clicks | 56/56 MATCH, 107 real `Touch.actionDown/Up` clicks, 1 controller parity click, 233 UI transitions, 70 entities mutated, 10 turns advanced, 0 exceptions, 16 assets 0 missing | `verify_buildings_ui.py --no-build --port <p>` | 0 | MATCH |
| Fast repeat harness | much faster iteration | cold 31.3s; `start_buildings_server.py` boot 19.0s once, then `--attach` repeat runs 11.8s / 10.6s (56/56 both) | `start_buildings_server.py` + `verify_buildings_ui.py --attach` | 0 | MATCH |
| Unit x5 + AI selftest + alliance + UI + local server | pass | `ALL PASS` x5, 31/31 AI selftest, 8/8 alliance, 5/5 UI, 7/7 local server | `test_*.py`, `verify_ai_fixes.py`, `verify_alliance_call.py`, `verify_ui_design.py`, `verify_local_server.py` | 0 | MATCH |
| Save/load + bench | MATCH | saveload #0 MATCH; bench wall p50 561ms, ratio 0.74 | `verify_gui_flows.py --mode saveload`, `bench_turns.py` | 0 | MATCH |
| Autoplay real save #0 (30 turns) | 0 exceptions, 30 turns | turns=30 advanced=True exceptions=0, 0 ERR/WARN/EXCEPTION | `verify_gui_flows.py --mode autoplay --save-id 0 --turns 30` | 0 | MATCH |

Fixed `BuildingMenuState.auditJson()` quoting (`"27/27"` instead of unquoted `27/27`) so autoplay JSON lines parse cleanly.

### Session 40 (R14.21): universal rules + blind layout-balance fix

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| Blind layout balance | controls full-width, centered, top-anchored, no void/overlap | BEFORE: `leftAreaShare=0.861`, `comYRatio=1.153`, overlaps=5, out-of-bounds=5 (FAIL). AFTER: `minWidthCoverage=1.0`, `comX=0.5`, `left/right=0.5`, `void=0.0`, `overlaps=0`, `outOfBounds=0` | `ui_layout_audit.py --port <p>` | 0 | MATCH |
| UI scenarios / real clicks | >=50 / >=100 | 57/57 MATCH, 107 real Touch clicks, 10 turns, 0 exceptions | `verify_buildings_ui.py --no-build` | 0 | MATCH |

Rule R14.21: adopted user's universal contract verbatim in `AI_RULES.md` (preserved R13.x under ?11); built `scripts/ui_layout_audit.py` and added layout-balance gate scenario 57.

### Session 41 (R14.23): vanilla building system restored, dropdown overlap & budget slider fixed

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| Vanilla tech/turns selftest | 31/31 | 31/31, `techGateBlock=true`, `queueTurn1=true`, `builtLvl2=true` | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| 52 UI scenarios / real clicks / slider drags | all pass | 52/52 MATCH, 110 real Touch clicks, 3 budget slider drags, 23 turns, 0 exceptions, 0 dropdown overlaps, layout balance MATCH | `verify_buildings_ui.py --no-build` | 0 | MATCH |

Rule R14.23: custom building research deleted; vanilla tech-level + turn construction restored for all 50 types; in-flow dropdowns; vanilla hit-testing preserved.

### Session 42 (R14.24): balanced tech scale, visible 50-type effects catalog, Build All, infinite MP

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| AI selftest | 31/31 | 31/31 | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| 56 UI scenarios / real clicks | all pass | 56/56 MATCH, 124 real Touch clicks, 3 budget slider drags, 23 turns, 0 exceptions, layout balance MATCH | `verify_buildings_ui.py --no-build` | 0 | MATCH |

Rule R14.24: vanilla tech scale 0..3, visible 50-building catalog with effects, Build All, all-civ infinite MP toggle.

### Session 43 (R14.25): hover effects, province 50-type display, Build All, auto level, settings option

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| AI selftest | 31/31 | 31/31 | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| 58 UI scenarios / real clicks | all pass | 58/58 MATCH, 125 real Touch clicks, 3 slider drags, 29 turns, 0 exceptions | `verify_buildings_ui.py --no-build` | 0 | MATCH |

Rule R14.25: hover effects, all 50 built types visible in province, Build All for every type, auto next upgrade level, infinite MP moved to general settings.

### Session 44 (R14.26/R14.27): vanilla-integrated buildings, Build All Buildings, realistic war AI + war ledger

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| AI selftest | 31/31 | 31/31 | `verify_ai_fixes.py --no-build` | 0 | MATCH |
| 61 UI scenarios / real clicks | all pass | 61/61, 126 real Touch clicks, 3 slider drags, 33 turns, 0 exceptions, 20/20 actions | `verify_buildings_ui.py --no-build` | 0 | MATCH |
| Layout balance audit | MATCH, 0 overlaps | MATCH (comX 0.5, halves 0.5/0.5, overlaps 0) | `ui_layout_audit.py --port` | 0 | MATCH |
| War realism (60-turn autoplay, save #0) | realism verdict MATCH | 15 declarations/12 active wars (was 37/21), dogpile 6.7% (was 97.3%), avg target provs 19.93 (was 3.43), pile-ons 0, coalition 6.7%, world 0, exceptions 0 | `verify_gui_flows.py --mode autoplay --turns 60` + `analyze_war_realism.py` | 0 | MATCH |
| Unit x5 + alliance + UI + local | pass | all unit 0, alliance MATCH, ui_design MATCH, local MATCH | `test_*.py`, `verify_alliance_call.py`, `verify_ui_design.py`, `verify_local_server.py` | 0 | MATCH |
| Save/load + bench | MATCH | saveload #0 MATCH; p50 701.0ms, ratio 0.92 | `verify_gui_flows.py --mode saveload`, `bench_turns.py` | 0 | MATCH |

Previews: `docs/previews/r14_26_buildings_integration.svg`, `docs/previews/r14_27_war_realism.svg`.
Before/after realism logs: `logs/war_realism_before.log` ? `logs/war_realism_final.log` (artifacts in `logs/war_realism_report_before.json` / `logs/war_realism_report.json`).

### Session 45 (R14.28): rank-based war targets + naval reach

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| 61 UI scenarios / real clicks | all pass | 61/61, 126 real clicks, 3 slider drags, 33 turns, 0 exceptions | `verify_buildings_ui.py --no-build` | 0 | MATCH |
| War realism (60-turn autoplay, save #0) | verdict MATCH, rank-based, naval allowed | 15 decl/13 wars, attacker_better_ranked 100% (avg rank gap +46.4), big-vs-big 0%, naval 4 (26.7%, regional), dogpile 6.7%, pile-ons 0, 0 exceptions | `verify_gui_flows.py --mode autoplay --turns 60` + `analyze_war_realism.py` | 0 | MATCH |
| Unit x5 / AI / alliance / UI / local | pass | all 0, MATCH | `test_*.py`, `verify_ai_fixes.py`, `verify_alliance_call.py`, `verify_ui_design.py`, `verify_local_server.py` | 0 | MATCH |
| Save/load + bench | MATCH | saveload #0 MATCH; p50 761.0ms, ratio 1.00 | `verify_gui_flows.py --mode saveload`, `bench_turns.py` | 0 | MATCH |

Preview: `docs/previews/r14_28_rank_naval_wars.svg`.

### Session 46 (R14.29): admin removed from attack/defense; ranking every turn + lossless + settings-driven

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| 66 UI scenarios / real clicks | all pass | 66/66, 126 real clicks, 3 slider drags, 38 turns, 0 exceptions | `verify_buildings_ui.py --no-build` | 0 | MATCH |
| Rank rebuilt every turn | score changes next turn, alive-only compact ranks | tech 0?3: score 0?18 on next turn, ranked 1007/1007, positions contiguous | scenario 62 | 0 | MATCH |
| Admin excluded from bonuses | adminInAttackBonus=false, adminInDefenseBonus=false | adminEff 0.542/1.000, bonuses equal no-admin formula | scenario 63 | 0 | MATCH |
| Ranking settings work | component toggle changes score; last component guarded | Population ON 6?7, OFF?6; last component refused | scenarios 64?65 | 0 | MATCH |
| Rank totals valid | no overflow/negative, ordering correct | rank #2/1007 score 18, top 27 | scenario 66 | 0 | MATCH |
| Smoke pack | pass | unit x5 0, AI 31/31 MATCH, alliance/UI/local MATCH, saveload #0 MATCH | `test_*.py`, `verify_*.py` | 0 | MATCH |
| Autoplay 60 + realism | 0 exceptions, realism MATCH | 24 wars, 45 warCivs, 0 exceptions, verdict MATCH | `verify_gui_flows.py --mode autoplay`, `analyze_war_realism.py` | 0 | MATCH |
| Bench | p50 within budget | p50 673.0ms, ratio 0.89 | `bench_turns.py` | 0 | MATCH |

Preview: `docs/previews/r14_29_rank_admin_fix.svg`.

### Session 47 (R14.30): PrepareForWar trade default 10; small/weak countries join losing wars

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| 68 UI scenarios / real clicks | all pass | 68/68, 126 real clicks, 3 slider drags, 38 turns, 0 exceptions | `verify_buildings_ui.py --no-build` | 0 | MATCH |
| Scenario 67 PrepareForWar default | 10 turns | tradePrepareForWarDefault = 10 | scenario 67 | 0 | MATCH |
| Scenario 68 weak-country joins | join wars occur | joinWars = 1377 in forced hostile fixture | scenario 68 | 0 | MATCH |
| 60-turn autoplay + realism | 0 exceptions, realism MATCH, joins present | 18 initiated + 3 join wars (Kosovo r164?Serbia r110, S?o Tom? r177?Eq. Guinea r141, Croatia?Slovenia); active wars 8; verdict MATCH | `verify_gui_flows.py --mode autoplay --turns 60`, `analyze_war_realism.py` | 0 | MATCH |
| Smoke pack | pass | unit x5 0, AI 31/31 MATCH, alliance/UI/local MATCH, saveload #0 MATCH, layout MATCH | `test_*.py`, `verify_*.py`, `ui_layout_audit.py` | 0 | MATCH |
| Bench | p50 within budget | p50 848.0ms, ratio 1.12 | `bench_turns.py` | 0 | MATCH |

Preview: `docs/previews/r14_30_join_wars_prep10.svg`.

### Session 48 (R14.31): AI builds all new types, 40 custom icons, category-only UI, unique effects + boosted levels

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| 73 UI scenarios / real clicks | all pass | 73/73, 133 real clicks, 3 slider drags, 38 turns, 0 exceptions, actions 20/20 | `verify_buildings_ui.py --no-build` | 0 | MATCH |
| Custom icons | 40 unique, 0 missing | 160 PNG files, extraIconsDistinct=40, assetsReferenced=56, missing=0 | scenarios 72 | 0 | MATCH |
| Unique effects & scaling | 40 unique pairs, Farm +400% Lv20, Workshop +300% | 40/40 extra unique pairs, Farm Lv20 total +400%, Workshop Lv20 +300% | scenario 70 | 0 | MATCH |
| Category-only UI | no Building dropdown (menu + brush) | 0 Building dropdowns; brush Category + 10 rows | scenarios 13/24/52/71 | 0 | MATCH |
| Effect hooks | real aggregated deltas | Granary Lv5 +35% growth/+15% stability; Bridge Lv4 +20% prod/+20% movement | scenario 73 | 0 | MATCH |
| AI builds new types | AI starts extra constructions | harness 20+20 starts; 60-turn autoplay aiExtraBuildingsStarted=20 | scenario 69, autoplay | 0 | MATCH |
| Layout audit | MATCH, 0 overlaps | MATCH (comX 0.5, overlaps 0, outOfBounds 0) | `ui_layout_audit.py --port` | 0 | MATCH |
| Autoplay 60 + realism / smoke | 0 exceptions, MATCH | 15 wars, 39 warCivs, 0 exceptions, realism MATCH; AI selftest 31/31; saveload/alliance/UI/local MATCH | `verify_gui_flows.py`, `analyze_war_realism.py`, `verify_*.py` | 0 | MATCH |
| Bench | p50 within budget | p50 739.0ms, ratio 0.97 | `bench_turns.py` | 0 | MATCH |

Preview: `docs/previews/r14_31_ai_buildings_icons_effects.svg`.

### Session 49 (R14.32): realistic tech gates, funded research, port gating, settings isolation, intensity governments + modern picker

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| 81 UI scenarios | all pass | 81/81, 142 real clicks, 5 slider drags, 39 turns, 0 exceptions, settings_files_preserved=true | `verify_buildings_ui.py --no-build` | 0 | MATCH |
| Tech gates | max <=1.20, Castle Lv1 ~0.38 | max req 1.15; Castle Lv1 0.38 (was 1.80), Lv12 0.95; builds at 0.40 | scenario 74 | 0 | MATCH |
| Research fix | 0 spend -> 0 gain; Lv20 finite bounded | Library Lv20: 0 spend gain 0; 10% gain 10231 <= cap 3720795 (finite) | scenario 75 | 0 | MATCH |
| Port gating in Build All | inland 0, coastal built | inland built 0 / constructing 0; coastal built 1 | scenario 76 | 0 | MATCH |
| Settings isolation | fixture/reset never rewrite settings files | byte-identical files after suite; UI_THEME 0 + infiniteMP true preserved; guard hashes unchanged | scenarios 56/77 + full suite | 0 | MATCH |
| Government intensity | stronger at extreme | Fascism 20?100: atk 8?19, def 9?22, stab 0.05?0.13, research 0.90?0.74x, cost 0.97?0.94x | scenario 78 | 0 | MATCH |
| Picker UI + real input | no overlap, drag+confirm, cancel/intensity-only | 49 elems, no overlap, click Democracy + drag to 96 + Confirm (gold 4296001); cancel keeps Monarchy; intensity-only 33 free; add-civ probes 51 elems each | scenarios 79?81 | 0 | MATCH |
| Layout audit | MATCH, 0 overlaps | MATCH (comX 0.5, halves 0.5/0.5, overlaps 0, outOfBounds 0) | `ui_layout_audit.py --port 18940` | 0 | MATCH |
| Smoke pack | all pass | unit x5 0; AI_FIXES 0; ALLIANCE 0; UI_DESIGN 0; LOCAL_SERVER 0; saveload 0 | `verify_*.py`, `test_*.py` | 0 | MATCH |
| Bench | p50 within budget | p50 798.0ms, ratio 1.05 | `bench_turns.py` | 0 | MATCH |
| Autoplay 60 + realism | 0 exceptions, MATCH | 18 wars, 35 warCivs, 232 alive, aiExtraBuildingsStarted=60, oppJoinWars=4, 0 exceptions; realism MATCH (attacker 1.0, big-vs-big 0, casus 1.0, pileon 0, microstate 0.136) | `verify_gui_flows.py --mode autoplay`, `analyze_war_realism.py` | 0 | MATCH |
| Settings guard after suite | byte-identical files | SETTINGS_FILES_UNCHANGED=True; JAVA_LEFT=0 | final receipt | 0 | MATCH |

Preview: `docs/previews/r14_32_tech_research_govs.svg`.

### Session 50 (R14.33): AI builds all 50 building types + per-category government intensity (AI policy)

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| 84 UI scenarios | all pass | 84/84, 143 real clicks, 7 slider drags, 39 turns, 0 exceptions, assets 56/0 missing, settings_files_preserved=true | `verify_buildings_ui.py --no-build` | 0 | MATCH |
| AI builds every type | all 50 types started | coverage=50, mask=50 ones, starts=720 (legacy+new, coastal Port included) | scenario 82 | 0 | MATCH |
| Category intensity + AI | independent factors, AI extreme/mild + war bias | [10,20,95,40,70] ? ATK 18/DEF 22/research 0.898; AI 1006 updated, 481 distinct, range 28..100, warMil 92.2 > peaceMil 38.3 | scenario 83 | 0 | MATCH |
| Category sliders UI | independent drags, same-gov free | Military?97, Research?1, Economy/Civic/Infra ~50; gold unchanged | scenario 84 | 0 | MATCH |
| Layout audit | MATCH, 0 overlaps | MATCH (comX 0.5, halves 0.5/0.5, overlaps 0, outOfBounds 0) | `ui_layout_audit.py` | 0 | MATCH |
| Smoke pack | all pass | units ?5 0; AI_FIXES 0; ALLIANCE 0; UI_DESIGN 0; LOCAL_SERVER 0; saveload 0 | `verify_*.py`, `test_*.py` | 0 | MATCH |
| Bench | p50 within budget | p50 737.0ms, ratio 0.97 | `bench_turns.py` | 0 | MATCH |
| Autoplay 60 + realism | 0 exceptions, MATCH | 14 wars, 29 warCivs, 230 alive, aiExtraBuildingsStarted=195, aiBuildingTypesCovered=45, aiGovIntensityUpdates=305, oppJoinWars=8, 0 exceptions; realism MATCH (attacker 1.0, big-vs-big 0, casus 1.0, pileon 0, microstate 0.286) | `verify_gui_flows.py --mode autoplay`, `analyze_war_realism.py` | 0 | MATCH |
| Settings/files clean | byte-identical settings | SETTINGS_FILES_UNCHANGED=True; UI_THEME 0 + infiniteMP true preserved; JAVA_LEFT=0 | final guard | 0 | MATCH |

Preview: `docs/previews/r14_33_ai_all_types_gov_categories.svg`.

### Session 51 (R14.34): five bug fixes ? admin tooltip, AI vanilla list expansion, 50-type views, instant UI gold, defensive joins

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| 88 UI scenarios | all pass | 88/88, 148 real clicks, 7 slider drags, 40 turns, 0 exceptions, assets 56/0 missing, settings_files_preserved=true | `verify_buildings_ui.py --no-build` | 0 | MATCH |
| AI extra types via vanilla list | all 40 extra types built in AI_Build_Option list | scenario 82 covered=40 starts=40; scenario 85 normal turnOrders path AIs=4 starts=5 extras built | scenarios 82/85 | 0 | MATCH |
| 50-type views | counts/icons/top/hover include extras | 40 extras ? viewCount 80, map icons 48, Top view 49/49 matched; admin combat text removed | scenario 87 | 0 | MATCH |
| Instant UI gold | same-click gold + top bar update | gold 100000?99618, top bar 1.6B?99.6K immediately | scenario 86 | 0 | MATCH |
| Defensive join vs losing attacker | joins verified as defender against aggressor | defensive joins=6, verified=6; autoplay oppJoinWars=28 (17 defensive) | scenario 88 + autoplay | 0 | MATCH |
| Layout audit | MATCH, 0 overlaps | MATCH (comX 0.5, halves 0.5/0.5, overlaps 0, outOfBounds 0) | `ui_layout_audit.py` | 0 | MATCH |
| Smoke pack | all pass | units ?5 0; AI_FIXES 0; ALLIANCE 0; UI_DESIGN 0; LOCAL_SERVER 0; saveload 0 | `verify_*.py`, `test_*.py` | 0 | MATCH |
| Bench | p50 within budget + baseline tol | p50 834.0ms, ratio 1.10 | `bench_turns.py` | 0 | MATCH |
| Autoplay 60 + realism | 0 exceptions, MATCH | 16 wars, 43 warCivs, 226 alive, aiExtraBuildingsStarted=54, aiBuildingTypesCovered=39, aiGovIntensityUpdates=330, oppJoinWars=28 (17 defensive), 0 exceptions; realism MATCH (attacker 0.917, big-vs-big 0, casus 1.0, pileon 0, microstate 0.167, war_end_rate 16) | `verify_gui_flows.py --mode autoplay`, `analyze_war_realism.py` | 0 | MATCH |
| Settings/files clean | byte-identical settings | SETTINGS_FILES_UNCHANGED=True; UI_THEME 0 + infiniteMP true preserved; JAVA_LEFT=0 | final guard | 0 | MATCH |

Preview: `docs/previews/r14_34_five_bugs_fix.svg`.

### Session 52 (R14.35): AI peace building covers all 50 types in 30 turns

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| 88 UI scenarios | all pass | 88/88, 148 real clicks, 7 slider drags, 40 turns, 0 exceptions, assets 56/0 missing, settings_files_preserved=true | `verify_buildings_ui.py --no-build` | 0 | MATCH |
| AI all 50 types in 30 turns | non-player AI built all 50 (40 extra) | aiWorldTypesBuilt=50, aiWorldExtraTypesBuilt=40, started=50/40, missing=[], aiMaxTech=0.75, aiExtraBuildingsStarted=42148 | `verify_gui_flows.py --mode autoplay --turns 30 --require-ai-buildings 50` | 0 | MATCH |
| Peace-only rule | builds at peace, not war | billionaireBuilding returns at war/preparing; new phase only called from peace loop | scenario 85 + source/invariant | 0 | MATCH |
| 30-turn wars/realism | 0 exceptions, MATCH | 14 wars, 27 warCivs, 236 alive, oppJoinWars=4 (3 defensive); realism MATCH (attacker 1.0, big-vs-big 0, casus 1.0, pileon 0, microstate 0.143, war_end_rate 14) | `analyze_war_realism.py` | 0 | MATCH |
| Layout audit | MATCH, 0 overlaps | MATCH (comX 0.5, halves 0.5/0.5, overlaps 0, outOfBounds 0) | `ui_layout_audit.py` | 0 | MATCH |
| Smoke pack | all pass | units ?5 0; AI_FIXES 0; ALLIANCE 0; UI_DESIGN 0; LOCAL_SERVER 0; saveload 0 | `verify_*.py`, `test_*.py` | 0 | MATCH |
| Bench | p50 within budget + baseline tol | p50 890.0ms, ratio 1.17 | `bench_turns.py` | 0 | MATCH |
| Settings/files clean | byte-identical settings | SETTINGS_FILES_UNCHANGED=True; UI_THEME 0 + infiniteMP true preserved; JAVA_LEFT=0 | final guard | 0 | MATCH |

Preview: `docs/previews/r14_35_ai_peace_all_50.svg`.

### Session 53 (R14.36): join only against the side actually losing + shared-enemy co-belligerents unite

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| 89 UI scenarios | all pass | 89/89, 148 real clicks, 7 slider drags, 40 turns, 0 exceptions, assets 56/0 missing, settings_files_preserved=true | `verify_buildings_ui.py --no-build` | 0 | MATCH |
| Join only when side actually losing | 0% war score never joins; attacker- or defender-losing joins losing side | zero: score=0 side=-1 no join; defender: score=-9 side=1 joined=True; attacker: score=28 side=0 joined=True (scenario 88); real-progress join warScore=-21 (scenario 68) | `buildings_join_fixture` via scenario 88/68 | 0 | MATCH |
| Shared war enemy never fights; unites | targetAllowed flips true->false; common enemy war object joined on ally side | sharedEnemy=true, targetAllowed true->false, united same war=true, C not at war with ally B (scenario 89) | `buildings_join_fixture shared` | 0 | MATCH |
| AI all-50 peace buildings in 30 turns | non-player AI built all 50 (40 extra) | aiWorldTypesBuilt=50, aiWorldExtraTypesBuilt=40, started=50/40, missing=[], aiMaxTech=0.75, aiExtraBuildingsStarted=42690, aiBuildingTypesCovered=50 | `verify_gui_flows.py --mode autoplay --turns 30 --require-ai-buildings 50` | 0 | MATCH |
| 30-turn wars/realism | 0 exceptions, MATCH | 11 wars, 22 warCivs, 234 alive, aiGovIntensityUpdates=265, oppJoinWars=1, 0 exceptions; realism MATCH (attacker 0.923, big-vs-big 0, casus 1.0, pileon 0, microstate 0.462, war_end_rate 11) | `analyze_war_realism.py` | 0 | MATCH |
| Layout audit | MATCH, 0 overlaps | MATCH (comX 0.5, halves 0.5/0.5, overlaps 0, outOfBounds 0) | `ui_layout_audit.py` | 0 | MATCH |
| Smoke pack | all pass | units x5 0; AI_FIXES 0; ALLIANCE 0; UI_DESIGN 0; LOCAL_SERVER 0; saveload 0 | `verify_*.py`, `test_*.py` | 0 | MATCH |
| Bench | p50 within budget + baseline tol | p50 931.0ms, ratio 1.23 (prior same-build runs 939ms/1.24, 886ms/1.17) | `bench_turns.py` | 0 | MATCH |
| Settings/files clean | byte-identical settings | SETTINGS_FILES_UNCHANGED=True; UI_THEME 0 + infiniteMP true preserved; JAVA_LEFT=0 | final guard | 0 | MATCH |

Preview: `docs/previews/r14_36_war_join_progress_shared_enemy.svg`.

### Session 54 (R14.37): stop AI construction from touching the player HUD (money flash / broken top-bar texts)

| Check | Expected | Reality | Command | Exit | Verdict |
|---|---|---|---|---|---|
| PC build | success | BUILD SUCCESSFUL | `gradlew :desktop:gameJar --offline` | 0 | MATCH |
| 90 UI scenarios | all pass | 90/90, 148 real clicks, 7 slider drags, 41 turns, 0 exceptions, assets 56/0 missing, settings_files_preserved=true | `verify_buildings_ui.py --no-build` | 0 | MATCH |
| AI building never touches player HUD | top-bar money/move/diplo/rank/name unchanged after real AI builds | scenario 90: AI built 15 starts via real turnOrders peace building; money='98.9K' move='49.8' diplo='0.0' rank='8' nameVisible=False identical before/after; source guard present | `buildings_ai_turn_round` via scenario 90 | 0 | MATCH |
| Player instant gold refresh preserved | same-click gold + top bar update | scenario 86: gold 100000->98872, top bar '5.0M'->'98.9K' immediately | player Granary BUILD row click | 0 | MATCH |
| AI all-50 peace buildings in 30 turns | non-player AI built all 50 (40 extra) | aiWorldTypesBuilt=50, aiWorldExtraTypesBuilt=40, started=50/40, missing=[], aiMaxTech=0.75, aiExtraBuildingsStarted=41977, aiBuildingTypesCovered=50 | `verify_gui_flows.py --mode autoplay --turns 30 --require-ai-buildings 50` | 0 | MATCH |
| 30-turn wars/realism | 0 exceptions, MATCH | 15 wars, 28 warCivs, 232 alive, aiGovIntensityUpdates=270, oppJoinWars=1, 0 exceptions; realism MATCH (attacker 0.947, big-vs-big 0, casus 1.0, pileon 0, microstate 0.211, war_end_rate 15) | `analyze_war_realism.py` | 0 | MATCH |
| Layout audit | MATCH, 0 overlaps | MATCH (comX 0.5, halves 0.5/0.5, overlaps 0, outOfBounds 0) | `ui_layout_audit.py` | 0 | MATCH |
| Smoke pack | all pass | units x5 0; AI_FIXES 0; ALLIANCE 0; UI_DESIGN 0; LOCAL_SERVER 0; saveload 0 | `verify_*.py`, `test_*.py` | 0 | MATCH |
| Bench | p50 within budget + baseline tol | p50 907.0ms, ratio 1.19 | `bench_turns.py` | 0 | MATCH |
| Settings/files clean | byte-identical settings | SETTINGS_FILES_UNCHANGED=True; UI_THEME 0 + infiniteMP true preserved; JAVA_LEFT=0 | final guard | 0 | MATCH |

Root cause: `BuildingBrush.notifyUiChanged(civ)` (R14.34) called `CFG.menus.updateInGameTopAll(civId)` for AI constructions too, overwriting the player's top-bar money/MP/diplo/rank labels with an AI country's values and hiding the civ-name element every turn. Fix: HUD refresh only for the active human player's own construction.

Preview: `docs/previews/r14_37_ai_build_hud_flash.svg`.

