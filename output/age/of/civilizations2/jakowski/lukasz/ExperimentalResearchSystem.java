package age.of.civilizations2.jakowski.lukasz;

/**
 * Unified experimental tech research (unit types + building types) and
 * configurable recruitment selection (R13.91 + R13.94).
 *
 * Save-compatible additive sidecar on {@code Save_Civ_GameData}: unlocked unit
 * and building type IDs, research progress/targets, Research-All toggle,
 * research share %, auto-recruit policy and manual selected recruit unit type.
 * Old saves deserialize safe defaults via {@code readObject}.
 *
 * Progress is economy-driven: a configurable share of the civ's research
 * spending (income * spendingResearchB) flows into unit and building projects.
 * Active roster affects battle attack/defence and recruitment cost while army
 * counts remain scalar longs (100% binary compatibility).
 */
public final class ExperimentalResearchSystem {
    public static final float DEFAULT_RESEARCH_SHARE_PERC = 30.0f;
    public static final float UNLOCK_LEAD_TECH = 0.25f;

    private ExperimentalResearchSystem() {}

    public static long costForUnitType(int typeID) {
        return 120L + (long)typeID * 40L;
    }

    public static long costForBuildingType(int typeID) {
        return 150L + (long)typeID * 45L;
    }

    /** Next locked unit type whose tech requirement is within reach. */
    public static int pickUnitTarget(Civilization civ) {
        if (civ == null || civ.civGD == null) return -1;
        float tech = Math.max(civ.getTechLevel(), TechEraPolicy.expectedTech()) + UNLOCK_LEAD_TECH;
        int[] unlocked = civ.civGD.unlockedUnitTypes;
        for (int i = 0; i < UnitCatalog.TYPE_COUNT; ++i) {
            UnitCatalog.UnitType t = UnitCatalog.get(i);
            if (t.minTech > tech) continue;
            if (!UnitCatalog.isUnlocked(unlocked, i)) return i;
        }
        return -1;
    }

    /** Next locked building type whose tech requirement is within reach. */
    public static int pickBuildingTarget(Civilization civ) {
        if (civ == null || civ.civGD == null) return -1;
        float tech = Math.max(civ.getTechLevel(), TechEraPolicy.expectedTech()) + UNLOCK_LEAD_TECH;
        int[] unlocked = civ.civGD.unlockedBuildingTypes;
        for (int i = 0; i < BuildingCatalog.TYPE_COUNT; ++i) {
            BuildingCatalog.BuildingType b = BuildingCatalog.get(i);
            if (b.minTech > tech) continue;
            if (!BuildingCatalog.isUnlocked(unlocked, i)) return i;
        }
        return -1;
    }

    public static boolean isBuildingUnlocked(Civilization civ, int id) {
        return civ != null && civ.civGD != null && BuildingCatalog.isUnlocked(civ.civGD.unlockedBuildingTypes, id);
    }

    public static boolean isUnitUnlocked(Civilization civ, int id) {
        return civ != null && civ.civGD != null && UnitCatalog.isUnlocked(civ.civGD.unlockedUnitTypes, id);
    }

    public static void setUnitResearchTarget(Civilization civ, int id) {
        if (civ == null || civ.civGD == null || id < 0 || id >= UnitCatalog.TYPE_COUNT) return;
        if (isUnitUnlocked(civ, id) || civ.civGD.experimentalResearchTarget == id) return;
        civ.civGD.experimentalResearchTarget = id;
        civ.civGD.experimentalResearchProgress = 0L;
    }

    public static void setBuildingResearchTarget(Civilization civ, int id) {
        if (civ == null || civ.civGD == null || id < 0 || id >= BuildingCatalog.TYPE_COUNT) return;
        if (isBuildingUnlocked(civ, id) || civ.civGD.buildingResearchTarget == id) return;
        civ.civGD.buildingResearchTarget = id;
        civ.civGD.buildingResearchProgress = 0L;
    }

    public static UnitCatalog.UnitType activeUnit(Civilization civ) {
        if (civ == null || civ.civGD == null) return UnitCatalog.get(0);
        int manual = civ.civGD.selectedRecruitUnitType;
        if (manual >= 0 && manual < UnitCatalog.TYPE_COUNT
                && isUnitUnlocked(civ, manual) && UnitCatalog.get(manual).minTech <= civ.getTechLevel() + 0.001f) {
            return UnitCatalog.get(manual);
        }
        UnitCatalog.UnitType t = civ.civGD.autoRecruitPolicy == 0
                ? TechEraPolicy.autoUnit(civ, 0)
                : UnitCatalog.choose(civ.civGD.unlockedUnitTypes, civ.getTechLevel(), civ.civGD.autoRecruitPolicy);
        return t != null ? t : UnitCatalog.get(0);
    }

