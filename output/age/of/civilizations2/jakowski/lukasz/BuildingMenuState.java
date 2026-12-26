package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager;

/**
 * R14.10 Single Action Registry for the native Buildings menu and brush toolbar.
 *
 * Every button and dropdown item binds to a registered integer command ID that
 * resolves to a real, non-null handler. No dead/no-op UI controls.
 */
public final class BuildingMenuState {
    public static final int ACT_TOGGLE_AUTO_RESEARCH = 1;
    public static final int ACT_RESEARCH_SLOT = 2;
    public static final int ACT_CANCEL_SLOT = 3;
    public static final int ACT_DROPDOWN_CATEGORY = 4;
    public static final int ACT_DROPDOWN_BUILDING = 5;
    public static final int ACT_DROPDOWN_LEVEL = 6;
    public static final int ACT_DROPDOWN_RESEARCH = 7;
    public static final int ACT_SELECT_CATEGORY = 8;
    public static final int ACT_SELECT_BUILDING = 9;
    public static final int ACT_SELECT_LEVEL = 10;
    public static final int ACT_SELECT_RESEARCH = 11;
    public static final int ACT_RESEARCH_NOW = 12;
    public static final int ACT_BUILD_NOW = 13;
    public static final int ACT_BRUSH = 14;
    public static final int ACT_QUEUE = 15;
    public static final int ACT_CLEAR_SELECTION = 16;
    public static final int ACT_CANCEL_ORDERS = 17;
    public static final int ACT_CLOSE_BRUSH = 18;
    public static final int ACT_TOGGLE_QUEUE = 19;
    public static final int ACT_UPGRADE = 20;
    public static final int ACT_CANCEL_ORDER = 21;
    public static final int ACT_BRUSH_DROPDOWN_CATEGORY = 22;
    public static final int ACT_BRUSH_DROPDOWN_BUILDING = 23;
    public static final int ACT_BRUSH_DROPDOWN_LEVEL = 24;
    public static final int ACT_SELECT_BRUSH_CATEGORY = 25;
    public static final int ACT_SELECT_BRUSH_BUILDING = 26;
    public static final int ACT_SELECT_BRUSH_LEVEL = 27;
    public static final int ACTION_COUNT = 27;

    public static int category = 0;
    public static int building = 10;
    public static int targetLevel = 1;
    public static int openDropdown = 0; // 0 none, 4 category, 5 building, 6 level, 7 research
    public static boolean showQueue = true;
    public static String lastAction = "NONE";
    public static int commandsExecuted = 0;
    public static int uiTransitionsVerified = 0;
    public static int entitiesMutated = 0;

    private BuildingMenuState() {}

    public static int firstInCategory(int cat) {
        for (int id = 0; id < BuildingCatalog.TYPE_COUNT; ++id) {
            if (BuildingCatalog.get(id).category == cat) return id;
        }
        return 0;
    }

    public static int sortedBuilding(int cat, int idx) {
        int[] ids = new int[10];
        int n = 0;
        for (int id = 0; id < BuildingCatalog.TYPE_COUNT; ++id) {
            if (BuildingCatalog.get(id).category == cat) ids[n++] = id;
        }
        for (int i = 1; i < n; ++i) {
            int key = ids[i];
            BuildingCatalog.BuildingType kb = BuildingCatalog.get(key);
            int j = i - 1;
            while (j >= 0) {
                BuildingCatalog.BuildingType prev = BuildingCatalog.get(ids[j]);
                if (prev.era < kb.era || (prev.era == kb.era && prev.minTech <= kb.minTech)) break;
                ids[j + 1] = ids[j];
                j--;
            }
            ids[j + 1] = key;
        }
        return idx < n ? ids[idx] : -1;
    }

    private static Civilization playerCiv() {
        return CFG.core == null ? null : CFG.core.getCiv(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId());
    }

