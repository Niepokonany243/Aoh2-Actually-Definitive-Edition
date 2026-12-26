package age.of.civilizations2.jakowski.lukasz;

import java.util.List;

/**
 * R14.20: year-gap priced building-level research with an animated progress bar.
 *
 * Building research no longer uses "research points" or multiple research slots.
 * One project is researched at a time. Every building type/level has a global
 * invention year; its research PRICE (work required) grows with how far in the
 * future that invention year is from the current game year. Economy and research
 * spending pay that price over real turns, shown by an animated native progress
 * bar. Auto-research is ON by default and deterministically picks the cheapest
 * next project. Existing tech level seeds the starting researched levels.
 */
public final class BuildingResearchSystem {
    public static final int MAX_CONCURRENT = 1;
    public static final float ECONOMY_PROGRESS_SHARE = 0.05f;
    /** Global invention year for era 0..4 (before common era ... modern). */
    public static final int[] INVENTION_BASE_YEARS = {-1000, 500, 1400, 1800, 1980};
    public static final int YEAR_STEP_PER_TYPE = 20;
    public static final int YEAR_STEP_PER_LEVEL = 45;
    public static final long PRICE_BASE = 40L;
    public static final long PRICE_PER_YEAR_AWAY = 2L;
    public static final long PRICE_PER_LEVEL = 50L;

    private BuildingResearchSystem() {}

    /** The year this building type/level would be invented globally. */
    public static int inventionYear(int buildingID, int level) {
        BuildingCatalog.BuildingType bt = BuildingCatalog.get(buildingID);
        if (bt == null) return Integer.MAX_VALUE;
        int era = Math.max(0, Math.min(INVENTION_BASE_YEARS.length - 1, bt.era));
        return INVENTION_BASE_YEARS[era]
                + (buildingID % 10) * YEAR_STEP_PER_TYPE
                + (Math.max(1, level) - 1) * YEAR_STEP_PER_LEVEL;
    }

    /** How many years ahead of the current year this invention is (0 = already invented). */
    public static int yearsAway(int buildingID, int level) {
        return Math.max(0, inventionYear(buildingID, level) - GameCalendar.currYear);
    }

    /** Research price (work units) driven by the year gap to global invention. */
    public static long researchPrice(int buildingID, int level) {
        if (BuildingCatalog.get(buildingID) == null) return Long.MAX_VALUE;
        return PRICE_BASE + (long)yearsAway(buildingID, level) * PRICE_PER_YEAR_AWAY
                + (long)buildingID * 4L + (long)Math.max(1, level) * PRICE_PER_LEVEL;
    }

    /** Legacy single-arg compatibility (level 1). */
    public static long costProgress(int buildingID) {
        return researchPrice(buildingID, 1);
    }

    public static long costProgress(int buildingID, int level) {
        return researchPrice(buildingID, level);
    }

