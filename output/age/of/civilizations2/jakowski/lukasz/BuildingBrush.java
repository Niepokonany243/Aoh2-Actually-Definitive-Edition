package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;

/**
 * R14.23: ONE real province-selection brush + persistent retrying build queue.
 *
 * Vanilla building rules are restored: construction requires the civilization's
 * tech level (BuildingsManager / BuildingCatalog.minTech), costs gold and
 * movement points, and takes real turns (Province_Save_GD.buildingConstructionTurns)
 * displayed natively by Button_Build_Level ("TurnsX"). Orders live on
 * Save_Civ_GameData.buildingBuildOrders and are retried every turn until the
 * target level is constructed or explicitly canceled.
 */
public final class BuildingBrush {
    public static boolean selectionMode = false;
    public static int brushCategory = 0;
    public static int brushBuilding = 3;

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

    public static float techRequirement(int buildingID, int nextLevel) {
        return BuildingCatalog.techRequirement(buildingID, nextLevel);
    }

    /** Starts turn-based construction in every owned province for a building type. */
    public static int buildAll(Civilization civ, int buildingID) {
        if (civ == null || BuildingCatalog.get(buildingID) == null) return 0;
        int built = 0;
        for (int i = 0; i < civ.getNumOfProvs(); ++i) {
            if (startConstruction(civ, civ.getProvID(i), buildingID)) built++;
        }
        if (built > 0) {
            CFG.toastM.addM("Build All: " + built, CFG.COLOR_POSITIVE);
            notifyUiChanged(civ);
        }
        return built;
    }

    /** R14.26: dry-run eligibility used by vanilla-style Build All rows (count/cost/MP totals). */
    public static boolean eligibleForBuildAll(Civilization civ, Province prov, int buildingID) {
        if (civ == null || prov == null || BuildingCatalog.get(buildingID) == null) return false;
        if (prov.getCivId() != civ.getCivId() || prov.isOccupied() || prov.getWastelandLvl() >= 0 || prov.getSeaProv()) return false;
        if (!BuildingCatalog.isBuildableInProvince(prov, buildingID)) return false;
        BuildingCatalog.BuildingType bt = BuildingCatalog.get(buildingID);
        if (BuildingCatalog.getConstructionTurns(prov, buildingID) > 0) return false;
        int level = BuildingCatalog.getLevel(prov, buildingID);
        if (level + 1 > bt.maxLevel) return false;
        return civ.getTechLevel() + 0.001f >= techRequirement(buildingID, level + 1);
    }

    public static int buildAllCount(Civilization civ, int buildingID) {
        if (civ == null) return 0;
        int n = 0;
        for (int i = 0; i < civ.getNumOfProvs(); ++i) {
            if (eligibleForBuildAll(civ, CFG.core.getProv(civ.getProvID(i)), buildingID)) n++;
        }
        return n;
    }

    public static long buildAllCost(Civilization civ, int buildingID) {
        if (civ == null) return 0L;
        long sum = 0L;
        for (int i = 0; i < civ.getNumOfProvs(); ++i) {
            Province prov = CFG.core.getProv(civ.getProvID(i));
            if (eligibleForBuildAll(civ, prov, buildingID)) {
                sum += BuildingCatalog.getBuildCost(prov, buildingID, BuildingCatalog.getLevel(prov, buildingID));
            }
        }
        return sum;
    }

    public static float buildAllMovement(Civilization civ, int buildingID) {
        return (float)buildAllCount(civ, buildingID) * (float)movementCost(buildingID);
    }

    /** R14.26: one click starts the next upgrade of EVERY building type in every owned province (gold permitting). */
    public static int buildAllEveryType(Civilization civ) {
        if (civ == null) return 0;
        int built = 0;
        for (int id = 0; id < BuildingCatalog.TYPE_COUNT; ++id) built += buildAll(civ, id);
        if (built > 0) {
            CFG.toastM.addM("Build All Buildings: " + built, CFG.COLOR_POSITIVE);
            notifyUiChanged(civ);
        }
        return built;
    }

    /** Starts a single turn-based construction step; charges gold & MP only on success. */
    /** R14.34/R14.37: refresh top-bar treasury/MP and province info immediately after construction.
     *  ONLY the active human player's own construction may touch the in-game HUD: AI
     *  construction during turn processing used to call updateInGameTopAll(aiCivId),
     *  which overwrote the player's top-bar treasury/MP/diplo/rank with an AI country's
     *  values and hid the civ-name label (money flashing + broken texts every turn). */
    public static void notifyUiChanged(Civilization civ) {
        if (civ == null || !civ.getIsPlayer()) return;
        try {
            if (CFG.core == null || CFG.core.getPlayer(CFG.PLAYER_TURN_ID) == null
                    || CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId() != civ.getCivId()) return;
        } catch (Throwable ignore) {
            return;
        }
        try {
            if (CFG.gameAction != null) CFG.gameAction.updateInGame_ProvinceInfo();
        } catch (Throwable ignore) {}
        try {
            if (CFG.menus != null) CFG.menus.updateInGameTopAll(civ.getCivId());
        } catch (Throwable ignore) {}
    }

