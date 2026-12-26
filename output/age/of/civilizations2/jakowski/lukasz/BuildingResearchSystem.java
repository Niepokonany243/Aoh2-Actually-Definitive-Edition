package age.of.civilizations2.jakowski.lukasz;

/**
 * Building research points + multi-project unlocks + era upgrade chains (R13.96).
 *
 * Mirrors the existing TechPoints skill mechanic: one building research point is
 * earned alongside each technology level completion (bonus from POINTS_RESEARCH
 * skill), and points are spent to run up to 4 concurrent building research
 * projects. Economy research spending also adds passive progress so research is
 * balanced and driven by the same economy as tech levels.
 *
 * Save-compatible additive sidecar on Save_Civ_GameData
 * (unlockedBuildingTypes, activeBuildingResearch[4], activeBuildingResearchProgress[4])
 * and one additive counter on TechPoints; serialVersionUID values unchanged.
 */
public final class BuildingResearchSystem {
    public static final int MAX_CONCURRENT = 4;
    public static final float TECH_UNLOCK_LEAD = 0.25f;
    public static final float ECONOMY_PROGRESS_SHARE = 0.05f;

    private BuildingResearchSystem() {}

    public static int costPoints(int buildingID) {
        return 1 + buildingID / 10;
    }

    public static long costProgress(int buildingID) {
        return 100L + (long)buildingID * 30L;
    }

    public static boolean isUnlocked(Civilization civ, int id) {
        return civ != null && civ.civGD != null
                && BuildingCatalog.isUnlocked(civ.civGD.unlockedBuildingTypes, id);
    }

    public static int availablePoints(Civilization civ) {
        return civ == null || civ.civGD == null || civ.civGD.techPoints == null
                ? 0 : Math.max(0, civ.civGD.techPoints.buildingResearchPoints);
    }

    public static boolean isResearching(Civilization civ, int id) {
        if (civ == null || civ.civGD == null) return false;
        for (int i = 0; i < MAX_CONCURRENT; ++i) {
            if (civ.civGD.activeBuildingResearch[i] == id) return true;
        }
        return false;
    }

    public static int progressSlot(Civilization civ, int id) {
        if (civ == null || civ.civGD == null) return -1;
        for (int i = 0; i < MAX_CONCURRENT; ++i) {
            if (civ.civGD.activeBuildingResearch[i] == id) return i;
        }
        return -1;
    }

    /** Start a new research project by spending building research points. */
    public static boolean startResearch(Civilization civ, int id) {
        if (civ == null || civ.civGD == null) return false;
        BuildingCatalog.BuildingType b = BuildingCatalog.get(id);
        if (b == null || isUnlocked(civ, id) || isResearching(civ, id)) return false;
        if (b.minTech > civ.getTechLevel() + TECH_UNLOCK_LEAD) return false;
        int points = costPoints(id);
        if (availablePoints(civ) < points) return false;
        int slot = -1;
        for (int i = 0; i < MAX_CONCURRENT; ++i) {
            if (civ.civGD.activeBuildingResearch[i] < 0) { slot = i; break; }
        }
        if (slot < 0) return false;
        civ.civGD.techPoints.buildingResearchPoints -= points;
        civ.civGD.activeBuildingResearch[slot] = id;
        civ.civGD.activeBuildingResearchProgress[slot] = 0L;
        return true;
    }