    /** Seed already-researched levels from existing tech level and built buildings. */
    public static int seedFromTechLevel(Civilization civ) {
        if (civ == null || civ.civGD == null) return 0;
        if (civ.civGD.unlockedBuildingLevels == null
                || civ.civGD.unlockedBuildingLevels.length < BuildingCatalog.TYPE_COUNT) {
            civ.civGD.unlockedBuildingLevels = new int[BuildingCatalog.TYPE_COUNT];
        }
        if (civ.civGD.activeBuildingResearch == null) civ.civGD.activeBuildingResearch = new int[MAX_CONCURRENT];
        if (civ.civGD.activeBuildingResearchLevel == null) civ.civGD.activeBuildingResearchLevel = new int[MAX_CONCURRENT];
        if (civ.civGD.activeBuildingResearchProgress == null) civ.civGD.activeBuildingResearchProgress = new long[MAX_CONCURRENT];
        // Legacy multi-slot saves: keep only the first active project.
        if (civ.civGD.activeBuildingResearch.length > MAX_CONCURRENT) {
            int[] ids = new int[MAX_CONCURRENT];
            int[] lvls = new int[MAX_CONCURRENT];
            long[] prog = new long[MAX_CONCURRENT];
            System.arraycopy(civ.civGD.activeBuildingResearch, 0, ids, 0, MAX_CONCURRENT);
            System.arraycopy(civ.civGD.activeBuildingResearchLevel, 0, lvls, 0, MAX_CONCURRENT);
            System.arraycopy(civ.civGD.activeBuildingResearchProgress, 0, prog, 0, MAX_CONCURRENT);
            civ.civGD.activeBuildingResearch = ids;
            civ.civGD.activeBuildingResearchLevel = lvls;
            civ.civGD.activeBuildingResearchProgress = prog;
        }
        for (int s = 0; s < MAX_CONCURRENT; ++s) {
            if (s >= civ.civGD.activeBuildingResearchLevel.length || civ.civGD.activeBuildingResearchLevel[s] <= 0) {
                civ.civGD.activeBuildingResearch[s] = -1;
                if (s < civ.civGD.activeBuildingResearchLevel.length) civ.civGD.activeBuildingResearchLevel[s] = 0;
                if (s < civ.civGD.activeBuildingResearchProgress.length) civ.civGD.activeBuildingResearchProgress[s] = 0L;
            }
        }
        // Existing tech level grants level 1 of legacy types already known;
        // built levels are preserved as researched.
        int techBonus = 1 + Math.max(0, civ.getTechLevelINT()) / 100;
        for (int id = 0; id < BuildingCatalog.TYPE_COUNT; ++id) {
            if (id < BuildingCatalog.LEGACY_COUNT && BuildingCatalog.isUnlocked(civ.civGD.unlockedBuildingTypes, id)) {
                civ.civGD.unlockedBuildingLevels[id] = Math.max(1, civ.civGD.unlockedBuildingLevels[id]);
            }
            if (civ.getTechLevel() >= BuildingCatalog.get(id).era * 0.55f && techBonus >= 1) {
                civ.civGD.unlockedBuildingLevels[id] = Math.max(civ.civGD.unlockedBuildingLevels[id], 1);
            }
        }
        for (int p = 0; p < civ.getNumOfProvs(); ++p) {
            Province prov = CFG.core.getProv(civ.getProvID(p));
            for (int id = 0; id < BuildingCatalog.TYPE_COUNT; ++id) {
                int lvl = BuildingCatalog.getLevel(prov, id);
                if (lvl > civ.civGD.unlockedBuildingLevels[id]) {
                    civ.civGD.unlockedBuildingLevels[id] = lvl;
                }
            }
        }
        civ.civGD.buildingResearchSeeded = true;
        return techBonus;
    }

    public static int unlockedLevel(Civilization civ, int id) {
        if (civ == null || civ.civGD == null || id < 0 || id >= BuildingCatalog.TYPE_COUNT) return 0;
        int[] levels = civ.civGD.unlockedBuildingLevels;
        return levels != null && id < levels.length ? Math.max(0, levels[id]) : 0;
    }

    public static boolean isLevelUnlocked(Civilization civ, int id, int level) {
        return level >= 0 && level <= unlockedLevel(civ, id);
    }

    public static int nextLevel(Civilization civ, int id) {
        BuildingCatalog.BuildingType bt = BuildingCatalog.get(id);
        if (bt == null) return -1;
        int next = unlockedLevel(civ, id) + 1;
        return next <= bt.maxLevel ? next : -1;
    }

    public static boolean isUnlocked(Civilization civ, int id) {
        return isLevelUnlocked(civ, id, 1);
    }

    /** Active single research project id, or -1. */
    public static int activeResearchID(Civilization civ) {
        if (civ == null || civ.civGD == null || civ.civGD.activeBuildingResearch == null) return -1;
        return civ.civGD.activeBuildingResearch[0];
    }

