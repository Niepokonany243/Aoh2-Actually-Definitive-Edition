# AI_RULES.md — Self-Evolving Engineering, Testing & Verification Contract

## 0. Mandatory Session Startup Gate (Read Before Anything Else)
- **Zero-action startup order:** Before editing code, running builds, or claiming a plan, read and acknowledge in order:
  1. This contract (`AI_RULES.md`) and active domain rule files.
  2. `RULES_CHANGELOG.jsonl` (recent mistakes, deprecations, and active constraints).
  3. Existing repo/module docs (`README`, architecture notes, `docs/ENV_CAPS.md`, `docs/LAST_RUN.md`).
  4. Available local tools & harnesses (probe once if missing or stale; never guess installed compilers, runners, or custom scripts).
- **Pre-edit interrogation (ask & answer yourself before touching files):**
  - *What rules/constraints apply here?* (Precedence, port parity, headless/Termux limits, forbidden crutches.)
  - *What tools and harnesses already exist?* (Reuse or upgrade before writing new ones; note what is missing.)
  - *What modes, scales, and preconditions are implied?* (Active toggles, entity counts, war states, required seeds.)
  - *What blast radius could break?* (Callers, shared state, save/load, UI parity, AI turns, per-module logs.)
- **Fail-closed startup:** If required docs or capability probes are missing, record `PARTIAL` or run discovery first—never skip straight to blind edits.

## 0.1 Agent Operating Contract (Token & Speed First)
- **Map before read:** Locate exact files and symbols first; read only required line ranges. Never read whole files or unrelated directories for a single edit.
- **Minimal diffs:** Edit only files required by the task. No drive-by reformatting, no speculative abstractions, no dead code left behind.
- **No spaghetti:** Single-responsibility modules, shallow nesting, explicit boundaries, zero circular imports.
- **Fail fast & typed:** Validate inputs at boundaries, return concise machine-readable error codes (`ERR_<CODE>`), never swallow exceptions, and keep writes/retries idempotent.
- **Hot-path discipline:** Avoid N+1 queries, unnecessary re-renders, per-frame heap allocations, and blocking I/O. Prefer O(n) or better and contiguous typed arrays or Struct-of-Arrays layouts for simulation ticks.

## 0.2 Mandatory Live To-Do List (Anti-Forgetfulness Gate)
- **Create before acting:** Immediately after the startup gate (Section 0), output a numbered/checkbox to-do list covering every step required for this task: docs/rules read, tools checked, preconditions/modes verified, minimal code edits, edge-case matrix, blast-radius smoke pack, Expected vs. Reality proof, doc/changelog updates, and end-of-session Git commit.
- **Update in real time:** Check items off (`[x]`) only after real command output proves them done—never batch-check at the end, never delete or skip a failing item.
- **No silent drops:** If an item is blocked or skipped (e.g., GUI-only on Termux), mark it `[SKIP:TERMUX]` or `[FAIL]` with the exact reason and command—never leave an open `[ ]` unmarked or claim completion while required items remain unchecked.

## 0.5 Hard Enforcement & Proof-of-Compliance Gate (No Exceptions)
- **No proof, not done:** A task or session is **INVALID** if the agent finishes without pasting real, non-simulated proof for every applicable gate below. Never claim "clean", "optimized", "fixed", or "verified" without output evidence.
- **Required Pre-Completion Interrogation & Evidence Block:** Before ending any task that edits files, explicitly **ask and answer with concrete proof**:
  1. *What changed & was it minimal?* — Paste exact `git diff --stat` (confirming minimal diffs, no dead code, no unrelated reformats, no spaghetti/circular imports).
  2. *Did it actually run clean & fast?* — Exact linter/typecheck/build command + exit code + measured hot-path/turn-speed/load metric (`p50`/`p95`/`p99`, allocs, or complexity note).
  3. *What docs were updated & what does everything do?* — Exact module `README`/docstring or `docs/` file updated covering responsibility, inputs/outputs, flags, log file, and invariants.
  4. *What could have stayed OFF or silently fallen back?* — Proof that every required mode/flag/entity count actually engaged (no peaceful-map or degraded fallback).
  5. *What neighboring or "unrelated" system could this have broken?* — Blast-radius list + proof from the baseline smoke pack and cross-module log scan.
  6. *Expected vs. Reality:* — Table with every check, `Expected`, `Reality (Actual)`, exact command run, exit code, and verdict (`MATCH` | `DRIFT` | `PARTIAL` | `FAIL` | `SKIP:TERMUX`).
  7. *Rules & Git state:* — `RULES_CHANGELOG.jsonl` update (if a bug/quirk occurred), `git status` showing no stray logs/secrets/artifacts, and the end-of-session commit hash + message (plus push status).
