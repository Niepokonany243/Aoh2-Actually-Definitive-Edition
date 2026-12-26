package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.GameValues.GameValues;
import java.util.Arrays;

public class MilitaryRealism {
    private static int cachedTurnID = -1;
    private static float cachedWorldEcoPerPop = 1.0f;
    private static int[] civCacheTurn = new int[0];
    private static int[] civCacheLevel = new int[0];
    private static long[] civCacheUnits = new long[0];
    private static long[] civCachePop = new long[0];
    private static long[] civCacheEco = new long[0];
    private static float[] civCacheEcoPerPop = new float[0];
    private static float[] civCacheRecruitCostFactor = new float[0];
    private static float[] civCacheUpkeepFactor = new float[0];
    private static int[] neighbourMark = new int[0];
    private static int[] neighbourList = new int[0];
    private static int neighbourGeneration = 0;

    public static boolean isEnabled() {
        return CFG.settingsGD != null && CFG.settingsGD.BAT_PLUS;
    }

    public static int getMobilizationLevel(int civID) {
        if (civID <= 0 || civID >= CFG.core.getCivsSize()) return 0;
        int max = GameValues.gvMilitaryRealism.MOBILIZATION_RECRUIT_COST.length - 1;
        return Math.max(0, Math.min(max, CFG.core.getCiv(civID).civGD.mobilizationLevel));
    }

    public static String getMobilizationName(int civID) {
        int level = getMobilizationLevel(civID);
        if (level < GameValues.gvMilitaryRealism.MOBILIZATION_NAME.length) {
            return GameValues.gvMilitaryRealism.MOBILIZATION_NAME[level];
        }
        return "Peace";
    }

    public static void updateMobilizationAllCivs() {
        if (!isEnabled()) return;
        for (int i = CFG.core.getNextAliveCiv(1); i >= 0; i = CFG.core.getNextAliveCiv(i + 1)) {
            updateMobilization(i);
        }
    }

    public static void updateMobilization(int civID) {
        if (civID <= 0 || civID >= CFG.core.getCivsSize()) return;
        Civilization civ = CFG.core.getCiv(civID);
        if (civ.getNumOfProvs() <= 0) {
            civ.civGD.mobilizationLevel = 0;
            invalidateCiv(civID);
            return;
        }
        // R13.97: manual player mobilisation is authoritative and must never be
        // overwritten when joining a war or when a province is occupied.
        if (civ.civGD.mobilizationManualLevel > 0) {
            int maxManual = GameValues.gvMilitaryRealism.MOBILIZATION_RECRUIT_COST.length - 1;
            int manual = Math.max(0, Math.min(maxManual, civ.civGD.mobilizationManualLevel - 1));
            if (getMobilizationLevel(civID) != manual) {
                civ.civGD.mobilizationLevel = manual;
                civ.civGD.mobilizationLastChangeTurnID = GameCalendar.TURNID;
                invalidateCiv(civID);
            }
            return;
        }
        int target = getTargetMobilization(civID);
        int current = getMobilizationLevel(civID);
        if (target > current) {
            civ.civGD.mobilizationLevel = target;
            civ.civGD.mobilizationLastChangeTurnID = GameCalendar.TURNID;
            invalidateCiv(civID);
        } else if (target < current && civ.civGD.mobilizationLastChangeTurnID + GameValues.gvMilitaryRealism.DEMOBILIZATION_TURNS <= GameCalendar.TURNID) {
            civ.civGD.mobilizationLevel = Math.max(target, current - 1);
            civ.civGD.mobilizationLastChangeTurnID = GameCalendar.TURNID;
            invalidateCiv(civID);
        }
    }

    public static void forceMobilization(int civID, int level) {
        if (civID <= 0 || civID >= CFG.core.getCivsSize()) return;
        int max = GameValues.gvMilitaryRealism.MOBILIZATION_RECRUIT_COST.length - 1;
        CFG.core.getCiv(civID).civGD.mobilizationLevel = Math.max(0, Math.min(max, level));
        CFG.core.getCiv(civID).civGD.mobilizationLastChangeTurnID = GameCalendar.TURNID;
        invalidateCiv(civID);
    }

