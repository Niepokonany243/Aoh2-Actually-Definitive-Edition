# Expected vs Reality — latest verification (2026-12-23 session 6)

Task: clicks needing two presses, auto peace still ending player/allied wars,
liberate-vassal opening the diplomacy editor, brush not painting, long-game
stutter, AI-controlled player army, area war declaration on many countries, and
removing alliance/union limits.

Host: Windows, JDK 17.0.11, Python 3.12.6, adb present, **no device attached**.

| # | Check | Expected | Reality (Actual) | Command | Exit | Verdict |
|---|---|---|---|---|---|---|
| 1 | PC + mobile-core build | success | `BUILD SUCCESSFUL in 12s` (incremental) | `gradlew.bat :desktop:gameJar :mobile-core:compileJava --offline` | 0 | MATCH |
| 2 | AI fixes parser/source unit tests | all pass | `ALL PASS` | `python scripts/test_verify_ai_fixes.py` | 0 | MATCH |
| 3 | Bench gate/parser unit tests | all pass | `ALL PASS` | `python scripts/test_bench_turns.py` | 0 | MATCH |
| 4 | Alliance selftest parser unit tests | all pass | `ALL PASS` | `python scripts/test_verify_alliance_call.py` | 0 | MATCH |
| 5 | AI in-game selftest (13 checks + 3 source checks) | all MATCH | `MATCH` 13/13; source checks MATCH | `python scripts/verify_ai_fixes.py --no-build --timeout-sec 300` | 0 | MATCH |
| 6 | Click hold window | desktop 800 ms and 10 min accepted; touch 800 ms rejected; drag rejected | `desktop800=true touch800=false desktop10min=true drag=false` (`click_hold_window`) | same | 0 | MATCH |
| 7 | Auto peace policy | player war blocked, AI-only allowed | `playerInvolvedMayAccept=false aiOnlyMayAccept=true` (`auto_peace_player_guard`) | same | 0 | MATCH |
| 8 | Peace removes pair from war | pair gone, other enemy keeps war | `warBefore=2 warAfter=-1 otherEnemyBefore=true otherEnemyAfter=true` (`peace_ends_war_and_cleans_war_object`) | same | 0 | MATCH |
| 9 | Stale selection cleared at turn start | choose/regroup false, `lMABX` empty | `chooseMode=false regroupMode=false lMABX=0` (`input_selection_reset_after_turn`) | same | 0 | MATCH |
| 10 | Alliance call-to-arms regression | 8/8 MATCH | 8/8 MATCH | `python scripts/verify_alliance_call.py --no-build --timeout-sec 300` | 0 | MATCH |
| 11 | PC benchmark gate | MATCH, wall p50 ≤ 1500 ms, ratio ≤ 1.25, A1–A5 | `MATCH`; wall p50 **565 ms**, sim p50 107 ms, ratio **1.11**, A1–A5 true | `python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --budget-ms-per-turn 1500 --no-build` | 0 | MATCH |
| 12 | Long-run stability (300 total-war turns) | no unbounded growth / no broken turns | 302 turns completed; wall median first25 **491 ms** → last25 **291 ms**; `moveAtWar` 147→88 ms; missions 16→19, regroup 9→11, messages 1468→1848 (bounded); 22 GCs / 288 ms total; max wall 721 ms | direct `java -Daoh2.bench.turns=300 ... -jar game.jar` | 0 | MATCH |
| 13 | Cross-module logs after final runs | no exceptions/ERR | no `Exception`/`ERROR`/`FATAL` in bench game log | `Select-String game.log` | — | MATCH |
| 14 | Mobile lane without device | `SKIP:TERMUX` exit 3 | `SKIP:TERMUX`, exit 3 | `python scripts/bench_turns.py --platform mobile --turns 1 --warmup 0 --no-build` | 3 | SKIP:TERMUX |
| 15 | Mobile on-device bench / APK rebuild | Android numbers / APK | not run: no device attached; APK not rebuilt | `--platform mobile --emulator` | — | SKIP:TERMUX / PARTIAL |
| 16 | Brush painting, liberate-vassal dialog, area war selection, AI-controlled army | working UI flows | implemented; GUI flows cannot be driven without a live click session (no automated UI harness for these menus) | `scripts/verify_army_click.py` (not re-run) | — | PARTIAL |

## What changed (minimal diff)

- **Clicks:** desktop click acceptance is no longer time-limited (a long hold or GC pause used to be rejected); drag distance still distinguishes drags. `Touch.resetAllModes()` now clears stuck pointer/pinch state so a lost touchUp cannot swallow the next click.
- **Stale selection:** turn start already resets choose/regroup modes and selected armies (`resetInputSelectionState`).
- **Brush:** when the cursor returns to a paintable province, `actionBrushMove` is cleared so painting resumes (all brush extra-actions).
- **Auto peace:** AI may not accept a peace treaty when any participant is a player (`aiMayAutoAcceptPeaceTreaty`, `respondToMessages` guard, `acceptPeaceTreaty` guard). `acceptPeaceOffer` cleans participants and deletes empty wars.
- **Liberate vassal:** the Decisions menu button now opens the liberation dialog instead of Manage Diplomacy → Vassals.
- **AI-controlled army:** the existing "Army controlled by AI" option (Army view) now also regroups armies at peace, not only at war, and says so in its hover.
- **Area war selection:** DeclareWar / PrepareForWar in the trade request side panel now open the map province selector in brush mode; provinces of any country can be painted and are converted to `lDeclareWarOnCivID` / `lPrepareForWarCivID` on back.
- **Limits:** union count / second-union province limits default to `Integer.MAX_VALUE`; alliance proposal province limit defaults to 0 (no limit).
- **Bench:** turn records now include `warObjects`, `missions`, `regroupArmies`, `messages`, `heapUsedMB`, `gcTimeMs`, `gcCount` for long-run analysis.

## Rules & Git state

- `AI_RULES.md` §13 rules R13.35–R13.41 added; `RULES_CHANGELOG.jsonl` ledger entries appended.
- Docs updated: `scripts/README.md`, `docs/LAST_RUN.md` (this report), `docs/PERF_FINDINGS.md`.
- Run artifacts under gitignored `logs/`; `game.jar` remains untracked build output.
- Known unverified neighbours: brush/liberate/area-select/AI-army GUI flows (PARTIAL), save/load round-trip, on-device mobile (SKIP:TERMUX).
