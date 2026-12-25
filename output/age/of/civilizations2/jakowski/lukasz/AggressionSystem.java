package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.GameValues.GameValues;
import age.of.civilizations2.jakowski.lukasz.GameValues.GV_Aggression;

/**
 * Earnable, respect-scaled personal + global aggression and weak-target evaluation (R13.87).
 *
 * Personal aggression lives in the existing save-compatible
 * {@code Civ_GameData.civAggressionLevel}, decaying every turn. A country earns
 * aggression from hostile acts (war declarations, war preparations, insults,
 * conquest), scaled by how respected it is (rank position, rank score and
 * diplomatic standing) and dampened by current world-wide aggression, so the
 * system is self-limiting and balanced.
 *
 * AI war targeting uses concrete vulnerability (army/budget/size advantage,
 * land or sea access, target instability, mobilisation and defensive treaties)
 * instead of relations alone: genuinely weak, exposed targets can be attacked
 * even with neutral or positive relations, while protected or strong targets
 * still need hostility.
 *
 * Stateless and allocation-free on hot paths; per-turn cached world aggregates.
 */
public final class AggressionSystem {
    private static int cacheTurn = -1;
    private static float cachedGlobal = 0.0f;
    private static float cachedAvgRankScore = 1.0f;
    private static int cachedAliveCivs = 1;

    private AggressionSystem() {}

    private static GV_Aggression gv() {
        return GameValues.gvAggression;
    }

    private static void refreshCache() {
        if (cacheTurn == GameCalendar.TURNID) return;
        int size = CFG.core.getCivsSize();
        float sum = 0.0f;
        long rankSum = 0L;
        int alive = 0;
        for (int i = 1; i < size; ++i) {
            if (!CFG.core.isAlive(i)) continue;
            alive++;
            sum += Math.max(0.0f, CFG.core.getCiv(i).civGD.civAggressionLevel);
            rankSum += Math.max(0L, CFG.core.getCiv(i).getRankScore());
        }
        cachedAliveCivs = Math.max(1, alive);
        cachedGlobal = Math.min(1.0f, (sum / cachedAliveCivs) / Math.max(0.01f, gv().GLOBAL_MAX));
        cachedAvgRankScore = Math.max(1.0f, (float)rankSum / cachedAliveCivs);
        cacheTurn = GameCalendar.TURNID;
    }

    /** Clear per-turn world aggregates after a save load or scenario reset. */
    public static void invalidateCache() {
        cacheTurn = -1;
    }

    /** Normalised world aggression in [0, 1]. */
    public static float globalAggression() {
        refreshCache();
        return cachedGlobal;
    }

    /** Global dampener: 1.0 in a peaceful world, down to (1 - GLOBAL_DAMPEN) at max aggression. */
    public static float globalDampener() {
        return Math.max(0.1f, 1.0f - gv().GLOBAL_DAMPEN * globalAggression());
    }

    /** How respected a country is (0..1): rank position, relative rank score and friendships. */
    public static float respectFactor(int civID) {
        int size = CFG.core.getCivsSize();
        if (civID <= 0 || civID >= size) return 0.0f;
        refreshCache();
        GV_Aggression gv = gv();
        Civilization civ = CFG.core.getCiv(civID);
        int rankPos = civ.getRankPos() > 0 ? civ.getRankPos() : (int)gv.RESPECT_RANK_BOTTOM;
        float rankPart = 1.0f - Math.min(1.0f, Math.max(0.0f,
                (float)(rankPos - 1) / Math.max(1.0f, gv.RESPECT_RANK_BOTTOM - 1.0f)));
        float scorePart = Math.min(1.0f, (float)Math.max(0L, civ.getRankScore()) / cachedAvgRankScore);
        float standingPart = Math.min(1.0f, civ.getFriendlyCivsSize() / 5.0f);
        float standing = (1.0f - gv.RESPECT_SCORE_WEIGHT - gv.RESPECT_STANDING_WEIGHT) * rankPart
                + gv.RESPECT_SCORE_WEIGHT * scorePart
                + gv.RESPECT_STANDING_WEIGHT * standingPart;
        return gv.RESPECT_MIN + (gv.RESPECT_MAX - gv.RESPECT_MIN) * Math.min(1.0f, Math.max(0.0f, standing));
    }

    /** Normalised personal aggression in [0, 1]. */
    public static float personalAggression(int civID) {
        int size = CFG.core.getCivsSize();
        if (civID <= 0 || civID >= size) return 0.0f;
        return Math.min(1.0f, Math.max(0.0f,
                CFG.core.getCiv(civID).civGD.civAggressionLevel / Math.max(0.01f, gv().MAX_PERSONAL_AGGRESSION)));
    }

