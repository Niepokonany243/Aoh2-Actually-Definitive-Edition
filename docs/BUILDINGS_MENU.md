# Native Buildings Menu, Year-Priced Research & Real Province Brush (R14.20)

## Responsibility
`Menu_InGame_Province_More` hosts the classic native Buildings menu. Research is
priced per building type/level by the year gap to global invention, progresses
on a single animated native progress bar, and auto-picks the cheapest next
project by default. One real province-selection brush button opens a compact
native toolbar; queued orders persist across turns and retry until built.

## Inputs / Outputs
- Input: `GameCalendar.currYear`, `GameCalendar.TURNID`, `Save_Civ_GameData`,
  `Province_Save_GD`, real projected-coordinate mouse clicks via `Touch`.
- Output: `buildingsMenuTopology()` text dump, `buildings_status` JSON,
  `BuildingResearchSystem.diagnosticsJson()`, `BuildingBrush.diagnosticsJson()`,
  `BuildingMenuState.auditJson()`.
- Log file: `logs/buildings_ui_game.log` (gitignored), run receipt stdout of
  `scripts/verify_buildings_ui.py`.

## Pricing invariant
`inventionYear(id, level) = INVENTION_BASE_YEARS[era] + (id%10)*20 + (level-1)*45`,
`yearsAway = max(0, inventionYear - currYear)`,
`researchPrice = 40 + yearsAway*2 + id*4 + level*50`.
No research points, no tech-level gates, one active project.

## Verification
- `python scripts/verify_buildings_ui.py --no-build --port <port>` — 56 scenarios,
  >=100 real projected-coordinate clicks through `Touch.actionDown/Up`,
  >=10 real research/construction turn pipeline advances, zero screenshots.
- Fast repeat mode: start `python scripts/start_buildings_server.py --port <port>`
  once, then run `python scripts/verify_buildings_ui.py --no-build --attach --port <port>`
  (skips JVM boot and save load).
- Full regression: `scripts/verify_ai_fixes.py`, unit suites, `verify_local_server.py`,
  `verify_gui_flows.py`, `bench_turns.py`.

## Invariants
- Single Action Registry: 27/27 actions mapped, zero dead controls.
- Native assets only: 16 referenced, 0 missing, 0 placeholder fallbacks.
- Popup dropdown rows appended last and hit-tested in reverse draw order.
- Construction is turn-based (`Province_Save_GD.buildingConstructionTurns`).
- Orders survive save/load on `Save_Civ_GameData.buildingBuildOrders`.

## R14.21 layout-balance invariant
All 15 buildings/research controls are placed at the top of `Menu_InGame_Province_More`
and span 100% of the parent panel width (`BUILDINGS_SECTION_END` leading widgets are
snapped to `tempW + extraW` before `initMenu`). No right-column-only action buttons and
no left-side empty void. Verified blind by `scripts/ui_layout_audit.py` (component-tree
bounds only, zero screenshots): `minWidthCoverage=1.0`, `comXRatio=0.5`,
`leftAreaShare=rightAreaShare=0.5`, `maxVerticalVoidRatio=0.0`, `overlaps=0`,
`outOfBoundsInView=0`; scenario 57 in `verify_buildings_ui.py` gates it on every run.

