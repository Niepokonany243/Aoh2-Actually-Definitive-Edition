package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.GameValues.GV_RelationImprove;
import age.of.civilizations2.jakowski.lukasz.GameValues.GameValues;

/**
 * Realistic diplomatic compatibility and collective alliance opinion (no distance veto).
 *
 * Shared enemies are the strongest real-world reason for cross-continent alliances
 * (e.g. Germany-Italy-Japan), followed by alliance/government/religion alignment,
 * borders, treaties and long-standing trust. An alliance is judged by the SUM of
 * how every member feels about the other side, not just one delegate.
 *
 * Relations drift 10x slower than vanilla and carry graded inertia: near-neutral
 * opinions move normally, while strong like/dislike resists change 10x harder,
 * with extra asymmetry against winning over enemies or eroding friendships.
 *
 * Stateless and allocation-free via generation-stamped scratch arrays; safe to
 * call from AI, UI, GameManager and Civilization without any save-format changes.
 */
public final class DiplomacyCompat {
    private static int[] seen = new int[0];
    private static int gen = 0;

    private DiplomacyCompat() {}

    private static void markEnemies(int civID, int generation) {
        Civilization civ = CFG.core.getCiv(civID);
        for (int i = 0; i < civ.isAtWarWithCivs.size(); ++i) {
            int id = civ.isAtWarWithCivs.get(i);
            if (id > 0 && id < seen.length) seen[id] = generation;
        }
        for (int i = 0; i < civ.civGD.civRivalsSize; ++i) {
            int id = civ.civGD.civRivals.get(i).iCivID;
            if (id > 0 && id < seen.length) seen[id] = generation;
        }
        for (int i = 0; i < civ.getHatedCivsSize(); ++i) {
            int id = civ.getHatedCiv(i).iCivID;
            if (id > 0 && id < seen.length) seen[id] = generation;
        }
    }

    /** Distinct enemies/rivals hated by BOTH countries (shared wars, rivals, hated). */
    public static int sharedEnemyCount(int a, int b) {
        int size = CFG.core.getCivsSize();
        if (a <= 0 || b <= 0 || a >= size || b >= size || a == b) return 0;
        if (seen.length < size) seen = new int[size];
        int generation = ++gen;
        if (generation == Integer.MAX_VALUE) {
            java.util.Arrays.fill(seen, 0);
            generation = gen = 1;
        }
        markEnemies(a, generation);
        int shared = 0;
        Civilization cb = CFG.core.getCiv(b);
        for (int i = 0; i < cb.isAtWarWithCivs.size(); ++i) {
            int id = cb.isAtWarWithCivs.get(i);
            if (id > 0 && id != a && id != b && seen[id] == generation) { seen[id] = 0; shared++; }
        }
        for (int i = 0; i < cb.civGD.civRivalsSize; ++i) {
            int id = cb.civGD.civRivals.get(i).iCivID;
            if (id > 0 && id != a && id != b && seen[id] == generation) { seen[id] = 0; shared++; }
        }
        for (int i = 0; i < cb.getHatedCivsSize(); ++i) {
            int id = cb.getHatedCiv(i).iCivID;
            if (id > 0 && id != a && id != b && seen[id] == generation) { seen[id] = 0; shared++; }
        }
        return shared;
    }

    /** Number of alive members in the alliance of civSide (1 when not in an alliance). */
    public static int allianceMemberCount(int civSide) {
        int size = CFG.core.getCivsSize();
        if (civSide <= 0 || civSide >= size) return 0;
        int allianceID = CFG.core.getCiv(civSide).getAlliance();
        if (allianceID <= 0 || allianceID >= CFG.core.getAlliancesSize()) return 1;
        age.of.civilizations2.jakowski.lukasz.Alliance alliance = CFG.core.getAlliance(allianceID);
        if (alliance == null) return 1;
        int count = 0;
        for (int i = 0; i < alliance.getCivilizationsSize(); ++i) {
            int member = alliance.getCivilization(i);
            if (member > 0 && member < size && CFG.core.isAlive(member)) count++;
        }
        return Math.max(1, count);
    }