    /** Earn aggression, bounded by respect and dampened by world-wide aggression. */
    public static float earnAggression(int civID, float rawAmount) {
        int size = CFG.core.getCivsSize();
        if (civID <= 0 || civID >= size || rawAmount <= 0.0f) return 0.0f;
        Civilization civ = CFG.core.getCiv(civID);
        float gain = rawAmount * respectFactor(civID) * globalDampener();
        float next = Math.min(gv().MAX_PERSONAL_AGGRESSION, Math.max(0.0f, civ.civGD.civAggressionLevel + gain));
        float applied = next - civ.civGD.civAggressionLevel;
        civ.civGD.civAggressionLevel = next;
        return applied;
    }

    /** Called when civID declares war. */
    public static float onWarDeclared(int aggressor, int target) {
        if (aggressor <= 0 || aggressor >= CFG.core.getCivsSize()) return 0.0f;
        float relativeStrength = 1.0f;
        if (target > 0 && target < CFG.core.getCivsSize()) {
            float a = Math.max(1L, CFG.core.getCiv(aggressor).getNumberOfUnits());
            float t = Math.max(1L, CFG.core.getCiv(target).getNumberOfUnits());
            relativeStrength = 0.75f + 0.5f * Math.min(1.0f, a / t);
        }
        return earnAggression(aggressor, gv().WAR_DECLARED_GAIN * relativeStrength);
    }

    public static float onWarPreparation(int civID) {
        return earnAggression(civID, gv().WAR_PREPARATION_GAIN);
    }

    public static float onInsult(int civID) {
        return earnAggression(civID, gv().INSULT_GAIN);
    }

    public static float onProvinceConquered(int civID) {
        return earnAggression(civID, gv().PROVINCE_CONQUERED_GAIN);
    }

    /** Decay personal aggression every turn, faster while at peace with no war preparations. */
    public static void decay(Civilization civ) {
        if (civ == null || civ.civGD == null) return;
        float decay = GameValues.gvDiplomacy.CIV_AGGRESSION_DECAY_PER_TURN;
        if (!civ.isAtWarC() && !civ.civGD.civPlans.isPreparingForTheWar()) {
            decay += gv().PEACE_DECAY_BONUS;
        }
        civ.civGD.civAggressionLevel = Math.max(0.0f, civ.civGD.civAggressionLevel - decay);
    }

    /** Faster war re-checks for earnable aggression (bounded, keeps rank suppression intact). */
    public static float warCheckAggressionMultiplier(int civID) {
        return 1.0f + gv().AGGRESSION_WAR_SPEED_BONUS
                * (0.65f * personalAggression(civID) + 0.35f * globalAggression());
    }

    /** True when attacker can reach and realistically take territory from target. */
    public static boolean hasAttackAccess(int attacker, int target) {
        int size = CFG.core.getCivsSize();
        if (attacker <= 0 || target <= 0 || attacker >= size || target >= size || attacker == target) return false;
        Civilization ca = CFG.core.getCiv(attacker);
        if (ca.isNeighbor(target)) return true;
        return ca.getSeaAccess() > 0 && CFG.core.getCiv(target).getSeaAccess() > 0;
    }

    /** Composite vulnerability score of target from attacker's perspective. */
    public static float targetVulnerability(int attacker, int target) {
        int size = CFG.core.getCivsSize();
        if (attacker <= 0 || target <= 0 || attacker >= size || target >= size || attacker == target) return 0.0f;
        GV_Aggression gv = gv();
        Civilization ca = CFG.core.getCiv(attacker);
        Civilization ct = CFG.core.getCiv(target);
        if (ct.getNumOfProvs() <= 0) return 0.0f;
        float armyAdv = Math.min(2.0f, (float)Math.max(1L, ca.getNumberOfUnits())
                / (float)Math.max(1L, ct.getNumberOfUnits()) / Math.max(0.1f, gv.EASY_ARMY_RATIO));
        float budgetAdv = Math.min(2.0f, (float)Math.max(1L, ca.iBudget)
                / (float)Math.max(1L, ct.iBudget) / Math.max(0.1f, gv.EASY_BUDGET_RATIO));
        float sizeAdv = Math.min(2.0f, (float)Math.max(1, ca.getNumOfProvs()) / (float)Math.max(1, ct.getNumOfProvs()));
        float access = ca.isNeighbor(target) ? 1.0f
                : (ca.getSeaAccess() > 0 && ct.getSeaAccess() > 0 ? 0.65f : 0.0f);
        float instability = (1.0f - Math.min(1.0f, Math.max(0.0f, ct.getHappiness() / 100.0f))) * 0.6f
                + (ct.isAtWarC() ? 0.4f : 0.0f);
        float mobilisation = Math.min(1.0f, Math.max(0.0f,
                MilitaryRealism.getMobilizationLevel(target) / 5.0f));
        float score = 0.35f * armyAdv + 0.20f * budgetAdv + 0.15f * sizeAdv
                + 0.20f * access + 0.10f * instability
                - gv.TARGET_MOBILIZATION_PENALTY * mobilisation;
        return Math.max(0.0f, score);
    }

