
package age.of.civilizations2.jakowski.lukasz;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class TradeRequest_List
implements Serializable {
    private static final long serialVersionUID = 0L;
    public long iGold = 0L;
    public List<Integer> lProvinces = new ArrayList<Integer>();
    public List<Integer> lDeclareWarOnCivID = new ArrayList<Integer>();
    public List<Integer> lPrepareForWarCivID = new ArrayList<Integer>();
    public static final int DEFAULT_PREPARE_FOR_WAR_TURNS = 10;
    public int iPrepareForWarTurns = DEFAULT_PREPARE_FOR_WAR_TURNS;
    public List<Integer> lFormCoalitionAgainst = new ArrayList<Integer>();
    public boolean fightCoalitionAllNeighbors = false;
    public boolean defensivePact = false;
    public boolean nonAggressionPact = false;
    public boolean proclaimIndependence = false;
    public boolean militaryAccess = false;
    // Sandbox-only offers: make the two countries enter the same alliance / union.
    // The lists are optional extra countries to include; empty means the two
    // countries taking part in the trade.
    public boolean joinAlliance = false;
    public boolean formUnion = false;
    public List<Integer> lJoinAllianceCivID = new ArrayList<Integer>();
    public List<Integer> lFormUnionCivID = new ArrayList<Integer>();
    public List<Integer> lSanctionCivID = new ArrayList<Integer>();
    public int iSanctionTurns = 250;
    // AI proxy war: the recipient declares war on lDeclareWarOnCivID while
    // the sponsor (sender) stays out of the war and pays iGold.
    public boolean proxyWar = false;
}