    public static int activeResearchLevel(Civilization civ) {
        if (civ == null || civ.civGD == null || civ.civGD.activeBuildingResearchLevel == null) return 0;
        return civ.civGD.activeBuildingResearchLevel[0];
    }

    public static long activeResearchProgress(Civilization civ) {
        if (civ == null || civ.civGD == null || civ.civGD.activeBuildingResearchProgress == null) return 0L;
        return civ.civGD.activeBuildingResearchProgress[0];
    }

    public static boolean isResearching(Civilization civ, int id) {
        return activeResearchID(civ) == id;
    }

    public static boolean isResearching(Civilization civ, int id, int level) {
        return activeResearchID(civ) == id && activeResearchLevel(civ) == level;
    }

    public static int progressSlot(Civilization civ, int id, int level) {
        return isResearching(civ, id, level) ? 0 : -1;
    }

    /** Starts research of the next locked level (no points, no tech gate). */
    public static boolean startResearch(Civilization civ, int id, int level) {
        if (civ == null || civ.civGD == null) return false;
        BuildingCatalog.BuildingType bt = BuildingCatalog.get(id);
        if (bt == null || level < 1 || level > bt.maxLevel) return false;
        if (level != unlockedLevel(civ, id) + 1) return false;
        if (activeResearchID(civ) >= 0) return false;
        if (civ.civGD.activeBuildingResearch.length == 0) return false;
        civ.civGD.activeBuildingResearch[0] = id;
        civ.civGD.activeBuildingResearchLevel[0] = level;
        civ.civGD.activeBuildingResearchProgress[0] = 0L;
        return true;
    }

    public static boolean startResearch(Civilization civ, int id) {
        return startResearch(civ, id, nextLevel(civ, id));
    }

    /** Cancels the active project; progress is lost (no points to refund). */
    public static boolean cancelResearch(Civilization civ) {
        if (civ == null || civ.civGD == null || activeResearchID(civ) < 0) return false;
        civ.civGD.activeBuildingResearch[0] = -1;
        civ.civGD.activeBuildingResearchLevel[0] = 0;
        civ.civGD.activeBuildingResearchProgress[0] = 0L;
        return true;
    }

    /** Deterministic cheapest-first auto-picker: closest invention year, then id, then level. */
    public static int autoPickNext(Civilization civ) {
        if (civ == null || civ.civGD == null) return -1;
        int bestId = -1;
        int bestLevel = 0;
        long bestPrice = Long.MAX_VALUE;
        for (int id = 0; id < BuildingCatalog.TYPE_COUNT; ++id) {
            int level = nextLevel(civ, id);
            if (level < 0) continue;
            long price = researchPrice(id, level);
            if (price < bestPrice || (price == bestPrice && id < bestId)) {
                bestPrice = price;
                bestId = id;
                bestLevel = level;
            }
        }
        return bestId < 0 ? -1 : bestId * 8 + bestLevel;
    }

    /** Starts the cheapest next project if auto-research is enabled and none active. */
    public static int autoResearch(Civilization civ) {
        if (civ == null || civ.civGD == null || !civ.civGD.autoBuildingResearch) return 0;
        if (activeResearchID(civ) >= 0) return 0;
        int pick = autoPickNext(civ);
        if (pick < 0) return 0;
        return startResearch(civ, pick / 8, pick % 8) ? 1 : 0;
    }