    /** SUM of how every alive member of civSide's alliance feels about otherCiv. */
    public static float allianceOpinionSum(int civSide, int otherCiv) {
        int size = CFG.core.getCivsSize();
        if (civSide <= 0 || civSide >= size || otherCiv <= 0 || otherCiv >= size) return 0.0f;
        int allianceID = CFG.core.getCiv(civSide).getAlliance();
        if (allianceID <= 0 || allianceID >= CFG.core.getAlliancesSize()) {
            return CFG.core.getCivRelationOfCivB(civSide, otherCiv);
        }
        age.of.civilizations2.jakowski.lukasz.Alliance alliance = CFG.core.getAlliance(allianceID);
        if (alliance == null) return CFG.core.getCivRelationOfCivB(civSide, otherCiv);
        float sum = 0.0f;
        for (int i = 0; i < alliance.getCivilizationsSize(); ++i) {
            int member = alliance.getCivilization(i);
            if (member > 0 && member < size && CFG.core.isAlive(member)) {
                sum += CFG.core.getCivRelationOfCivB(member, otherCiv);
            }
        }
        return sum;
    }

    /** Mean opinion of civSide's alliance toward otherCiv. */
    public static float allianceOpinionAverage(int civSide, int otherCiv) {
        return allianceOpinionSum(civSide, otherCiv) / (float)allianceMemberCount(civSide);
    }

    /** SUM over every alive member of civSide's alliance of (opinion - that member's acceptance threshold). */
    public static float allianceCollectiveOpinion(int civSide, int otherCiv) {
        int size = CFG.core.getCivsSize();
        if (civSide <= 0 || civSide >= size || otherCiv <= 0 || otherCiv >= size) return 0.0f;
        int allianceID = CFG.core.getCiv(civSide).getAlliance();
        if (allianceID <= 0 || allianceID >= CFG.core.getAlliancesSize()) {
            return CFG.core.getCivRelationOfCivB(civSide, otherCiv) - CFG.core.getCiv(civSide).RESPONSE_ALLIANCE_OPINION;
        }
        age.of.civilizations2.jakowski.lukasz.Alliance alliance = CFG.core.getAlliance(allianceID);
        if (alliance == null) {
            return CFG.core.getCivRelationOfCivB(civSide, otherCiv) - CFG.core.getCiv(civSide).RESPONSE_ALLIANCE_OPINION;
        }
        float sum = 0.0f;
        for (int i = 0; i < alliance.getCivilizationsSize(); ++i) {
            int member = alliance.getCivilization(i);
            if (member > 0 && member < size && CFG.core.isAlive(member)) {
                sum += CFG.core.getCivRelationOfCivB(member, otherCiv) - CFG.core.getCiv(member).RESPONSE_ALLIANCE_OPINION;
            }
        }
        return sum;
    }

    private static int sharedWarCacheTurn = -1;
    private static int sharedWarCacheCivs = -1;
    private static int sharedWarCacheWars = -1;
    private static java.util.BitSet[] sharedWarEnemySets = new java.util.BitSet[0];
    private static int[][] sharedWarsByCiv = new int[0][];

    /** R14.36: invalidate cached war-enemy sets (called by Core whenever wars change). */
    public static void invalidateSharedWarCache() {
        sharedWarCacheTurn = -1;
        sharedWarCacheCivs = -1;
        sharedWarCacheWars = -1;
    }

