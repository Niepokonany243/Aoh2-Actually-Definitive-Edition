package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.GameValues.GameValues;

/**
 * Realistic diplomatic compatibility (no distance veto).
 *
 * Shared enemies are the strongest real-world reason for cross-continent
 * alliances (e.g. Germany-Italy-Japan), followed by alliance/government/religion
 * alignment, borders, treaties and long-standing trust. Relations are sticky:
 * hostility is slow to reconcile and friendship is slow to erode.
 *
 * Stateless and allocation-free via generation-stamped scratch arrays; safe to
 * call from AI, UI and GameManager without any save-format changes.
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
        return ca.getRelationD(b) >= GameValues.gvRelations.FRIENDLY_MIN_RELATION + 30.0f;
    }

    /** Single source of truth for alliance acceptance (AI, UI and scenario menus). */
    public static boolean allianceAcceptable(int proposer, int recipient) {
        return hasStrategicReason(proposer, recipient)
                && GameManager.getAllianceProposal_Positive(proposer, recipient)
                 + GameManager.getAllianceProposal_Negative(proposer, recipient) > 0;
    }

    /** Asymmetric relation inertia: hard to win over an enemy, hard to break a friend. */
    public static float relationStability(boolean improving, float currentRelation) {
        if (improving) {
            return currentRelation < 0.0f ? GameValues.gvRelations.RELATION_STABILITY_ENEMY_UP : 1.0f;
        }
        return currentRelation > 0.0f ? GameValues.gvRelations.RELATION_STABILITY_FRIEND_DOWN : 1.0f;
    }
}
