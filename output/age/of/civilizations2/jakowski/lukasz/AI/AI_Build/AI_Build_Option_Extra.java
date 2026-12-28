package age.of.civilizations2.jakowski.lukasz.AI.AI_Build;

import age.of.civilizations2.jakowski.lukasz.BuildingBrush;
import age.of.civilizations2.jakowski.lukasz.BuildingCatalog;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Civilization;
import age.of.civilizations2.jakowski.lukasz.Province;

/**
 * R14.35: generic AI_Build_Option for any catalog building type (id 0..49),
 * used by the peace-time AI building list so additional types compete with
 * vanilla ones through the same option mechanism.
 */
public class AI_Build_Option_Extra extends AI_Build_Option {
    private final int buildingID;
    private int cachedCivID = -1;
    private int cachedTurn = -1;
    private float cachedScore = 0.0f;
    private long budgetCap = -1L;

    public AI_Build_Option_Extra(int buildingID) {
        this.buildingID = buildingID;
    }

    public int getBuildingID() {
        return this.buildingID;
    }

    /** >= 0: explicit spend cap (peace phase, ignores reserve); -1: use normal reserve-based money. */
    public void setBudgetCap(long cap) {
        this.budgetCap = cap;
    }

    public void invalidateScore() {
        this.cachedCivID = -1;
        this.cachedTurn = -1;
        this.cachedScore = 0.0f;
    }

    @Override
    public float getScore(int nCivID) {
        if (this.cachedCivID == nCivID && this.cachedTurn == age.of.civilizations2.jakowski.lukasz.GameCalendar.TURNID) {
            return this.cachedScore;
        }
        float out = 0.0f;
        try {
            Civilization civ = CFG.core.getCiv(nCivID);
            BuildingCatalog.BuildingType bt = BuildingCatalog.get(this.buildingID);
            if (civ != null && civ.civGD != null && bt != null && civ.getNumOfProvs() > 0) {
                boolean anyBuiltOrStarted = false;
                int builtLevels = 0;
                boolean hasNew = false;
                boolean hasUpgrade = false;
                int provs = Math.max(1, civ.getNumOfProvs());
                float tech = civ.getTechLevel();
                // R14.35 hot path: value depends only on type + war state (not province).
                boolean atWar = civ.isAtWarC() || (civ.civGD.civPlans != null && civ.civGD.civPlans.isPreparingForTheWar());
                float val = bt.effectPerLevel * BuildingCatalog.aiEffectWeight(bt.effect, atWar);
                if (bt.effect2 >= 0 && bt.effect2PerLevel > 0.0f) {
                    val += bt.effect2PerLevel * BuildingCatalog.aiEffectWeight(bt.effect2, atWar);
                }
                if (val > 0.0f) {
                    for (int i = 0; i < civ.getNumOfProvs(); ++i) {
                        Province prov = CFG.core.getProv(civ.getProvID(i));
                        if (prov == null || prov.getSeaProv() || prov.isOccupied() || prov.getWastelandLvl() >= 0) continue;
                        if (prov.getCivId() != nCivID) continue;
                        int lvl = BuildingCatalog.getLevel(prov, this.buildingID);
                        int turns = BuildingCatalog.getConstructionTurns(prov, this.buildingID);
                        builtLevels += lvl;
                        if (lvl > 0 || turns > 0) anyBuiltOrStarted = true;
                        if (!BuildingCatalog.isBuildableInProvince(prov, this.buildingID)) continue;
                        if (lvl >= bt.maxLevel || turns > 0) continue;
                        if (tech + 0.001f < BuildingBrush.techRequirement(this.buildingID, lvl + 1)) continue;
                        if (lvl == 0) hasNew = true;
                        else hasUpgrade = true;
                    }
                }
                float bestNew = hasNew ? val : 0.0f;
                float bestUpgrade = hasUpgrade ? val : 0.0f;
                if (anyBuiltOrStarted) {
                    float bestVal = Math.max(bestNew, bestUpgrade);
                    if (bestVal > 0.0f) {
                        float coverage = 1.0f - Math.min(0.85f,
                                (float)builtLevels / (float)Math.max(1, bt.maxLevel * provs));
                        out = bestVal * 2.0f * Math.max(0.15f, coverage);
                    }
                } else if (bestNew > 0.0f) {
                    // Breadth first: a type this AI has never built/started outranks
                    // classic options (max ~1.13) so every unlocked type is established.
                    out = Math.max(1.35f, bestNew * 8.0f);
                }
            }
        } catch (Throwable t) {
            out = 0.0f;
        }
        this.cachedCivID = nCivID;
        this.cachedTurn = age.of.civilizations2.jakowski.lukasz.GameCalendar.TURNID;
        this.cachedScore = out;
        return out;
    }

    @Override
    public AI_Build getData(int nCivID) {
        long money = this.budgetCap >= 0L
                ? Math.min(Math.max(0L, CFG.core.getCiv(nCivID).getGold()), this.budgetCap)
                : this.getMoney(nCivID);
        return new AI_Build_Extra(nCivID, money, this.buildingID, this.budgetCap);
    }
}