- **Hard failure rules:**
  - Missing verification command, unanswered question, or unrun precondition => mark `PARTIAL` or `FAIL`, never `PASS`.
  - Any `FAIL` in required checks blocks push to main/shared branches (commit only to a WIP branch clearly marked `FAIL`/`PARTIAL`).
  - Never fabricate command outputs, log lines, metrics, or test results.

## 1. Mandatory Rule Creation & Self-Updating (Living Rules)
- **Never repeat a solved mistake:** Whenever a bug, build failure, token trap, environment quirk, or false assumption occurs, append a concise, actionable rule to this file (or a domain rule file if the main file grows too large) in the same task.
- **Rule amendment ledger:** Record every rule change as one JSON-lines entry in the repo changelog ledger with timestamp, rule ID, action (`ADD`, `UPDATE`, `DEPRECATE`), trigger, reason, and verifying check.
- **Prune & merge:** Keep rules imperative and short. Consolidate duplicates and drop obsolete rules rather than letting them rot.
- **Precedence:** Explicit user prompt > this file > domain rule files > agent defaults. Never weaken safety, audit, or verification gates without explicit user approval.

## 2. Autonomous Tool Discovery & Custom Test-Harness Synthesis
- **Discover before guessing:** On a new repo or environment, probe available runtimes, compilers, linters, test runners, and CLI tools once, then cache capabilities in a local capabilities doc (gitignored if machine-specific).
- **Fastest shortcut first:** Choose the narrowest, fastest verification path for the change (targeted unit test -> module harness -> smoke gate -> full suite only at merge or release gates).
- **Build custom tools without external crutches:** When built-in runners cannot target game entities, UI elements, or states reliably, synthesize a minimal project-local driver/harness (CLI, IPC, stdin command hook, scripted input injector, and state asserter) using whatever local runtime is available—without relying on screenshots, vision models, or brittle recording macros.
- **Synthesize tests for every feature:** For every new feature, parser, compiler, map generator, or physics rule, write a standalone verification script covering happy path with deterministic seeds, malformed inputs and expected `ERR_*` codes, domain invariants, and non-zero exit codes on failure.
- **Self-healing harnesses:** Upgrade slow, flaky, or blind verification scripts and document why—never delete, skip, or mute failing assertions to fake a pass.

## 2.5 Context-Aware Test Setup & Anti-Blind-Spot Edge Cases
- **Extract every context precondition first:** Before running any benchmark, debug loop, or test harness, list all task-implied modes, scales, targets, and prerequisites (for example, "global war turn speed" requires full-world active combatants, multi-front war state, and any required total-war toggle—never a quiet default/peaceful map).
- **Mode-activation & no-silent-fallback gate:** Every harness must assert that requested stress modes, flags, and entity counts actually engaged. If a required mode is broken, disabled, or falls back to a smaller simulation, treat that as a primary bug to fix and log—never silently benchmark the degraded state.
- **Structured edge-case matrix (no relying on AI "creativity"):** Because models routinely miss obscure failure modes, every test suite must cover a fixed checklist regardless of whether the prompt mentions edge cases:
  - *Cardinality & scale:* `0`, `1`, boundary, max-capacity, empty rosters, all-vs-all saturation.
  - *State & mode interactions:* conflicting toggles, mid-action/in-flight states, ownership flips, zero-resource/zero-army entities, sea/border transitions, reset/reload mid-cycle.
  - *Numeric & invariant traps:* ties, rounding/drift, `NaN`/`Inf` guards, order-dependence (shuffled IDs/iteration order), idempotency on repeat calls.
  - *Failure & recovery paths:* malformed inputs, partial writes, timeouts, missing hooks, expected `ERR_*` codes.
- **Seeded mutation & stress sweeps:** Pair fixed edge cases with deterministic multi-seed fuzz/replay runs (varying RNG seeds, action orders, and load spikes) and promote every caught hang, desync, or regression into a permanent named test case.
- **Pre-finish blind-spot audit:** Before closing a task, explicitly check "what precondition could have stayed OFF?" and "what state transition was assumed without a failing assertion?"—add missing checks or mark the run `PARTIAL`.

