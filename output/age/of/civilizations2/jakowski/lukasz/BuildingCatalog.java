package age.of.civilizations2.jakowski.lukasz;

/**
 * Data-driven catalogue of additional era/tech-gated building types (R13.94).
 *
 * Save-compatible: levels live in a single additive {@code int[] extraBuildingLevels}
 * on {@code Province_Save_GD}; old saves deserialize it as null/empty (level 0).
 * Effects are applied through existing economy/growth/research/recruit/defence
 * hooks via {@link #getEffect(Province, int)}, without changing any existing
 * serialized field or ConstructionType ordinal.
 */
public final class BuildingCatalog {
    public static final int EFFECT_TAX = 0;
    public static final int EFFECT_PRODUCTION = 1;
    public static final int EFFECT_GROWTH = 2;
    public static final int EFFECT_RESEARCH = 3;
    public static final int EFFECT_RECRUIT_DISCOUNT = 4;
    public static final int EFFECT_UPKEEP_REDUCTION = 5;
    public static final int EFFECT_DEFENSE = 6;
    public static final int EFFECT_COUNT = 7;

    public static final class BuildingType {
        public final int id;
        public final String name;
        public final int era;
        public final float minTech;
        public final int maxLevel;
        public final float baseCost;
        public final int effect;
        public final float effectPerLevel;

        BuildingType(int id, String name, int era, float minTech, int maxLevel,
                     float baseCost, int effect, float effectPerLevel) {
            this.id = id;
            this.name = name;
            this.era = era;
            this.minTech = minTech;
            this.maxLevel = maxLevel;
            this.baseCost = baseCost;
            this.effect = effect;
            this.effectPerLevel = effectPerLevel;
        }
    }

    // 15 new building types across 5 historical eras (3 per era).
    private static final String[][] NAMES = {
        {"Granary", "Barracks", "WatchPost"},
        {"Hospital", "Guildhall", "Monastery"},
        {"Bank", "Observatory", "Foundry"},
        {"Factory", "PowerPlant", "RailDepot"},
        {"ResearchInstitute", "AirBase", "CyberCenter"}
    };
    private static final int[][] EFFECTS = {
        {EFFECT_GROWTH, EFFECT_RECRUIT_DISCOUNT, EFFECT_DEFENSE},
        {EFFECT_GROWTH, EFFECT_TAX, EFFECT_RESEARCH},
        {EFFECT_TAX, EFFECT_RESEARCH, EFFECT_PRODUCTION},
        {EFFECT_PRODUCTION, EFFECT_PRODUCTION, EFFECT_UPKEEP_REDUCTION},
        {EFFECT_RESEARCH, EFFECT_DEFENSE, EFFECT_TAX}
    };

    public static final int TYPE_COUNT = 15;
    private static final BuildingType[] TYPES = new BuildingType[TYPE_COUNT];

    static {
        for (int era = 0; era < 5; ++era) {
            for (int k = 0; k < 3; ++k) {
                int id = era * 3 + k;
                int maxLvl = era >= 3 ? 5 : 4;
                float tech = era * 0.6f + 0.1f;
                float baseCost = 0.035f + era * 0.025f + k * 0.008f;
                float effectVal = 0.03f + era * 0.015f;
                TYPES[id] = new BuildingType(id, NAMES[era][k], era, tech, maxLvl,
                        baseCost, EFFECTS[era][k], effectVal);
            }
        }
    }

    private static float[][] civEffects = new float[0][EFFECT_COUNT];
    private static float[][] provinceEffects = new float[0][EFFECT_COUNT];
    private static int cacheTurn = -1;

    private BuildingCatalog() {}

    public static void invalidateCache() {
        cacheTurn = -1;
    }

    /** One O(provinces) pass per turn; O(1) per province/civ/effect lookup afterwards. */
    private static void refreshCivEffects() {
        if (cacheTurn == GameCalendar.TURNID) return;
        int civs = CFG.core.getCivsSize();
        int provs = CFG.core.getProvinSize();
        if (civEffects.length < civs) civEffects = new float[civs][EFFECT_COUNT];
        if (provinceEffects.length < provs) provinceEffects = new float[provs][EFFECT_COUNT];
        for (int i = 0; i < civs; ++i) {
            for (int e = 0; e < EFFECT_COUNT; ++e) civEffects[i][e] = 0.0f;
        }
        for (int p = 0; p < provs; ++p) {
            for (int e = 0; e < EFFECT_COUNT; ++e) provinceEffects[p][e] = 0.0f;
            Province prov = CFG.core.getProv(p);
            if (prov.provGD == null || prov.provGD.extraBuildingLevels == null) continue;
            int[] levels = prov.provGD.extraBuildingLevels;
            for (int i = 0; i < Math.min(levels.length, TYPE_COUNT); ++i) {
                if (levels[i] <= 0) continue;
                BuildingType t = TYPES[i];
                provinceEffects[p][t.effect] += t.effectPerLevel * levels[i];
            }
            int c = prov.getCivId();
            if (c > 0 && c < civs) {
                for (int e = 0; e < EFFECT_COUNT; ++e) civEffects[c][e] += provinceEffects[p][e];
            }
        }
        cacheTurn = GameCalendar.TURNID;
    }

