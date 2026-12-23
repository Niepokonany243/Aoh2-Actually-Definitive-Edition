# scripts/

Verification and stress harnesses (Python 3 stdlib, no external deps).

## `bench_turns.py` — zero-touch whole-world-war turn-speed bench

Boots straight into the worst case (Earth14K 1440: 13,892 provinces, 1,007 alive
civs, all-AI spectator, `TOTAL_WARMODE` => ~2,100 at-war neighbour pairs), advances
`warmup + turns` turns with no clicks or scenario menus, and gates the result.

- **Inputs / flags:** `--platform {pc,mobile,all}`, `--turns N` (default 20),
  `--warmup N` (3), `--seed INT` (1337), `--map Earth14K`,
  `--budget-ms-per-turn MS`, `--budget-p95-mult F` (2.0),
  `--regression-tol F` (0.25; bench run-to-run wall variance is ~15-20%),
  `--baseline PATH`, `--capture-baseline`,
  `--no-build`, `--emulator`, `--serial`, `--timeout-sec`, `--out DIR`,
  `--keep-going`, `--force`.
- **In-game side:** `output/age/of/civilizations2/jakowski/lukasz/TurnBench.java`
  (`-Daoh2.bench.enabled=1 -Daoh2.bench.turns -Daoh2.bench.warmup -Daoh2.bench.seed
  -Daoh2.bench.scenarioTag`; on Android the same names as `am start --es` extras,
  converted to system properties by `AndroidLauncher`). Off by default: every hook is
  one branch, zero allocations.
- **Outputs:** `logs/sim_turns.jsonl` (one JSON per turn: `wallMs`, `simMs`,
  `phases{}`, `moveGroups`, `battles`, `wars`, `civsAlive`, `armiesMoving`,
  `heapDeltaMB`); mirrored as `[BENCHJSON] {...}` in `game.log` / logcat.
  Harness run artifacts: `logs/runs/<ts>/{run.json,summary.md,game.log,sim_turns.jsonl,perf/}`,
  baseline: `logs/runs/baseline-<platform>-<map>-<seed>.json`.
  All under gitignored `logs/`.
- **Gates (anti-cheat first):** A1 consecutive turns + warmup split; A2 `wars>0` and
  `battles>0 || moveGroups>0`; A3 provinces>10000 and civsAlive>=50% of start;
  A4 `simMs>0`, `wall>=0.5*sim`, moving>0 on >=50% turns; A5 `{ev:done}` + log.
  Budget and regression gates use `wallMs` (full turn cycle), `simMs` is reported.
  Regression baseline must match `platform+map+seed+turns+warmup`
  (`ERR_BENCH_BASELINE_MISMATCH` exit 2 otherwise). Bench trajectory is stochastic
  and settings-sensitive: materialise `War_GameData` for all TOTAL_WARMODE pairs,
  record `warObjects0`, and recapture baselines per environment (default
  `--regression-tol 0.25` reflects measured ~15–20% run-to-run wall jitter).
- **Phase diagnostics in JSONL:** `phases{}` includes `main.turnMoves`,
  `main.battleResolve` (nanosecond accumulated), `main.startNewTurn_End`,
  `main.simpleTasks`, `simple.{regions,neighbors,other}`, `Actions.turnOrders_*`,
  `turnMoves.loop1/2/tail`, `ai.moveAtWar/recruit/expandNeutral/regroupAfterRecruit/colonize`;
  `counts{}` has per-turn task counts.

## `verify_alliance_call.py` — diplomacy + grid parity selftest

Launches the game with `-Daoh2.bench.enabled=1 -Daoh2.selftest=alliance`
(`TurnBench.tryAllianceSelftest`): loads Earth14K 1440, builds a 4-member defender
alliance attacked by 5 countries at once, a 4-member alliance whose member joins an
existing war, and a `setProviPoint` grid-vs-linear parity sample.

- **Checks (8):** `defence_5_attackers_all_members_called` ×3, `defence_repeat_notify_deduped`,
  `join_war_all_alliance_members_called` ×3, `provi_point_grid_parity`.
- **Exit codes:** `0` MATCH, `1` FAIL (`ERR_ALLIANCE_*`, `ERR_SELFTEST_*`), `2` setup
  (`ERR_ALLIANCE_BUILD_FAIL`, `ERR_ALLIANCE_NO_JAR`).
- **Outputs:** `logs/runs/<ts>_alliance/{run.json,summary.md,game.log,selftest.jsonl}`.
- **Unit tests:** `scripts/test_verify_alliance_call.py` (fixtures for pass, failed
  check, missing done/header, error record, empty records → `ERR_ALLIANCE_NO_RECORDS`).