    /** Protected by an alliance, defensive pact, guarantee, non-aggression pact or truce. */
    public static boolean isProtectedTarget(int attacker, int target) {
        if (CFG.core.isAlly(attacker, target)) return true;
        return CFG.core.getDefensivePact(attacker, target) > 0
                || CFG.core.getDefensivePact(target, attacker) > 0
                || CFG.core.getGuarantee(attacker, target) > 0
                || CFG.core.getGuarantee(target, attacker) > 0
                || CFG.core.getCivNonAggressionPact(attacker, target) > 0
                || CFG.core.getCivTruce(attacker, target) > 0;
    }

    /** A weak, reachable, unprotected target may be attacked even at neutral/positive relations. */
    public static boolean isEasyTarget(int attacker, int target) {
        GV_Aggression gv = gv();
        if (attacker <= 0 || target <= 0 || CFG.core.getCivsAtWar(attacker, target)) return false;
        if (isProtectedTarget(attacker, target)) return false;
        if (CFG.core.getCiv(target).getPuppetOfCiv() != target) return false;
        if (!hasAttackAccess(attacker, target)) return false;
        if (CFG.core.getCiv(attacker).isFriendlyCiv(target) >= 0) return false;
        float armyAdv = (float)Math.max(1L, CFG.core.getCiv(attacker).getNumberOfUnits())
                / (float)Math.max(1L, CFG.core.getCiv(target).getNumberOfUnits());
        return armyAdv >= gv.EASY_ARMY_RATIO
                && targetVulnerability(attacker, target) >= gv.VULNERABILITY_THRESHOLD;
    }

    /** Relation ceiling for war consideration: relaxed for genuinely easy targets. */
    public static float maxRelationForWar(int attacker, int target) {
        if (isEasyTarget(attacker, target)) return gv().EASY_MAX_RELATION;
        return GameValues.gvAiDeclareWar.DECLARE_WAR_TARGET_RELATION;
    }

    /** Score multiplier rewarding vulnerable targets and accumulated aggression. */
    public static float attackScoreBonus(int attacker, int target) {
        GV_Aggression gv = gv();
        float bonus = 1.0f + gv.AGGRESSION_SCORE_WEIGHT * personalAggression(attacker);
        if (isEasyTarget(attacker, target)) bonus *= 1.0f + gv.EASY_SCORE_BONUS;
        return bonus * (0.75f + 0.25f * Math.min(2.0f, targetVulnerability(attacker, target)));
    }

    /** Raw breakdown for autoplay diagnostics (never collapsed into one ambiguous count). */
    public static String diagnosticsJson() {
        refreshCache();
        float sum = 0.0f;
        float max = 0.0f;
        int aboveHalf = 0;
        int easyPairs = 0;
        try {
            int size = CFG.core.getCivsSize();
            int scanned = 0;
            for (int i = 1; i < size; ++i) {
                if (!CFG.core.isAlive(i)) continue;
                float a = personalAggression(i);
                sum += a;
                max = Math.max(max, a);
                if (a >= 0.5f) aboveHalf++;
                if (scanned < 25) {
                    Civilization ci = CFG.core.getCiv(i);
                    for (int k = 0; k < ci.civsInRange.size() && easyPairs < 50; ++k) {
                        int other = ci.civsInRange.get(k).iCivID;
                        if (other > 0 && other < size && CFG.core.isAlive(other) && isEasyTarget(i, other)) easyPairs++;
                    }
                    scanned++;
                }
            }
        } catch (Throwable ignore) {}
        return "\"globalAggression\":" + Math.round(cachedGlobal * 1000.0f) / 1000.0f
                + ",\"globalDampener\":" + Math.round(globalDampener() * 1000.0f) / 1000.0f
                + ",\"personalAggressionAvg\":" + Math.round(sum / cachedAliveCivs * 1000.0f) / 1000.0f
                + ",\"personalAggressionMax\":" + Math.round(max * 1000.0f) / 1000.0f
                + ",\"civsAboveHalfAggression\":" + aboveHalf
                + ",\"easyTargetsSampled\":" + easyPairs
                + ",\"easyMaxRelation\":" + gv().EASY_MAX_RELATION
                + ",\"hardMaxRelation\":" + GameValues.gvAiDeclareWar.DECLARE_WAR_TARGET_RELATION;
    }
}