## 2.6 Mandatory Blast-Radius & Cross-System Regression Gate
- **Never test in a vacuum:** Fixing or optimizing one system (e.g., turn speed, UI bar, pathfinding) is **never** verified until dependent and baseline game systems are also smoke-checked. Do not wait for the human to list each system to test.
- **Auto-map the blast radius first:** Before closing a change, trace callers, shared state, data schemas, and tick-order neighbors from the diff, and add their checks to the run automatically.
- **Universal baseline smoke pack (always run after core/shared edits):** Regardless of what the task asked for, verify the core loop hasn't silently regressed:
  - *Boot & loading health:* cold startup/load time against baseline budget, zero missing assets/specs, zero load-time errors.
  - *Core player interactions:* entity/province selection, movement/command dispatch, turn advance, and UI state parity.
  - *AI & autonomous systems:* AI completes at least one full decision cycle with valid actions (no frozen turns, skipped factions, infinite loops, or `NaN`/illegal moves).
  - *State persistence & reset:* save/load or snapshot round-trip and clean restart without state leakage between runs.
  - *Cross-system telemetry:* compare `logs/*.jsonl` and `logs/perf.jsonl` across **all** modules—flag any new `ERR`/`WARN`, spike, or unexpected silence in an "unrelated" module as a regression candidate.
- **Fail closed on unrun neighbors:** If a baseline subsystem couldn't be executed in the current environment, mark it `PARTIAL` or `SKIP:TERMUX` with the exact reason and command—never assume "unrelated, so probably fine."

## 3. Targeted Input, State Parity & Honest Verification
- **No blind coordinate scanning:** Never debug UI or map interactions by sweeping random or grid clicks when entity coordinates or IDs are computable. Resolve exact target IDs and projected screen coordinates from logs, state dumps, or test hooks first.
- **Separate input math from UI state:** When an automated click misses or state looks wrong, drive both (1) exact projected-coordinate injection and (2) direct controller/handler invocation with the same entity ID, proving whether the bug is input/camera projection or logic/UI branching.
- **UI-branch parity gates:** Assert both internal state flags and visible UI states together (for example, selected source ID, active mode flag, expected bar/menu shown, conflicting bar/menu hidden) so silent or half-updated state transitions count as `FAIL`, never a pass.
- **Honest verification scope:** Never mark an end-to-end flow as verified if the required precondition was never actually executed (such as clicking a confirmed player-owned entity). Label it `PARTIAL` or `FAIL` with the exact missing transition.

## 4. Zero-Touch Stress Harnesses & Swarm Log Optimization
- **Hands-off scenario & stress drivers:** Build automated test tools that boot straight into stress/edge states without menus, save-loading, manual setup, or player clicks (e.g., `--scenario total_war`, `--seed <n>`, `--turns <k>`, zero-army, border-spam, multi-front siege, tie/overflow states).
- **Swarm log triage for turn-speed bottlenecks:** When diagnosing slow turns under total-world combat, fan out read-only analysis across per-module logs (`sim`, `ai`, `combat`, `path`, `ui`, `perf`) in parallel workers—each scoped to one module, stage timing bucket, or target port—to rank slowest phases, hot call sites, allocation spikes, and redundant queries.
- **Cross-port turn-speed parity & budgets:** Benchmark and compare total-war turn times on both mobile/Android and PC ports under identical seeds and world states; track `p50`, `p95`, `p99`, and max turn duration, flagging regressions and isolating whether slowdowns are algorithmic, GC/allocation-driven, or platform/IPC-bound.
- **Automated edge-case & regression synthesis:** Whenever a stress run catches a hang, desync, or turn spike, synthesize a minimal deterministic reproducer and add it to the automated test suite so it runs on every future gate.

## 5. Clean Documentation & Expected-vs-Reality Reporting
- **Concise module docs:** Every module folder needs a short README or header summary explaining what it does, inputs/outputs, CLI flags, its isolated log file, and its invariants.
- **Mandatory Expected vs. Reality report:** Every verification run and task handoff must compare Expected vs. Reality per check using verdicts `MATCH`, `DRIFT`, `PARTIAL`, `FAIL`, or `SKIP:TERMUX`, including root cause whenever not `MATCH`.
- **Run artifacts:** Persist structured JSON run records and a concise markdown summary of the latest run, keeping noisy logs out of source commits.

## 6. Isolated, Compact Logging
- **Per-module files:** Write each module or service to its own log file under the logs directory (for example, `sim.jsonl`, `net.jsonl`, `ui.jsonl`); never dump everything into one shared log.
- **One-line schema:** Emit one JSON object per line with timestamp, level, module, trace ID, short message, and bounded key-value metadata. Redact secrets, tokens, and credentials; enforce UTF-8 and `LF` line endings.
- **Safe rotation:** Rotate by size or count using close-before-rename handling so Windows file locks never break agents.
- **Aggregated performance telemetry:** Never log every frame. Emit windowed summaries (`p50`, `p95`, `p99` frame/tick time, minimum FPS, draw calls, entity count, memory) to a dedicated performance log and fail gates when budgets are breached.

