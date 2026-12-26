package age.of.civilizations2.jakowski.lukasz;

/**
 * 50 categorized building types (R13.96): 10 legacy + 40 additive types.
 *
 * Categories: 0 Economy, 1 Military, 2 Science, 3 Infrastructure, 4 Civic (10 each).
 * IDs 0..9 wrap the original serialized province fields (Farm, Workshop, etc.),
 * so the R13.90 income-anchored cost/level reworks and all old saves remain valid.
 * IDs 10..49 live in a single additive {@code int[] extraBuildingLevels} on
 * {@code Province_Save_GD} (serialVersionUID 0L; old saves deserialize null -> 0).
 *
 * Effects are aggregated once per turn into O(1) province/civ caches and wired
 * into the existing income, growth, research, recruit, upkeep and defence hooks.
 * {@code upgradesTo} defines historical upgrade chains (e.g. Watchtower ->
 * Fort -> Castle -> Bastion -> AirBase -> MissileSilo).
 */
public final class BuildingCatalog {
    public static final int TYPE_COUNT = 50;
    public static final int LEGACY_COUNT = 10;
    public static final int EXTRA_COUNT = TYPE_COUNT - LEGACY_COUNT;
    public static final int CATEGORY_COUNT = 5;
    public static final String[] CATEGORY_NAMES = {"ECONOMY", "MILITARY", "SCIENCE", "INFRASTRUCTURE", "CIVIC"};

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
        public final int category;
        public final int era;
        public float minTech;
        public final int maxLevel;
        public final float baseCost;
        public final int effect;
        public final float effectPerLevel;
        public final int upgradesTo;

