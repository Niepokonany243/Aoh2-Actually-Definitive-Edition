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

## R14.31 rework: unique effects, higher levels, custom icons, category-only UI, AI building
- **Effects (12):** Tax, Production, Growth, Research, Recruit Discount, Upkeep
  Reduction, Defense, Attack, Stability, Movement, Construction Speed, Admin Cost
  Reduction ? each wired to real game hooks (`BuildingCatalog.getEffect` /
  `getCivEffect`). Every one of the 40 new types has a unique primary+secondary
  pair; legacy types use vanilla role + boosted scaling.
- **Boosted levels:** Farm max Lv 20 (+335% catalog + 65% vanilla = **+400% growth**),
  Workshop Lv 20 (+300% production), Market Lv 20 (+240% tax), Library Lv 20
  (+240% research), Port Lv 18, Watchtower Lv 12, Fort/Armoury/Supply/AirDefense
  Lv 15. New types Lv 10?14. Tech requirement interpolates minTech ? 3.00 at
  max level. Cost/construction turns fall back to catalog formulas above legacy
  vanilla max levels.
- **Custom icons:** `scripts/gen_building_icons.py` writes 40 unique PNGs
  `b_new_10..49.png` into `UI/interface/{H,XH,XXH,XXXH}/icons/` (160 files);
  loaded via `Images.extraBuildingIcons` in `Menu_InitGame`; `BuildingCatalog.iconOf`
  returns the unique icon; hover/labels show both effects and current bonus.
- **UI simplification:** Building dropdown removed from the province Buildings
  menu and brush toolbar; only the Category dropdown remains. Buildings are
  selected by clicking the visible category list rows (native `Button_Build_Level`);
  brush shows 10 building rows + Category dropdown. Topology `dropdowns=1`.
- **AI:** `AIPlaystyle.buildExtraBuildings(n)` runs from `buildBuildings` every
  turn; picks best value/cost new-type upgrade per province with `BuildingBrush`
  turn-based construction (60% available gold cap, ?4 starts/turn).
- Preview: `docs/previews/r14_31_ai_buildings_icons_effects.svg`.

## R14.32: realistic tech gates, funded research, port gating, settings safety, intensity governments
- **Building tech scale:** `BuildingCatalog.techRequirement` is now linear from each type's
  first-level gate to a reachable per-type cap: legacy Port 0.95, Watchtower 0.85, Fort 0.95,
  Farm 1.05, Library 1.15, Armoury 0.95, Workshop 1.10, Supply Camp 0.95, Market 1.05,
  Air Defense 1.15; 40 new types gate 0.10?0.46 and cap 0.55?1.07. Max catalog requirement is
  **1.15** against a megapower ceiling ~1.20 (previously interpolated to 3.00; Castle Lv1 was
  1.50/1.80). Scenario 74: Castle Lv1 0.38, Lv12 0.95; blocked at tech 0.30, builds at 0.40.
- **Build All port/inaccessible gating:** `BuildingCatalog.isBuildableInProvince` +
  `BuildingBrush` guards require Ports to be land provinces with `lvlOfPort >= 0` and a sea
  neighbour; sea/wasteland/occupied provinces are skipped by Build All, Build All Buildings,
  brush queue, and construction start. Scenario 76: inland ports built 0 / constructing 0,
  coastal ports built.
- **Research freedom fix:** `TechManager.provinceResearchGain`/`applyResearchForCiv` make
  library/building research effort-gated (`spendingResearchB > 0`) and capped at 30% of the
  next tech per turn at ?10% budget effort ? research speed; library level lookup is clamped
  so Library Lv6?20 never divide by zero (no Infinity/free big-pop progress). Scenario 75:
  Library Lv20 with 0 research spending ? gain 0; 10% share ? bounded finite gain.
- **Settings test isolation:** fixtures never call `saveSettings`; `buildings_reset` keeps
  infinite MP; every game-launching harness snapshots/restores `settings/settingsAoH2DE.txt`,
  `settings/settingsAoH2DE`, `game/RankingSettings.properties`; TurnBench ui_design snapshots
  user settings bytes at start and restores at end. Full-suite guard hashes unchanged.
