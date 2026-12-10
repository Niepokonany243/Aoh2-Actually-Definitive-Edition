
package age.of.civilizations2.jakowski.lukasz.RegroupArmy;

import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.RegroupArmy.RegroupArmy;
import java.util.ArrayList;
import java.util.List;

public class RegroupArmy_PortToBuild
extends RegroupArmy {
    public RegroupArmy_PortToBuild(int nCivID, int fromProvinceID, int toProvinceID) {
        super(nCivID, fromProvinceID, toProvinceID);
    }

    @Override
    public boolean buildRoute(int nCivID, int fromProvinceID, int toProvinceID) {
        ArrayList<Integer> tP;
        int i;
        this.route.clear();
        this.fromProvinceID = fromProvinceID;
        if (fromProvinceID < 0 || toProvinceID < 0 || CFG.core.getProv(toProvinceID).getWastelandLvl() >= 0) {
            return false;
        }
        if (!CFG.core.getProv(fromProvinceID).getSeaProv() && CFG.core.getProv(fromProvinceID).getNeighProvincesSize() == 0 && CFG.core.getProv(fromProvinceID).getLvlOfPort() <= 0) {
            return false;
        }
        ArrayList<Integer> was = new ArrayList<Integer>();
        was.add(fromProvinceID);
        CFG.core.getProv((int)fromProvinceID).wasInProv = true;
        ArrayList<Integer> in = new ArrayList<Integer>();
        ArrayList<List<Integer>> inPath = new ArrayList<List<Integer>>();
        for (i = 0; i < CFG.core.getProv(fromProvinceID).getNeighProvincesSize(); ++i) {
            if (!RegroupArmy_PortToBuild.canBeUsedInPath(nCivID, CFG.core.getProv(fromProvinceID).getNeighProvinces(i), RegroupArmy_PortToBuild.isFriendlyProvince(nCivID, toProvinceID), toProvinceID)) continue;
            in.add(CFG.core.getProv(CFG.core.getProv(fromProvinceID).getNeighProvinces(i)).getProvID());
            tP = new ArrayList<Integer>();
            tP.add(CFG.core.getProv(CFG.core.getProv(fromProvinceID).getNeighProvinces(i)).getProvID());
            inPath.add(tP);
            was.add(CFG.core.getProv(CFG.core.getProv(fromProvinceID).getNeighProvinces(i)).getProvID());
            CFG.core.getProv((int)CFG.core.getProv((int)CFG.core.getProv((int)fromProvinceID).getNeighProvinces((int)i)).getProvID()).wasInProv = true;
        }
        if (!CFG.core.getProv(fromProvinceID).getSeaProv()) {
            for (i = 0; i < CFG.core.getProv(fromProvinceID).getNeighSeaProvincesSize(); ++i) {
                in.add(CFG.core.getProv(CFG.core.getProv(fromProvinceID).getNeighSeaProvinces(i)).getProvID());
                tP = new ArrayList();
                tP.add(CFG.core.getProv(CFG.core.getProv(fromProvinceID).getNeighSeaProvinces(i)).getProvID());
                inPath.add(tP);
                was.add(CFG.core.getProv(CFG.core.getProv(fromProvinceID).getNeighSeaProvinces(i)).getProvID());
                CFG.core.getProv((int)CFG.core.getProv((int)CFG.core.getProv((int)fromProvinceID).getNeighSeaProvinces((int)i)).getProvID()).wasInProv = true;
            }
        }
        this.buildPath(nCivID, was, in, inPath, fromProvinceID, toProvinceID);
        return true;
    }

    // Path search is inherited from RegroupArmy (iterative BFS). The old recursive
    // override copied a full path per expanded neighbour and could overflow the stack.
}

