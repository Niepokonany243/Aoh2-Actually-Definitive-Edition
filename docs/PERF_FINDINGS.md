# Turn-speed findings — whole-world-at-war (PC + mobile)

Source: swarm analysis of the 33 perf reports `perf_report_20261221_17*.txt`
(990 s, archived in `logs/perf_archive_20261221/`), static code map of the turn
pipeline, and the new zero-touch bench baseline (`logs/runs/baseline-pc-Earth14K-1337.json`).

## 1. What the 33 perf logs show (PC, 8 cores, Earth14K)

- Turns are discrete bursts, not continuous simulation: only 4/33 windows are
  turn-peak and 5/33 shoulders; in 24/33 windows all 16 `aoh2-desktop-*` workers
  are at exactly 0 ms CPU (`ThreadPoolExecutor#getTask` parked). Workers are active
  in 9/33 windows and never more than 10/16 at once (`aoh2-desktop-3` and `-10`
  never received work).
- 93.7% of all thread CPU is `main` (216.7 s of 231.3 s); workers contribute 14.6 s
  (6.3%). Strict turn/AI leaf samples are only 50 hits = 2.5% of non-idle samples —
  battle resolution runs on the GL thread and is almost invisible to the sampler.
- Heap is a sawtooth, no leak: +24 MB per 30 s window in steady render, then GC drops
  of 140–368 MB only in turn windows (~1.8 GB reclaimed in 7 events over 16.5 min);
  post-GC floor flat at 343–371 MB. Allocation rate is high: 100 MB/min all threads,
  390 MB in the worst 30 s window -> GC pauses are part of turn spikes.
- Non-idle leaves are render-bound: `Image#drawO` 17.4%, `BufferUtils#copyJni` 10.3%,
  `glBindTexture` 8.4%, `nglVertexAttribPointer` 5.1%; top-9 = 61.7%. Steady render
  burns ~24% of one core at vsync. Caller `hits` are lower bounds — the profiler
  prints only the top 60 frames (`PerfAnalyzer.java:568-582`).

## 2. New bench measurement (PC, zero-touch, Earth14K 1440, seed 1337)

Baseline: 13,892 provinces, 1,008 civs, 1,007 alive, 2,101 at-war neighbour pairs;
2 warmup + 5 timed turns (`wallMs` = full Next-Turn cycle, `simMs` = `NewTurn` only).

| Metric | Value |
|---|---|
| `wallMs` median / p50 / p95 / max | 2060 / 2060 / 2419 / ~2900 ms |
| `simMs` (`NewTurn.lastTurnTime`) median / p95 | 172 / ~236 ms |
| `Actions.buildAI_Data` median | ~56 ms |
| `Actions.turnOrders` median | ~360 ms |
| `NewTurn.updateCivs_Money` / `civLoop` / `diplomacy` median | 28 / 9 / 2 ms |
| `moveGroups` executed per turn (`turnMoves_MoveCurrentArmy`) | ~1,800 |
| `battles` (`battleReports`) | 0 by design in spectator (player-only counter) |

Derived split of the ~2,050 ms wall: `Actions` ~420 ms (worker) + `NewTurn` ~180 ms
(worker) leaves **~1,450 ms (~70%)** in `turnMoves` battle resolution on the GL
thread + frame polling/`startNewTurn_End`. The stack-sampled 33-window corpus and
the phase-timed bench agree on the shape: worker-side AI is 300–600 ms, the
user-visible turn is dominated by main-thread work.

## 3. Ranked PC improvements (file:line evidence in code map)