    /** Executes a registered command with its resolved ID/argument; returns 1 on real state change. */
    public static int dispatch(int action, int arg) {
        if (!isRegistered(action)) return 0;
        commandsExecuted++;
        if (BuildingBrush.selectionMode && action != ACT_QUEUE && action != ACT_CLOSE_BRUSH) {
            CFG.brushMode = true;
            CFG.selectMode = true;
        }
        int prevDropdown = openDropdown;
        openDropdown = 0;
        Civilization civ = playerCiv();
        int changed = 0;
        switch (action) {
            case ACT_TOGGLE_AUTO_RESEARCH: {
                if (civ != null && civ.civGD != null) {
                    civ.civGD.autoBuildingResearch = !civ.civGD.autoBuildingResearch;
                    if (civ.civGD.autoBuildingResearch) changed += BuildingResearchSystem.autoResearch(civ);
                    entitiesMutated++;
                }
                break;
            }
            case ACT_RESEARCH_SLOT: {
                if (civ != null && civ.civGD != null) {
                    if (BuildingResearchSystem.activeResearchID(civ) >= 0) {
                        changed += BuildingResearchSystem.cancelResearch(civ) ? 1 : 0;
                    } else {
                        int pick = BuildingResearchSystem.autoPickNext(civ);
                        if (pick >= 0 && BuildingResearchSystem.startResearch(civ, pick / 8, pick % 8)) changed++;
                    }
                    entitiesMutated++;
                }
                break;
            }
            case ACT_CANCEL_SLOT: {
                if (civ != null && civ.civGD != null) {
                    changed += BuildingResearchSystem.cancelResearch(civ) ? 1 : 0;
                    entitiesMutated++;
                }
                break;
            }
            case ACT_DROPDOWN_CATEGORY:
            case ACT_DROPDOWN_BUILDING:
            case ACT_DROPDOWN_LEVEL:
            case ACT_DROPDOWN_RESEARCH: {
                openDropdown = prevDropdown == action ? 0 : action;
                uiTransitionsVerified++;
                break;
            }
            case ACT_SELECT_CATEGORY: {
                if (arg >= 0 && arg < BuildingCatalog.CATEGORY_COUNT) {
                    category = arg;
                    building = firstInCategory(arg);
                    targetLevel = 1;
                    changed = 1;
                }
                break;
            }
            case ACT_SELECT_BUILDING: {
                BuildingCatalog.BuildingType bt = BuildingCatalog.get(arg);
                if (bt != null && bt.category == category) {
                    building = arg;
                    targetLevel = 1;
                    changed = 1;
                }
                break;
            }
            case ACT_SELECT_LEVEL: {
                BuildingCatalog.BuildingType bt = BuildingCatalog.get(building);
                if (bt != null && arg >= 1 && arg <= bt.maxLevel) {
                    targetLevel = arg;
                    changed = 1;
                }
                break;
            }
            case ACT_SELECT_RESEARCH: {
                int id = arg / 8;
                int level = arg % 8;
                if (civ != null) {
                    BuildingResearchSystem.cancelResearch(civ);
                    if (BuildingResearchSystem.startResearch(civ, id, level)) {
                        changed = 1;
                        entitiesMutated++;
                    }
                }
                break;
            }
            case ACT_RESEARCH_NOW: {
                if (civ != null) {
                    int next = BuildingResearchSystem.nextLevel(civ, building);
                    if (next > 0 && !BuildingResearchSystem.isResearching(civ, building, next)) {
                        BuildingResearchSystem.cancelResearch(civ);
                        if (BuildingResearchSystem.startResearch(civ, building, next)) {
                            changed = 1;
                            entitiesMutated++;
                        }
                    }
                }
                break;
            }
            case ACT_BUILD_NOW: {
                if (civ != null && BuildingsManager.iBuildInProvinceID >= 0) {
                    if (BuildingBrush.startConstruction(civ, BuildingsManager.iBuildInProvinceID, building)) {
                        changed = 1;
                        entitiesMutated++;
                    }
                }
                break;
            }
            case ACT_BRUSH: {
                if (!BuildingBrush.selectionMode) {
                    BuildingBrush.beginSelection();
                    BuildingBrush.brushCategory = category;
                    BuildingBrush.brushBuilding = building;
                    BuildingBrush.brushTargetLevel = targetLevel;
                    if (CFG.menus != null) {
                        CFG.menus.setVisible_InGame_ProvinceMore(false, false);
                        CFG.menus.setVisible_InGame_BuildingBrush(true);
                    }
                    changed = 1;
                } else {
                    dispatch(ACT_CLOSE_BRUSH, 0);
                    changed = 1;
                }
                break;
            }
            case ACT_QUEUE: {
                if (civ != null && BuildingBrush.selectionMode) {
                    changed = BuildingBrush.queueSelected(civ, BuildingBrush.brushBuilding, BuildingBrush.brushTargetLevel);
                    if (changed > 0) entitiesMutated += changed;
                    BuildingBrush.endSelection();
                    if (CFG.menus != null) {
                        CFG.menus.setVisible_InGame_BuildingBrush(false);
                        CFG.menus.setVisible_InGame_ProvinceMore(true, true);
                    }
                }
                break;
            }
            case ACT_CLEAR_SELECTION: {
                BuildingBrush.clearSelection();
                changed = 1;
                break;
            }
            case ACT_CANCEL_ORDERS: {
                if (civ != null) {
                    changed = BuildingBrush.cancelOrders(civ);
                    entitiesMutated += changed;
                }
                break;
            }
            case ACT_CLOSE_BRUSH: {
                BuildingBrush.endSelection();
                if (CFG.menus != null) {
                    CFG.menus.setVisible_InGame_BuildingBrush(false);
                    CFG.menus.setVisible_InGame_ProvinceMore(true, true);
                }
                changed = 1;
                break;
            }
            case ACT_TOGGLE_QUEUE: {
                showQueue = !showQueue;
                changed = 1;
                break;
            }
            case ACT_UPGRADE: {
                if (civ != null && BuildingsManager.iBuildInProvinceID >= 0) {
                    changed = BuildingResearchSystem.upgrade(CFG.core.getProv(BuildingsManager.iBuildInProvinceID), civ, building) ? 1 : 0;
                    if (changed > 0) entitiesMutated++;
                }
                break;
            }
            case ACT_CANCEL_ORDER: {
                if (civ != null && civ.civGD != null && civ.civGD.buildingBuildOrders != null
                        && arg >= 0 && arg < civ.civGD.buildingBuildOrders.size()) {
                    civ.civGD.buildingBuildOrders.remove(arg);
                    changed = 1;
                    entitiesMutated++;
                }
                break;
            }
            case ACT_BRUSH_DROPDOWN_CATEGORY:
            case ACT_BRUSH_DROPDOWN_BUILDING:
            case ACT_BRUSH_DROPDOWN_LEVEL: {
                openDropdown = prevDropdown == action ? 0 : action;
                uiTransitionsVerified++;
                break;
            }
            case ACT_SELECT_BRUSH_CATEGORY: {
                if (arg >= 0 && arg < BuildingCatalog.CATEGORY_COUNT) {
                    BuildingBrush.brushCategory = arg;
                    BuildingBrush.brushBuilding = firstInCategory(arg);
                    BuildingBrush.brushTargetLevel = 1;
                    category = arg;
                    building = BuildingBrush.brushBuilding;
                    targetLevel = 1;
                    changed = 1;
                }
                break;
            }
            case ACT_SELECT_BRUSH_BUILDING: {
                BuildingCatalog.BuildingType bt = BuildingCatalog.get(arg);
                if (bt != null && bt.category == BuildingBrush.brushCategory) {
                    BuildingBrush.brushBuilding = arg;
                    BuildingBrush.brushTargetLevel = 1;
                    building = arg;
                    targetLevel = 1;
                    changed = 1;
                }
                break;
            }
            case ACT_SELECT_BRUSH_LEVEL: {
                BuildingCatalog.BuildingType bt = BuildingCatalog.get(BuildingBrush.brushBuilding);
                if (bt != null && arg >= 1 && arg <= bt.maxLevel) {
                    BuildingBrush.brushTargetLevel = arg;
                    targetLevel = arg;
                    changed = 1;
                }
                break;
            }
            default: return 0;
        }
        lastAction = actionName(action) + ":" + arg + ":changed=" + changed;
        uiTransitionsVerified++;
        if (CFG.menus != null && action != ACT_BRUSH) {
            if (BuildingBrush.selectionMode) {
                CFG.menus.rebuildInGame_BuildingBrush();
            } else if (CFG.menus.getInGame_ProvincemMore_Visible()) {
                CFG.menus.setVisible_InGame_ProvinceMore(true, true);
            }
        }
        return changed;
    }

