# Expected vs Reality — latest verification (2026-12-23 session 4)

Task: fix PC lost single clicks, the disappearing main attacker army when attacking
alongside allies, the New Game options misalignment after removing the AI
war-declaration rows, and analyse/optimise turn performance.

Host: Windows, JDK 17.0.11, Python 3.12.6, adb present, **no device attached**.

| # | Check | Expected | Reality (Actual) | Command | Exit | Verdict |
|---|---|---|---|---|---|---|
| 1 | PC + mobile-core build | success | `BUILD SUCCESSFUL in 51s` (full after Java edits), final incremental `1s` | `gradlew.bat :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| 2 | AI fixes parser/source unit tests | all pass | `ALL PASS` (9 cases incl. 2 source checks) | `python scripts/test_verify_ai_fixes.py` | 0 | MATCH |
| 3 | Bench gate/parser unit tests | all pass | `ALL PASS` | `python scripts/test_bench_turns.py` | 0 | MATCH |
| 4 | Alliance selftest parser unit tests | all pass | `ALL PASS` | `python scripts/test_verify_alliance_call.py` | 0 | MATCH |
| 5 | AI in-game selftest (10 checks + 2 source checks) | all MATCH | `MATCH` 10/10 checks; source checks MATCH | `python scripts/verify_ai_fixes.py --no-build --timeout-sec 300` | 0 | MATCH |
| 6 | Slow desktop click accepted | desktop 800 ms click is a click; touch 800 ms is not; > max not; drag not | `desktop800=true touch800=false tooLong=false drag=false` (`click_hold_window`) | same | 0 | MATCH |
| 7 | Multi-attacker survivors | both allied attackers keep armies | with fix `atkA=1999966 atkB=999983` (`multi_attacker_survivors_kept`); **without fix re-run: `atkA=0 atkB=999983`** (regression caught) | same (fix temporarily disabled to prove the check) | 0 | MATCH |
| 8 | New Game options alignment | unique in-range text targets, no removed war rows | `elements=60 targets=59 duplicates=[] inRange=true noRemovedKeys=true`; HEAD version would fail (`duplicates=[55,58,59]`, removed keys referenced) | `python scripts/verify_ai_fixes.py --no-build` | 0 | MATCH |
| 9 | Alliance call-to-arms regression | 8/8 MATCH | 8/8 MATCH | `python scripts/verify_alliance_call.py --no-build --timeout-sec 300` | 0 | MATCH |
| 10 | PC benchmark gate | MATCH, wall p50 ≤ 1500 ms, ratio ≤ 1.25, A1–A5 | `MATCH`; wall p50 **535 ms**, p95 715.8 ms, sim p50 95 ms, moveGroups 339, warsMedian 2100, ratio **1.05**, A1–A5 true | `python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --budget-ms-per-turn 1500 --no-build` | 0 | MATCH |
| 11 | Cross-module logs after final runs | no exceptions/ERR | no `Exception`/`ERROR`/`FATAL` in bench game log | `Select-String game.log` | — | MATCH |
| 12 | Mobile lane without device | `SKIP:TERMUX` exit 3 | `SKIP:TERMUX`, exit 3 | `python scripts/bench_turns.py --platform mobile --turns 1 --warmup 0 --no-build` | 3 | SKIP:TERMUX |
| 13 | Mobile on-device bench / APK rebuild | Android numbers / APK | not run: no device attached; APK not rebuilt (shared source compiled in `:mobile-core`) | `--platform mobile --emulator` | — | SKIP:TERMUX / PARTIAL |
| 14 | GUI click E2E with a real mouse | end-to-end click | selftest covers the click acceptance math; real mouse interaction not automatable here | `scripts/verify_army_click.py` (not re-run) | — | PARTIAL |
| 15 | Concurrent bench + alliance selftest | isolated runs | `FAIL timed n=0` (both write `logs/sim_turns.jsonl`, mixed records); sequential reruns MATCH (rule R13.29) | parallel invocation | 1 | FAIL (resolved: run harnesses sequentially) |

## What changed (minimal diff)

- **PC click loss (`TouchManager`):** province selection only accepted releases within 350 ms of mouse-down; desktop now allows 2000 ms (`CLICK_MAX_HOLD_MS_DESKTOP`) through `isClickWithinLimits`, touch keeps 350 ms, drag distance (`PADD*DENSITY`) unchanged.
- **Main attacker army disappearing (`GameAction.turnMoves_MoveCurrentArmy_Impl`):** in the multi-civ won battle branch, ownership changes (`updateArmy4(0)`, `setCivId`) cleared the province army list and only secondary attackers were restored. All attackers' proportional survivors are now placed after ownership handling (main gets `mainAttackerRemaining`, others `floor(share)`, clamped ≥ 0). Added `GameAction.selftestRunMoveUnits` hook.
- **New Game options (`Menu_CreateNewGame_Options2`):** after deleting the two war-declaration rows, hardcoded `getMenuElem(N)` labels still pointed at old indices (duplicates 55/58/59, nukes..vassal-independence off by 2, removed `UseNewAIWarDeclarationSystem`/`OldAIWar` texts). All labels now follow element order.
- **Performance (`AIPlaystyle.moveAtWar`):** replaced two O(F²) selection loops (front sorting, score ordering) with stable descending sorts O(F log F); same max-first ordering, earliest index on ties.

## Rules & Git state

- `AI_RULES.md` §13 rules R13.25–R13.29 added; `RULES_CHANGELOG.jsonl` ledger entries appended.
- Docs updated: `scripts/README.md`, `docs/PERF_FINDINGS.md`, `docs/LAST_RUN.md` (this report).
- Run artifacts under gitignored `logs/`; `game.jar` remains untracked build output.
- Known unverified neighbours: real-mouse GUI E2E, save/load round-trip, on-device mobile bench/APK → PARTIAL / SKIP:TERMUX above.
