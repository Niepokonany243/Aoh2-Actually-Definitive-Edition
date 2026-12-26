# Native Buildings Menu ? vanilla tech + turns, 50 types & real brush (R14.23)

## Responsibility
`Menu_InGame_Province_More` hosts the classic Buildings menu. Research is fully
vanilla (`TechManager` / `BuildingsManager` tech-level gates). All 50 building
types (10 legacy + 40 additive) are selectable via in-flow native dropdowns;
construction takes real turns (`TurnsX` native clock) and can be brush-queued
across provinces with persistent retrying orders.

## Inputs / Outputs
- Input: `Civilization.getTechLevel()`, `GameCalendar.TURNID`, `Save_Civ_GameData`,
  `Province_Save_GD`, real projected-coordinate mouse clicks/drags via `Touch`.
- Output: `buildingsMenuTopology()` text dump, `buildings_status` JSON,
  `BuildingBrush.diagnosticsJson()`, `BuildingMenuState.auditJson()`.
- Log file: `logs/buildings_ui_game.log` (gitignored).

## Invariants
- Vanilla tech gate: `BuildingBrush.techRequirement(id, nextLevel)` =
  `BuildingCatalog.minTech + (nextLevel-1)*0.25`; construction blocked until
  `civ.getTechLevel() >= techRequirement`.
- Turn-based construction: `Province_Save_GD.buildingConstructionTurns` ticked
  each turn by `TechManager.updateCivs_ResearchProgress()`; displayed natively
  by `Button_Build_Level` (`TurnsX`).
- Dropdowns expand **in-flow** (trigger + option rows inserted in menu order,
  pushing later controls down) ? zero overlap; global `MenuManager.actionDown`
  keeps vanilla first-match hit-testing so budget sliders and all vanilla menus work.
- Single Action Registry: 21/21 actions mapped, zero dead controls.
- Real brush: `CFG.brushMode` + `CFG.core.getProvSelected()` + persistent
  `BuildingBuildOrder` list on `Save_Civ_GameData` (status, remainingSteps,
  blockReason, attempts), retried every turn until built or canceled.
- Native assets only: 16 referenced, 0 missing, 0 placeholder fallbacks.

## Verification
- `python scripts/verify_buildings_ui.py --no-build --port <port>` (52 scenarios,
  >=100 real Touch clicks, 3 real slider drags, blind layout balance).
- `python scripts/ui_layout_audit.py --port <port>` (zero-screenshot balance math).
- Fast repeat: `start_buildings_server.py` once, then `verify_buildings_ui.py --attach`.
