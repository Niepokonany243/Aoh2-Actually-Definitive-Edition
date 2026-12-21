# AI_RULES.md — Self-Evolving Engineering, Testing & Verification Contract

## 0. Agent Operating Contract (Token & Speed First)
- **Map before read:** Locate exact files and symbols first; read only required line ranges. Never read whole files or unrelated directories for a single edit.
- **Minimal diffs:** Edit only files required by the task. No drive-by reformatting, no speculative abstractions, no dead code left behind.
- **No spaghetti:** Single-responsibility modules, shallow nesting, explicit boundaries, zero circular imports.
- **Fail fast & typed:** Validate inputs at boundaries, return concise machine-readable error codes (`ERR_<CODE>`), never swallow exceptions, and keep writes/retries idempotent.
- **Hot-path discipline:** Avoid N+1 queries, unnecessary re-renders, per-frame heap allocations, and blocking I/O. Prefer O(n) or better and contiguous typed arrays or Struct-of-Arrays layouts for simulation ticks.

## 0.5 Hard Enforcement & Proof-of-Compliance Gate (No Exceptions)
- **No proof, not done:** A task or session is **INVALID** if the agent finishes without pasting real, non-simulated proof for every applicable gate below. Never claim "clean", "optimized", "fixed", or "verified" without output evidence.
- **Required Pre-Completion Evidence Block:** Before ending any task that edits files, output:
  1. **Changed files & diff budget:** exact `git diff --stat` (confirming minimal diffs, no dead code, no unrelated reformats, no spaghetti/circular imports introduced).
  2. **Cleanliness & optimization proof:** exact linter/typecheck/build command + exit code + any measured hot-path/turn-speed metric (`p50`/`p95`/`p99`, allocs, or complexity note).
  3. **Documentation proof:** exact module `README`/docstring or `docs/` file updated explaining responsibility, inputs/outputs, flags, log file, and invariants.
  4. **Expected vs. Reality table:** every check with `Expected`, `Reality (Actual)`, exact command run, exit code, and verdict (`MATCH` | `DRIFT` | `PARTIAL` | `FAIL` | `SKIP:TERMUX`).
  5. **Rule ledger & Git proof:** `RULES_CHANGELOG.jsonl` update (if a bug/quirk occurred), `git status` showing no stray logs/secrets/artifacts, and the end-of-session commit hash + message (plus push status).
- **Hard failure rules:**
  - Missing verification command or unrun precondition => mark `PARTIAL` or `FAIL`, never `PASS`.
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
- **R13.1 (JVM for game.jar):** `game.jar` is compiled to class-file v61 (Java 17) by Gradle; bundled `jre/` is Java 8. Always launch/bench with a >=17 JVM (PATH `java` preferred); `scripts/bench_turns.py:pick_java()` enforces this.
- **R13.2 (Stale bench dump):** Delete `logs/sim_turns.jsonl` (and clear logcat) before every bench launch — a stale `{"ev":"done"}` makes the poll loop kill the new process instantly.
- **R13.3 (Deferred neighbors vs seeding):** `buildCivilizationsRegions()` queues `buildNeighbors` as a deferred `SimpleTask`. Programmatic same-frame seeding (NO-UI bench) must call `civNeighbors.buildNeighbors(i)` for all civs before `Menus.NewGame.Menu_CreateNewGame.newGame()`, or `TOTAL_WARMODE` in `newGamePrep()` sees zero neighbours and seeds zero wars.
- **R13.4 (War/battle counters):** `battleReports` (`SAVE_REPORT`) is only populated when a human player is attacker/defender, so in spectator all-AI it is 0 legitimately. Bench war-simulation gate uses executed move groups (`TurnBench.addMoveGroup()` in `GameAction.turnMoves_MoveCurrentArmy`) + at-war neighbour pair count (`Core.getCivsAtWar`), and `A2` requires `wars>0 && (battles>0 || moveGroups>0)`.
- **R13.5 (Gate on wallMs):** Turn-speed gates use `wallMs` (full turn cycle: `Actions` + `turnMoves` battles on GL thread + `NewTurn` + frame polling); `simMs` (`NewTurn.lastTurnTime`) is ~10% of wall in total war and is reported only.
- **R13.6 (Baseline comparability):** Regression gate only valid for identical `platform+map+seed+turns+warmup`; mismatch is a setup error `ERR_BENCH_BASELINE_MISMATCH` exit 2, never a drifted/faked ratio.
- **R13.7 (No device = SKIP:TERMUX):** Mobile lane with no adb or no attached device returns exit 3 `SKIP:TERMUX` and prints the preserved desktop command; do not mark it PASS.
- **R13.8 (Source root):** `output/` is canonical (settings.gradle redirects all modules there); PC and mobile share `output/age/**`. Mobile-only divergence: 6 overrides in `output/mobile-core/src/.../lukasz/` + forked `ProvinceMesh` in `output/mobile-port/` (shipped APK uses `:mobile-port`, not `:mobile-core`).
- **R13.9 (Dead code, do not profile):** `TurnThreads/*` and `FrameWorkScheduler` have zero live callers on both ports; real turn path is `GameTaskScheduler` + `Parallel.range`.