- **Intensity governments:** all 20 `Governments.json` entries gain `ATTACK_BONUS`,
  `STABILITY_BONUS`, `RESEARCH_SPEED`, `BUILDING_COST`, `CONSTRUCTION_SPEED`; every existing
  government field is intensity-scaled per civ (`civGD.governmentIntensity`, 0?100, default
  50; factor 0.4x?1.6x). Wired hooks: tax/production/research cost+speed/upkeep/admin,
  defense/attack, stability, construction speed, building cost, recruit/move/disband/plunder
  costs, caps. Fascism 20?100: ATK 8?19, DEF 9?22, stability 0.05?0.13, research 0.90?0.74x,
  building cost 0.97?0.94x.
- **Modern picker UI:** shared `GovernmentPickerUI` + `Button_GovCard`, `Button_GovPanel`,
  `Text_GovLabel`, `Slider_GovIntensity`; two-column card list + live effect grid + intensity
  slider (Mild/Moderate/Balanced/Hardline/Extreme) + Confirm/Cancel, used by in-game change
  government and both add-civ editors. Scenarios 79?81 cover layout/no-overlap, real drag +
  confirm, cancel/intensity-only free adjust, and add-civ picker probes.
- Preview: `docs/previews/r14_32_tech_research_govs.svg`.

## R14.33: AI builds all 50 types + per-category government intensity (AI too)
- **Unified AI construction:** `AIPlaystyle.buildExtraBuildings` now covers every catalog type
  id 0?49 (legacy + new) via `BuildingBrush` turn-based construction: coastal-only Ports,
  tech gates, level < max, not already constructing, 65% available-gold cap, level-0 breadth
  bonus ?1.85 so all types are built before upgrades, up to 6 starts per province, 12
  provinces, 18 starts per AI turn. `BuildingCatalog.tickConstruction` completes all due
  types instead of returning after the first. Telemetry: `aiBuildingTypesCovered` and
  `aiBuildingTypeMask` (50-bit binary); scenario 82 boosts a coastal AI and verifies all **50/50**
  types started (mask 50 ones, starts 720); 60-turn autoplay covers 45/50 with 195 starts.
- **Per-category government intensity:** 5 independent 0?100 sliders (master + Economy,
  Research, Military, Civic, Infrastructure) each scaling only its fields at 0.4x?1.6x:
  Economy = tax/production/tax-goods-investment caps; Research = research speed/cost;
  Military = attack/defense/upkeep/recruit/disband costs; Civic = stability/admin;
  Infrastructure = construction speed/building cost/move/plunder costs. Saved per civ
  (`civGD.governmentCategoryIntensity[5]`, `-1` inherits overall; old saves default 50).
  Scenario 83 verifies [10,20,95,40,70] ? ATK 18 / DEF 22 / research ?0.898; scenario 84
  drags Military to 97 and Research to 1 while others stay ~50, same-government free.
- **AI government policy:** every 12 turns (and after AI government change) each AI picks
  its own category targets: war pushes Military/Civic (~92), peace pushes Research/Economy/
  Infrastructure, with aggression/taxation/research personality, ideology group and
  deterministic per-civ bias. Scenario 83: 1,006 AIs updated, 481 distinct profiles, range
  28?100, war Military avg **92.2** > peace **38.3** (855 war vs 151 peace AIs); 60-turn
  autoplay: 305 AI intensity updates. Command `ai_government_intensity_round` + fixtures
  `setGovernmentCategories`, `aiBoostCoastal`, `clearAllConstruction`.
- Preview: `docs/previews/r14_33_ai_all_types_gov_categories.svg`.

## R14.34: five reported bugs fixed
- **Old administration tooltip removed:** `Menu_InGame_ProvInfo` no longer appends
  `(Attack: +X%, Defense: +Y%)` to the Administration hover; admin remains only for
  admin cost, investment speed and display quality.
- **AI builds extra types through the vanilla option list (no separate pass):**
  `AI_Build_Option_Extra` (one per additional building id 10?49) and `AI_Build_Extra`
  are appended to the SAME `AI_Build_Option` list used by Farm/Workshop/Market/Library/
  Port/Fort/Tower/Armoury/Supplies/Invest in `buildBuildings` and
  `sandboxBuildBuildingsOnly`. Unbuilt-type breadth scores `max(1.25, value?8)` so every
  unlocked extra type is established before upgrades; upgrades score `value?2?coverage`.
  Scenario 82: vanilla list built all **40 extra types** (`covered=40, starts=40`);
  scenario 85: normal `turnOrders` path built extras (AIs=4, starts=5).