    /** Advance unified unit + building research once per turn from economic research spending. */
    public static void updateCiv(Civilization civ) {
        if (civ == null || civ.civGD == null || civ.getNumOfProvs() <= 0) return;
        if (!civ.civGD.experimentalResearchEnabled) return;
        if (civ.getGold() < (long)age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvTechnology.MIN_MONEY_REQUIRED_TO_ENABLE_RESEARCH) return;
        float share = Math.max(0.0f, Math.min(80.0f, civ.civGD.researchSharePerc)) / 100.0f;
        float pool = CFG.gameUpdate.getResearchSpending(civ.getCivId(), civ.iBudget) * share;
        if (pool <= 0.0f) return;

        if (civ.civGD.researchAllEnabled && (civ.civGD.experimentalResearchTarget < 0
                || isUnitUnlocked(civ, civ.civGD.experimentalResearchTarget))) {
            civ.civGD.experimentalResearchTarget = pickUnitTarget(civ);
            civ.civGD.experimentalResearchProgress = 0L;
        }
        if (civ.civGD.researchAllEnabled && (civ.civGD.buildingResearchTarget < 0
                || isBuildingUnlocked(civ, civ.civGD.buildingResearchTarget))) {
            civ.civGD.buildingResearchTarget = pickBuildingTarget(civ);
            civ.civGD.buildingResearchProgress = 0L;
        }
        boolean unitActive = civ.civGD.experimentalResearchTarget >= 0;
        boolean buildingActive = civ.civGD.buildingResearchTarget >= 0;
        if (!unitActive && !buildingActive) return;
        float unitPoints = unitActive ? (buildingActive ? pool * 0.5f : pool) : 0.0f;
        float buildingPoints = buildingActive ? (unitActive ? pool * 0.5f : pool) : 0.0f;
        if (unitActive) {
            int target = civ.civGD.experimentalResearchTarget;
            civ.civGD.experimentalResearchProgress += (long)Math.ceil(unitPoints);
            long cost = costForUnitType(target);
            if (civ.civGD.experimentalResearchProgress >= cost) {
                civ.civGD.unlockedUnitTypes = UnitCatalog.unlock(civ.civGD.unlockedUnitTypes, target);
                civ.civGD.experimentalResearchProgress -= cost;
                civ.civGD.experimentalResearchTarget = civ.civGD.researchAllEnabled ? pickUnitTarget(civ) : -1;
            }
        }
        if (buildingActive) {
            int target = civ.civGD.buildingResearchTarget;
            civ.civGD.buildingResearchProgress += (long)Math.ceil(buildingPoints);
            long cost = costForBuildingType(target);
            if (civ.civGD.buildingResearchProgress >= cost) {
                civ.civGD.unlockedBuildingTypes = BuildingCatalog.unlock(civ.civGD.unlockedBuildingTypes, target);
                civ.civGD.buildingResearchProgress -= cost;
                civ.civGD.buildingResearchTarget = civ.civGD.researchAllEnabled ? pickBuildingTarget(civ) : -1;
            }
        }
    }

    public static void updateAll() {
        for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
            if (CFG.core.isAlive(i)) updateCiv(CFG.core.getCiv(i));
        }
    }

    public static float getAttackMultiplier(int civID) {
        if (civID <= 0 || civID >= CFG.core.getCivsSize()) return 1.0f;
        return 0.5f + 0.5f * activeUnit(CFG.core.getCiv(civID)).attack;
    }

    public static float getDefenseMultiplier(int civID) {
        if (civID <= 0 || civID >= CFG.core.getCivsSize()) return 1.0f;
        return 0.5f + 0.5f * activeUnit(CFG.core.getCiv(civID)).defense;
    }

    public static float getRecruitCostMultiplier(int civID) {
        if (civID <= 0 || civID >= CFG.core.getCivsSize()) return 1.0f;
        return 0.6f + 0.4f * activeUnit(CFG.core.getCiv(civID)).recruitCost;
    }

    public static String diagnosticsJson() {
        int unlockedUnits = 0;
        int unlockedBuildings = 0;
        int researchAll = 0;
        int manualRecruit = 0;
        float maxAttackMult = 1.0f;
        try {
            for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
                if (!CFG.core.isAlive(i)) continue;
                Civilization c = CFG.core.getCiv(i);
                if (c.civGD.unlockedUnitTypes != null) unlockedUnits += c.civGD.unlockedUnitTypes.length;
                if (c.civGD.unlockedBuildingTypes != null) unlockedBuildings += c.civGD.unlockedBuildingTypes.length;
                if (c.civGD.researchAllEnabled) researchAll++;
                if (c.civGD.selectedRecruitUnitType >= 0) manualRecruit++;
                maxAttackMult = Math.max(maxAttackMult, getAttackMultiplier(i));
            }
        } catch (Throwable ignore) {}
        return "\"unitCatalogSize\":" + UnitCatalog.TYPE_COUNT
                + ",\"buildingCatalogSize\":" + BuildingCatalog.TYPE_COUNT
                + ",\"unitTypesUnlockedTotal\":" + unlockedUnits
                + ",\"buildingTypesUnlockedTotal\":" + unlockedBuildings
                + ",\"civsResearchAll\":" + researchAll
                + ",\"civsManualRecruitType\":" + manualRecruit
                + ",\"maxUnitAttackMultiplier\":" + Math.round(maxAttackMult * 1000.0f) / 1000.0f;
    }
}