    public static boolean startConstruction(Civilization civ, int provinceID, int buildingID) {
        if (civ == null || civ.civGD == null || provinceID < 0 || provinceID >= CFG.core.getProvinSize()) return false;
        Province prov = CFG.core.getProv(provinceID);
        if (prov.getCivId() != civ.getCivId() || prov.isOccupied() || prov.getWastelandLvl() >= 0 || prov.getSeaProv()) return false;
        if (!BuildingCatalog.isBuildableInProvince(prov, buildingID)) return false;
        BuildingCatalog.BuildingType bt = BuildingCatalog.get(buildingID);
        if (bt == null) return false;
        if (BuildingCatalog.getConstructionTurns(prov, buildingID) > 0) return false;
        int level = BuildingCatalog.getLevel(prov, buildingID);
        int nextLevel = level + 1;
        if (nextLevel > bt.maxLevel) return false;
        // Vanilla tech-level gate.
        if (civ.getTechLevel() + 0.001f < techRequirement(buildingID, nextLevel)) return false;
        int cost = BuildingCatalog.getBuildCost(prov, buildingID, level);
        int mpCost = movementCost(buildingID);
        if (civ.getGold() < cost || civ.getMovemPoints() < mpCost) return false;
        civ.setGold(civ.getGold() - cost);
        civ.setMovementPoints(civ.getMovemPoints() - mpCost);
        int turns = BuildingCatalog.constructionTurns(buildingID, nextLevel);
        // R14.31: Construction Speed effect (e.g. Mine/Railway/Telegraph) shortens building time.
        float speed = Math.min(0.65f, BuildingCatalog.getCivEffect(civ.getCivId(), BuildingCatalog.EFFECT_CONSTRUCTION));
        if (speed > 0.0f) {
            turns = Math.max(1, (int)Math.round((float)turns * Math.max(0.35f, 1.0f - speed)));
        }
        // R14.32: government intensity construction speed multiplier.
        float govSpeed = CFG.ideologiesMgr == null ? 1.0f : CFG.ideologiesMgr.getConstructionSpeed(civ.getCivId());
        if (govSpeed > 0.0f) {
            turns = Math.max(1, (int)Math.round((float)turns / Math.max(0.5f, Math.min(2.0f, govSpeed))));
        }
        BuildingCatalog.setConstructionTurns(prov, buildingID, Math.max(1, turns));
        ProvinceMesh.markDirty(provinceID);
        notifyUiChanged(civ);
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
            if (!BuildingCatalog.isBuildableInProvince(prov, buildingID)) continue;
            int current = BuildingCatalog.getLevel(prov, buildingID);
            // 0 = automatic next upgrade level for this province.
            int target = targetLevel <= 0
                    ? Math.min(BuildingCatalog.get(buildingID).maxLevel, current + 1)
                    : Math.min(BuildingCatalog.get(buildingID).maxLevel, Math.max(1, targetLevel));
            if (current >= target) continue;
            boolean dup = false;
            for (BuildingBuildOrder o : civ.civGD.buildingBuildOrders) {
                if (o.provinceID == provID && o.buildingID == buildingID && o.targetLevel <= target
                        && !o.status.equals(BuildingBuildOrder.STATUS_DONE)) {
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

    public static final String STATUS_TECH_LEVEL = "TECH_LEVEL";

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
            float reqTech = techRequirement(order.buildingID, nextLevel);
            if (civ.getTechLevel() + 0.001f < reqTech) {
                order.status = STATUS_TECH_LEVEL;
                order.blockReason = "TECH_" + (int)(reqTech * 100.0f);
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
        int techBlocked = 0;
        int waiting = 0;
        int constructing = 0;
        try {
            Civilization pc = CFG.core.getCiv(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId());
            if (pc.civGD != null && pc.civGD.buildingBuildOrders != null) {
                orders = pc.civGD.buildingBuildOrders.size();
                for (BuildingBuildOrder o : pc.civGD.buildingBuildOrders) {
                    if (STATUS_TECH_LEVEL.equals(o.status)) techBlocked++;
                    else if (BuildingBuildOrder.STATUS_WAITING_RESOURCES.equals(o.status)) waiting++;
                    else if (BuildingBuildOrder.STATUS_CONSTRUCTING.equals(o.status)) constructing++;
                }
            }
        } catch (Throwable ignore) {}
        return "\"buildingBrushSelectionMode\":" + selectionMode
                + ",\"buildingBrushSelectedProvinces\":" + selectedProvinceCount()
                + ",\"buildingBuildOrdersPlayer\":" + orders
                + ",\"buildingOrdersTechBlocked\":" + techBlocked
                + ",\"buildingOrdersWaitingResources\":" + waiting
                + ",\"buildingOrdersConstructing\":" + constructing;
    }
}