## 7. Zero-Screenshot Verification & Fast Test Loops
- **Ban image/screenshot loops:** Never inspect screenshots or images to debug. Verify via DOM or accessibility snapshot refs, CLI stdout, JSON assertions, exit codes, telemetry, and per-module logs.
- **Deterministic hooks:** Expose `--smoke`, `--module <name>`, `--seed <n>`, `--dump-ascii`, and idempotent reset/teardown commands so agents can test and re-run without manual UI clicks.
- **Audit-safe runs:** Keep generated logs and test artifacts out of source commits; never silence or rewrite failing assertions.

## 8. Blind Visual, Color & Layout Math (No Eyes Required)
- **Perceptual color gates:** Generate colors in perceptual spaces (OKLCH, HSL, or CIELAB), never unguarded random RGB. Enforce adjacency separation across neighbor graphs (minimum perceptual distance or distinct hue/luminance bands) and WCAG contrast ratios (`>= 4.5:1` for labels/text, `>= 3.0:1` for borders/icons).
- **Geometry & UI invariants:** Assert finite coordinates (no `NaN` or `Inf`), positive area, valid winding, no unintended polygon or element overlaps, non-zero bounds, and label anchors inside their own bounds.
- **Text topology dumps:** Support coarse ASCII or ID-grid dumps (`--dump-ascii`) to verify borders, connectivity, and layout directly in terminal output.

## 9. Universal Parametric 2D & 3D Assets (Strategy + Soft-Body)
- **Single source of truth:** Define assets as declarative parametric specs (dimensions, tunable parameters, sockets/mates, materials, LODs, physics) compiled into targets:
  - *2D UI & Strategy:* Vector/SVG specs, layered atlases, adjacency and color metadata.
  - *2D Soft-Body (BeamNG-2D style):* Nodes, beams (stiffness, damping, deformation/break limits), collision segments/polygons, wheel and axle constraints.
  - *3D Simulations:* Mesh assets paired with 3D node-beam graphs, joints, and collision hulls.
- **Physics & mesh gates:** Enforce unit scale (`1 unit = 1m` in 3D), applied transforms, LOD node/triangle budgets, and deterministic headless tick stability (for example, 100 steps under gravity with bounded energy and drift) before accepting an asset.

## 10. Cross-Platform Parity, Compilation & Headless-to-Target Usage
- **Portable tooling:** Prefer cross-platform scripting (Python 3 stdlib where practical), normalized paths, UTF-8 + `LF`, and no hardcoded shell-only commands or OS-specific path separators.
- **Termux / Android rules:**
  - *Compilation allowed:* Native builds (`clang`, `cmake`, `rustc`, `go`, C/C++ extensions) are allowed. Cap parallelism to avoid OOM kills, reuse build caches, and fall back to mock or interface checks only if a toolchain is missing or fails.
  - *Headless-to-target workflow:* Run headless simulation ticks, CLI commands, local API/state checks, and per-module logs on-device. Mark GUI-only E2E suites as `SKIP:TERMUX` while preserving the exact desktop command. Sync specs, builds, and logs to Windows, desktop, or target runtimes for final interactive and visual playtesting.
  - *Scripts & daemons:* Prefer portable entry points over `.bat`/`.ps1`/`.exe`, support polling/one-shot modes, and handle `SIGINT`/`SIGTERM` cleanly.

## 11. Git, GitHub & End-of-Session Auto-Commit
- **End-of-session auto-commit:** Before ending any task or session that modified tracked files, inspect `git status` and `git diff`, stage only intended source, specs, scripts, docs, and updated rules (never `logs/`, build artifacts, secrets, or machine-specific caches), and create a concise scoped commit describing what changed and its verification verdict (`PASS`, `PARTIAL`, or `FAIL`).
- **Safe push & sync:** Push to the active branch only after the pre-push gate exits `0` (or push to a WIP branch if verification is `PARTIAL`/`FAIL`, clearly marked in the commit message). Never force-push shared branches, and pull/rebase first when syncing between Termux and Windows.
- **Git-safe artifacts:** Keep `logs/`, build outputs, temp harnesses, and machine-specific env/run reports gitignored; commit only clean source, specs, self-contained verification scripts, living rules, and concise docs.
- **CI & PR parity:** Mirror local `--smoke` and invariant checks in GitHub workflows (respecting headless/no-GUI execution) so GitHub enforces the same gates as the agent.

## 12. Expected Repo Structure (Agents Synthesize Scripts & Loggers)
- Keep `AI_RULES.md` and `RULES_CHANGELOG.jsonl` at the root.
- Keep environment capability notes and the latest Expected vs. Reality report under `docs/`.
- Keep parametric specs under `specs/` and colocated feature modules (each with concise docs) under `src/`.
- Let the AI synthesize and maintain `scripts/` verification harnesses, zero-touch stress/scenario drivers, custom entity-targeting drivers, per-module JSONL loggers, asset/physics checkers, and map/color invariant checkers tailored to the project.
- Keep `logs/` gitignored with per-module files, performance summaries, and run records.