    private static void ensureSharedWarCache() {
        int size = CFG.core.getCivsSize();
        int warsSize = CFG.core.getWarsSize();
        if (sharedWarCacheTurn == GameCalendar.TURNID && sharedWarCacheCivs == size
                && sharedWarCacheWars == warsSize) return;
        sharedWarCacheTurn = GameCalendar.TURNID;
        sharedWarCacheCivs = size;
        sharedWarCacheWars = warsSize;
        if (sharedWarEnemySets.length < size) {
            sharedWarEnemySets = new java.util.BitSet[size];
        }
        for (int i = 0; i < size; ++i) {
            if (sharedWarEnemySets[i] == null) sharedWarEnemySets[i] = new java.util.BitSet(size);
            else sharedWarEnemySets[i].clear();
        }
        for (int i = 1; i < size; ++i) {
            Civilization ci = CFG.core.getCiv(i);
            if (ci == null) continue;
            for (int k = 0; k < ci.isAtWarWithCivs.size(); ++k) {
                int e = ci.isAtWarWithCivs.get(k).intValue();
                if (e > 0 && e < size && e != i) {
                    sharedWarEnemySets[i].set(e);
                    sharedWarEnemySets[e].set(i);
                }
            }
        }
        int[] warCounts = new int[size];
        for (int w = 0; w < warsSize; ++w) {
            age.of.civilizations2.jakowski.lukasz.War_GameData war = CFG.core.getWar(w);
            if (war == null) continue;
            for (int a = 0; a < war.getAggressorsSize(); ++a) {
                int ai = war.getAggressorID(a).getCivID();
                if (ai <= 0 || ai >= size) continue;
                warCounts[ai]++;
                for (int d = 0; d < war.getDefendersSize(); ++d) {
                    int di = war.getDefenderID(d).getCivID();
                    if (di <= 0 || di >= size || di == ai) continue;
                    sharedWarEnemySets[ai].set(di);
                    sharedWarEnemySets[di].set(ai);
                }
            }
            for (int d = 0; d < war.getDefendersSize(); ++d) {
                int di = war.getDefenderID(d).getCivID();
                if (di > 0 && di < size) warCounts[di]++;
            }
        }
        if (sharedWarsByCiv.length < size) sharedWarsByCiv = new int[size][];
        for (int i = 0; i < size; ++i) {
            if (sharedWarsByCiv[i] == null || sharedWarsByCiv[i].length != warCounts[i]) {
                sharedWarsByCiv[i] = new int[warCounts[i]];
            }
        }
        int[] warFill = new int[size];
        for (int w = 0; w < warsSize; ++w) {
            age.of.civilizations2.jakowski.lukasz.War_GameData war = CFG.core.getWar(w);
            if (war == null) continue;
            for (int a = 0; a < war.getAggressorsSize(); ++a) {
                int ai = war.getAggressorID(a).getCivID();
                if (ai > 0 && ai < size) sharedWarsByCiv[ai][warFill[ai]++] = w;
            }
            for (int d = 0; d < war.getDefendersSize(); ++d) {
                int di = war.getDefenderID(d).getCivID();
                if (di > 0 && di < size) sharedWarsByCiv[di][warFill[di]++] = w;
            }
        }
    }

    /** R14.36: wars currently listing civID as a participant (cached per turn). */
    public static int[] getWarsWithCiv(int civID) {
        int size = CFG.core.getCivsSize();
        if (civID <= 0 || civID >= size) return new int[0];
        ensureSharedWarCache();
        int[] arr = sharedWarsByCiv[civID];
        return arr == null ? new int[0] : arr;
    }

    /** R14.36: all countries currently at war with civID (cached per turn). */
    public static int[] getSharedWarEnemyIds(int civID) {
        int size = CFG.core.getCivsSize();
        if (civID <= 0 || civID >= size) return new int[0];
        ensureSharedWarCache();
        java.util.BitSet set = sharedWarEnemySets[civID];
        if (set == null || set.isEmpty()) return new int[0];
        int[] out = new int[set.cardinality()];
        int n = 0;
        for (int id = set.nextSetBit(0); id >= 0; id = set.nextSetBit(id + 1)) {
            out[n++] = id;
        }
        return out;
    }

    /** True when both countries are at war with the SAME third country (shared war enemy).
     *  Such co-belligerents must not fight each other; they should unite against the common enemy. */
    public static boolean hasSharedWarEnemy(int a, int b) {
        int size = CFG.core.getCivsSize();
        if (a <= 0 || b <= 0 || a >= size || b >= size || a == b) return false;
        ensureSharedWarCache();
        java.util.BitSet ea = sharedWarEnemySets[a];
        java.util.BitSet eb = sharedWarEnemySets[b];
        if (ea == null || eb == null) return false;
        java.util.BitSet small = ea.cardinality() <= eb.cardinality() ? ea : eb;
        java.util.BitSet other = small == ea ? eb : ea;
        for (int id = small.nextSetBit(0); id >= 0; id = small.nextSetBit(id + 1)) {
            if (id != a && id != b && other.get(id)) return true;
        }
        return false;
    }

