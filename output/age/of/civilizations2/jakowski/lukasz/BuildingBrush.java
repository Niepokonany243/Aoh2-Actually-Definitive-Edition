package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * R14.10: ONE real province-selection brush + persistent retrying build queue.
 *
 * Flow: the single BRUSH button enters province-selection mode (native
 * {@code CFG.brushMode} / {@code CFG.core.getProvSelected()} and TouchManager
 * drag/box painting). The player picks a building type and target level from
 * native dropdowns, then QUEUE creates one {@link BuildingBuildOrder} per
 * selected province. Orders live on Save_Civ_GameData, survive save/load and
 * are retried every turn until the target level is built, even when the first
 * turn lacks research, gold or movement points.
 *
 * Construction takes real turns (stored in Province_Save_GD.buildingConstructionTurns)
 * and is displayed natively by Button_Build_Level ("TurnsX").
 */
public final class BuildingBrush {
    public static boolean selectionMode = false;
    public static int brushCategory = 0;
    public static int brushBuilding = 10;
    public static int brushTargetLevel = 1;

    private BuildingBrush() {}

    public static void beginSelection() {
        selectionMode = true;
        CFG.brushMode = true;
        CFG.selectMode = true;
        CFG.core.getProvSelected().clearSelectedProvinces();
        CFG.core.setActiveProvID(-1);
        RenderProvince.updateDrawProvinces();
    }

    public static void endSelection() {
        selectionMode = false;
        CFG.brushMode = false;
        CFG.selectMode = false;
        CFG.toastM.addM("Building brush closed", CFG.COLOR_NEUTRAL2);
    }

    public static void clearSelection() {
        CFG.core.getProvSelected().clearSelectedProvinces();
        RenderProvince.updateDrawProvinces();
    }

    public static int selectedProvinceCount() {
        return CFG.core == null ? 0 : CFG.core.getProvSelected().getProvSize();
    }

    /** Adds a validated, owned province to the real brush selection; dedupes. */
    public static boolean onProvinceTouched(int provinceID) {
        if (!selectionMode || provinceID < 0 || provinceID >= CFG.core.getProvinSize()) return false;
        Province prov = CFG.core.getProv(provinceID);
        int civID = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
        if (prov.getCivId() != civID && CFG.core.getCiv(prov.getCivId()).getPuppetOfCiv() != civID) return false;
        if (prov.getSeaProv() || prov.isOccupied() || prov.getWastelandLvl() >= 0) return false;
        return CFG.core.getProvSelected().addProv(provinceID);
    }

    /** Resolves a screen coordinate through the real map transform and paints that province. */
    public static boolean paintAtScreen(int nPosX, int nPosY) {
        if (!selectionMode || CFG.core == null || CFG.menus == null || !CFG.menus.getInGameView()) return false;
        int provID = CFG.menus.getHoveredProvinceID();
        if (provID < 0) {
            com.badlogic.gdx.math.Vector2 world = MapTransform.screenToWorld(nPosX, nPosY);
            provID = CFG.core.setProvinceID_HoverAProvince_Clean((int)world.x, (int)world.y);
        }
        if (provID < 0) return false;
        boolean added = onProvinceTouched(provID);
        if (added) RenderProvince.updateDrawProvinces();
        return added;
    }

    public static int movementCost(int buildingID) {
        return buildingID < BuildingCatalog.LEGACY_COUNT ? 4 : 2;
    }

    public static int constructionTurns(int nextLevel) {
        return Math.max(1, 1 + nextLevel / 3);
    }

    /** Starts a single turn-based construction step; charges gold & MP only on success. */
    public static boolean startConstruction(Civilization civ, int provinceID, int buildingID) {
        if (civ == null || civ.civGD == null || provinceID < 0 || provinceID >= CFG.core.getProvinSize()) return false;
        Province prov = CFG.core.getProv(provinceID);
        if (prov.getCivId() != civ.getCivId() || prov.isOccupied() || prov.getWastelandLvl() >= 0) return false;
        BuildingCatalog.BuildingType bt = BuildingCatalog.get(buildingID);
        if (bt == null) return false;
        if (BuildingCatalog.getConstructionTurns(prov, buildingID) > 0) return false;
        int level = BuildingCatalog.getLevel(prov, buildingID);
        int nextLevel = level + 1;
        if (nextLevel > bt.maxLevel || !BuildingResearchSystem.isLevelUnlocked(civ, buildingID, nextLevel)) return false;
        int cost = BuildingCatalog.getBuildCost(prov, buildingID, level);
        int mpCost = movementCost(buildingID);
        if (civ.getGold() < cost || civ.getMovemPoints() < mpCost) return false;
        civ.setGold(civ.getGold() - cost);
        civ.setMovementPoints(civ.getMovemPoints() - mpCost);
        BuildingCatalog.setConstructionTurns(prov, buildingID, constructionTurns(nextLevel));
        ProvinceMesh.markDirty(provinceID);
        return true;
    }