## 13. Project-Specific Rules (AoH2 — PC + Android, libGDX)
- **R13.1 (JVM for game.jar):** `game.jar` is class-file v61 (Java 17); bundled `jre/` is Java 8. Always launch/bench with a >=17 JVM (`scripts/bench_turns.py:pick_java()`).
- **R13.2 (Stale bench dump):** Delete `logs/sim_turns.jsonl` (and clear logcat on mobile) before every bench/selftest launch — a stale `{"ev":"done"}` makes the poll loop kill the new process instantly.
- **R13.3 (Deferred neighbors vs seeding):** `buildCivilizationsRegions()` queues `buildNeighbors` as a deferred `SimpleTask`; same-frame seeding must call `civNeighbors.buildNeighbors(i)` for all civs before `Menu_CreateNewGame.newGame()`, else `TOTAL_WARMODE` seeds zero wars.
- **R13.4 (War/battle counters):** `battleReports` (`SAVE_REPORT`) is player-only; spectator all-AI legitimately reports 0. Bench gate A2 uses executed move groups (`TurnBench.addMoveGroup()` in `GameAction.turnMoves_MoveCurrentArmy`) + at-war pair count (`getCivsAtWar`): `wars>0 && (battles>0 || moveGroups>0)`.
- **R13.5 (Gate on wallMs):** Gates use `wallMs` (full turn cycle: `Actions` + `turnMoves` + `NewTurn` + frame polling); `simMs` is reported only.
- **R13.6 (Baseline comparability):** Regression base must match `platform+map+seed+turns+warmup`; mismatch = `ERR_BENCH_BASELINE_MISMATCH` exit 2.
- **R13.7 (No device = SKIP:TERMUX):** Mobile lane with no adb/device returns exit 3 `SKIP:TERMUX` and prints the desktop command.
- **R13.8 (Source root):** `output/` is canonical; PC+mobile share `output/age/**`; 6 mobile overrides in `output/mobile-core/src/.../lukasz/` + forked `ProvinceMesh` in `output/mobile-port/` (shipped APK uses `:mobile-port`).
- **R13.9 (Dead code, do not profile):** `TurnThreads/*` and `FrameWorkScheduler` have zero live callers; real turn path is `GameTaskScheduler.submit` + `Parallel.range`.
- **R13.10 (Bench trajectory is stochastic):** Same code+seed produced moveGroups ~70–1,800 across sessions (world settings/state and parallel AI order differ). Recapture baseline after any settings/session change; never compare baselines across environments. `TOTAL_WARMODE` alone sets only relations — the bench materialises `War_GameData` for all at-war pairs (`warObjects0=2101`) and records `warObjects0` in the header.
- **R13.11 (Regression tolerance 0.25):** Run-to-run wall-median jitter is ~15–20% (ratio 1.178 observed with 0.15 tol); default `--regression-tol` is 0.25. Gates must stay meaningful (no unlimited tolerance).
- **R13.12 (Never remove settings files):** Moving `settings/settingsAoH2DE*` away boots the game into the language chooser (`LANG_TAG` empty) and hangs the bench. Restore from `logs/settings_backup/` if touched.
- **R13.13 (Region text-path stutter):** `Core.setProviPoint` originally scanned all 13,892 provinces per text point inside `buildRegionPath` retries (up to 100×); a lazy 64×64 bbox grid (`ProviPointGrid`, invalidated in `disposeCivilizations`) preserves first-match order and cuts `simple.regions` from ~5.6 ms/civ to ~0.5 ms/civ. Verified by `provi_point_grid_parity` selftest check vs naive linear scan.
- **R13.14 (SimpleTask dedupe):** `SimpleTask.hashCode()` returns 0, so `ConcurrentLinkedDeque.contains` was O(n) with string comparisons per enqueue. Use the `simpleTaskKeys` set for O(1) dedupe; `updateSimpleTask()` returns early when empty and removes keys on poll.
- **R13.15 (parallelRange worker fan-out):** A worker-thread `parallelRange` must fan out to all workers (not one helper); nested ranges run inline when `parallelCoordinator` is already held (no deadlock).
- **R13.16 (Call-to-arms fan-out):** `MessageBox_GameData.addMessage` dedupes `WAR_DECLARED_ON_ALLY` by `(fromCivID, iValue/attacker)`, not sender alone. `GameManager.sendCallToArmsToAllAllianceMembers(by, against)` (alliance + vassals + puppet, auto, per-pair deduped) must be invoked on `declareWar` (both sides, all early-return branches), `joinWar`, `acceptCallToArms`, `joinAWar`, and AI `case WAR`; verified by `scripts/verify_alliance_call.py` (8 checks).
- **R13.17 (turnMoves puppet scan):** Replace the O(allCivs) per-move-group puppet/overlord scan in `turnMoves()` with `civRTO.civGD.vassals` + overlord lookup (`turnMoves_MergePuppetMoves*`).
- **R13.18 (moveAtWar dedupe):** Use generation-stamped `warSeenProvinces`/`warSeenGeneration` for front-line dedupe in `AIPlaystyle.moveAtWar` (replaces 5 O(F²) linear scans per civ per turn).
- **R13.19 (Bench phase diagnostics):** `TurnBench` phases include `main.turnMoves`, `main.battleResolve` (nanosecond-accurate via `markNanos`), `main.startNewTurn_End`, `main.simpleTasks` + `simple.regions/neighbors/other` + `counts{}`, `Actions.turnOrders_*`, `turnMoves.loop1/loop2/tail`, `ai.moveAtWar/recruit/expandNeutral/regroupAfterRecruit/colonize`.
- **R13.20 (Legacy-only AI war declaration):** The "new" `diplomacyActions_DeclareWar(int)` system, its `USE_NEW_DECLARE_WAR_SYSTEM` / `USE_OLD_DECLARE_WAR_CHANGE_100` flags and UI rows are removed; `diplomacyActions` and `diplomacyActions_diplomacyActions_DeclareWar` call `diplomacyActions_DeclareWar_Old` only. Save files ignore the removed fields (fixed `serialVersionUID = 0L`). Verified by `scripts/verify_ai_fixes.py` (`legacy_declare_war_dispatch` + source check).
- **R13.21 (Big-country rank avoidance):** In the legacy declaration path, big countries (`rankPos <= RANK_AVOID_BIG_COUNTRY_RANK_MAX`, default 10) divide direct-war chance by rank-diff bucket: diff 0–1 `/3`, diff 2–3 `/2`, diff 4–8 `/1.4`, >8 `/1` (`AIPlaystyle.rankProximityDivisor` / `rankWarChanceDivisor` / `isRankWarSuppressed`). Relations below `RANK_AVOID_RELATION_START` (-50) erode the avoidance linearly up to `RANK_AVOID_MAX_RELAX` (0.75) at -100; suppressed checks add `RANK_AVOID_RETRY_EXTRA_TURNS` (20) so war is delayed but still possible. Values live in `GameValues.gvAiDeclareWar` and `modsExamples/gameValues_AllFiles/gvAiDeclareWar.json`.
- **R13.22 (Proxy wars):** Suppressed big countries call `AIPlaystyle.trySpawnProxyWar(sponsor, target)`: picks an independent third country (prefers target neighbour / hostile rival), sends a `TradeRequest_GameData` with `listRight.proxyWar = true`, `listRight.lDeclareWarOnCivID = {target}`, `listLEFT.iGold = proxyWarGoldRequired(proxy,target)`; `listRight.proxyWar` offers are handled before generic war offers in `respondToMessages`/`tradeDealAI_ResponseInfo` via `willAcceptProxyWarOffer`. On accept the proxy declares war on the target and the sponsor pays gold but does NOT join the war. Selftest checks offer creation, `gold=0` rejection, proxy-at-war and sponsor-not-at-war.
- **R13.23 (Sea invasion fixes):** `AIPlaystyle.moveAtWar` resolves `moveAtWar_AtSea_New`/`moveAtWar_AtSea` BEFORE land orders so land combat cannot consume all movement points; the old `bordersWithEnemy == 0` / `!= 0` blocks are removed so a land war no longer disables overseas invasions; source selection prefers existing port provinces (`hasExistingOrBuildablePort`, port filter) instead of picking a portless province and stalling on port construction; `CivArmyMission_NavalInvasion` skips enemy-army recruit waits when the civ cannot afford recruits (sends existing army; land-war mission cap 45–60% of total, old 35–50%). Verified by `scripts/verify_ai_fixes.py` (`sea_invasion_land_border_low_gold_mission`, `sea_invasion_poor_sends_army`).
- **R13.24 (Peace disband blocked by own-province guard):** `GameAction.disbandArmy` rejected every AI disband in its own province because `puppetOfCivID == nCivID == provinceOwnerCivID` matched the "puppet in overlord land" guard; fixed to only block when `provinceOwnerCivID != nCivID && puppetOfCiv == provinceOwner`. Peace target is now consistent for units and spending: `updateMilitarySpending` includes linear base upkeep in `iMilitaryUpkeep_PERC` at peace, `getPeaceTargetUnits` bounds peace armies, `isPeaceArmyAboveDisbandTarget` checks both upkeep and target units, and `armyOverBudget_Disband_ForcedPeace` disbands by actual upkeep delta (binary search per province, no overshoot, idempotent). Verified by `peace_disband_to_military_target`.
- **R13.25 (Click acceptance window):** `TouchManager.actionUp_setActiveProvinceID` only accepted a click when it was released within 350 ms of mouse-down and within `PADD*DENSITY` pixels; normal deliberate mouse clicks were silently dropped. Use `TouchManager.isClickWithinLimits(downX, downY, upX, upY, elapsedMs, desktop)`: desktop hold limit `CLICK_MAX_HOLD_MS_DESKTOP` (2000 ms), touch stays `CLICK_MAX_HOLD_MS_TOUCH` (350 ms), drag distance unchanged. Verified by selftest `click_hold_window` (desktop 800 ms accepted, touch 800 ms rejected, over-limit rejected, drag rejected).
- **R13.26 (Multi-attacker survivors):** In the multi-civ won battle branch (`GameAction.turnMoves_MoveCurrentArmy_Impl`) ownership changes clear the province army list (`updateArmy4(0)`, `setCivId`) and only secondary attackers were restored, so the biggest attacker's army vanished while an ally's remained. After all ownership handling, place every attacker's survivors (`mainAttackerRemaining` for the biggest, `floor(army/total*survivorsTotal)` otherwise, clamped >= 0). Verified by `multi_attacker_survivors_kept` (without fix `atkA=0, atkB≈1M`; with fix both > 0).
- **R13.27 (New Game options index alignment):** Removing `menuElements` from a menu requires renumbering every hardcoded `getMenuElem(N)` label/setter in the same menu and shifting every later row; do not shift rows without an index audit. `scripts/verify_ai_fixes.py:source_new_game_options_aligned` asserts constructor text targets are unique and in range and no removed war-declaration rows/keys remain.
- **R13.28 (moveAtWar sort):** Replace the O(F²) selection loops in `AIPlaystyle.moveAtWar` (front sorting and score ordering) with stable descending sorts (max first, earliest index on ties). Same ordering semantics; bench gate MATCH p50 535 ms (ratio 1.05) vs 569 ms before.
- **R13.29 (Never run two game harnesses at once):** all PC harnesses (`bench_turns`, `verify_alliance_call`, `verify_ai_fixes`) write the shared `logs/sim_turns.jsonl`. Concurrent runs mix records (observed: bench parsed an alliance selftest header → A1–A5 FAIL, `timed n=0`). Run them sequentially.
- **R13.30 (No auto peace):** `AI.checkWarsLookingForPeace`/`addPeaceMessage` and the AI `case WE_CAN_SIGN_PEACE`/`WE_CAN_SIGN_PEACE_STATUS_QUO` auto-signing were removed; AI civs no longer generate or sign status-quo peace treaties on their own (manual peace menu and treaty responses remain). `Core.acceptPeaceOffer` now also calls `cleanupWarParticipants_AfterPeace`, which drops participants with no remaining enemy and deletes the war when one side is empty (fixes wars lingering after peace). Verified by `peace_ends_war_and_cleans_war_object` (warBefore=2 → warAfter=-1 while another enemy keeps fighting) and the source check `source_auto_peace_removed_and_input_reset`.
- **R13.31 (Stale map selection at turn start):** a half-finished army choose/regroup selection from the previous turn used to swallow the first click after every turn (HUD and armies). `GameAction.startNewTurn_End` calls `GameAction.resetInputSelectionState()` → `Core.resetChooseProvinceData_Immediately()`, `Core.resetRegroupArmy_Data()`, `TouchManager.cMABX()`. Verified by `input_selection_reset_after_turn` (chooseMode/regroupMode cleared, `lMABX` empty).
- **R13.32 (Relation lookup boxing):** `Civilization.getRelationD` reads `ConcurrentHashMap<Integer, Float>`, so each get autoboxed a new `Integer` (276 MB in a 12-turn JFR profile). Use a shared growable `Integer[] RELATION_KEYS` cache (`relationKey(i)`) for get/put; do not change the map type (save compatibility).
- **R13.33 (Region draw-data allocation):** `Civilization_Region` spline sampling allocated `Vector2` per point (~89 MB) and text metrics allocated `GlyphLayout` + String per civ-name character. Sample into thread-local `float[]` scratch (`TEXT_POINTS_*`, `PATH_POINTS_*`; separate per method because `buildRegionPath` recurses and calls `canDrawTextProperly`) and reuse a thread-local `GlyphLayout` with an allocation-free one-char `CharSequence`.
- **R13.34 (Bench GC/heap telemetry):** `TurnBench` turn records now include `heapUsedMB`, `heapDeltaMB`, `gcTimeMs`, `gcCount` (via `GarbageCollectorMXBean`), so stutter can be attributed to allocation churn vs live-memory growth. JFR (`-XX:StartFlightRecording`, `jfr print --events jdk.ObjectAllocationSample`) is the tool for allocation site analysis; PowerShell redirection writes UTF-16, so decode before parsing.
- **R13.35 (Desktop click has no hold limit):** A deliberate desktop click can easily last seconds (and a GC pause can stretch it), so `CLICK_MAX_HOLD_MS_DESKTOP` is effectively unlimited (`Long.MAX_VALUE/4`); drag distance (`PADD*DENSITY`) still separates clicks from drags. `Touch.resetAllModes()` also resets `primaryPointer`/`secondPointer`/`suppressClickOnUp`, because a lost touchUp used to swallow the next click. Touch keeps `CLICK_MAX_HOLD_MS_TOUCH` (350 ms).
- **R13.36 (Brush resumes on valid province):** In brush mode, leaving the paintable area set `actionBrushMove` and moved the map forever; when the cursor is back on a valid province the flag must be cleared so painting resumes. Applied to all brush extra-actions in `TouchManager`.
- **R13.37 (No AI auto peace in player wars):** `AIPlaystyle.aiMayAutoAcceptPeaceTreaty(playerInvolved)` returns false for player wars; `respondToMessages` PEACE_TREATY skips acceptance when any war participant is a player, and `GameManager.acceptPeaceTreaty` refuses AI acceptance of treaties containing the player. `Core.acceptPeaceOffer` also cleans war participants (`cleanupWarParticipants_AfterPeace`) so wars cannot linger after a peace.
- **R13.38 (Liberate vassal entry):** The Decisions menu "LiberateAVassal" button must open `Menu_InGame_LiberateAVassal` (`CFG.menus.rebuildInGame_LiberateAVassal`), not the Manage Diplomacy vassal editor (`rebuildManageDiplomacy_Vassals` + `View.eMANAGE_DIPLOMACY`).
- **R13.39 (Area war selection):** War/prepare-war target selection uses `Menu_InGame_SelectProvinces` with brush mode; `isWarSelectionType` lets the brush paint provinces of any country (not only `MANAGE_DIPLOMACY_CUSTOMIZE_ALLIANCE_ID`), and `applyWarSelection()` fills `lDeclareWarOnCivID`/`lPrepareForWarCivID` from distinct province owners on back. The DeclareWar/PrepareForWar trade-request buttons open this menu instead of the single-civ picker.
- **R13.40 (No union/alliance limits):** `GV_AI_Diplomacy.UNION_MAX_NUM_OF_UNIONS` and `UNION_SECOND_UNION_MAX_PROVINCES` default to `Integer.MAX_VALUE`; `CFG.MAX_PROVINCES_FOR_ALLIANCE_PROPOSAL` defaults to 0 (= no limit, as the UI already renders "NoLimit").
- **R13.41 (Long-run bench):** A 300-turn total-war run (seed 1337) is the long-game smoke: wall median fell 491→291 ms, `moveAtWar` 147→88 ms, missions/regroup/messages stayed bounded (~16/9/1468 → ~19/11/1848), 22 GCs / 288 ms total, max wall 721 ms. Use it to check for unbounded growth; it does not reproduce a specific player save, so save-specific "things stop working" reports stay PARTIAL unless reproduced.
- **R13.42 (AI army control spend mode):** When `MOVE_AND_RECRUIT_ARMY_AT_WAR_BY_AI` lets the AI control a player's army, its spending is governed by `CFG.AI_ARMY_CONTROL_SPEND_PERC`: **-1 = AI decides (default, no cap)**, 0 = move only, 1–100 = percent of the player's gold. The player's gold is temporarily set to the cap around the AI call and restored with `AIPlaystyle.restoreGoldAfterAiControl(original, cap, remaining)` = `original - spent + gained`, so army movement (movement points) still happens while recruiting/building is limited. Configured in the Army view next to the AI checkbox. Verified by selftest `ai_army_spend_cap` (AI decides, cap 0/10/100/150%, exact restore for no-spend/spend/gain).
- **R13.43 (Dead/ghost wars):** `Core.cleanupWars` removes ANY participant with 0 provinces (not only rebels), neutralising its relations, and deletes a war when a side is empty or when no aggressor/defender pair is still at war. Otherwise peace leaves a war in the UI showing a non-existing civilization.
- **R13.44 (Relation primitive cache):** `Civilization.getRelationD` keeps a transient `float[] relationFast` + `boolean[] relationFastHas` cache of `civGD.relation` (the map stays the source of truth for saves). The cache is built lazily from the map, updated by `setRelationD`/`setRelationD_AtWar`, and cleared by `buildDiplomacy(true)` / `updateDiplomacy_AfterRemoveCivilization_Relations`; `relationFast` is volatile and written after `relationFastHas` for safe publication. Verified by selftest `relation_cache_parity`.
