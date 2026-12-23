# Expected vs Reality — latest verification (2026-12-23 session 5)

Task: fix clicks needing two presses (HUD/armies after a turn), remove the buggy
auto peace, and reduce long-game stutters after Next Turn.

Host: Windows, JDK 17.0.11, Python 3.12.6, adb present, **no device attached**.

| # | Check | Expected | Reality (Actual) | Command | Exit | Verdict |
|---|---|---|---|---|---|---|
| 1 | PC + mobile-core build | success | `BUILD SUCCESSFUL in 59s` (incremental) | `gradlew.bat :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| 2 | AI fixes parser/source unit tests | all pass | `ALL PASS` (9 cases incl. 3 source checks) | `python scripts/test_verify_ai_fixes.py` | 0 | MATCH |
| 3 | Bench gate/parser unit tests | all pass | `ALL PASS` | `python scripts/test_bench_turns.py` | 0 | MATCH |
| 4 | Alliance selftest parser unit tests | all pass | `ALL PASS` | `python scripts/test_verify_alliance_call.py` | 0 | MATCH |
| 5 | AI in-game selftest (12 checks + 3 source checks) | all MATCH | `MATCH` 12/12 checks; source checks MATCH | `python scripts/verify_ai_fixes.py --no-build --timeout-sec 300` | 0 | MATCH |
| 6 | Stale selection cleared at turn start | choose/regroup modes false, `lMABX` empty | `chooseMode=false regroupMode=false lMABX=0` (`input_selection_reset_after_turn`) | same | 0 | MATCH |
| 7 | Auto peace removed + war cleanup | no auto-peace generator/response; peace removes pair from war | `noAutoPeace=True turnReset=True`; `atWarBefore=true atWarAfter=false warBefore=2 warAfter=-1 otherEnemyBefore=true otherEnemyAfter=true` (`peace_ends_war_and_cleans_war_object`) | same | 0 | MATCH |
| 8 | Alliance call-to-arms regression | 8/8 MATCH | 8/8 MATCH | `python scripts/verify_alliance_call.py --no-build --timeout-sec 300` | 0 | MATCH |
| 9 | Long-game allocation churn (30 total-war turns) | no live leak; less garbage per turn | heap after GC stable (~350 MB); `heapDeltaMB` median **~46–53 → ~28–41 MB/turn**; 2 GCs totalling ~40 ms over 30 turns (`heapUsedMB/gcTimeMs/gcCount` telemetry) | direct `java -Daoh2.bench.turns=30 ... -jar game.jar` | 0 | MATCH (improved) |
| 10 | PC benchmark gate | MATCH, wall p50 ≤ 1500 ms, ratio ≤ 1.25, A1–A5 | `MATCH`; wall p50 **572 ms**, sim p50 105 ms, ratio **1.12**, A1–A5 true | `python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --budget-ms-per-turn 1500 --no-build` | 0 | MATCH |
| 11 | Cross-module logs after final runs | no exceptions/ERR | no `Exception`/`ERROR`/`FATAL` in bench game log | `Select-String game.log` | — | MATCH |
| 12 | Mobile lane without device | `SKIP:TERMUX` exit 3 | `SKIP:TERMUX`, exit 3 | `python scripts/bench_turns.py --platform mobile --turns 1 --warmup 0 --no-build` | 3 | SKIP:TERMUX |
| 13 | Mobile on-device bench / APK rebuild | Android numbers / APK | not run: no device attached; APK not rebuilt (shared source compiled in `:mobile-core`) | `--platform mobile --emulator` | — | SKIP:TERMUX / PARTIAL |
| 14 | Real-mouse GUI double-click E2E | one click registers | not automatable without driving the live window; selftest covers the selection reset and click-window math | `scripts/verify_army_click.py` (not re-run) | — | PARTIAL |

## What changed (minimal diff)

- **Double-click (armies + HUD after a turn):** stale `chooseProvinceMode`/`regroupArmyMode`/`lMABX` selection from the previous turn swallowed the first click. `GameAction.startNewTurn_End` now calls `GameAction.resetInputSelectionState()` (reset choose data, regroup data, selected armies).
- **Auto peace:** removed `AI.checkWarsLookingForPeace`/`addPeaceMessage` and the AI `WE_CAN_SIGN_PEACE(_STATUS_QUO)` auto-treaty branch. `Core.acceptPeaceOffer` now fixes the message-removal typo and calls `cleanupWarParticipants_AfterPeace`: participants with no remaining enemy are removed and the war is deleted when a side is empty.
- **Stutter/allocation:** JFR allocation sampling showed `Civilization.getRelationD` boxing 276 MB of `Integer` and `Civilization_Region` allocating 89 MB of `Vector2` plus a `GlyphLayout`/String per civ-name character. Added a shared growable `Integer[]` key cache for relation lookups, thread-local `float[]` spline scratch, and a reused thread-local `GlyphLayout` with an allocation-free one-char `CharSequence`. Bench now records `heapUsedMB`, `heapDeltaMB`, `gcTimeMs`, `gcCount`.

## Rules & Git state

- `AI_RULES.md` §13 rules R13.30–R13.34 added; `RULES_CHANGELOG.jsonl` ledger entries appended.
- Docs updated: `scripts/README.md`, `docs/PERF_FINDINGS.md`, `docs/LAST_RUN.md` (this report).
- Run artifacts under gitignored `logs/`; `game.jar` remains untracked build output.
- Known unverified neighbours: real-mouse GUI E2E, save/load round-trip, on-device mobile bench/APK → PARTIAL / SKIP:TERMUX above.
