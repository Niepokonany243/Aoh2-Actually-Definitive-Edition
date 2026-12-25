package age.of.civilizations2.jakowski.lukasz;

/**
 * Experimental unit-type research + configurable auto-recruit policy (R13.91).
 *
 * Save-compatible additive sidecar on {@code Save_Civ_GameData}: unlocked unit
 * type IDs, research progress/target, auto-recruit toggle and policy (0..3).
 * Old saves deserialize with empty unlocked set (legacy type 0 only) and
 * experimental research enabled, so AI progressively unlocks new types.
 *
 * Progress is economy-driven: a fixed share of the civ's research spending
 * (income * spendingResearchB) flows into the current unit-type project.
 * Active roster affects battle attack/defence and recruitment cost; army counts
 * remain scalar longs so all 42 existing army call sites are untouched.
 */
public final class ExperimentalResearchSystem {
    public static final float RESEARCH_SHARE = 0.30f;
    public static final float UNLOCK_LEAD_TECH = 0.25f;

    private ExperimentalResearchSystem() {}

    public static long costForType(int typeID) {
        return 120L + (long)typeID * 40L;
    }

    /** Next locked unit type whose tech requirement is within reach. */
    public static int pickTarget(Civilization civ) {
        if (civ == null || civ.civGD == null) return -1;
        float tech = civ.getTechLevel() + UNLOCK_LEAD_TECH;
        int[] unlocked = civ.civGD.unlockedUnitTypes;
        for (int i = 0; i < UnitCatalog.TYPE_COUNT; ++i) {
            UnitCatalog.UnitType t = UnitCatalog.get(i);
            if (t.minTech > tech) continue;
            if (!UnitCatalog.isUnlocked(unlocked, i)) return i;
        }
        return -1;
    }

    public static UnitCatalog.UnitType activeUnit(Civilization civ) {
        if (civ == null || civ.civGD == null) return UnitCatalog.get(0);
        int policy = civ.civGD.autoRecruitPolicy;
        UnitCatalog.UnitType t = UnitCatalog.choose(civ.civGD.unlockedUnitTypes, civ.getTechLevel(), policy);
        return t != null ? t : UnitCatalog.get(0);
    }

    /** Advance experimental research once per turn from economic research spending. */
    public static void updateCiv(Civilization civ) {
        if (civ == null || civ.civGD == null || civ.getNumOfProvs() <= 0) return;
        if (!civ.civGD.experimentalResearchEnabled) return;
        if (civ.getGold() < (long)age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvTechnology.MIN_MONEY_REQUIRED_TO_ENABLE_RESEARCH) return;
        int target = civ.civGD.experimentalResearchTarget;
        if (target < 0 || UnitCatalog.isUnlocked(civ.civGD.unlockedUnitTypes, target)) {
            target = pickTarget(civ);
            civ.civGD.experimentalResearchTarget = target;
            civ.civGD.experimentalResearchProgress = 0L;
        }
        if (target < 0) return;
        float researchPoints = CFG.gameUpdate.getResearchSpending(civ.getCivId(), civ.iBudget) * RESEARCH_SHARE;
        if (researchPoints <= 0.0f) return;
        civ.civGD.experimentalResearchProgress += (long)Math.ceil(researchPoints);
        long cost = costForType(target);
        if (civ.civGD.experimentalResearchProgress >= cost) {
            civ.civGD.unlockedUnitTypes = UnitCatalog.unlock(civ.civGD.unlockedUnitTypes, target);
            civ.civGD.experimentalResearchProgress -= cost;
            civ.civGD.experimentalResearchTarget = pickTarget(civ);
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
        int unlockedTotal = 0;
        int withExperimental = 0;
        int policyActive = 0;
        float maxAttackMult = 1.0f;
        try {
            for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
                if (!CFG.core.isAlive(i)) continue;
                Civilization c = CFG.core.getCiv(i);
                if (c.civGD.unlockedUnitTypes != null) unlockedTotal += c.civGD.unlockedUnitTypes.length;
                if (c.civGD.experimentalResearchEnabled) withExperimental++;
                if (c.civGD.autoRecruitEnabled) policyActive++;
                maxAttackMult = Math.max(maxAttackMult, getAttackMultiplier(i));
            }
        } catch (Throwable ignore) {}
        return "\"unitCatalogSize\":" + UnitCatalog.TYPE_COUNT
                + ",\"unitTypesUnlockedTotal\":" + unlockedTotal
                + ",\"civsExperimentalResearch\":" + withExperimental
                + ",\"civsAutoRecruitPolicy\":" + policyActive
                + ",\"maxUnitAttackMultiplier\":" + Math.round(maxAttackMult * 1000.0f) / 1000.0f;
    }
}