    public static void setManualMobilization(int civID, int levelIndex) {
        if (civID <= 0 || civID >= CFG.core.getCivsSize()) return;
        if (levelIndex < 0) {
            CFG.core.getCiv(civID).civGD.mobilizationManualLevel = 0;
            CFG.core.getCiv(civID).civGD.sandboxMilitarise = false;
            updateMobilization(civID);
        } else {
            int max = Math.min(GameValues.gvMilitaryRealism.MOBILIZATION_NAME.length, GameValues.gvMilitaryRealism.MOBILIZATION_RECRUIT_COST.length) - 1;
            levelIndex = Math.max(0, Math.min(max, levelIndex));
            CFG.core.getCiv(civID).civGD.mobilizationManualLevel = levelIndex + 1;
            CFG.core.getCiv(civID).civGD.sandboxMilitarise = false;
            forceMobilization(civID, levelIndex);
        }
        invalidateCiv(civID);
    }

    public static void cycleManualMobilization(int civID) {
        if (civID <= 0 || civID >= CFG.core.getCivsSize()) return;
        int maxManual = Math.min(GameValues.gvMilitaryRealism.MOBILIZATION_NAME.length, GameValues.gvMilitaryRealism.MOBILIZATION_RECRUIT_COST.length);
        int next = CFG.core.getCiv(civID).civGD.mobilizationManualLevel + 1;
        if (next > maxManual) next = 0;
        CFG.core.getCiv(civID).civGD.mobilizationManualLevel = next;
        if (next > 0) {
            CFG.core.getCiv(civID).civGD.sandboxMilitarise = next == 5;
            forceMobilization(civID, next - 1);
        } else {
            CFG.core.getCiv(civID).civGD.sandboxMilitarise = false;
            updateMobilization(civID);
        }
        invalidateCiv(civID);
    }

    public static String getManualMobilizationName(int civID) {
        if (civID <= 0 || civID >= CFG.core.getCivsSize()) return "Auto";
        int manual = CFG.core.getCiv(civID).civGD.mobilizationManualLevel;
        if (manual <= 0) return "Auto";
        int level = Math.max(0, Math.min(GameValues.gvMilitaryRealism.MOBILIZATION_NAME.length - 1, manual - 1));
        return GameValues.gvMilitaryRealism.MOBILIZATION_NAME[level];
    }

    public static int getTargetMobilization(int civID) {
        Civilization civ = CFG.core.getCiv(civID);
        // Manual selection outranks war, occupation and threat escalation (R13.97).
        if (civ.civGD.mobilizationManualLevel > 0) return civ.civGD.mobilizationManualLevel - 1;
        int capital = civ.getCapitalProvID();
        if (capital >= 0 && CFG.core.getProv(capital).getCivId() != civID) return 5;
        for (int i = 0; i < civ.getNumOfProvs(); ++i) {
            if (CFG.core.getProv(civ.getProvID(i)).isOccupied()) return 4;
        }
        if (civ.civGD.sandboxMilitarise) return 4;
        if (civ.civGD.civPlans.isPreparingForTheWar()) return 4;
        int threatLevel = getNeighborhoodThreatLevel(civID);
        if (civ.isAtWarC()) {
            // Trait-driven posture: a peaceful nation keeps a partial mobilisation
            // while at war, an aggressive one escalates towards total mobilisation
            // (Switzerland vs Russia). AI_CIV_AGGRESSION is per-civ and saved.
            float aggression = civ.civGD.civPers == null ? 0.5f
                    : Math.max(0.0f, Math.min(1.0f, civ.civGD.civPers.AI_CIV_AGGRESSION));
            return Math.max(Math.min(4, 1 + Math.round(aggression * 4.0f)), threatLevel);
        }
        return threatLevel;
    }

    private static float lastNeighborRelationSum = 0.0f;

    /** Summed relations from all independent neighbouring countries (latest evaluation). */
    public static float getNeighborRelationSum(int civID) {
        getNeighborhoodThreatLevel(civID);
        return lastNeighborRelationSum;
    }