    /** Enqueues persistent build orders for every province in the real brush selection. */
    public static int queueSelected(Civilization civ, int buildingID, int targetLevel) {
        if (civ == null || civ.civGD == null || BuildingCatalog.get(buildingID) == null) return 0;
        if (civ.civGD.buildingBuildOrders == null) {
            civ.civGD.buildingBuildOrders = new ArrayList<BuildingBuildOrder>();
        }
        int queued = 0;
        for (int i = 0; i < CFG.core.getProvSelected().getProvSize(); ++i) {
            int provID = CFG.core.getProvSelected().getProv(i);
            Province prov = CFG.core.getProv(provID);
            if (prov.getCivId() != civ.getCivId() && CFG.core.getCiv(prov.getCivId()).getPuppetOfCiv() != civ.getCivId()) continue;
            if (prov.getSeaProv() || prov.isOccupied() || prov.getWastelandLvl() >= 0) continue;
            int current = BuildingCatalog.getLevel(prov, buildingID);
            int target = Math.min(BuildingCatalog.get(buildingID).maxLevel, Math.max(1, targetLevel));
            if (current >= target) continue;
            boolean dup = false;
            for (BuildingBuildOrder o : civ.civGD.buildingBuildOrders) {
                if (o.provinceID == provID && o.buildingID == buildingID && o.targetLevel <= target && !o.status.equals(BuildingBuildOrder.STATUS_DONE)) {
                    dup = true;
                    break;
                }
            }
            if (dup) continue;
            civ.civGD.buildingBuildOrders.add(new BuildingBuildOrder(provID, buildingID, target, current));
            queued++;
        }
        return queued;
    }

    public static int cancelOrders(Civilization civ) {
        if (civ == null || civ.civGD == null || civ.civGD.buildingBuildOrders == null) return 0;
        int before = civ.civGD.buildingBuildOrders.size();
        civ.civGD.buildingBuildOrders.clear();
        return before;
    }

    /** Called once per turn: finishes pending construction and retries queued orders. */
    public static void processOrders(Civilization civ) {
        if (civ == null || civ.civGD == null || civ.civGD.buildingBuildOrders == null) return;
        List<BuildingBuildOrder> orders = civ.civGD.buildingBuildOrders;
        for (int i = orders.size() - 1; i >= 0; --i) {
            BuildingBuildOrder order = orders.get(i);
            if (order.provinceID < 0 || order.provinceID >= CFG.core.getProvinSize()) {
                orders.remove(i);
                continue;
            }
            Province prov = CFG.core.getProv(order.provinceID);
            if (prov.getCivId() != civ.getCivId() && CFG.core.getCiv(prov.getCivId()).getPuppetOfCiv() != civ.getCivId()) {
                order.status = BuildingBuildOrder.STATUS_QUEUED;
                order.blockReason = "PROVINCE_NOT_OWNED";
                continue;
            }
            int level = BuildingCatalog.getLevel(prov, order.buildingID);
            order.remainingSteps = Math.max(0, order.targetLevel - level);
            if (level >= order.targetLevel) {
                order.status = BuildingBuildOrder.STATUS_DONE;
                orders.remove(i);
                continue;
            }
            order.attempts++;
            int nextLevel = level + 1;
            if (!BuildingResearchSystem.isLevelUnlocked(civ, order.buildingID, nextLevel)) {
                if (civ.civGD.autoBuildingResearch) {
                    BuildingResearchSystem.startResearch(civ, order.buildingID, nextLevel);
                }
                order.status = BuildingBuildOrder.STATUS_NEEDS_RESEARCH;
                order.blockReason = "LV_" + nextLevel + "_NOT_RESEARCHED";
                continue;
            }
            if (BuildingCatalog.getConstructionTurns(prov, order.buildingID) > 0) {
                order.status = BuildingBuildOrder.STATUS_CONSTRUCTING;
                order.blockReason = "";
                continue;
            }
            int cost = BuildingCatalog.getBuildCost(prov, order.buildingID, level);
            int mp = movementCost(order.buildingID);
            if (civ.getGold() < cost || civ.getMovemPoints() < mp) {
                order.status = BuildingBuildOrder.STATUS_WAITING_RESOURCES;
                order.blockReason = civ.getGold() < cost ? "GOLD" : "MOVEMENT";
                continue;
            }
            if (startConstruction(civ, order.provinceID, order.buildingID)) {
                order.status = BuildingBuildOrder.STATUS_CONSTRUCTING;
                order.blockReason = "";
            } else {
                order.status = BuildingBuildOrder.STATUS_WAITING_RESOURCES;
                order.blockReason = "BLOCKED";
            }
        }
    }

    public static void tickAllConstruction() {
        for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
            if (BuildingCatalog.tickConstruction(CFG.core.getProv(p)) >= 0) {
                ProvinceMesh.markDirty(p);
            }
        }
    }

    public static String diagnosticsJson() {
        int orders = 0;
        int needsResearch = 0;
        int waiting = 0;
        int constructing = 0;
        int pendingTurns = 0;
        try {
            for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                pendingTurns += BuildingCatalog.getConstructionTurns(CFG.core.getProv(p), p % BuildingCatalog.TYPE_COUNT);
            }
            Civilization pc = CFG.core.getCiv(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId());
            if (pc.civGD != null && pc.civGD.buildingBuildOrders != null) {
                orders = pc.civGD.buildingBuildOrders.size();
                for (BuildingBuildOrder o : pc.civGD.buildingBuildOrders) {
                    if (BuildingBuildOrder.STATUS_NEEDS_RESEARCH.equals(o.status)) needsResearch++;
                    else if (BuildingBuildOrder.STATUS_WAITING_RESOURCES.equals(o.status)) waiting++;
                    else if (BuildingBuildOrder.STATUS_CONSTRUCTING.equals(o.status)) constructing++;
                }
            }
        } catch (Throwable ignore) {}
        return "\"buildingBrushSelectionMode\":" + selectionMode
                + ",\"buildingBrushSelectedProvinces\":" + selectedProvinceCount()
                + ",\"buildingBuildOrdersPlayer\":" + orders
                + ",\"buildingOrdersNeedsResearch\":" + needsResearch
                + ",\"buildingOrdersWaitingResources\":" + waiting
                + ",\"buildingOrdersConstructing\":" + constructing
                + ",\"buildingPendingConstructionTurnsSample\":" + pendingTurns;
    }
}