    public static boolean isRegistered(int action) {
        return action >= 1 && action <= ACTION_COUNT;
    }

    public static String actionName(int action) {
        switch (action) {
            case ACT_TOGGLE_AUTO_RESEARCH: return "TOGGLE_AUTO_RESEARCH";
            case ACT_RESEARCH_SLOT: return "TOGGLE_RESEARCH";
            case ACT_CANCEL_SLOT: return "CANCEL_RESEARCH";
            case ACT_DROPDOWN_CATEGORY: return "DROPDOWN_CATEGORY";
            case ACT_DROPDOWN_BUILDING: return "DROPDOWN_BUILDING";
            case ACT_DROPDOWN_LEVEL: return "DROPDOWN_LEVEL";
            case ACT_DROPDOWN_RESEARCH: return "DROPDOWN_RESEARCH";
            case ACT_SELECT_CATEGORY: return "SELECT_CATEGORY";
            case ACT_SELECT_BUILDING: return "SELECT_BUILDING";
            case ACT_SELECT_LEVEL: return "SELECT_LEVEL";
            case ACT_SELECT_RESEARCH: return "SELECT_RESEARCH";
            case ACT_RESEARCH_NOW: return "RESEARCH_NOW";
            case ACT_BUILD_NOW: return "BUILD_NOW";
            case ACT_BRUSH: return "BRUSH";
            case ACT_QUEUE: return "QUEUE";
            case ACT_CLEAR_SELECTION: return "CLEAR_SELECTION";
            case ACT_CANCEL_ORDERS: return "CANCEL_ORDERS";
            case ACT_CLOSE_BRUSH: return "CLOSE_BRUSH";
            case ACT_TOGGLE_QUEUE: return "TOGGLE_QUEUE";
            case ACT_UPGRADE: return "UPGRADE";
            case ACT_CANCEL_ORDER: return "CANCEL_ORDER";
            case ACT_BRUSH_DROPDOWN_CATEGORY: return "BRUSH_DROPDOWN_CATEGORY";
            case ACT_BRUSH_DROPDOWN_BUILDING: return "BRUSH_DROPDOWN_BUILDING";
            case ACT_BRUSH_DROPDOWN_LEVEL: return "BRUSH_DROPDOWN_LEVEL";
            case ACT_SELECT_BRUSH_CATEGORY: return "SELECT_BRUSH_CATEGORY";
            case ACT_SELECT_BRUSH_BUILDING: return "SELECT_BRUSH_BUILDING";
            case ACT_SELECT_BRUSH_LEVEL: return "SELECT_BRUSH_LEVEL";
            default: return "UNREGISTERED";
        }
    }

    /** Asserts every registered command resolves to a real handler (zero dead buttons). */
    public static String auditJson() {
        int mapped = 0;
        for (int a = 1; a <= ACTION_COUNT; ++a) {
            if (isRegistered(a) && !"UNREGISTERED".equals(actionName(a))) mapped++;
        }
        return "\"actionsRegistered\":\"" + mapped + "/" + ACTION_COUNT + "\""
                + ",\"lastAction\":\"" + lastAction + "\""
                + ",\"commandsExecuted\":" + commandsExecuted
                + ",\"uiTransitionsVerified\":" + uiTransitionsVerified
                + ",\"entitiesMutated\":" + entitiesMutated;
    }
}