    /**
     * Strategic posture from the SUM of relations across all independent
     * neighbouring countries (positive neighbours offset hostile ones), not a
     * majority count: sum <= -100 => TotalMobilization (4), <= -50 =>
     * FullMobilization (3); power and aggression traits drive the lower tiers.
     * Island nations fall back to cached in-range neighbours. Allocation-free
     * per call via generation-stamped scratch arrays.
     */
    public static int getNeighborhoodThreatLevel(int civID) {
        if (civID <= 0 || civID >= CFG.core.getCivsSize()) return 0;
        Civilization civ = CFG.core.getCiv(civID);
        if (civ.getNumOfProvs() <= 0) return 0;
        int civsSize = CFG.core.getCivsSize();
        if (neighbourMark.length < civsSize) {
            neighbourMark = new int[civsSize];
            neighbourList = new int[civsSize];
        }
        int gen = ++neighbourGeneration;
        if (gen == Integer.MAX_VALUE) {
            Arrays.fill(neighbourMark, 0);
            neighbourGeneration = gen = 1;
        }
        int nNeighbours = 0;
        for (int p = 0; p < civ.getNumOfProvs(); ++p) {
            Province prov = CFG.core.getProv(civ.getProvID(p));
            for (int k = 0; k < prov.getNeighProvincesSize(); ++k) {
                int nbID = CFG.core.getProv(prov.getNeighProvinces(k)).getCivId();
                if (nbID <= 0 || nbID == civID || neighbourMark[nbID] == gen) continue;
                neighbourMark[nbID] = gen;
                neighbourList[nNeighbours++] = nbID;
            }
        }
        if (nNeighbours == 0) {
            for (int k = 0; k < civ.civsInRange.size(); ++k) {
                int nbID = civ.civsInRange.get(k).iCivID;
                if (nbID <= 0 || nbID >= neighbourMark.length || nbID == civID || neighbourMark[nbID] == gen) continue;
                neighbourMark[nbID] = gen;
                neighbourList[nNeighbours++] = nbID;
                if (nNeighbours >= 8) break;
            }
        }
        if (nNeighbours == 0) {
            lastNeighborRelationSum = 0.0f;
            return 0;
        }
        double ownStrength = Math.max(1.0, (double)civ.iBudget + (double)civ.getNumberOfUnits());
        float relationSum = 0.0f;
        double threat = 0.0;
        for (int i = 0; i < nNeighbours; ++i) {
            int nbID = neighbourList[i];
            Civilization nb = CFG.core.getCiv(nbID);
            if (nb.getNumOfProvs() <= 0 || nb.getAlliance() > 0 && nb.getAlliance() == civ.getAlliance()) continue;
            if (nb.getPuppetOfCiv() == civID || civ.getPuppetOfCiv() == nbID) continue;
            boolean atWar = CFG.core.getCivsAtWar(civID, nbID);
            float rel = civ.getRelationD(nbID);
            // Sum relations from ALL independent neighbours: friendly neighbours
            // offset hostile ones, so a majority of enemies is not enough by itself.
            relationSum += atWar ? Math.min(rel, -100.0f) : rel;
            boolean negative = atWar || rel < 0.0f;
            if (!negative) continue;
            boolean hostile = atWar || rel < -20.0f;
            double ratio = Math.min(4.0, ((double)nb.iBudget + (double)nb.getNumberOfUnits()) / ownStrength);
            float traitAggr = nb.civGD.civPers == null ? 0.5f : Math.max(0.0f, Math.min(1.0f, nb.civGD.civPers.AI_CIV_AGGRESSION));
            float behaviourAggr = Math.min(1.0f, Math.max(0.0f, nb.civGD.civAggressionLevel) / 5.0f);
            threat += (atWar ? 2.0 : hostile ? 1.2 : 0.4) * (0.5 + traitAggr + behaviourAggr) * ratio;
        }
        lastNeighborRelationSum = relationSum;
        age.of.civilizations2.jakowski.lukasz.GameValues.GV_MilitaryRealism gv = GameValues.gvMilitaryRealism;
        int level;
        if (relationSum <= gv.MOBILIZATION_EMERGENCY_RELATION_SUM) level = 5; // EmergencyLevy
        else if (relationSum <= gv.MOBILIZATION_TOTAL_RELATION_SUM) level = 4; // TotalMobilization
        else if (relationSum <= gv.MOBILIZATION_FULL_RELATION_SUM) level = 3; // FullMobilization
        else if (relationSum <= gv.MOBILIZATION_PARTIAL_RELATION_SUM) level = 2; // PartialMobilization
        else if (relationSum <= gv.MOBILIZATION_ALERT_RELATION_SUM) level = 1; // Alert
        else if (relationSum <= gv.MOBILIZATION_PEACE_RELATION_SUM) level = 0; // Peace
        else if (relationSum <= gv.MOBILIZATION_ADVANCED_RELATION_SUM) level = 6; // AdvancedArmy
        else if (relationSum <= gv.MOBILIZATION_PROFESSIONAL_RELATION_SUM) level = 7; // ProfessionalArmy
        else level = 8; // EliteArmy
        // Power/aggression-weighted threat still raises readiness in the
        // borderline bands, but never strips a peaceful civilisation of its
        // army-quality benefit entirely unless a great power is hostile.
        if (relationSum <= gv.MOBILIZATION_PEACE_RELATION_SUM) {
            if (threat >= 1.2f) level = Math.max(level, 2);
            else if (threat >= 0.5f) level = Math.max(level, 1);
        } else if (threat >= 1.2f && level > 6) {
            level = 6;
        }
        return Math.max(0, Math.min(GameValues.gvMilitaryRealism.MOBILIZATION_RECRUIT_COST.length - 1, level));
    }