        BuildingType(int id, String name, int category, int era, float minTech,
                     int maxLevel, float baseCost, int effect, float effectPerLevel, int upgradesTo) {
            this.id = id;
            this.name = name;
            this.category = category;
            this.era = era;
            this.minTech = minTech;
            this.maxLevel = maxLevel;
            this.baseCost = baseCost;
            this.effect = effect;
            this.effectPerLevel = effectPerLevel;
            this.upgradesTo = upgradesTo;
        }
    }

    // 10 legacy types (IDs match ConstructionType ordinals) + 40 additive types = 50 total (10 per category).
    private static final String[] NAMES = {
        "Port", "Watchtower", "Fort", "Farm", "Library", "Armoury", "Workshop", "Supply Camp", "Market", "Air Defense",
        "Granary", "Bank", "Plantation", "Mine", "Factory", "Stock Exchange",
        "Barracks", "Castle", "Bastion", "Tank Factory", "Air Base",
        "Academy", "University", "Observatory", "Laboratory", "Research Institute", "Archive", "Think Tank", "Cyber Lab", "Space Center",
        "Road", "Bridge", "Railway", "Aqueduct", "Dam", "Power Plant", "Telegraph", "Airport", "Highway", "Maglev",
        "Town Hall", "Hospital", "School", "Temple", "Monument", "Court", "Press", "Theatre", "Stadium", "World Congress"
    };
    private static final int[] CATEGORY_OF = {
        0, 1, 1, 0, 2, 1, 0, 1, 0, 1,
        0, 0, 0, 0, 0, 0,
        1, 1, 1, 1, 1,
        2, 2, 2, 2, 2, 2, 2, 2, 2,
        3, 3, 3, 3, 3, 3, 3, 3, 3, 3,
        4, 4, 4, 4, 4, 4, 4, 4, 4, 4
    };
    private static final int[] EFFECTS = {
        EFFECT_PRODUCTION, EFFECT_DEFENSE, EFFECT_DEFENSE, EFFECT_GROWTH, EFFECT_RESEARCH, EFFECT_RECRUIT_DISCOUNT, EFFECT_PRODUCTION, EFFECT_UPKEEP_REDUCTION, EFFECT_TAX, EFFECT_DEFENSE,
        EFFECT_GROWTH, EFFECT_TAX, EFFECT_PRODUCTION, EFFECT_PRODUCTION, EFFECT_PRODUCTION, EFFECT_TAX,
        EFFECT_RECRUIT_DISCOUNT, EFFECT_DEFENSE, EFFECT_DEFENSE, EFFECT_PRODUCTION, EFFECT_DEFENSE,
        EFFECT_RESEARCH, EFFECT_RESEARCH, EFFECT_RESEARCH, EFFECT_RESEARCH, EFFECT_RESEARCH, EFFECT_RESEARCH, EFFECT_RESEARCH, EFFECT_RESEARCH, EFFECT_RESEARCH,
        EFFECT_TAX, EFFECT_TAX, EFFECT_PRODUCTION, EFFECT_GROWTH, EFFECT_PRODUCTION, EFFECT_PRODUCTION, EFFECT_TAX, EFFECT_TAX, EFFECT_TAX, EFFECT_PRODUCTION,
        EFFECT_TAX, EFFECT_GROWTH, EFFECT_RESEARCH, EFFECT_GROWTH, EFFECT_TAX, EFFECT_TAX, EFFECT_RESEARCH, EFFECT_GROWTH, EFFECT_GROWTH, EFFECT_TAX
    };
    // Historical upgrade chains (e.g. Watchtower -> Fort -> Castle -> Bastion -> Air Base).
    private static final int[] UPGRADES_TO = {
        8, 2, 17, 10, 22, 16, 14, 16, 11, 20,
        11, 15, 14, 14, 15, -1,
        18, 18, 20, 20, -1,
        23, 24, 25, 26, 27, 28, 28, 29, -1,
        32, 33, 35, 34, 35, 38, 38, 39, 39, -1,
        41, 42, 26, 47, 47, 46, 47, 48, 49, -1
    };

    private static final BuildingType[] TYPES = new BuildingType[TYPE_COUNT];

    static {
        for (int id = 0; id < TYPE_COUNT; ++id) {
            int category = CATEGORY_OF[id];
            int step = id < LEGACY_COUNT ? Math.min(9, id % 10) : (id - LEGACY_COUNT) % 10;
            int era = Math.min(4, step / 2);
            // R14.24: vanilla tech-level scale is 0.00..3.00 (MAX_TECHNOLOGY_LEVEL),
            // NOT calendar years. Keep all 50 types reachable within that range.
            float minTech = id < LEGACY_COUNT ? 0.0f : era * 0.45f + (step % 2) * 0.15f;
            int maxLevel = id < LEGACY_COUNT ? age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getBuildingLegacyMaxLevel(id) : (era >= 3 ? 5 : 4);
            float baseCost = 0.035f + era * 0.022f + (step % 3) * 0.006f;
            float effectVal = 0.03f + era * 0.015f + (category == 2 ? 0.01f : 0.0f);
            TYPES[id] = new BuildingType(id, NAMES[id], category, era, minTech, maxLevel,
                    baseCost, EFFECTS[id], effectVal, UPGRADES_TO[id]);
        }
        // Vanilla tech-level gates restored: buildings unlock via civilization
        // tech level and construction takes turns. Legacy 10 mirror BuildingsManager.
        TYPES[0].minTech = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBuildingPort.PORT_TECHNOLOGY_LEVEL[1];
        TYPES[1].minTech = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBuildingWatchTower.TOWER_TECHNOLOGY_LEVEL[1];
        TYPES[2].minTech = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBuildingFort.FORT_TECH_LEVEL[1];
        TYPES[3].minTech = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBuildingFarm.FARM_TECHNOLOGY_LEVEL[1];
        TYPES[4].minTech = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBuildingLibrary.LIBRARY_TECH_LEVEL[1];
        TYPES[5].minTech = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBuildingArmoury.ARMOURY_TECH_LEVEL[1];
        TYPES[6].minTech = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBuildingWorkshop.WORKSHOP_TECHNOLOGY_LEVEL[1];
        TYPES[7].minTech = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBuildingSupplyCamp.SUPPLY_TECH_LEVEL[1];
        TYPES[8].minTech = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBuildingMarket.MARKET_TECHNOLOGY_LEVEL[1];
        TYPES[9].minTech = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAirDefense.AIR_DEFENSE_TECH_LEVEL[1];
    }

    private static float[][] provinceEffects = new float[0][EFFECT_COUNT];
    private static float[][] civEffects = new float[0][EFFECT_COUNT];
    private static int cacheTurn = -1;

    private BuildingCatalog() {}

    public static BuildingType get(int id) {
        return id >= 0 && id < TYPE_COUNT ? TYPES[id] : null;
    }

    public static long researchCost(int id) {
        return 100L + (long)id * 35L;
    }

    public static void invalidateCache() { cacheTurn = -1; }

    public static int getLevel(Province prov, int id) {
        if (prov == null || id < 0 || id >= TYPE_COUNT || prov.provGD == null) return 0;
        if (id < LEGACY_COUNT) return Math.max(0, age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getLegacyLevel(prov, id));
        int[] levels = prov.provGD.extraBuildingLevels;
        int idx = id - LEGACY_COUNT;
        return levels != null && idx < levels.length ? Math.max(0, levels[idx]) : 0;
    }

    public static void setLevel(Province prov, int id, int level) {
        if (prov == null || id < 0 || id >= TYPE_COUNT || prov.provGD == null) return;
        if (id < LEGACY_COUNT) {
            age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.setLegacyLevel(prov, id, level);
        } else {
            int[] levels = prov.provGD.extraBuildingLevels;
            if (levels == null || levels.length < EXTRA_COUNT) {
                int[] next = new int[EXTRA_COUNT];
                if (levels != null) System.arraycopy(levels, 0, next, 0, Math.min(levels.length, EXTRA_COUNT));
                levels = prov.provGD.extraBuildingLevels = next;
            }
            levels[id - LEGACY_COUNT] = Math.max(0, Math.min(TYPES[id].maxLevel, level));
        }
        invalidateCache();
    }

    /** Real native icon for any of the 50 building types (category-based for extra types). */
    public static int iconOf(int id) {
        switch (id) {
            case 0: return age.of.civilizations2.jakowski.lukasz.Images.bPort;
            case 1: return age.of.civilizations2.jakowski.lukasz.Images.bTower;
            case 2: return age.of.civilizations2.jakowski.lukasz.Images.bFort;
            case 3: return age.of.civilizations2.jakowski.lukasz.Images.bFarm;
            case 4: return age.of.civilizations2.jakowski.lukasz.Images.bLibrary;
            case 5: return age.of.civilizations2.jakowski.lukasz.Images.bArmoury;
            case 6: return age.of.civilizations2.jakowski.lukasz.Images.bWorkshop;
            case 7: return age.of.civilizations2.jakowski.lukasz.Images.bSupply;
            case 8: return age.of.civilizations2.jakowski.lukasz.Images.bMarket;
            case 9: return age.of.civilizations2.jakowski.lukasz.Images.bFort;
            default:
                BuildingType bt = get(id);
                if (bt == null) return age.of.civilizations2.jakowski.lukasz.Images.bMarket;
                switch (bt.category) {
                    case 0: return age.of.civilizations2.jakowski.lukasz.Images.bFarm;
                    case 1: return age.of.civilizations2.jakowski.lukasz.Images.bFort;
                    case 2: return age.of.civilizations2.jakowski.lukasz.Images.bLibrary;
                    case 3: return age.of.civilizations2.jakowski.lukasz.Images.bWorkshop;
                    default: return age.of.civilizations2.jakowski.lukasz.Images.bMarket;
                }
        }
    }

    /** Short readable effect label for any of the 50 building types. */
    public static String effectLabel(int id) {
        BuildingType bt = get(id);
        if (bt == null) return "-";
        String stat;
        switch (bt.effect) {
            case EFFECT_TAX: stat = "Tax"; break;
            case EFFECT_PRODUCTION: stat = "Production"; break;
            case EFFECT_GROWTH: stat = "Growth"; break;
            case EFFECT_RESEARCH: stat = "Research"; break;
            case EFFECT_RECRUIT_DISCOUNT: stat = "Recruit Discount"; break;
            case EFFECT_UPKEEP_REDUCTION: stat = "Upkeep Reduction"; break;
            default: stat = "Defense"; break;
        }
        int pct = (int)(bt.effectPerLevel * 100.0f + 0.5f);
        return stat + " +" + pct + "%/Lv";
    }

    /** Vanilla tech-gated construction turns for any of the 50 building types. */
    public static int constructionTurns(int id, int nextLevel) {
        if (id < 0 || id >= TYPE_COUNT) return 1;
        if (id < LEGACY_COUNT) {
            switch (id) {
                case 0: return age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getPort_Construction(nextLevel);
                case 1: return age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getTower_Construction(nextLevel);
                case 2: return age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFort_Construction(nextLevel);
                case 3: return age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_Construction(nextLevel);
                case 4: return age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getLibrary_Construction(nextLevel);
                case 5: return age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getArmoury_Construction(nextLevel);
                case 6: return age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getWorkshop_Construction(nextLevel);
                case 7: return age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getSupply_Construction(nextLevel);
                case 8: return age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getMarket_Construction(nextLevel);
                default: return age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getAirDefense_Construction(nextLevel);
            }
        }
        return Math.max(1, 1 + nextLevel / 2 + TYPES[id].era);
    }

    /** R14.10: pending construction turns per building type (0 = none in progress). */
    public static int getConstructionTurns(Province prov, int id) {
        if (prov == null || prov.provGD == null || id < 0 || id >= TYPE_COUNT) return 0;
        int[] turns = prov.provGD.buildingConstructionTurns;
        return turns != null && id < turns.length ? Math.max(0, turns[id]) : 0;
    }

    public static void setConstructionTurns(Province prov, int id, int turns) {
        if (prov == null || prov.provGD == null || id < 0 || id >= TYPE_COUNT) return;
        int[] arr = prov.provGD.buildingConstructionTurns;
        if (arr == null || arr.length < TYPE_COUNT) {
            int[] next = new int[TYPE_COUNT];
            if (arr != null) System.arraycopy(arr, 0, next, 0, Math.min(arr.length, TYPE_COUNT));
            arr = prov.provGD.buildingConstructionTurns = next;
        }
        arr[id] = Math.max(0, turns);
    }

    /** Returns the building type id completed this turn, or -1. */
    public static int tickConstruction(Province prov) {
        if (prov == null || prov.provGD == null) return -1;
        int[] arr = prov.provGD.buildingConstructionTurns;
        if (arr == null) return -1;
        for (int id = 0; id < Math.min(TYPE_COUNT, arr.length); ++id) {
            if (arr[id] <= 0) continue;
            arr[id]--;
            if (arr[id] == 0) {
                setLevel(prov, id, getLevel(prov, id) + 1);
                ProvinceMesh.markDirty(prov.getProvID());
                return id;
            }
        }
        return -1;
    }

    /** Total building levels in a province (map/UI indicator). */
    public static int getProvinceBuildingTotal(Province prov) {
        if (prov == null || prov.provGD == null) return 0;
        int total = 0;
        for (int i = 0; i < TYPE_COUNT; ++i) total += getLevel(prov, i);
        return total;
    }

    /** Income-anchored cost, preserving R13.90 balanced legacy costs for IDs 0..9. */
    public static int getBuildCost(Province prov, int id, int currentLevel) {
        BuildingType t = get(id);
        if (t == null || prov == null) return Integer.MAX_VALUE;
        if (id < LEGACY_COUNT) return age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getLegacyBuildCost(prov, id, currentLevel + 1);
        float income = Math.max(0.0f, prov.incomeTaxation + prov.incomeProduction);
        if (prov.getCivId() > 0 && prov.getCivId() < CFG.core.getCivsSize()) {
            Civilization civ = CFG.core.getCiv(prov.getCivId());
            income += 0.5f * Math.max(0.0f, (float)civ.iBudget / (float)Math.max(1, civ.getNumOfProvs()));
        }
        float anchor = Math.max(25.0f, income);
        float raw = anchor * t.baseCost * 3.5f * (1.0f + currentLevel * 0.8f)
                * (1.0f + CFG.terrainTypesManager.getBuildCost(prov.getTerrainTypeID()));
        return raw > (float)Integer.MAX_VALUE ? Integer.MAX_VALUE : Math.max(50, (int)raw);
    }

    /** One O(provinces) pass per turn; O(1) per province/civ/effect lookup afterwards. */
    private static void refreshEffects() {
        if (cacheTurn == GameCalendar.TURNID) return;
        int civs = CFG.core.getCivsSize();
        int provs = CFG.core.getProvinSize();
        if (civEffects.length < civs) civEffects = new float[civs][EFFECT_COUNT];
        if (provinceEffects.length < provs) provinceEffects = new float[provs][EFFECT_COUNT];
        for (int i = 0; i < civs; ++i) for (int e = 0; e < EFFECT_COUNT; ++e) civEffects[i][e] = 0.0f;
        for (int p = 0; p < provs; ++p) {
            for (int e = 0; e < EFFECT_COUNT; ++e) provinceEffects[p][e] = 0.0f;
            Province prov = CFG.core.getProv(p);
            for (int id = 0; id < TYPE_COUNT; ++id) {
                int lvl = getLevel(prov, id);
                if (lvl > 0) provinceEffects[p][TYPES[id].effect] += TYPES[id].effectPerLevel * lvl;
            }
            int c = prov.getCivId();
            if (c > 0 && c < civs) {
                for (int e = 0; e < EFFECT_COUNT; ++e) civEffects[c][e] += provinceEffects[p][e];
            }
        }
        cacheTurn = GameCalendar.TURNID;
    }

    public static float getEffect(Province prov, int effectType) {
        if (prov == null || effectType < 0 || effectType >= EFFECT_COUNT) return 0.0f;
        refreshEffects();
        int p = prov.getProvID();
        return p >= 0 && p < provinceEffects.length ? provinceEffects[p][effectType] : 0.0f;
    }

    public static float getCivEffect(int civID, int effectType) {
        if (civID <= 0 || effectType < 0 || effectType >= EFFECT_COUNT) return 0.0f;
        refreshEffects();
        return civID < civEffects.length ? civEffects[civID][effectType] : 0.0f;
    }

    public static boolean isUnlocked(int[] unlocked, int id) {
        if (unlocked == null) return id < LEGACY_COUNT;
        for (int i = 0; i < unlocked.length; ++i) if (unlocked[i] == id) return true;
        return id < LEGACY_COUNT;
    }

    public static int[] unlock(int[] unlocked, int id) {
        if (isUnlocked(unlocked, id)) return unlocked;
        int[] next = new int[(unlocked == null ? 0 : unlocked.length) + 1];
        if (unlocked != null) System.arraycopy(unlocked, 0, next, 0, unlocked.length);
        next[next.length - 1] = id;
        return next;
    }

    public static String diagnosticsJson() {
        int unlockedTotal = 0;
        int extraPlaced = 0;
        try {
            for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
                if (CFG.core.isAlive(i) && CFG.core.getCiv(i).civGD.unlockedBuildingTypes != null) {
                    unlockedTotal += CFG.core.getCiv(i).civGD.unlockedBuildingTypes.length;
                }
            }
            for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                int[] l = CFG.core.getProv(p).provGD.extraBuildingLevels;
                if (l != null) for (int k = 0; k < l.length; ++k) extraPlaced += Math.max(0, l[k]);
            }
        } catch (Throwable ignore) {}
        return "\"buildingTypesTotal\":" + TYPE_COUNT
                + ",\"buildingUnlockedTotal\":" + unlockedTotal
                + ",\"extraBuildingsPlaced\":" + extraPlaced
                + ",\"buildingCategories\":" + CATEGORY_COUNT;
    }
}