| # | Hotspot | Evidence | Fix class | Impact/Risk |
|---|---|---|---|---|
| 1 | `GameAction.turnMoves()` — all battles sequential on GL thread; O(all civs) puppet scan per move group, O(U) `ArrayList.remove` per order, boxed `Report_Data` per battle | `GameAction.java:1089-1371`, `:1145-1156`, `:1253-1264`, `:1901+` | Pre-group orders by destination in `Actions`; puppet→members index; move resolution off the render thread with a per-frame apply budget; primitive/reused report buffers | **Largest measured share (~1.45 s/turn)**; medium risk |
| 2 | `parallelRange` from a worker thread uses 2 of 16 threads (single global `parallelCoordinator` AtomicBoolean; 14 threads parked) | `GameTaskScheduler.java:51-107`, call sites `NewTurn.java:754` (13,892 provs), `AI.java:338`, `GameAction.java:491` | Recursive/depth-limited splitting or work-stealing instead of single helper split; consider `cores` not `2×cores` workers | High, low–medium risk; unlocks all parallel phases |
| 3 | `AI.turnOrders*` whole AI is one sequential loop per civ (`moveAtWar`, regroup BFS, recruit) | `AI/AI.java:110-215`, `AIPlaystyle.java:151-330`, `:622-700` | Parallel partition by civ after #2; per-civ scratch isolation; lock only at shared writes | High (~360 ms median, up to 1 s+ in long wars); medium risk |
| 4 | Every army change rescans the whole civ (`updateNumberOfUnits` O(P_civ)), takes global `GLYPH_LAYOUT_LOCK`, allocates `"" + army` | `Province.java:3109-3144`, `Civilization.java:3007-3019`, `Province_Army.java:84-88`, `CFG.java:800-817` | Incremental `numOfUnits` delta; lazy/dirty army width; cached short-army strings; drop per-element synchronized in `getArmyInAnotherProviP` | High multiplicative cost on every move/battle; low risk |
| 5 | `AI.buildAI_Data` — full 13,892-province scan with ~7 boxed-hashmap diplomacy lookups per neighbour, sequential | `AI/AI.java:329-552`, `:554-729`, `Core.java:14890-15054` | Per-turn primitive relation/at-war matrix (`float[][]`/bitset) built once; parallel `buildProvinceData` with per-thread accumulators; stamp-based frontline dedup | Medium (~56 ms baseline, grows with wars); base for #3 |
| 6 | `moveAtWar` O(F²) dedup/sorts, per-query linear scans of moveUnits/regroup/missions, dozens of boxed scratch lists | `AIPlaystyle.java:3214+`, `:7022-7044`, `:3736-3746`, `Civilization.java:2903-2909` | Generation-stamp `int[]` dedup; primitive sort; per-turn `movingArmyTo[]`/`extraMoved[]` indexes; thread-local scratch reuse | Medium-high under total war |
| 7 | `RegroupArmy` BFS fills 13,892-entry arrays per search and hash-checks relations per neighbour; legacy shared `wasInProv` blocks parallel AI | `RegroupArmy.java:31-220`, `:264-274`, `GV_InGame.java:83` | Generation-stamp visited/parent; per-civ friendly bitset per phase; radius cap/A*; per-turn route memo | Medium |
| 8 | `NewTurn` long sequential civ loop + full scans; money/upkeep do `Math.pow` per province | `NewTurn.java:102-302`, `GameUpdate.java:428-453`, `:75-104`, `:689-708` | Dirty-flag incremental income/upkeep; cached/exp lookup for pow; parallel civ loop after #2; desktop parity for Android-only parallel money update | Low-medium |
| 9 | Render competes during turns: desktop borders draw one `SpriteBatch.draw` per segment (`drawSegment`); capital flags loop all civs/frame; `ProvinceMesh.updateAllStates()` every frame | `ProvinceBorder.java:539-551,696-747`, `Core.java:7447-7450`, `RenderProvince.java:1417-1419` | Enable existing vertex-batch path on desktop; use `VisibleProvinceCache` capitals; skip upload when dirty span off-screen; throttle UI render during `LOAD_AI_RTO`/`TURN_ACTIONS` | Medium (frees main thread between/within turns) |
| 10 | Main-thread `SimpleTask` drain rebuilds whole-civ regions/neighbours per conquest with no frame budget; string-concat dedup keys | `Core.java:487,699-728,4453-4454,16757-16794`, `NewTurn.java:470-492`, `Civilization_Region.java:166-303`, `CivilizationsNeighbors.java:13-52` | Incremental region update; stamp/BitSet dedup; budget drain (the unused `FrameWorkScheduler` was intended for this) or move to workers | Medium (removes hitches during total war) |

