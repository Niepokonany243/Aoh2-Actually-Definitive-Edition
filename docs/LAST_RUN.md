# Expected vs Reality — latest verification (2026-12-23 session 7)

Task: wars lingering with non-existing civilizations, default AI army-control
spending, and performance from the attached profiler reports.

Host: Windows, JDK 17.0.11, Python 3.12.6, adb present, **no device attached**.

| # | Check | Expected | Reality (Actual) | Command | Exit | Verdict |
|---|---|---|---|---|---|---|
| 1 | PC + mobile-core build | success | `BUILD SUCCESSFUL in 13s` (incremental) | `gradlew.bat :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| 2 | AI fixes parser/source unit tests | all pass | `ALL PASS` | `python scripts/test_verify_ai_fixes.py` | 0 | MATCH |
| 3 | AI in-game selftest (16 checks + 3 source checks) | all MATCH | `MATCH` 16/16; source checks MATCH | `python scripts/verify_ai_fixes.py --no-build --timeout-sec 300` | 0 | MATCH |
| 4 | Dead civ removed from wars | no war lists the dead civ; war unqueryable | `warBefore=3 deadProvs=0 stillListed=false warAfter=-1` (`war_dead_civ_cleaned`) | same | 0 | MATCH |
| 5 | Relation cache parity | cached reads equal set values and map | `read1=-42.5 read2=12.25 map=12.25` (`relation_cache_parity`) | same | 0 | MATCH |
| 6 | AI army spend mode | AI decides = full, 0% = move only, 10% = 10k, exact restore | `capAi=100000 cap0=0 cap10=10000 restoreNoSpend=50000 restoreSpent=44000` (`ai_army_spend_cap`) | same | 0 | MATCH |
| 7 | Alliance call-to-arms regression | 8/8 MATCH | 8/8 MATCH | `python scripts/verify_alliance_call.py --no-build --timeout-sec 300` | 0 | MATCH |
| 8 | PC benchmark gate | MATCH, wall p50 ≤ 1500 ms, ratio ≤ 1.25, A1–A5 | `MATCH`; wall p50 **536 ms**, sim p50 117 ms, ratio **1.05**, `ai.moveAtWar` 151 ms, `turnOrders_main` 227 ms, `buildAI_Data` 41 ms, `turnMoves.loop2` 41 ms | `python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --budget-ms-per-turn 1500 --no-build` | 0 | MATCH |
| 9 | Profiler-report analysis (85 attached reports) | identify hot spots / leak | main-thread rendering dominates; top app frames `Province.getArmyCivID1` 620, `getProvinceValue_Capital` 531, `drawCities_OnlyCapitals` 483, `draw_FogOfWarDiscovery` 321, `updateActiveCivilizationInfoInGame` 174, `updateRegionsInView` 139, `RegroupArmy.bfsFindPath` 138; heap sawtooth 350–950 MB reclaimed by GC, no monotonic leak | parse `logs/performance/perf_report_*.txt` | — | MATCH |
| 10 | Turn-path JFR samples | rank turn hot spots | `ConcurrentHashMap.get` (relations) top game-adjacent sample → primitive relation cache added; `Province.getArmyCivID1`, `Core.getProv`, `CopyOnWriteArrayList.elementAt` remain documented candidates | `jfr print --events jdk.ExecutionSample logs/alloc2.jfr` | — | MATCH |
| 11 | Mobile lane without device | `SKIP:TERMUX` exit 3 | `SKIP:TERMUX`, exit 3 | `python scripts/bench_turns.py --platform mobile --turns 1 --warmup 0 --no-build` | 3 | SKIP:TERMUX |
| 12 | Mobile on-device bench / APK rebuild | Android numbers / APK | not run: no device attached; APK not rebuilt | `--platform mobile --emulator` | — | SKIP:TERMUX / PARTIAL |
| 13 | Real-mouse GUI flows (brush, area war selection, AI army button) | interactive smoke | implemented; not automatable without a live click session | `scripts/verify_army_click.py` (not re-run) | — | PARTIAL |

## What changed (minimal diff)

- **Lingering wars:** `Core.cleanupWars` now removes any 0-province civilization from every war (previously only rebels), resets its relations, deletes wars with an empty side, and deletes "ghost" wars where no aggressor/defender pair is still at war.
- **AI army control default:** `AI_ARMY_CONTROL_SPEND_PERC` is now **-1 = AI decides (default, no cap)**, with 0 = move only and 1–100 = percent-of-gold cap; the Army-view button cycles `AI decides → 0% → 10% → 25% → 50% → 100%`.
- **Performance:** added a primitive read cache for `Civilization.getRelationD` (transient `float[]`/`boolean[]`, lazily built from the relation map, write-through, cleared on rebuild/load), removing `ConcurrentHashMap` hashing from one of the hottest turn paths while keeping save compatibility.

## Rules & Git state

- `AI_RULES.md` §13: R13.42 updated, R13.43–R13.44 added; `RULES_CHANGELOG.jsonl` entries appended (1 UPDATE, 2 ADD).
- Docs updated: `scripts/README.md`, `docs/PERF_FINDINGS.md`, `docs/LAST_RUN.md` (this report).
- Run artifacts under gitignored `logs/`; `game.jar` remains untracked build output.
- Known unverified neighbours: GUI flows, save/load round-trip, on-device mobile → PARTIAL / SKIP:TERMUX above.
