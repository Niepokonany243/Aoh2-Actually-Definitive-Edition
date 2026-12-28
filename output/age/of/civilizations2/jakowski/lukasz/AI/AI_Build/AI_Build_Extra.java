package age.of.civilizations2.jakowski.lukasz.AI.AI_Build;

import age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle;
import age.of.civilizations2.jakowski.lukasz.BuildingBrush;
import age.of.civilizations2.jakowski.lukasz.BuildingCatalog;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Civilization;
import age.of.civilizations2.jakowski.lukasz.Province;
import java.util.ArrayList;

/**
 * R14.35: vanilla-style AI_Build for any catalog building type (0..49).
 * Selected through AI_Build_Option_Extra; uses turn-based BuildingBrush
 * construction. When budgetCap >= 0 the builder spends only from that cap
 * (peace phase, same 50% gold rule as the old billionaireBuilding loop).
 */
public class AI_Build_Extra extends AI_Build {
    private final int buildingID;
    private final long budgetCap;
    private final ArrayList<Integer> lProvinces = new ArrayList<Integer>();

    public AI_Build_Extra(int nCivID, long nMoney, int buildingID) {
        this(nCivID, nMoney, buildingID, -1L);
    }

    public AI_Build_Extra(int nCivID, long nMoney, int buildingID, long budgetCap) {
        super(nCivID, nMoney);
        this.buildingID = buildingID;
        this.budgetCap = budgetCap;
        Civilization civ = CFG.core.getCiv(nCivID);
        BuildingCatalog.BuildingType bt = BuildingCatalog.get(buildingID);
        if (civ == null || civ.civGD == null || bt == null) return;
        for (int i = 0; i < civ.getNumOfProvs(); ++i) {
            int pid = civ.getProvID(i);
            Province prov = CFG.core.getProv(pid);
            if (prov == null || prov.getCivId() != nCivID || prov.getSeaProv() || prov.isOccupied() || prov.getWastelandLvl() >= 0) continue;
            if (!BuildingCatalog.isBuildableInProvince(prov, buildingID)) continue;
            int lvl = BuildingCatalog.getLevel(prov, buildingID);
            if (lvl >= bt.maxLevel) continue;
            if (BuildingCatalog.getConstructionTurns(prov, buildingID) > 0) continue;
            if (civ.getTechLevel() + 0.001f < BuildingBrush.techRequirement(buildingID, lvl + 1)) continue;
            this.lProvinces.add(pid);
        }
    }

    @Override
    public boolean build(int nCivID, int iteration, boolean out) {
        Civilization civ = CFG.core.getCiv(nCivID);
        BuildingCatalog.BuildingType bt = BuildingCatalog.get(this.buildingID);
        if (civ == null || civ.civGD == null || bt == null) return out;
        int mpCost = BuildingBrush.movementCost(this.buildingID);
        long remainingCap = this.budgetCap;
        while (true) {
            long money;
            if (this.budgetCap >= 0L) {
                money = Math.min(Math.max(0L, civ.getGold()), remainingCap);
            } else {
                money = this.getMoney(nCivID);
            }
            if (money <= 0L || civ.getMovemPoints() < mpCost) return out;
            int bestIdx = -1;
            float bestScore = -1.0f;
            for (int i = 0; i < this.lProvinces.size(); ++i) {
                int pid = this.lProvinces.get(i);
                Province prov = CFG.core.getProv(pid);
                if (prov == null || prov.getCivId() != nCivID || prov.isOccupied()) {
                    this.lProvinces.remove(i--);
                    continue;
                }
                int lvl = BuildingCatalog.getLevel(prov, this.buildingID);
                if (lvl >= bt.maxLevel
                        || BuildingCatalog.getConstructionTurns(prov, this.buildingID) > 0
                        || civ.getTechLevel() + 0.001f < BuildingBrush.techRequirement(this.buildingID, lvl + 1)) {
                    this.lProvinces.remove(i--);
                    continue;
                }
                int cost = BuildingCatalog.getBuildCost(prov, this.buildingID, lvl);
                if (cost <= 0 || cost > money || civ.getGold() < cost) continue;
                float val = BuildingCatalog.aiBuildingScore(civ, prov, this.buildingID);
                if (val <= 0.0f) continue;
                float score = val / (float)Math.max(1, cost);
                if (lvl == 0) score *= 3.5f;
                if (score > bestScore) {
                    bestScore = score;
                    bestIdx = i;
                }
            }
            if (bestIdx < 0) return out;
            int pid = this.lProvinces.get(bestIdx);
            long goldBefore = civ.getGold();
            if (!BuildingBrush.startConstruction(civ, pid, this.buildingID)) {
                this.lProvinces.remove(bestIdx);
                continue;
            }
            long spent = Math.max(0L, goldBefore - civ.getGold());
            if (this.budgetCap >= 0L) {
                remainingCap -= spent;
            }
            this.lProvinces.remove(bestIdx);
            AIPlaystyle.recordAiBuildingStarted(this.buildingID);
            out = true;
            // Vanilla AI_Build_* options construct up to 4 provinces per call.
            if (iteration >= 4 || (this.budgetCap >= 0L && remainingCap <= 0L)) return out;
            iteration++;
        }
    }
}