Lowest-risk first wins already available in the tree: desktop build is missing
Android-only optimisations (parallel money update, border vertex batching, visible
capital cache) and two "scheduler" classes (`FrameWorkScheduler`, `TurnThreads/`)
are dead code on both ports (`TurnThreads/*` has zero live callers; real path is
`GameTaskScheduler.submit` + `Parallel.range`).

## 4. Ranked mobile-port findings

Source layout: `output/` is canonical; PC and mobile compile the same `output/age/**`
(2,332/2,345 files identical). Mobile-only divergence is 6 overrides in
`output/mobile-core/src/main/java/.../lukasz/` plus a forked `ProvinceMesh` in
`output/mobile-port/` (similarity 0.29 vs PC, already drifted; the shipped `:app`
APK depends on `:mobile-port`, **not** `:mobile-core` — benchmark the right module).

| # | Finding | Evidence | Fix class |
|---|---|---|---|
| M1 | Worker ceiling 2–4 at `NORM-1` priority vs desktop `2×cores`; fixed at install time, no core/thermal adaptation | `AndroidLauncher.java:64-69`, `PerformanceOverlay` (display-only temps) | Raise workers on big.LITTLE (cap by big-core count, keep priority below GL), adaptive worker count from thermal signal |
| M2 | 1-worker default pool + `Core.NUM_THREADS` frozen at class load — any non-launcher harness silently measures single-threaded turns | `GameTaskScheduler.java:21`, `Core.java:181` | Install pool before any `Core` touch (harness must go through launcher path); make `NUM_THREADS` read live parallelism |
| M3 | Mobile runs `runRevolts()` on the GL thread (PC runs it on a worker) and rebuilds minimap on the render thread (mobile cadence every 30 turns) | `GameAction.java:3033-3035`, `Actions.java:31-33`, `GameAction.java:3104` | Move `runRevolts()` to the Actions task on Android; rebuild minimap on worker/off-frame |
| M4 | No CPU attribution on mobile: `PerfAnalyzer` override is heap-only (native stack dumps SIGSEGV ART), `AndroidPerfTracer` is render-only and never feeds its `AI` phase, `GameLogger` file rate-limit (30 lines/s) drops PERF lines under load, reports wiped on every restart | `output/mobile-core/.../PerfAnalyzer.java:492-503`, `AndroidPerfTracer`, `GameLogger.java` override, `AndroidLauncher.java:54` | The new `TurnBench` fills this gap on mobile (per-turn `wallMs`/`simMs`/`phases{}`/`moveGroups`/`wars` via shared `output/age` code, logcat mirror + `Download/AoH2/performance/sim_turns.jsonl`); pull artifacts before restart |
| M5 | `:mobile-port` `ProvinceMesh` fork (ratio 0.29 vs PC, PC edited later) — shipped APK diverges from PC rendering code | `output/mobile-port/.../ProvinceMesh.java`, `settings.gradle`, `output/android/build.gradle:126` | Re-base fork on PC `ProvinceMesh` or port PC fixes to both; add parity gate |
| M6 | Render-budget machinery present but disabled/dead: `MobileRenderBudget.setEnabled(false)` unconditionally, consumers only in non-compiled `.bak`; `OverlayTextCache` zero callers | `AoCGame.java:192`, `MobileRenderBudget`, `OverlayTextCache` | Enable `MobileRenderBudget` for pan/zoom degradation on low-end; wire overlay text cache or delete it |
| M7 | Mali / <4096-texture devices fall back to 1024² flag atlas = 256 slots with LRU eviction; >256-civ Earth14K causes mid-game re-render churn (PC preloads all flags) | mobile `FlagAtlas.java` init, PC `FlagAtlas.java` | Keep lazy load; raise atlas budget/test churn or decode directly to small region for low-end |
| M8 | Mobile CI/headless blockers: no tests/CI, `x86_64` emulator ABIs opt-in (`-PemulatorAbis`), GLES3 required, 378 MB debug APK, asset-zip extraction cold start, `CFG.isAndroid()` type gating makes desktop-JVM runs of mobile jar unrepresentative | `output/android/build.gradle:9-10,53-59,137-140`, `AndroidManifest.xml`, `emu_apk_build.log` | Use the bench mobile lane (adb emulator `--emulator` or device); treat emulator as smoke lane, gate only on-device baselines keyed by device |