    public static float getCivEffect(int civID, int effectType) {
        if (civID <= 0 || effectType < 0 || effectType >= EFFECT_COUNT) return 0.0f;
        refreshCivEffects();
        return civID < civEffects.length ? civEffects[civID][effectType] : 0.0f;
    }

    public static BuildingType get(int id) {
        return id >= 0 && id < TYPE_COUNT ? TYPES[id] : null;
    }

    public static int getLevel(Province prov, int id) {
        if (prov == null || prov.provGD == null || prov.provGD.extraBuildingLevels == null) return 0;
        int[] levels = prov.provGD.extraBuildingLevels;
        return id >= 0 && id < levels.length ? Math.max(0, levels[id]) : 0;
    }

    public static void setLevel(Province prov, int id, int level) {
        if (prov == null || prov.provGD == null) return;
        int[] levels = prov.provGD.extraBuildingLevels;
        if (levels == null || levels.length < TYPE_COUNT) {
            int[] next = new int[TYPE_COUNT];
            if (levels != null) System.arraycopy(levels, 0, next, 0, Math.min(levels.length, TYPE_COUNT));
            levels = prov.provGD.extraBuildingLevels = next;
        }
        if (id >= 0 && id < TYPE_COUNT) levels[id] = Math.max(0, Math.min(TYPES[id].maxLevel, level));
        invalidateCache();
    }

    /** O(1) cached additive effect of all extra buildings in a province. */
    public static float getEffect(Province prov, int effectType) {
        if (prov == null || effectType < 0 || effectType >= EFFECT_COUNT) return 0.0f;
        refreshCivEffects();
        int p = prov.getProvID();
        return p >= 0 && p < provinceEffects.length ? provinceEffects[p][effectType] : 0.0f;
    }

    public static boolean isUnlocked(int[] unlocked, int id) {
        if (unlocked == null) return false;
        for (int i = 0; i < unlocked.length; ++i) {
            if (unlocked[i] == id) return true;
        }
        return false;
    }

    public static int[] unlock(int[] unlocked, int id) {
        if (isUnlocked(unlocked, id)) return unlocked;
        int[] next = new int[(unlocked == null ? 0 : unlocked.length) + 1];
        if (unlocked != null) System.arraycopy(unlocked, 0, next, 0, unlocked.length);
        next[next.length - 1] = id;
        return next;
    }

    /** Total extra building levels in a province (map/UI indicator, null-safe). */
    public static int getProvinceBuildingTotal(Province prov) {
        if (prov == null || prov.provGD == null || prov.provGD.extraBuildingLevels == null) return 0;
        int[] levels = prov.provGD.extraBuildingLevels;
        int total = 0;
        for (int i = 0; i < Math.min(levels.length, TYPE_COUNT); ++i) total += Math.max(0, levels[i]);
        return total;
    }

    /** Economy-anchored construction cost for one level of an extra building. */
    public static int getBuildCost(Province prov, int id, int currentLevel) {
        BuildingType t = get(id);
        if (t == null || prov == null) return Integer.MAX_VALUE;
        float income = Math.max(0.0f, prov.incomeTaxation + prov.incomeProduction);
        if (prov.getCivId() > 0 && prov.getCivId() < CFG.core.getCivsSize()) {
            Civilization civ = CFG.core.getCiv(prov.getCivId());
            income += 0.5f * Math.max(0.0f, (float)civ.iBudget / (float)Math.max(1, civ.getNumOfProvs()));
        }
        float anchor = Math.max(25.0f, income);
        float raw = anchor * t.baseCost * (1.0f + currentLevel * 0.75f)
                * (1.0f + CFG.terrainTypesManager.getBuildCost(prov.getTerrainTypeID()));
        return raw > (float)Integer.MAX_VALUE ? Integer.MAX_VALUE : Math.max(50, (int)raw);
    }
}
