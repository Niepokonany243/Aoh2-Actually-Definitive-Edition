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

## R14.24 additions
- Tech scale: `0.00..3.00` (`GV_Technology.MAX_TECHNOLOGY_LEVEL`); header prints `Tech X.XX`.
  Extra building `minTech = era*0.45 + (step%2)*0.15`, level step `+0.15/Lv`, clamped at 3.00.
- All 50 types visible: 10 full-width `Button_Build_Level` catalog rows for the active
  category with icon, effect (`BuildingCatalog.effectLabel`, e.g. `Production +5%/Lv`),
  level, tech gate, cost, MP and `TurnsX`; clicking a row selects it.
- `BUILD ALL - <type>` starts turn-based construction across every owned province
  (respecting tech level, gold, MP, sea/occupation and pending turns).
- `INFINITE MP (ALL CIVS)` saved setting (`SettingsGD.INFINITE_MOVEMENT_POINTS_ALL_CIVS`)
  makes `Civilization.getMovemPoints()` return `Integer.MAX_VALUE/4` for every country.

## R14.25 additions
- **Hover effects:** `buildElemHover()` on selected and catalog building rows shows
  native tooltip with `BuildingCatalog.effectLabel`, current level bonus, tech gate,
  gold/MP cost and `TurnsX`.
- **Province built buildings (all 50):** `Menu_InGame_ProvInfo`, `ProvInfoSmall` and
  `ProvInfoSmallClassic` append `BuildingCatalog.iconOf(eb)` for every extra type
  with `getLevel > 0`; province hover lists each extra type with its effect and bonus.
- **Build All for all 50:** `Menu_InGame_Province_MoreAll` lists 40 extra `BUILD ALL`
  rows at the top with hover effects; `BuildingBrush.buildAll` enqueues turn-based
  construction across every owned province.
- **Automatic upgrade level:** manual level dropdown removed from both Buildings
  menu and brush toolbar; selecting a building targets `currentLevel + 1` per province.
- **Infinite MP in general settings:** `Menu_Settings_Options` top checkbox
  `Infinite Movement Points (All Countries)` toggles saved `SettingsGD` flag.

## R14.26 vanilla integration
- **More: All Provinces** is a single unified vanilla list of all 50 types:
  export order is 5 category headers (`ECONOMY..CIVIC`) ? 10 types sorted by
  era/minTech; each row is icon stripe + `ButtonN_ActionAll` (name, province
  count, gold, MP, icon) + `>>` execute button. The separate text-only
  "BUILD ALL - ..." block was removed. Legacy rows delegate to
  `BuildingsManager`/`Core.xAllProvinces`, extra rows to `BuildingBrush`.
- **Build All Buildings:** vanilla `Button_BuildAll` row in the province More
  menu ("BUILD ALL BUILDINGS - 50 types: All Provinces") and the first row of
  the unified MoreAll list; action `ACT_BUILD_ALL_TYPES=20` calls
  `BuildingBrush.buildAllEveryType` (one next upgrade per type per owned
  province, tech/gold permitting). Registry is now 20/20 actions.
- **Province info:** ProvInfo, ProvInfoSmall and ProvInfoSmallClassic share one
  merged `for` loop over all 50 catalog IDs (`BuildingCatalog.iconOf`) and the
  hover list shows each built extra type's name/level/effect.
- **Lang gotcha:** `Bundle.properties` values are parsed on first whitespace;
  do not add spaced keys (they overwrite the first word). Missing keys fall
  back to their own name.
- Preview: `docs/previews/r14_26_buildings_integration.svg`.