## `verify_gui_flows.py` — automated GUI/game flows (no screenshots)

Launches the real game hidden (`-Daoh2.smoke=1`) with an existing save
(`-Daoh2.autoLoad=<n>`) and drives the real menu state machines:

- `--mode autoplay --turns N` (`-Daoh2.autoPlayTurns=N`): plays N turns as the
  save's country, running AI army actions each turn (move at war, regroup at
  peace, recruit, regroup-after-recruit), then ends the turn. Fails on any
  exception, a stalled turn, or if the turn did not advance.
- `--mode saveload` (`-Daoh2.saveLoadTest=1`): opens the real save menu, waits
  for the 26-step save state machine, reloads the new save through the real load
  menu and compares turn / player civ / civs / provinces / gold before vs after.
- **Exit codes:** `0` MATCH, `1` FAIL (`ERR_GUI_*`), `2` setup.
- **Outputs:** `logs/runs/<ts>_gui_<mode>/{run.json,summary.md,game.log,records.jsonl}`.
- **Unit tests:** `scripts/test_verify_gui_flows.py`.

## `verify_ai_fixes.py` — AI war / peace / sea invasion selftest

Launches the game with `-Daoh2.bench.enabled=1 -Daoh2.selftest=ai_fixes`
(`TurnBench.tryAiFixesSelftest`): loads Earth14K 1440 and exercises:

- **Checks (16 + static source checks):** `rank_avoid_divisors`, `rank_avoid_suppression_roll`,
  `legacy_declare_war_dispatch`, `proxy_war_offer_created`,
  `proxy_war_proxy_declares_sponsor_stays_out`,
  `sea_invasion_land_border_low_gold_mission`, `sea_invasion_poor_sends_army`,
  `peace_disband_to_military_target`, `multi_attacker_survivors_kept`,
  `peace_ends_war_and_cleans_war_object`, `click_hold_window`,
  `input_selection_reset_after_turn`, `auto_peace_player_guard`,
  `ai_army_spend_cap`, `relation_cache_parity`, `war_dead_civ_cleaned`; plus source
  checks `source_new_declare_war_removed`, `source_new_game_options_aligned`,
  `source_auto_peace_removed_and_input_reset`.
- **Exit codes:** `0` MATCH, `1` FAIL (`ERR_AI_FIXES_*`), `2` setup
  (`ERR_AI_FIXES_BUILD_FAIL`, `ERR_AI_FIXES_NO_JAR`).
- **Outputs:** `logs/runs/<ts>_ai_fixes/{run.json,summary.md,game.log,selftest.jsonl}`.
- **Unit tests:** `scripts/test_verify_ai_fixes.py` (pass/failed check/missing
  done/error/empty/missing header/done failed/source check).
- **Exit codes:** `0` MATCH / BASELINE_CAPTURED, `1` FAIL / DRIFT (budget, regression,
  anti-cheat `ERR_BENCH_FAKE_TURNS`, seed `ERR_BENCH_SEED`), `2` setup
  (`ERR_BENCH_NO_JAR`, `ERR_BENCH_BUILD_FAIL`, `ERR_BENCH_NO_APK`,
  `ERR_BENCH_BASELINE_MISMATCH`, `ERR_BENCH_SETUP`), `3` `SKIP:TERMUX`
  (mobile lane without adb/device; desktop command printed and saved in summary).
- **Invariants:** never PASS when a stress precondition is off (no wars / no moves /
  wrong map); never overwrite an existing baseline without `--force`; stale
  `sim_turns.jsonl` is deleted before each launch; PC uses a >=17 JVM (bundled `jre/`
  is Java 8).

## `test_bench_turns.py` — unit tests for gates/parsers (no game launch)

Covers happy path, fake turns (no move groups), missing turn, budget fail, DRIFT vs
FAIL regression ratios, baseline config mismatch, seed error, BENCHJSON/logcat and
JSONL parsers, quantile stats. `ALL PASS`, exit 0.

## `verify_army_click.py` (existing)

Win32 click-driven UI check for the army choose-destination flow; reads `[autoChoose]`
/ `[chooseMode]` diagnostics from the game log. Not used by the bench.

## Android lane

```
python scripts/bench_turns.py --platform mobile --emulator [--serial SERIAL]
```
Builds `:app:assembleDebug` with `-PemulatorAbis`, installs via adb, launches with
`am start -n aoc.kingdoms.lukasz.jakowski.android/.AndroidLauncher --es aoh2.bench.enabled 1 ...`,
parses `[BENCHJSON]` from logcat and pulls
`/sdcard/Download/AoH2/performance/sim_turns.jsonl` as the primary source.
On hosts without a device/emulator the lane exits `3` (`SKIP:TERMUX`).