## 5. How to reproduce / compare

```
# PC baseline capture (phase 1) and gate (phase 2)
python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --capture-baseline --no-build
python scripts/bench_turns.py --platform pc --turns 5 --warmup 2 --seed 1337 --budget-ms-per-turn 5000 --no-build

# mobile (needs adb device, or --emulator for x86_64 smoke lane)
python scripts/bench_turns.py --platform mobile --turns 5 --warmup 2 --seed 1337
```

## 6. Optimisations implemented in session 2 (with measured proof)

Benchmark caveat: run-to-run world trajectory is stochastic (same code+seed gave
`moveGroups` ~70–1,800 across sessions; `settings/settingsAoH2DE.txt` is mutable by
playing). The bench now materialises `War_GameData` for all TOTAL_WARMODE at-war pairs
(`warObjects0=2101`), records it in the header, and baselines must be recaptured per
environment/config (R13.10).

Final baseline/gate (Earth14K 1440, seed 1337, 2 warmup + 5 timed, `20261221_200738`):
`wallMs` p50 **488 ms**, p95 ~640 ms; `simMs` 113 ms; `moveGroups` ~79/turn; A1–A5
true; ratio 0.95 vs fresh baseline (511 ms).

| Change | Where | Measured effect |
|---|---|---|
| 64×64 province-bbox grid for `setProviPoint` (lazy, ascending-ID lists, invalidated on scenario load) | `Core.ProviPointGrid`, `Core.setProviPoint`, `Core.disposeCivilizations` | `simple.regions` 275 ms (49 civs) → **9–21 ms** (11–37 civs); `main.simpleTasks` 46–325 ms → **4–22 ms**; ~10× faster per region rebuild. Parity selftest: 200/200 samples match naive linear scan |
| O(1) SimpleTask dedupe set + empty fast path + poll loop | `Core.addSimpleTask*`, `Core.updateSimpleTask` | removes O(n) (hashCode==0) `contains` scans on every enqueue during global wars (`simple.neighbors` ~0–1 ms) |
| Worker-thread `parallelRange` fans out to all pool workers (nested ranges inline via coordinator) | `GameTaskScheduler.parallelRange` | unlocks `NewTurn.updateGameData` (13,892 provinces), `updateIsSupplied`, AI data clear loops from 2/16 threads |
| O(puppets) merge instead of O(allCivs) scan per move group | `GameAction.turnMoves_MergePuppetMoves*` | removes 1007-civ scan per move group (was ~1.8M iterations/turn in heavy wars) |
| Generation-stamped front-line dedupe (replaces five O(F²) linear scans per civ) | `AIPlaystyle.moveAtWar` | keeps `ai.moveAtWar` ~114–146 ms/turn on a 1007-civ total war |
| Per-phase nanosecond instrumentation (`markNanos`, counts) | `TurnBench`, `GameAction`, `Actions`, `Core`, `AIPlaystyle` | phase breakdown: `main.turnMoves`, `main.battleResolve`, `turnMoves.loop1/2/tail`, `main.simpleTasks`, `simple.regions/neighbors`, `Actions.turnOrders_*`, `ai.moveAtWar/recruit/...` |