    /** True when ANY alive member of civSide's alliance is at war with or hates otherCiv. */
    public static boolean allianceAnyMemberHostile(int civSide, int otherCiv) {
        int size = CFG.core.getCivsSize();
        if (civSide <= 0 || civSide >= size || otherCiv <= 0 || otherCiv >= size) return false;
        int allianceID = CFG.core.getCiv(civSide).getAlliance();
        if (allianceID <= 0 || allianceID >= CFG.core.getAlliancesSize()) return false;
        age.of.civilizations2.jakowski.lukasz.Alliance alliance = CFG.core.getAlliance(allianceID);
        if (alliance == null) return false;
        for (int i = 0; i < alliance.getCivilizationsSize(); ++i) {
            int member = alliance.getCivilization(i);
            if (member <= 0 || member >= size || member == otherCiv || !CFG.core.isAlive(member)) continue;
            if (CFG.core.getCivsAtWar(member, otherCiv)
                    || CFG.core.getCivRelationOfCivB(member, otherCiv) <= (float)GameValues.gvRelations.HATED_MIN_RELATION) {
                return true;
            }
        }
        return false;
    }

    /** True when there is a real geopolitical reason to cooperate across any distance. */
    public static boolean hasStrategicReason(int a, int b) {
        int size = CFG.core.getCivsSize();
        if (a <= 0 || b <= 0 || a >= size || b >= size || a == b) return false;
        if (sharedEnemyCount(a, b) > 0) return true;
        Civilization ca = CFG.core.getCiv(a);
        Civilization cb = CFG.core.getCiv(b);
        if (ca.isNeighbor(b)) return true;
        if (ca.getAlliance() > 0 && ca.getAlliance() == cb.getAlliance()) return true;
        if (CFG.ideologiesMgr.getIdeologyID(ca.getIdeology()).GOV_GROUP_ID == CFG.ideologiesMgr.getIdeologyID(cb.getIdeology()).GOV_GROUP_ID) return true;
        if (CFG.religionManager.getReligion(ca.getReligionID()).ReligionGroupID == CFG.religionManager.getReligion(cb.getReligionID()).ReligionGroupID) return true;
        if (CFG.core.getDefensivePact(a, b) > 0 || CFG.core.getCivNonAggressionPact(a, b) > 0
                || CFG.core.getGuarantee(a, b) > 0 || CFG.core.getMilitaryAccess(a, b) > 0) return true;
        return allianceOpinionAverage(a, b) >= GameValues.gvRelations.FRIENDLY_MIN_RELATION + 30.0f;
    }

    /** Single source of truth for alliance acceptance (AI, UI and scenario menus). */
    public static boolean allianceAcceptable(int proposer, int recipient) {
        return hasStrategicReason(proposer, recipient)
                && !allianceAnyMemberHostile(recipient, proposer)
                && !allianceAnyMemberHostile(proposer, recipient)
                && GameManager.getAllianceProposal_Positive(proposer, recipient)
                 + GameManager.getAllianceProposal_Negative(proposer, recipient)
                 + GameManager.getAllianceProposal_Negative_CoalitionOpinion(proposer, recipient) > 0;
    }

    /** Graded stability: 1.0 near neutral, 0.1 at |relation| >= full; asymmetric against
     *  winning over an enemy or eroding a friend. */
    public static float relationStability(boolean improving, float currentRelation) {
        float GV = GameValues.gvRelations.RELATION_STABILITY_START_ABS;
        float span = Math.max(1.0f, GameValues.gvRelations.RELATION_STABILITY_FULL_ABS - GV);
        float ramp = (Math.abs(currentRelation) - GV) / span;
        if (ramp < 0.0f) ramp = 0.0f;
        else if (ramp > 1.0f) ramp = 1.0f;
        float inertia = 1.0f - (1.0f - GameValues.gvRelations.RELATION_STABILITY_HIGH_INERTIA) * ramp;
        if (improving && currentRelation < 0.0f) {
            inertia = Math.min(inertia, GameValues.gvRelations.RELATION_STABILITY_ENEMY_UP);
        } else if (!improving && currentRelation > 0.0f) {
            inertia = Math.min(inertia, GameValues.gvRelations.RELATION_STABILITY_FRIEND_DOWN);
        }
        return inertia;
    }