    /** Passive economy-driven progress on all active projects; returns unlocked count. */
    public static int updateCiv(Civilization civ) {
        if (civ == null || civ.civGD == null || civ.getNumOfProvs() <= 0) return 0;
        if (civ.getGold() < (long)age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvTechnology.MIN_MONEY_REQUIRED_TO_ENABLE_RESEARCH) return 0;
        float pool = CFG.gameUpdate.getResearchSpending(civ.getCivId(), civ.iBudget) * ECONOMY_PROGRESS_SHARE;
        if (pool <= 0.0f) return 0;
        int active = 0;
        for (int i = 0; i < MAX_CONCURRENT; ++i) if (civ.civGD.activeBuildingResearch[i] >= 0) active++;
        if (active == 0) return 0;
        long share = (long)Math.ceil(pool / active);
        int unlocked = 0;
        for (int i = 0; i < MAX_CONCURRENT; ++i) {
            int id = civ.civGD.activeBuildingResearch[i];
            if (id < 0) continue;
            civ.civGD.activeBuildingResearchProgress[i] += share;
            if (civ.civGD.activeBuildingResearchProgress[i] >= costProgress(id)) {
                civ.civGD.unlockedBuildingTypes = BuildingCatalog.unlock(civ.civGD.unlockedBuildingTypes, id);
                civ.civGD.activeBuildingResearch[i] = -1;
                civ.civGD.activeBuildingResearchProgress[i] = 0L;
                unlocked++;
            }
        }
        return unlocked;
    }

    public static void updateAll() {
        for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
            if (CFG.core.isAlive(i)) updateCiv(CFG.core.getCiv(i));
            autoSpendAI(CFG.core.getCiv(i));
        }
    }

    /** AI spends its building research points on the cheapest feasible locked building. */
    public static void autoSpendAI(Civilization civ) {
        if (civ == null || civ.civGD == null || civ.getIsPlayer()) return;
        int guard = 0;
        while (availablePoints(civ) >= 1 && guard++ < 4) {
            int chosen = -1;
            for (int id = BuildingCatalog.LEGACY_COUNT; id < BuildingCatalog.TYPE_COUNT; ++id) {
                if (isUnlocked(civ, id) || isResearching(civ, id)) continue;
                if (BuildingCatalog.get(id).minTech > civ.getTechLevel() + TECH_UNLOCK_LEAD) continue;
                if (availablePoints(civ) < costPoints(id)) continue;
                chosen = id;
                break;
            }
            if (chosen < 0 || !startResearch(civ, chosen)) break;
        }
    }

    public static int upgradeTo(Civilization civ, int fromID) {
        BuildingCatalog.BuildingType from = BuildingCatalog.get(fromID);
        return from != null && isUnlocked(civ, fromID) ? from.upgradesTo : -1;
    }

    public static boolean canUpgrade(Province prov, Civilization civ, int fromID) {
        int toID = upgradeTo(civ, fromID);
        if (toID < 0 || prov == null || !isUnlocked(civ, toID)) return false;
        BuildingCatalog.BuildingType to = BuildingCatalog.get(toID);
        return to.minTech <= civ.getTechLevel() + 0.001f && BuildingCatalog.getLevel(prov, fromID) > 0;
    }

    /** Replaces an older building with its modern alternative, preserving invested levels. */
    public static boolean upgrade(Province prov, Civilization civ, int fromID) {
        if (!canUpgrade(prov, civ, fromID)) return false;
        int toID = upgradeTo(civ, fromID);
        int lvl = BuildingCatalog.getLevel(prov, fromID);
        BuildingCatalog.setLevel(prov, fromID, 0);
        BuildingCatalog.setLevel(prov, toID, Math.min(BuildingCatalog.get(toID).maxLevel, lvl + 1));
        return true;
    }

    public static String diagnosticsJson() {
        int unlocked = 0;
        int researching = 0;
        try {
            for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
                if (!CFG.core.isAlive(i)) continue;
                Civilization c = CFG.core.getCiv(i);
                if (c.civGD.unlockedBuildingTypes != null) unlocked += c.civGD.unlockedBuildingTypes.length;
                for (int s = 0; s < MAX_CONCURRENT; ++s) if (c.civGD.activeBuildingResearch[s] >= 0) researching++;
            }
        } catch (Throwable ignore) {}
        return "\"buildingTypesTotal\":" + BuildingCatalog.TYPE_COUNT
                + ",\"buildingUnlockedTotal\":" + unlocked
                + ",\"activeBuildingResearchSlots\":" + researching;
    }
}
