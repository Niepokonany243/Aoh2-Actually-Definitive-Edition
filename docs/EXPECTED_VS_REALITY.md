# Expected vs Reality — latest verification (2026-12-21)

Task: swarm analysis of 33 perf logs for whole-world-war turn speed (PC + mobile)
+ zero-touch auto-test tool. Host: Windows, JDK 17.0.11, Python 3.12.6, adb binary
present but **no device/emulator attached**.

| # | Check | Expected | Reality (Actual) | Command | Exit | Verdict |
|---|---|---|---|---|---|---|
| 1 | Gate/parser unit tests | all cases pass | `ALL PASS` (16 checks: happy path, fake turns, missing turn, budget, DRIFT/FAIL regression, baseline config match/mismatch x4, seed error, parsers, stats) | `python scripts/test_bench_turns.py` | 0 | MATCH |
| 2 | PC build with new hooks (`TurnBench` + 6 one-line hook edits) | `BUILD SUCCESSFUL` | `BUILD SUCCESSFUL in 1m 18s`, build counter success 440 | `gradlew.bat :desktop:gameJar --offline` | 0 | MATCH |
| 2b | Shared `TurnBench.java` compiles for the mobile source set (`:mobile-core` compiles `output/age/**` with mobile overrides/exclusions) | `BUILD SUCCESSFUL` | `BUILD SUCCESSFUL in 17s` for `:core:compileJava :desktop:gameJar :mobile-core:compileJava` | `gradlew.bat :core:compileJava :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| 3 | Zero-touch PC bench, all-AI total war | seeds Earth14K 1440 with no clicks, >0 wars, consecutive turns, run reaches `{ev:done}` | header `provinces=13892, civs=1008, civsAlive0=1007, wars0=2101`; timed 5 turns; `warsMedian=1858`; `moveGroupsSum=8985`; anti-cheat A1–A5 all true | `python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --capture-baseline --no-build --timeout-sec 600` | 0 | MATCH |
| 4 | Baseline gate run, same config | baseline matched, within tolerance | `wallMs` median 2049 ms vs budget 5000 ms; `ratio=0.9947` vs baseline wall median 2060 ms; `simMs` median 182 ms; `moveGroups=8985`; verdict `MATCH` | `python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --budget-ms-per-turn 5000 --no-build --timeout-sec 600` | 0 | MATCH |
| 5 | Baseline config mismatch (turns=1 vs baseline turns=5) | typed setup error exit 2 | verdict `FAIL`, `ERR_BENCH_BASELINE_MISMATCH`, exit 2 (baseline not overwritten) | `python scripts/bench_turns.py --platform pc --turns 1 --warmup 0 --seed 1337 --budget-ms-per-turn 5000 --no-build --timeout-sec 300` | 2 | MATCH |
| 6 | Mobile lane without device | `SKIP:TERMUX` exit 3, desktop command preserved | verdict `SKIP:TERMUX`, exit 3, desktop command printed + in `summary.md`/`run.json` | `python scripts/bench_turns.py --platform mobile --turns 1 --warmup 0 --seed 1337 --no-build` | 3 | SKIP:TERMUX |
| 7 | Mobile on-device/emulator bench | p50/p95 wall, wars>0, moveGroups>0 on Android | not executed — no device/emulator attached, APK not installed/run in this task | `python scripts/bench_turns.py --platform mobile --emulator` (not run) | — | SKIP:TERMUX |
| 8 | Mobile APK rebuild (`:app:assembleDebug`) with `AndroidLauncher` extras hook | compiles | not rebuilt in this task (previous `emu_apk_build.log`: success 1m31s, 378 MB) — hook is 12 lines in `AndroidLauncher.onCreate` before `initialize()` | — | — | PARTIAL |
| 9 | Swarm log analysis of all 33 perf reports | all 33 parsed | 33/33 parsed by script; 990 s span; see `docs/PERF_FINDINGS.md` §1 | (temp python parser; archived logs in `logs/perf_archive_20261221/`) | 0 | MATCH |
| 10 | Working rules + ledger at root | `AI_RULES.md`, `RULES_CHANGELOG.jsonl` present | both created; 9 project-specific rules R13.1–R13.9 with triggers and verifying checks | file check | — | MATCH |

## Root causes of issues fixed during verification

- **`UnsupportedClassVersionError` class file 61.0 vs 52.0**: bundled `jre/` is Java 8; Gradle compiles with JDK 17. Fixed by `pick_java()` choosing a >=17 JVM (PATH first). Rule R13.1.
- **Second run exited instantly, 0-byte `game.log`**: stale `logs/sim_turns.jsonl` contained `{"ev":"done"}` from the first run, poll loop killed the new process. Fixed by deleting the dump before launch (and clearing logcat on mobile). Rule R13.2.
- **`wars0=0` despite `TOTAL_WARMODE=true`**: `buildNeighbors` runs as a deferred `SimpleTask`; same-frame seeding reached `newGamePrep()` with empty neighbour lists. Fixed by building neighbours synchronously before `Menu_CreateNewGame.newGame()`. Rule R13.3.
- **`battles=0` despite ~1,800 move groups/turn**: `battleReports`/`SAVE_REPORT` is populated only when a human player is attacker/defender. Fixed by counting executed move groups in `GameAction.turnMoves_MoveCurrentArmy` (`moveGroups`) and gating `A2` on `wars>0 && (battles>0 || moveGroups>0)`. Rule R13.4.
- **Spurious `DRIFT +20%`**: compared 5-turn median against 10-turn baseline. Fixed by enforcing exact config match (`ERR_BENCH_BASELINE_MISMATCH`, exit 2) and recapturing baseline at the same config. Rule R13.6.
- **Mobile no-device returned exit 2**: changed to `SKIP:TERMUX` exit 3 as specified for hosts without a device. Rule R13.7.

## Measured performance baseline (PC, Earth14K 1440, seed 1337, 2 warmup + 5 timed)

- `wallMs` median/p50 2049–2060 ms, p95 2227–2419 ms.
- `simMs` (`NewTurn.lastTurnTime`) median 172–182 ms, p95 ~237 ms.
- Phase medians: `Actions.turnOrders` ~360 ms, `Actions.buildAI_Data` ~56 ms, `NewTurn.updateCivs_Money` ~28 ms, `NewTurn.civLoop` ~9 ms, `NewTurn.diplomacy` ~2 ms.
- `moveGroups` ~1,800/turn; `warsMedian` ~1,858–1,862 at-war neighbour pairs; `battles` 0 (player-only counter).
- Derived: ~70% of wall (~1,450 ms) is `turnMoves` battle resolution on the GL thread + frame polling; worker AI (`Actions`) ~420 ms.
