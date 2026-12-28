package age.of.civilizations2.jakowski.lukasz;

/**
 * 50 categorized building types: 10 legacy (IDs 0..9 wrap the original
 * serialized province fields) + 40 new types (IDs 10..49 in
 * Province_Save_GD.extraBuildingLevels).
 *
 * R14.31 rework:
 *  - 12 effect types (tax, production, growth, research, recruit discount,
 *    upkeep reduction, defense, attack, stability, movement, construction
 *    speed, administration cost reduction), all wired into real game hooks.
 *  - Every one of the 40 new types has a UNIQUE primary+secondary effect pair
 *    (no two building types share the same effect combination) + unique max
 *    level, per-level scaling, cost and tech gate.
 *  - Legacy max levels/scaling raised: Farm up to Lv 20 (= +335% catalog +
 *    +65% vanilla farm bonus = +400% growth), Workshop Lv 20 (+300%
 *    production), Market Lv 20 (+240% tax), Library Lv 20 (+240% research),
 *    Port Lv 18, Fort/Armoury/Supply/AirDefense Lv 15, Watchtower Lv 12.
 *  - techRequirement(id, nextLevel) interpolates linearly from minTech to
 *    MAX_TECHNOLOGY_LEVEL (3.00) at the building's max level.
 *  - Unique icon per new type via Images.extraBuildingIcons (generated PNGs).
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
    public static final int EFFECT_ATTACK = 7;
    public static final int EFFECT_STABILITY = 8;
    public static final int EFFECT_MOVEMENT = 9;
    public static final int EFFECT_CONSTRUCTION = 10;
    public static final int EFFECT_ADMIN_COST = 11;
    public static final int EFFECT_COUNT = 12;

    public static final String[] EFFECT_NAMES = {
        "Tax", "Production", "Growth", "Research", "Recruit Discount",
        "Upkeep Reduction", "Defense", "Attack", "Stability", "Movement",
        "Construction Speed", "Admin Cost Reduction"
    };

    public static final class BuildingType {
        public final int id;
        public final String name;
        public final int category;
        public final int era;
        public float minTech;
        public float maxTech;
        public final int maxLevel;
        public final float baseCost;
        public final int effect;
        public final float effectPerLevel;
        public final int effect2;
        public final float effect2PerLevel;
        public final int upgradesTo;

        BuildingType(int id, String name, int category, int era, float minTech,
                     int maxLevel, float baseCost, int effect, float effectPerLevel,
                     int effect2, float effect2PerLevel, int upgradesTo) {
            this.id = id;
            this.name = name;
            this.category = category;
            this.era = era;
            this.minTech = minTech;
            this.maxLevel = maxLevel;
            this.baseCost = baseCost;
            this.effect = effect;
            this.effectPerLevel = effectPerLevel;
            this.effect2 = effect2;
            this.effect2PerLevel = effect2PerLevel;
            this.upgradesTo = upgradesTo;
        }
    }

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
    private static final int E = -1;
    private static final int T = EFFECT_TAX;
    private static final int P = EFFECT_PRODUCTION;
    private static final int G = EFFECT_GROWTH;
    private static final int R = EFFECT_RESEARCH;
    private static final int RC = EFFECT_RECRUIT_DISCOUNT;
    private static final int U = EFFECT_UPKEEP_REDUCTION;
    private static final int D = EFFECT_DEFENSE;
    private static final int A = EFFECT_ATTACK;
    private static final int S = EFFECT_STABILITY;
    private static final int M = EFFECT_MOVEMENT;
    private static final int C = EFFECT_CONSTRUCTION;
    private static final int AD = EFFECT_ADMIN_COST;

    // Primary + secondary effect per type. R14.31: every new type (10..49) has
    // a unique {primary, secondary} pair; legacy types use vanilla role + boost.
    private static final int[] E1 = {
        P, D, D, G, R, RC, P, U, T, D,
        G, T, G, P, P, T,
        RC, D, D, A, A,
        R, R, R, R, R, R, R, R, R,
        T, P, P, G, P, P, T, T, T, M,
        T, G, S, S, S, AD, R, G, G, G
    };
    private static final float[] E1_PER_LEVEL = {
        0.08f, 0.05f, 0.08f, 0.1675f, 0.12f, 0.04f, 0.15f, 0.03f, 0.12f, 0.09f,
        0.07f, 0.09f, 0.06f, 0.10f, 0.08f, 0.10f,
        0.05f, 0.09f, 0.07f, 0.08f, 0.06f,
        0.08f, 0.09f, 0.07f, 0.08f, 0.10f, 0.06f, 0.09f, 0.08f, 0.12f,
        0.05f, 0.05f, 0.06f, 0.08f, 0.09f, 0.10f, 0.05f, 0.07f, 0.06f, 0.10f,
        0.05f, 0.09f, 0.05f, 0.07f, 0.05f, 0.08f, 0.05f, 0.04f, 0.05f, 0.05f
    };
    private static final int[] E2 = {
        T, M, E, E, E, A, AD, M, AD, A,
        S, U, P, C, A, R,
        S, C, U, C, M,
        RC, G, S, P, C, AD, U, M, D,
        S, M, S, C, RC, U, C, M, G, S,
        RC, U, A, U, AD, U, A, A, RC, M
    };
    private static final float[] E2_PER_LEVEL = {
        0.04f, 0.02f, 0f, 0f, 0f, 0.03f, 0.03f, 0.02f, 0.02f, 0.02f,
        0.03f, 0.03f, 0.06f, 0.02f, 0.03f, 0.03f,
        0.03f, 0.03f, 0.03f, 0.03f, 0.04f,
        0.02f, 0.03f, 0.03f, 0.04f, 0.03f, 0.04f, 0.03f, 0.03f, 0.03f,
        0.02f, 0.05f, 0.03f, 0.03f, 0.02f, 0.02f, 0.04f, 0.06f, 0.04f, 0.03f,
        0.03f, 0.03f, 0.02f, 0.03f, 0.04f, 0.04f, 0.02f, 0.02f, 0.02f, 0.02f
    };
    // R14.31: boosted max levels (legacy much higher; extras 10-14 levels).
    private static final int[] MAX_LEVEL = {
        18, 12, 15, 20, 20, 15, 20, 15, 20, 15,
        10, 12, 10, 12, 14, 12,
        12, 12, 12, 12, 10,
        12, 12, 10, 12, 12, 10, 10, 10, 10,
        12, 10, 12, 10, 10, 12, 10, 10, 12, 10,
        12, 10, 12, 10, 10, 10, 10, 10, 10, 10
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
            // R14.32: tech gates balanced to the real in-game tech scale (megapower ceiling ~1.20).
            float minTech = id < LEGACY_COUNT ? 0.0f : 0.10f + era * 0.08f + (step % 2) * 0.04f;
            float maxTech = id < LEGACY_COUNT ? 0.0f : 0.55f + era * 0.12f + (step % 2) * 0.04f;
            float baseCost = id < LEGACY_COUNT
                    ? (0.035f + category * 0.004f + step * 0.002f)
                    : (0.035f + era * 0.022f + (step % 3) * 0.006f);
            TYPES[id] = new BuildingType(id, NAMES[id], category, era,
                    minTech, MAX_LEVEL[id], baseCost,
                    E1[id], E1_PER_LEVEL[id], E2[id], E2_PER_LEVEL[id], UPGRADES_TO[id]);
            TYPES[id].maxTech = maxTech;
        }
        // Vanilla tech gates for the 10 legacy types (kept on the 0..3 scale).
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
        // R14.32: legacy max-level tech caps (<= 1.15, reachable by a tech-focused power; normal countries ~0.6-0.8).
        TYPES[0].maxTech = 0.95f;  // Port (Lv18)
        TYPES[1].maxTech = 0.85f;  // Watchtower (Lv12)
        TYPES[2].maxTech = 0.95f;  // Fort (Lv15)
        TYPES[3].maxTech = 1.05f;  // Farm (Lv20)
        TYPES[4].maxTech = 1.15f;  // Library (Lv20)
        TYPES[5].maxTech = 0.95f;  // Armoury (Lv15)
        TYPES[6].maxTech = 1.10f;  // Workshop (Lv20)
        TYPES[7].maxTech = 0.95f;  // Supply Camp (Lv15)
        TYPES[8].maxTech = 1.05f;  // Market (Lv20)
        TYPES[9].maxTech = 1.15f;  // Air Defense (Lv15)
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

    /** Real native icon for any of the 50 building types. */
    public static int iconOf(int id) {
        if (id >= LEGACY_COUNT && id < TYPE_COUNT) {
            int[] extra = age.of.civilizations2.jakowski.lukasz.Images.extraBuildingIcons;
            int idx = id - LEGACY_COUNT;
            if (extra != null && idx >= 0 && idx < extra.length && extra[idx] > 0) {
                return extra[idx];
            }
        }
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

    public static String effectName(int effect) {
        return effect >= 0 && effect < EFFECT_COUNT ? EFFECT_NAMES[effect] : "";
    }

    private static String fmtPct(float v) {
        float p = v * 100.0f;
        int ip = (int)Math.round(p);
        if (Math.abs(p - ip) < 0.05f) return String.valueOf(ip);
        return String.format(java.util.Locale.ROOT, "%.1f", p);
    }

    /** Short readable effect label (both primary and secondary effects). */
    public static String effectLabel(int id) {
        BuildingType bt = get(id);
        if (bt == null) return "-";
        String s = effectName(bt.effect) + " +" + fmtPct(bt.effectPerLevel) + "%/Lv";
        if (bt.effect2 >= 0 && bt.effect2PerLevel > 0f) {
            s += " | " + effectName(bt.effect2) + " +" + fmtPct(bt.effect2PerLevel) + "%/Lv";
        }
        return s;
    }

    /** Current total bonus at a given level for both effects, e.g. "Growth +70% | Stability +30%". */
    public static String currentBonusText(int id, int level) {
        BuildingType bt = get(id);
        if (bt == null) return "-";
        int lvl = Math.max(0, level);
        String s = effectName(bt.effect) + " +" + CFG.getPrecision2(bt.effectPerLevel * lvl * 100.0f, 100) + "%";
        if (bt.effect2 >= 0 && bt.effect2PerLevel > 0f) {
            s += " | " + effectName(bt.effect2) + " +" + CFG.getPrecision2(bt.effect2PerLevel * lvl * 100.0f, 100) + "%";
        }
        return s;
    }

    /**
     * R14.32: tech required for nextLevel, linear from the type's first-level gate
     * to its max-level cap (legacy 0.85-1.15, new types 0.55-1.07). Never above the
     * reachable megapower scale (~1.20), unlike the old naive 3.00 interpolation.
     */
    public static float techRequirement(int id, int nextLevel) {
        BuildingType bt = get(id);
        if (bt == null) return 0.0f;
        int lv = Math.max(1, Math.min(bt.maxLevel, nextLevel));
        if (bt.maxLevel <= 1) return Math.min(bt.minTech, bt.maxTech);
        float t = (float)(lv - 1) / (float)(bt.maxLevel - 1);
        float req = bt.minTech + (bt.maxTech - bt.minTech) * t;
        float maxTech = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvTechnology.MAX_TECHNOLOGY_LEVEL;
        return Math.max(0.0f, Math.min(maxTech, req));
    }

    /** R14.32: physical province eligibility (Port only on land provinces adjacent to sea; never on sea/wasteland). */
    public static boolean isBuildableInProvince(Province prov, int id) {
        if (prov == null || id < 0 || id >= TYPE_COUNT) return false;
        if (prov.getSeaProv() || prov.getWastelandLvl() >= 0) return false;
        if (id == 0) {
            return prov.getLvlOfPort() >= 0 && prov.getNeighSeaProvincesSize() > 0;
        }
        return true;
    }

    /** Vanilla tech-gated construction turns for any of the 50 building types. */
    public static int constructionTurns(int id, int nextLevel) {
        if (id < 0 || id >= TYPE_COUNT) return 1;
        if (id < LEGACY_COUNT && nextLevel <= age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getBuildingLegacyMaxLevel(id)) {
            int vanilla;
            switch (id) {
                case 0: vanilla = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getPort_Construction(nextLevel); break;
                case 1: vanilla = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getTower_Construction(nextLevel); break;
                case 2: vanilla = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFort_Construction(nextLevel); break;
                case 3: vanilla = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_Construction(nextLevel); break;
                case 4: vanilla = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getLibrary_Construction(nextLevel); break;
                case 5: vanilla = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getArmoury_Construction(nextLevel); break;
                case 6: vanilla = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getWorkshop_Construction(nextLevel); break;
                case 7: vanilla = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getSupply_Construction(nextLevel); break;
                case 8: vanilla = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getMarket_Construction(nextLevel); break;
                default: vanilla = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getAirDefense_Construction(nextLevel); break;
            }
            if (vanilla > 0) return vanilla;
        }
        return Math.max(1, 1 + Math.max(1, nextLevel - 1) / 3 + TYPES[id].era / 2);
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
        int firstCompleted = -1;
        for (int id = 0; id < Math.min(TYPE_COUNT, arr.length); ++id) {
            if (arr[id] <= 0) continue;
            arr[id]--;
            if (arr[id] == 0) {
                int newLevel = Math.min(TYPES[id].maxLevel, getLevel(prov, id) + 1);
                setLevel(prov, id, newLevel);
                onBuildingCompleted(prov, id);
                ProvinceMesh.markDirty(prov.getProvID());
                if (firstCompleted < 0) firstCompleted = id;
            }
        }
        return firstCompleted;
    }

    /** R14.34: keep civ completion stats and legacy building counters in sync for all 50 types. */
    private static void onBuildingCompleted(Province prov, int id) {
        try {
            int civID = prov.getCivId();
            if (civID <= 0 || civID >= CFG.core.getCivsSize()) return;
            Civilization civ = CFG.core.getCiv(civID);
            if (civ == null || civ.civGD == null) return;
            civ.civGD.numOfBuildingsConstructed++;
            if (id < LEGACY_COUNT) {
                switch (id) {
                    case 0: civ.numOf_Ports++; break;
                    case 1: civ.numOf_Towers++; break;
                    case 2: civ.numOf_Forts++; break;
                    case 3: civ.numOf_Farms++; break;
                    case 4: civ.numOf_Libraries++; break;
                    case 5: civ.numOf_Armories++; break;
                    case 6: civ.numOf_Workshops++; break;
                    case 7: civ.numOf_SuppliesCamp++; break;
                    case 8: civ.numOf_Markets++; break;
                    default: break;
                }
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.invalidateBuildingCountCacheAll();
            }
        } catch (Throwable ignore) {}
    }

    /** All built type ids in a province (map/view integration for all 50 types). */
    public static java.util.ArrayList<Integer> builtTypeIds(Province prov) {
        java.util.ArrayList<Integer> out = new java.util.ArrayList<Integer>();
        if (prov == null) return out;
        for (int id = 0; id < TYPE_COUNT; ++id) {
            if (getLevel(prov, id) > 0) out.add(id);
        }
        return out;
    }

    /** R14.35: world-wide AI building coverage telemetry (excludes the player civ). */
    public static String aiWorldCoverageJson() {
        try {
            int playerCiv = -1;
            try { playerCiv = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId(); } catch (Throwable ignore) {}
            boolean[] built = new boolean[TYPE_COUNT];
            boolean[] started = new boolean[TYPE_COUNT];
            for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                Province prov = CFG.core.getProv(p);
                if (prov == null || prov.getSeaProv()) continue;
                int c = prov.getCivId();
                if (c <= 0 || c == playerCiv) continue;
                for (int id = 0; id < TYPE_COUNT; ++id) {
                    if (built[id] && started[id]) continue;
                    if (getLevel(prov, id) > 0) built[id] = true;
                    if (getConstructionTurns(prov, id) > 0) started[id] = true;
                }
            }
            int nBuilt = 0, nExtraBuilt = 0, nStarted = 0, nExtraStarted = 0;
            StringBuilder missingBuilt = new StringBuilder();
            StringBuilder missingStarted = new StringBuilder();
            for (int id = 0; id < TYPE_COUNT; ++id) {
                if (built[id]) { nBuilt++; if (id >= LEGACY_COUNT) nExtraBuilt++; }
                else missingBuilt.append(missingBuilt.length() == 0 ? "" : ",").append(id);
                if (built[id] || started[id]) { nStarted++; if (id >= LEGACY_COUNT) nExtraStarted++; }
                else missingStarted.append(missingStarted.length() == 0 ? "" : ",").append(id);
            }
            float maxAiTech = 0.0f;
            int aiAlive = 0;
            for (int c = 1; c < CFG.core.getCivsSize(); ++c) {
                if (c == playerCiv) continue;
                Civilization civ = CFG.core.getCiv(c);
                if (civ == null || civ.getNumOfProvs() <= 0) continue;
                aiAlive++;
                if (civ.getTechLevel() > maxAiTech) maxAiTech = civ.getTechLevel();
            }
            return "\"aiWorldTypesBuilt\":" + nBuilt
                    + ",\"aiWorldExtraTypesBuilt\":" + nExtraBuilt
                    + ",\"aiWorldTypesStarted\":" + nStarted
                    + ",\"aiWorldExtraTypesStarted\":" + nExtraStarted
                    + ",\"aiWorldMissingBuiltIds\":\"" + missingBuilt + "\""
                    + ",\"aiWorldMissingStartedIds\":\"" + missingStarted + "\""
                    + ",\"aiMaxTech\":" + String.format(java.util.Locale.ROOT, "%.2f", maxAiTech)
                    + ",\"aiAliveCivs\":" + aiAlive;
        } catch (Throwable t) {
            return "\"aiWorldTypesBuilt\":0,\"aiWorldExtraTypesBuilt\":0,\"aiWorldTypesStarted\":0,\"aiWorldExtraTypesStarted\":0,\"aiWorldMissingBuiltIds\":\"\",\"aiWorldMissingStartedIds\":\"\",\"aiMaxTech\":0,\"aiAliveCivs\":0";
        }
    }

    /** Total building levels in a province (map/UI indicator). */
    public static int getProvinceBuildingTotal(Province prov) {
        if (prov == null || prov.provGD == null) return 0;
        int total = 0;
        for (int i = 0; i < TYPE_COUNT; ++i) total += getLevel(prov, i);
        return total;
    }

    /** Income-anchored cost, preserving R13.90 balanced legacy costs up to vanilla max. */
    public static int getBuildCost(Province prov, int id, int currentLevel) {
        BuildingType t = get(id);
        if (t == null || prov == null) return Integer.MAX_VALUE;
        long base;
        if (id < LEGACY_COUNT && currentLevel + 1 <= age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getBuildingLegacyMaxLevel(id)) {
            int legacy = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getLegacyBuildCost(prov, id, currentLevel + 1);
            base = legacy > 0 ? (long)legacy : -1L;
        } else {
            base = -1L;
        }
        if (base < 0L) {
            float income = Math.max(0.0f, prov.incomeTaxation + prov.incomeProduction);
            if (prov.getCivId() > 0 && prov.getCivId() < CFG.core.getCivsSize()) {
                Civilization civ = CFG.core.getCiv(prov.getCivId());
                income += 0.5f * Math.max(0.0f, (float)civ.iBudget / (float)Math.max(1, civ.getNumOfProvs()));
            }
            float anchor = Math.max(25.0f, income);
            float raw = anchor * t.baseCost * 3.2f * (1.0f + currentLevel * 0.45f)
                    * (1.0f + CFG.terrainTypesManager.getBuildCost(prov.getTerrainTypeID()));
            base = raw > (float)Integer.MAX_VALUE ? Integer.MAX_VALUE : Math.max(50L, (long)raw);
        }
        // R14.32: government intensity building cost multiplier.
        float govCost = CFG.ideologiesMgr == null ? 1.0f : CFG.ideologiesMgr.getBuildingCost(prov.getCivId());
        long scaled = Math.round((double)base * (double)Math.max(0.25f, Math.min(4.0f, govCost)));
        return scaled > (long)Integer.MAX_VALUE ? Integer.MAX_VALUE : (int)Math.max(1L, scaled);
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
                if (lvl > 0) {
                    BuildingType bt = TYPES[id];
                    provinceEffects[p][bt.effect] += bt.effectPerLevel * lvl;
                    if (bt.effect2 >= 0 && bt.effect2PerLevel > 0f) {
                        provinceEffects[p][bt.effect2] += bt.effect2PerLevel * lvl;
                    }
                }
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

    /** R14.31: simple AI value heuristic for a province's next upgrade of a type. */
    public static float aiBuildingScore(Civilization civ, Province prov, int id) {
        BuildingType bt = get(id);
        if (bt == null || civ == null || prov == null) return 0.0f;
        int lvl = getLevel(prov, id);
        if (lvl >= bt.maxLevel) return 0.0f;
        boolean war = civ.isAtWarC() || (civ.civGD != null && civ.civGD.civPlans != null && civ.civGD.civPlans.isPreparingForTheWar());
        float score = 0.0f;
        score += bt.effectPerLevel * aiEffectWeight(bt.effect, war);
        if (bt.effect2 >= 0) score += bt.effect2PerLevel * aiEffectWeight(bt.effect2, war);
        return score;
    }

    public static float aiEffectWeight(int effect, boolean war) {
        switch (effect) {
            case EFFECT_TAX: return 1.10f;
            case EFFECT_PRODUCTION: return 1.10f;
            case EFFECT_GROWTH: return 1.05f;
            case EFFECT_RESEARCH: return 1.10f;
            case EFFECT_RECRUIT_DISCOUNT: return war ? 1.25f : 0.80f;
            case EFFECT_UPKEEP_REDUCTION: return war ? 1.30f : 0.85f;
            case EFFECT_DEFENSE: return war ? 1.45f : 0.85f;
            case EFFECT_ATTACK: return war ? 1.45f : 0.70f;
            case EFFECT_STABILITY: return 1.15f;
            case EFFECT_MOVEMENT: return 1.00f;
            case EFFECT_CONSTRUCTION: return 0.85f;
            case EFFECT_ADMIN_COST: return 1.00f;
            default: return 1.0f;
        }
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
        int extraTypesBuilt = 0;
        try {
            boolean[] built = new boolean[EXTRA_COUNT];
            for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
                if (CFG.core.isAlive(i) && CFG.core.getCiv(i).civGD.unlockedBuildingTypes != null) {
                    unlockedTotal += CFG.core.getCiv(i).civGD.unlockedBuildingTypes.length;
                }
            }
            for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                int[] l = CFG.core.getProv(p).provGD.extraBuildingLevels;
                if (l != null) for (int k = 0; k < l.length; ++k) {
                    if (l[k] > 0) {
                        extraPlaced += l[k];
                        if (k < built.length) built[k] = true;
                    }
                }
            }
            for (int k = 0; k < built.length; ++k) if (built[k]) extraTypesBuilt++;
        } catch (Throwable ignore) {}
        return "\"buildingTypesTotal\":" + TYPE_COUNT
                + ",\"buildingUnlockedTotal\":" + unlockedTotal
                + ",\"extraBuildingsPlaced\":" + extraPlaced
                + ",\"extraBuildingTypesBuilt\":" + extraTypesBuilt
                + ",\"buildingCategories\":" + CATEGORY_COUNT;
    }
}