    /** Global slowdown for incremental relation drift (10x by default). */
    public static float scaleRelationDelta(float rawDelta, float currentRelation) {
        if (rawDelta == 0.0f || Float.isNaN(rawDelta) || Float.isInfinite(rawDelta)) return 0.0f;
        return rawDelta * GameValues.gvRelations.RELATION_CHANGE_GLOBAL_SCALE
                * relationStability(rawDelta > 0.0f, currentRelation);
    }

    /** Multi-property affinity multiplier for improving relations (government, religion,
     *  shared enemies, border, treaties, power balance, happiness and coalition opinion). */
    public static float relationAffinity(int a, int b) {
        int size = CFG.core.getCivsSize();
        if (a <= 0 || b <= 0 || a >= size || b >= size || a == b) return 0.0f;
        if (allianceAnyMemberHostile(a, b) || CFG.core.getCivsAtWar(a, b)) return 0.0f;
        GV_RelationImprove gv = GameValues.gvRelationImprove;
        Civilization ca = CFG.core.getCiv(a);
        Civilization cb = CFG.core.getCiv(b);
        float mult = 1.0f;
        int govA = CFG.ideologiesMgr.getIdeologyID(ca.getIdeology()).GOV_GROUP_ID;
        int govB = CFG.ideologiesMgr.getIdeologyID(cb.getIdeology()).GOV_GROUP_ID;
        if (govA == govB) {
            mult += ca.getIdeology() == cb.getIdeology() ? gv.AFFINITY_SAME_GOVERNMENT : gv.AFFINITY_SAME_GOVERNMENT_GROUP;
        } else {
            mult += gv.AFFINITY_DIFFERENT_GOVERNMENT_GROUP;
        }
        int relA = CFG.religionManager.getReligion(ca.getReligionID()).ReligionGroupID;
        int relB = CFG.religionManager.getReligion(cb.getReligionID()).ReligionGroupID;
        if (relA == relB) {
            mult += ca.getReligionID() == cb.getReligionID() ? gv.AFFINITY_SAME_RELIGION : gv.AFFINITY_SAME_RELIGION_GROUP;
        } else {
            mult += gv.AFFINITY_DIFFERENT_RELIGION_GROUP;
        }
        mult += Math.min(gv.AFFINITY_SHARED_ENEMY_MAX, sharedEnemyCount(a, b) * gv.AFFINITY_SHARED_ENEMY_PER_ENEMY);
        if (ca.isNeighbor(b)) mult += gv.AFFINITY_BORDER;
        boolean treaty = CFG.core.getDefensivePact(a, b) > 0 || CFG.core.getCivNonAggressionPact(a, b) > 0
                || CFG.core.getGuarantee(a, b) > 0 || CFG.core.getMilitaryAccess(a, b) > 0;
        if (treaty) mult += gv.AFFINITY_TREATY;
        if (ca.getAlliance() > 0 && ca.getAlliance() == cb.getAlliance()) mult += gv.AFFINITY_ALLIANCE;
        float rankA = Math.max(1.0f, ca.getRankScore());
        float rankB = Math.max(1.0f, cb.getRankScore());
        float ratio = rankA / rankB;
        mult += (ratio >= 0.5f && ratio <= 2.0f) ? gv.AFFINITY_POWER_BALANCE : gv.AFFINITY_POWER_IMBALANCE;
        float happiness = (ca.getHappiness() + cb.getHappiness()) * 0.5f;
        mult += happiness >= 60.0f ? gv.AFFINITY_HAPPY : (happiness < 35.0f ? gv.AFFINITY_UNHAPPY : 0.0f);
        mult += allianceOpinionAverage(a, b) / 100.0f * gv.AFFINITY_COALITION_OPINION_WEIGHT;
        if (mult < gv.AFFINITY_MIN) return gv.AFFINITY_MIN;
        if (mult > gv.AFFINITY_MAX) return gv.AFFINITY_MAX;
        return mult;
    }
}