Before/after on the same session/trajectory: timed-turn wall median ~680–700 ms
(diag runs `bench_diag4`–`diag6`, `simple.regions` 275 ms spikes) → **~488–522 ms**
(`bench_diag8/9`, final gate). Session-3 AI/sea/peace fixes re-ran the same bench
gate (`20261222_194537`): wall p50 **569 ms** (p95 710 ms), sim p50 120 ms,
moveGroups 339, ratio **1.11** vs baseline 511 ms. Session-4 (multi-attacker
survivors, click window, New Game options) plus the `moveAtWar` sort rewrite:
wall p50 **535 ms** (p95 715.8 ms), sim p50 95 ms, moveGroups 339, ratio **1.05**,
gate MATCH (≤1500 ms budget, ≤1.25 tolerance). Remaining top costs in the final
run: `Actions.turnOrders_main` ~232 ms (`ai.moveAtWar` ~153 ms),
`Actions.buildAI_Data` ~47 ms, `turnMoves.loop2` ~36 ms,
`NewTurn.updateCivs_Money` ~27 ms. Next candidates (unchanged from §3):
parallel/algorithmic work inside `moveAtWar` (repeated `isMovingUnitsToProvID`
scans), per-turn primitive relation matrix for `buildAI_Data`, `updateNumberOfUnits`
incremental counter, and `turnMoves.loop2` dynamic-min-army/pop lookups.

## 7. Session-5 allocation profile (JFR) and long-run stutter

A 30-turn total-war bench with `-Xmx4G` showed heap after GC stable at ~350 MB
(no live leak) but ~46–53 MB allocated per turn (median), a GC every ~11 turns
costing 13–17 ms, and `ai.moveAtWar` growing 155 ms → 217 ms as move groups grow.

JFR (`-XX:StartFlightRecording=settings=profile`, `jfr print --events
jdk.ObjectAllocationSample`) ranked the game allocation sites. Per-turn ones:

| Site | Before | Fix | After |
|---|---|---|---|
| `Civilization.getRelationD` (`ConcurrentHashMap<Integer,Float>` get) | 276 MB boxed `Integer` | shared growable `Integer[]` key cache for get/put | no per-call boxing |
| `Civilization_Region.buildDrawData` spline sampling | 89 MB `Vector2` | thread-local `float[]` scratch (`TEXT_POINTS_*`, `PATH_POINTS_*`) | no per-point objects |
| `Civilization_Region.buildDrawData` text metrics | `GlyphLayout` + String/char[] per character | thread-local reused `GlyphLayout` + one-char `CharSequence` | no per-char objects |

Measured 30-turn result after the fixes: `heapDeltaMB` median ~28–41 MB/turn
(~25–40% less churn), 2 GCs / ~40 ms total, heap stable. The 5-turn gate still
MATCHes (p50 565 ms, ratio 1.11). Remaining growth is `moveAtWar` work as wars
mature (more front-line provinces and move groups), not a memory leak.

## 8. Session-6 long-run analysis (300 total-war turns)

A 300-turn run (seed 1337) with the new telemetry (`heapUsedMB`, `gcTimeMs`,
`missions`, `regroupArmies`, `messages`, `warObjects`) shows no unbounded growth:
wall median fell from 491 ms (first 25 timed turns) to 291 ms (last 25),
`ai.moveAtWar` 147→88 ms, missions 16→19, regroup armies 9→11, message-box
messages 1468→1848, 22 GCs / 288 ms total, max wall 721 ms. The early-turn peak
is the heavy world war; activity decreases as wars consolidate. A specific
player save can still differ, so save-specific "things stop working" reports
remain PARTIAL until reproduced.

Session-6 input/brush/peace fixes: desktop clicks are no longer hold-time
limited and pointer state self-heals each click; brush drag resumes painting
after leaving an invalid province; AI cannot auto-sign peace for player wars and
peace removes stale war participants; stale army/regroup selection is cleared
at turn start.

## 9. Session-7 profiler reports (85 live 30 s sessions)

The attached `perf_report_*.txt` files are temporary CPU/RAM profiler reports
from real play. Aggregated findings:

- Main thread dominates CPU; worker pool is mostly parked (waiting), so the
  bottleneck is not thread starvation.
- Top game frames by summed `topHits`: `Province.getArmyCivID1` 620,
  `Core.getProvinceValue_Capital` 531, `drawCities_OnlyCapitals_Images_FogOfWarDiscovery`
  483, `Province.draw_FogOfWarDiscovery` 321, `drawProvincesBorder_Only_CivilizationBorder_InGame`
  233, `CFG.updateActiveCivilizationInfoInGame` 174, `Render.updateRegionsInView`
  139, `RegroupArmy.bfsFindPath` 138.