    /** Economy-driven progress on the active project; returns unlocked count. */
    public static int updateCiv(Civilization civ) {
        if (civ == null || civ.civGD == null || civ.getNumOfProvs() <= 0) return 0;
        if (!civ.civGD.buildingResearchSeeded) seedFromTechLevel(civ);
        if (civ.civGD.autoBuildingResearch) autoResearch(civ);
        if (civ.getGold() < (long)age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvTechnology.MIN_MONEY_REQUIRED_TO_ENABLE_RESEARCH) return 0;
        float pool = CFG.gameUpdate.getResearchSpending(civ.getCivId(), civ.iBudget) * ECONOMY_PROGRESS_SHARE;
        int id = activeResearchID(civ);
        if (pool <= 0.0f || id < 0) return 0;
        int level = activeResearchLevel(civ);
        civ.civGD.activeBuildingResearchProgress[0] += (long)Math.max(1.0f, pool);
        if (civ.civGD.activeBuildingResearchProgress[0] >= researchPrice(id, level)) {
            civ.civGD.unlockedBuildingLevels[id] = Math.max(civ.civGD.unlockedBuildingLevels[id], level);
            civ.civGD.unlockedBuildingTypes = BuildingCatalog.unlock(civ.civGD.unlockedBuildingTypes, id);
            civ.civGD.activeBuildingResearch[0] = -1;
            civ.civGD.activeBuildingResearchLevel[0] = 0;
            civ.civGD.activeBuildingResearchProgress[0] = 0L;
            autoResearch(civ);
            return 1;
        }
        return 0;
    }

    public static void updateAll() {
        BuildingBrush.tickAllConstruction();
        for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
            if (!CFG.core.isAlive(i)) continue;
            Civilization c = CFG.core.getCiv(i);
            updateCiv(c);
            autoResearch(c);
        }
        for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
            if (CFG.core.isAlive(i)) BuildingBrush.processOrders(CFG.core.getCiv(i));
        }
    }

    public static int upgradeTo(Civilization civ, int fromID) {
        BuildingCatalog.BuildingType from = BuildingCatalog.get(fromID);
        return from != null && isUnlocked(civ, fromID) ? from.upgradesTo : -1;
    }

    public static boolean canUpgrade(Province prov, Civilization civ, int fromID) {
        int toID = upgradeTo(civ, fromID);
        return toID >= 0 && prov != null && isUnlocked(civ, toID) && BuildingCatalog.getLevel(prov, fromID) > 0;
    }

    public static boolean upgrade(Province prov, Civilization civ, int fromID) {
        if (!canUpgrade(prov, civ, fromID)) return false;
        int toID = upgradeTo(civ, fromID);
        int lvl = BuildingCatalog.getLevel(prov, fromID);
        BuildingCatalog.setLevel(prov, fromID, 0);
        BuildingCatalog.setLevel(prov, toID, Math.min(BuildingCatalog.get(toID).maxLevel, lvl + 1));
        return true;
    }

    public static String diagnosticsJson() {
        int unlockedLevels = 0;
        int active = 0;
        int seeded = 0;
        int autoOn = 0;
        int queuedOrders = 0;
        try {
            for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
                if (!CFG.core.isAlive(i)) continue;
                Civilization c = CFG.core.getCiv(i);
                if (c.civGD == null) continue;
                if (c.civGD.unlockedBuildingLevels != null) {
                    for (int k = 0; k < c.civGD.unlockedBuildingLevels.length; ++k) unlockedLevels += Math.max(0, c.civGD.unlockedBuildingLevels[k]);
                }
                if (activeResearchID(c) >= 0) active++;
                if (c.civGD.buildingResearchSeeded) seeded++;
                if (c.civGD.autoBuildingResearch) autoOn++;
                if (c.civGD.buildingBuildOrders != null) queuedOrders += c.civGD.buildingBuildOrders.size();
            }
        } catch (Throwable ignore) {}
        return "\"buildingTypesTotal\":" + BuildingCatalog.TYPE_COUNT
                + ",\"buildingUnlockedLevelsTotal\":" + unlockedLevels
                + ",\"activeBuildingResearchSlots\":" + active
                + ",\"buildingResearchSeededCivs\":" + seeded
                + ",\"autoBuildingResearchCivs\":" + autoOn
                + ",\"buildingBuildOrdersQueued\":" + queuedOrders
                + ",\"researchPriceModel\":\"YEAR_GAP\"";
    }
}