    public static int getRecruitCost(int provinceID, int civID, boolean instantly) {
        int armouryReduction = CFG.core.getProv(provinceID).getLvlOfArmoury() > 0 ? GameValues.gvBuildingArmoury.COST_OF_RECRUIT_ARMY_GOLD_PER_UNIT_REDUCTION * CFG.core.getProv(provinceID).getLvlOfArmoury() : 0;
        float base = (float)GameValues.gvArmyRecruit.COST_OF_RECRUIT_ARMY_GOLD_PER_UNIT * (instantly ? GameValues.gvArmyRecruit.COST_OF_RECRUIT_ARMY_GOLD_PER_UNIT_CONSCRIPT_EXTRA : 1.0f) - (float)armouryReduction;
        if (!isEnabled()) return Math.max(1, (int)base);
        if (civID <= 0) civID = CFG.core.getProv(provinceID).getCivId();
        return Math.max(1, (int)Math.ceil(base * getRecruitCostFactor(civID) * Math.max(0.5f, 1.0f - age.of.civilizations2.jakowski.lukasz.BuildingCatalog.getCivEffect(civID, age.of.civilizations2.jakowski.lukasz.BuildingCatalog.EFFECT_RECRUIT_DISCOUNT))));
    }

    public static float getRecruitCostFactor(int civID) {
        if (!isEnabled() || civID <= 0 || civID >= CFG.core.getCivsSize()) return 1.0f;
        ensureCivCache(civID);
        return civCacheRecruitCostFactor[civID];
    }

    public static float getMilitaryUpkeepFactor(int civID) {
        if (!isEnabled() || civID <= 0 || civID >= CFG.core.getCivsSize()) return 1.0f;
        ensureCivCache(civID);
        return civCacheUpkeepFactor[civID];
    }

    public static float getAttackBonusPercent(int civID) {
        if (!isEnabled()) return 0.0f;
        return getArray(GameValues.gvMilitaryRealism.MOBILIZATION_ATTACK_BONUS, getMobilizationLevel(civID), 0.0f);
    }

    public static float getDefenseBonusPercent(int civID) {
        if (!isEnabled()) return 0.0f;
        return getArray(GameValues.gvMilitaryRealism.MOBILIZATION_DEFENSE_BONUS, getMobilizationLevel(civID), 0.0f);
    }

    private static float getWorldEcoPerPop() {
        if (cachedTurnID == GameCalendar.TURNID) return cachedWorldEcoPerPop;
        long eco = 0L;
        long pop = 0L;
        for (int i = CFG.core.getNextAliveCiv(1); i >= 0; i = CFG.core.getNextAliveCiv(i + 1)) {
            Civilization civ = CFG.core.getCiv(i);
            eco += Math.max(0L, civ.countEco());
            pop += Math.max(0L, civ.countPop());
        }
        cachedWorldEcoPerPop = pop > 0L ? Math.max(0.0001f, (float)eco / (float)pop) : 1.0f;
        cachedTurnID = GameCalendar.TURNID;
        return cachedWorldEcoPerPop;
    }

    private static float getCivEcoPerPop(int civID) {
        ensureCivCache(civID);
        return civCacheEcoPerPop[civID];
    }