- **All 50 types in view surfaces:** `View Buildings` count (`getProvinceBuildingTotal`),
  province rows (`Button_View_Buildings`), `View Buildings Top` (category grouped all
  50 types), map-mode building icons (`Core.drawProvinceBuildings`, no per-frame
  allocations, adaptive height), map-mode hover and province hovers all include extras;
  completed buildings increment `numOfBuildingsConstructed` and legacy civ counters.
  Scenario 87: 40 extra types set ? viewCount 80, map icons 48, Top view 49/49 match.
- **Instant UI gold/MP refresh:** `BuildingBrush.notifyUiChanged` refreshes
  `updateInGame_ProvinceInfo()` and `menus.updateInGameTopAll(civId)` after each
  successful construction/Build All; `BuildingMenuState.dispatch` notifies after
  mutating actions. Scenario 86: extra Granary click reduced gold 100000?99618 and top
  bar `1.6B`?`99.6K` immediately.
- **Countries join war against a losing attacker:** dedicated defensive-join pass in
  `AIPlaystyle.diplomacyActions_OpportunisticWars` with a per-turn cached
  losing-aggressor index (budget/army/province/territory ratios), reachable-candidate
  scan, alliance/guarantee/truce/NAP/friendly checks, `Core.joinWar(joiner, aggressor,
  warID)` (joiner becomes defender), 6 joins/turn cap, ledger `joinSide=defenders`,
  `againstAttacker=true`, verified flags. Scenario 88: 6 joins, 6 verified; 60-turn
  autoplay 28 join wars (17 defensive), realism MATCH.
- Preview: `docs/previews/r14_34_five_bugs_fix.svg`.

## R14.35: AI peace building expanded to all 50 types (30-turn proof)
- **Why vanilla only:** visible AI buildings came from `AIPlaystyle.billionaireBuilding()`
  ? an instant random legacy-only loop (`buildPort/buildWorkshop/buildFort/buildTower/
  buildAirDefense/buildFarm`) that runs at peace and returns at war/preparing. The
  expanded `buildBuildings()` option list was rarely reached (after billionaireBuilding
  spent gold, gated on `movemPoints > 11`, non-invest turn, and `gold > treasury reserve`).
- **Fix, preserving the vanilla rule (peace only, never at war):** `billionaireBuilding()`
  keeps its gold?1000 check, war/preparing return, missile upgrade and 20% development
  invest cap; its random instant vanilla-only block is replaced by
  `runPeaceBuildingPhase(n, 50% start-gold cap, 3)`. A per-AI cursor cycles all 50
  catalog types (legacy 0..9 + additional 10..49); each selected type is built via
  `AI_Build_Option_Extra` / `AI_Build_Extra` with tech/coastal/MP/gold gates and
  turn-based `BuildingBrush` construction (up to 4 provinces per selected type).
- **30-turn real autoplay (save #0, non-player AI provinces):**
  `verify_gui_flows.py --mode autoplay --turns 30 --require-ai-buildings 50` ? exit 0:
  `aiWorldTypesBuilt=50`, `aiWorldExtraTypesBuilt=40`, `aiWorldTypesStarted=50`,
  `aiWorldExtraTypesStarted=40`, `aiWorldMissingBuiltIds=""`, `aiMaxTech=0.75`,
  `aiExtraBuildingsStarted=42148`, 14 wars / 27 warCivs / 236 alive / 0 exceptions,
  realism MATCH.
- **Telemetry/gate:** `BuildingCatalog.aiWorldCoverageJson()` in autoplay records and
  server status; `--require-ai-buildings N` option in `scripts/verify_gui_flows.py`.
- **Regression:** 88/88 UI scenarios; bench p50 890 ms ratio 1.17; layout MATCH; smoke
  pack/saveload pass; settings files byte-identical.
- Preview: `docs/previews/r14_35_ai_peace_all_50.svg`.

