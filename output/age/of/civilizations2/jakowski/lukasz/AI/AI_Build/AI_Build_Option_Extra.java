package age.of.civilizations2.jakowski.lukasz.AI.AI_Build;

import age.of.civilizations2.jakowski.lukasz.BuildingBrush;
import age.of.civilizations2.jakowski.lukasz.BuildingCatalog;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Civilization;
import age.of.civilizations2.jakowski.lukasz.Province;

/**
 * R14.34: vanilla AI_Build_Option entry for an additional building type
 * (id 10..49) so the classic option list (Farm/Workshop/Market/.../Invest)
 * picks and constructs the additional types too.
 */
public class AI_Build_Option_Extra extends AI_Build_Option {
    private final int buildingID;
    private int cachedCivID = -1;
    private int cachedTurn = -1;
    private float cachedScore = 0.0f;

    public AI_Build_Option_Extra(int buildingID) {
        this.buildingID = buildingID;
    }

    public int getBuildingID() {
        return this.buildingID;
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
            if (civ != null && civ.civGD != null && bt != null) {
                long money = this.getMoney(nCivID);
                if (money > 0L && civ.getMovemPoints() >= BuildingBrush.movementCost(this.buildingID)) {
                    float bestNew = 0.0f;
                    float bestUpgrade = 0.0f;
                    int builtLevels = 0;
                    int provs = Math.max(1, civ.getNumOfProvs());
                    for (int i = 0; i < civ.getNumOfProvs(); ++i) {
                        Province prov = CFG.core.getProv(civ.getProvID(i));
                        if (prov == null || prov.getSeaProv() || prov.isOccupied() || prov.getWastelandLvl() >= 0) continue;
                        int lvl = BuildingCatalog.getLevel(prov, this.buildingID);
                        builtLevels += lvl;
                        if (!BuildingCatalog.isBuildableInProvince(prov, this.buildingID)) continue;
                        if (lvl >= bt.maxLevel) continue;
                        if (BuildingCatalog.getConstructionTurns(prov, this.buildingID) > 0) continue;
                        if (civ.getTechLevel() + 0.001f < BuildingBrush.techRequirement(this.buildingID, lvl + 1)) continue;
                        int cost = BuildingCatalog.getBuildCost(prov, this.buildingID, lvl);
                        if (cost <= 0 || cost > money || civ.getGold() < cost) continue;
                        float val = BuildingCatalog.aiBuildingScore(civ, prov, this.buildingID);
                        if (val <= 0.0f) continue;
                        if (lvl == 0) {
                            if (val > bestNew) bestNew = val;
                        } else {
                            if (val > bestUpgrade) bestUpgrade = val;
                        }
                    }
                    if (bestNew > 0.0f) {
                        // Breadth first: any not-yet-built type outranks vanilla options
                        // (max ~1.13) so the AI establishes every unlocked type before upgrades.
                        out = Math.max(1.25f, bestNew * 8.0f);
                    } else if (bestUpgrade > 0.0f) {
                        // Upgrades compete at the same scale as classic AI_Build_Option scores.
                        float coverage = 1.0f - Math.min(0.85f,
                                (float)builtLevels / (float)Math.max(1, bt.maxLevel * provs));
                        out = bestUpgrade * 2.0f * Math.max(0.15f, coverage);
                    }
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
        return new AI_Build_Extra(nCivID, this.getMoney(nCivID), this.buildingID);
    }
}