    private static void ensureCivCache(int civID) {
        ensureCivCacheSize();
        Civilization civ = CFG.core.getCiv(civID);
        int level = getMobilizationLevel(civID);
        long units = civ.getNumberOfUnits();
        if (civCacheTurn[civID] == GameCalendar.TURNID && civCacheLevel[civID] == level && civCacheUnits[civID] == units) return;
        long pop = Math.max(1L, civ.countPop());
        long eco = Math.max(1L, civ.countEco());
        float ecoPerPop = Math.max(0.0001f, (float)eco / (float)pop);
        float recruitFactor = getArray(GameValues.gvMilitaryRealism.MOBILIZATION_RECRUIT_COST, level, 1.0f);
        float world = getWorldEcoPerPop();
        if (ecoPerPop < world) {
            float poverty = Math.max(0.0f, Math.min(1.0f, 1.0f - ecoPerPop / world));
            recruitFactor *= 1.0f - poverty * GameValues.gvMilitaryRealism.LOW_ECONOMY_RECRUIT_COST_REDUCTION_MAX;
        } else if (world > 0.0f) {
            float wealth = Math.max(0.0f, ecoPerPop / world - 1.0f);
            recruitFactor *= 1.0f + Math.min(GameValues.gvMilitaryRealism.HIGH_ECONOMY_RECRUIT_COST_INCREASE_MAX, wealth * GameValues.gvMilitaryRealism.HIGH_ECONOMY_RECRUIT_COST_INCREASE);
        }
        float upkeepFactor = getArray(GameValues.gvMilitaryRealism.MOBILIZATION_UPKEEP, level, 1.0f);
        if (ecoPerPop < world) {
            float poverty = Math.max(0.0f, Math.min(1.0f, 1.0f - ecoPerPop / world));
            upkeepFactor *= 1.0f - poverty * GameValues.gvMilitaryRealism.LOW_ECONOMY_RECRUIT_COST_REDUCTION_MAX;
        } else if (world > 0.0f) {
            float wealth = Math.max(0.0f, ecoPerPop / world - 1.0f);
            upkeepFactor *= 1.0f + Math.min(GameValues.gvMilitaryRealism.HIGH_ECONOMY_RECRUIT_COST_INCREASE_MAX, wealth * GameValues.gvMilitaryRealism.HIGH_ECONOMY_RECRUIT_COST_INCREASE);
        }
        float armyShare = (float)units / (float)pop;
        float over = Math.max(0.0f, armyShare - GameValues.gvMilitaryRealism.LOGISTICS_ARMY_POPULATION_THRESHOLD);
        upkeepFactor *= 1.0f + Math.min(GameValues.gvMilitaryRealism.LOGISTICS_UPKEEP_MAX, over * GameValues.gvMilitaryRealism.LOGISTICS_UPKEEP_PER_OVER_THRESHOLD);

        civCacheTurn[civID] = GameCalendar.TURNID;
        civCacheLevel[civID] = level;
        civCacheUnits[civID] = units;
        civCachePop[civID] = pop;
        civCacheEco[civID] = eco;
        civCacheEcoPerPop[civID] = ecoPerPop;
        civCacheRecruitCostFactor[civID] = Math.max(0.1f, recruitFactor);
        civCacheUpkeepFactor[civID] = Math.max(0.25f, upkeepFactor);
    }

    private static void ensureCivCacheSize() {
        int civsSize = CFG.core.getCivsSize();
        if (civCacheTurn.length >= civsSize) return;
        int oldSize = civCacheTurn.length;
        int newSize = Math.max(civsSize, oldSize * 2 + 8);
        civCacheTurn = Arrays.copyOf(civCacheTurn, newSize);
        civCacheLevel = Arrays.copyOf(civCacheLevel, newSize);
        civCacheUnits = Arrays.copyOf(civCacheUnits, newSize);
        civCachePop = Arrays.copyOf(civCachePop, newSize);
        civCacheEco = Arrays.copyOf(civCacheEco, newSize);
        civCacheEcoPerPop = Arrays.copyOf(civCacheEcoPerPop, newSize);
        civCacheRecruitCostFactor = Arrays.copyOf(civCacheRecruitCostFactor, newSize);
        civCacheUpkeepFactor = Arrays.copyOf(civCacheUpkeepFactor, newSize);
        Arrays.fill(civCacheTurn, oldSize, newSize, -1);
    }

    public static void invalidateCiv(int civID) {
        if (civID > 0 && civID < civCacheTurn.length) {
            civCacheTurn[civID] = -1;
        }
    }

    private static float getArray(float[] values, int index, float fallback) {
        if (values == null || index < 0 || index >= values.length) return fallback;
        return values[index];
    }
}
