
package age.of.civilizations2.jakowski.lukasz.RegroupArmy;

import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.GameValues.GameValues;
import age.of.civilizations2.jakowski.lukasz.Province;
import age.of.civilizations2.jakowski.lukasz.RegroupArmy.RegroupArmy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class RegroupArmy_Migrate
extends RegroupArmy {
    public RegroupArmy_Migrate(int nCivID, int fromProvinceID, int toProvinceID) {
        super(nCivID, fromProvinceID, toProvinceID);
    }

    @Override
    public final boolean buildRoute(int nCivID, int fromProvinceID, int toProvinceID) {
        this.route.clear();
        this.fromProvinceID = fromProvinceID;
        if (fromProvinceID < 0 || toProvinceID < 0 || CFG.core.getProv(toProvinceID).getWastelandLvl() >= 0) {
            return false;
        }
        if (!CFG.core.getProv(fromProvinceID).getSeaProv() && CFG.core.getProv(fromProvinceID).getNeighProvincesSize() == 0 && CFG.core.getProv(fromProvinceID).getLvlOfPort() <= 0) {
            return false;
        }
        if (GameValues.gvInGame.USE_REGROUP_BUILD_PATH_2) {
            ArrayList<Integer> tP;
            int i;
            ArrayList<Boolean> wasBool = new ArrayList<Boolean>();
            for (int i2 = 0; i2 < CFG.core.getProvinSize(); ++i2) {
                wasBool.add(false);
            }
            wasBool.set(fromProvinceID, true);
            ArrayList<Integer> in = new ArrayList<Integer>();
            ArrayList<List<Integer>> inPath = new ArrayList<List<Integer>>();
            Province provinceA = CFG.core.getProv(fromProvinceID);
            for (i = 0; i < provinceA.getNeighProvincesSize(); ++i) {
                if (!RegroupArmy_Migrate.canBeUsedInPath(nCivID, provinceA.getNeighProvinces(i), RegroupArmy_Migrate.isFriendlyProvince(nCivID, toProvinceID), toProvinceID)) continue;
                in.add(CFG.core.getProv(provinceA.getNeighProvinces(i)).getProvID());
                tP = new ArrayList<Integer>();
                tP.add(CFG.core.getProv(provinceA.getNeighProvinces(i)).getProvID());
                inPath.add(tP);
                wasBool.set(CFG.core.getProv(provinceA.getNeighProvinces(i)).getProvID(), true);
            }
            if (!provinceA.getSeaProv() && provinceA.getLvlOfPort() > 0) {
                for (i = 0; i < provinceA.getNeighSeaProvincesSize(); ++i) {
                    in.add(CFG.core.getProv(provinceA.getNeighSeaProvinces(i)).getProvID());
                    tP = new ArrayList();
                    tP.add(CFG.core.getProv(provinceA.getNeighSeaProvinces(i)).getProvID());
                    inPath.add(tP);
                    wasBool.set(CFG.core.getProv(provinceA.getNeighSeaProvinces(i)).getProvID(), true);
                }
            }
            for (i = 0; i < in.size(); ++i) {
                if (CFG.core.getProv((Integer)in.get(i)).getProvID() != toProvinceID) continue;
                this.setPath(fromProvinceID, toProvinceID, (List)inPath.get(i), toProvinceID);
                return true;
            }
            ArrayList<Integer> nIN = new ArrayList<Integer>();
            ArrayList<List<Integer>> nINPath = new ArrayList<List<Integer>>();
            return this.buildPath2(nCivID, in, inPath, fromProvinceID, toProvinceID, true, false, wasBool, nIN, nINPath);
        }
        ArrayList<Integer> was = new ArrayList<Integer>();
        was.add(fromProvinceID);
        CFG.core.getProv((int)fromProvinceID).wasInProv = true;
        ArrayList<Integer> in = new ArrayList<Integer>();
        ArrayList<List<Integer>> inPath = new ArrayList<List<Integer>>();
        for (int i = 0; i < CFG.core.getProv(fromProvinceID).getNeighProvincesSize(); ++i) {
            if (CFG.core.getProv(CFG.core.getProv(fromProvinceID).getNeighProvinces(i)).getCivId() != 0) continue;
            in.add(CFG.core.getProv(CFG.core.getProv(fromProvinceID).getNeighProvinces(i)).getProvID());
            ArrayList<Integer> tP = new ArrayList<Integer>();
            tP.add(CFG.core.getProv(CFG.core.getProv(fromProvinceID).getNeighProvinces(i)).getProvID());
            inPath.add(tP);
            was.add(CFG.core.getProv(CFG.core.getProv(fromProvinceID).getNeighProvinces(i)).getProvID());
            CFG.core.getProv((int)CFG.core.getProv((int)CFG.core.getProv((int)fromProvinceID).getNeighProvinces((int)i)).getProvID()).wasInProv = true;
        }
        this.buildPath(nCivID, was, in, inPath, fromProvinceID, toProvinceID);
        return true;
    }

    // Path search is inherited from RegroupArmy (iterative BFS). The old recursive
    // overrides here copied a full path per expanded neighbour and recursed until
    // StackOverflowError; they are intentionally not replaced.
}