- Heap used oscillates ~350–950 MB and is fully reclaimed by GC; there is no
  monotonic leak across the reports (first/last sample per report bounce between
  the same band).
- JFR execution samples filtered to turn processing show
  `ConcurrentHashMap.get` (relation lookups), `CopyOnWriteArrayList.elementAt`,
  `Province.getArmyCivID1` and `Core.getProv` as the leading leaves.

Fix applied from this: `Civilization.getRelationD` now reads a transient
primitive cache (`float[]` + `boolean[]`) instead of hashing the
`ConcurrentHashMap` on every call, with the map kept as the save source of truth.
Remaining candidates (documented, not yet changed): army-slot lookup caching,
`Core.getProv` array access, and region/view rebuild throttling. Final bench gate
after the change: MATCH, wall p50 536 ms (ratio 1.05).

## 10. Session-8 loading speed and real-save turn cost

**Loading:** bench logs showed `[ProvinceTexture] Preload ... ms=3500` at startup.
The preload re-read and re-parsed the province scale list file for every one of
13,892 provinces and read 12,103 texture files serially. Caching the scale list
once and reading the textures with `Parallel.range` (independent array slots,
synchronized counters/logging) cut it to **628 ms** in the final gate (5.6×).
The province texture bytes are the same; only the read scheduling changed.

**Real save (autoplay harness):** loading save #50 (turn 2876, 378 living civs,
100 war objects, 3 004 478 gold) and playing 3 turns as civ 87 produced:

| turn | wallMs | turnOrders_main | turnMoves | battleResolve | regroupArmies |
|---|---|---|---|---|---|
| 2877 | 1629 | 752 | 43 | 27 | 36 |
| 2878 | 2450 | 1342 | 291 | 276 | 252 |
| 2879 | 1748 | 650 | 390 | 368 | 363 |

This is the user-reported long-game lag: the AI turn orders dominate, and
`regroupArmies`/`moveGroups` climb quickly on a mature save. Save/load of the
same save round-trips exactly (turn/civ/civs/provinces/gold). Next candidates from
this data: cap or deduplicate regroup armies, and short-circuit `moveAtWar` work
for civs whose front lines did not change.

## 11. Session-9 real-save turn optimisation

JFR execution samples on the turn-2876 save pinned `Province.getArmyCivID1`
(62/72 `turnMoves` samples) and `RegroupArmy.bfsFindPath`/`canBeUsedInPath`
(41+30 `moveAtWar` samples). `bfsFindPath` filled two province-sized arrays
(13,892 entries) for every path search, and `canBeUsedInPath` re-fetched the same
civ/puppet/alliance/player facts for every neighbour.

Changes: touched-node tracking in BFS (clear only visited nodes), per-search
civ facts hoisted into an overload, single-slot fast path in `getArmyCivID1`.

Measured on save #50 (`verify_gui_flows.py --mode autoplay --save-id 50 --turns 3`):

| turn | wallMs before → after | turnOrders_main | turnMoves | battleResolve | moveAtWar |
|---|---|---|---|---|---|
| 2877 | 1629 → 1291 | 752 → 472 | 43 → 37 | 27 → 23 | 90 → 61 |
| 2878 | 2450 → 2121 | 1342 → 1347 | 291 → 283 | 276 → 218 | 58 → 48 |
| 2879 | 1748 → 1357 | 650 → 580 | 390 → 208 | 368 → 189 | 34 → 36 |

Standard bench gate after the changes: MATCH, wall p50 519 ms, ratio 1.02.
Remaining: `turnOrders_main` on the mature save is still 0.5–1.3 s (per-civ AI
work), and regroup armies still grow with war activity.

Follow-up JFR pass ranked `Civilization.updateNumberOfUnits()` first in
`turnMoves` (58/69 samples): `Province.updateArmy4` recomputed the civ's whole
unit count for every battle tick. The existing-slot path now applies the exact
delta (`Civilization.addNumberOfUnits(new - old)`), keeping the once-per-turn
full recompute as the self-healing baseline. Real-save measurements after this:

| turn | wallMs | turnOrders_main | turnMoves | battleResolve |
|---|---|---|---|---|
| 2877 | 1259 | 519 | 45 | 30 |
| 2878 | 1698 | 1163 | 67 | 54 |
| 2879 | 1068 | 588 | 77 | 61 |

vs. the session start (1629/2450/1748 wall, 43/291/390 turnMoves,
27/276/368 battleResolve): wall -21% on turns 2–3, turnMoves -76%/-63%,
battleResolve -75%/-68%. The standard bench gate stayed MATCH (final run
p50 618 ms, ratio 1.21; an earlier run of the same code measured 519 ms /
1.02 - run-to-run jitter per R13.11) and the save/load round-trip still
passed exactly.

## 12. Met-province discovery pass

JFR on save #50 attributed 119 `Core.getProv` bounds-check samples to
`Player.buildMetProvinces_BasedOnDistance`: for every province it looped all of
the player's provinces and re-fetched the civ, tech level, map max distance,
map height and ~8 ArrayList elements per inner iteration.

Changes: player province IDs/objects, tech level, max distance and
`heightM / 10` are hoisted out of both loops; `Distance` gained a
`getDistanceFromCapital(Province, Province)` overload (the int version
delegates to it); `AI.buildProvinceData` resolves each neighbor province once
instead of four times.

Result: in the identical 8-turn autoplay JFR profile, samples of
`Distance.getDistanceFromCapital` reached through this caller went 119 -> 0.
Standard bench gate MATCH (p50 607 ms, ratio 1.19; run-to-run jitter R13.11).

## 13. Session 11: 2000-turn total-war baseline, GC and render analysis

Baseline: Earth14K, seed 1337, TOTAL_WARMODE, 2003 turns (3 warmup + 2000 timed),
captured with `bench_turns.py --turns 2000` before this session's AI changes
(`logs/runs/20261223_210419/run.json`).

| metric | value |
|---|---|
| wall p50 / p95 / max | 272 / 524 / 1139 ms |
| sim p50 / p95 / max | 52 / 96 / 246 ms |
| GC time per turn (median / mean / max) | 0 / 1 / 37 ms |
| heap used (median / max) | 649 / 903 MB |

Phase medians of the same run:

| phase | ms |
|---|---|
| Actions.turnOrders | 120 |
| Actions.turnOrders_main | 104 |
| ai.moveAtWar | 83 |
| Actions.buildAI_Data | 20 |
| main.turnMoves | 16 |
| NewTurn.updateCivs_Money | 14 |
| Actions.turnOrders_1 | 13 |
| turnMoves.loop2 | 11 |
| NewTurn.civLoop | 4 |
| main.battleResolve | 3 |

Conclusions: GC is not the stutter source (0.3% of wall). The turn is
CPU-bound in per-civ AI decisions: `turnOrders_main` + `buildAI_Data` are
about half the wall, and `moveAtWar` alone is ~30%. A JFR profile of a 20-turn
total-war run shows no single sim-thread leaf above ~7% (bounds checks 42,
`AI.buildProvinceData` 36, `CopyOnWriteArrayList.elementAt` 32,
`Civilization.ensureRelationFast` 28, `Core.getProv` 28...), i.e. the cost is
spread across hundreds of small AI queries rather than one hot function.

Rendering: the main thread uses 17-20 s CPU per 30 s of gameplay, half of it
parked on vsync/sleep; the remaining render leaves are `sortProvincesInView`
(primitive quicksort over provinces in view), `updateRegionsInView`,
`drawCities_*`, region path rebuilds on ownership changes, and GL draw calls.
Texture-atlas lookups happen at load time only.

Safe optimisations applied this session: `moveAtWar_AttackTo_Score` resolves
the target province and its neighbours once instead of four lookups each.
Getting a further large multiple would require parallelising per-civ AI
(cross-civ army/diplomacy mutations) or cutting AI behaviour, not micro fixes.

