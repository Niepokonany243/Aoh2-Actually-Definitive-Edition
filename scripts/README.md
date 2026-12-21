# scripts/

Verification and stress harnesses (Python 3 stdlib, no external deps).

## `bench_turns.py` — zero-touch whole-world-war turn-speed bench

Boots straight into the worst case (Earth14K 1440: 13,892 provinces, 1,007 alive
civs, all-AI spectator, `TOTAL_WARMODE` => ~2,100 at-war neighbour pairs), advances
`warmup + turns` turns with no clicks or scenario menus, and gates the result.

- **Inputs / flags:** `--platform {pc,mobile,all}`, `--turns N` (default 20),
  `--warmup N` (3), `--seed INT` (1337), `--map Earth14K`,
  `--budget-ms-per-turn MS`, `--budget-p95-mult F` (2.0),
  `--regression-tol F` (0.15), `--baseline PATH`, `--capture-baseline`,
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
  (`ERR_BENCH_BASELINE_MISMATCH` exit 2 otherwise).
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
