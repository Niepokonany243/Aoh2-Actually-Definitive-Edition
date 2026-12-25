package age.of.civilizations2.jakowski.lukasz;

/**
 * 50 historical/technological unit types across 5 eras (R13.91).
 *
 * Stateless catalogue: armies themselves remain save-compatible scalar long
 * counts; the active/unlocked roster is a civ-level additive sidecar on
 * {@code Save_Civ_GameData}. Unit types modify a civ's effective attack,
 * defence, recruitment cost and upkeep rather than splitting 42 serialized
 * army containers, preserving 100% binary compatibility with existing saves.
 */
public final class UnitCatalog {
    public static final int TYPE_COUNT = 50;
    public static final int ERA_COUNT = 5;
    public static final int TYPES_PER_ERA = 10;

    public static final int CATEGORY_INFANTRY = 0;
    public static final int CATEGORY_CAVALRY = 1;
    public static final int CATEGORY_ARTILLERY = 2;
    public static final int CATEGORY_ARMOR = 3;
    public static final int CATEGORY_AIR = 4;

    public static final class UnitType {
        public final int id;
        public final String name;
        public final int era;
        public final float minTech;
        public final int category;
        public final float attack;
        public final float defense;
        public final float recruitCost;
        public final float upkeep;

        UnitType(int id, String name, int era, float minTech, int category,
                 float attack, float defense, float recruitCost, float upkeep) {
            this.id = id;
            this.name = name;
            this.era = era;
            this.minTech = minTech;
            this.category = category;
            this.attack = attack;
            this.defense = defense;
            this.recruitCost = recruitCost;
            this.upkeep = upkeep;
        }
    }

    private static final String[][] NAMES = {
        {"Militia", "Spearman", "Hoplites", "Slinger", "Archer", "Swordsman", "Horseman", "Chariot", "Skirmisher", "Heavy Infantry"},
        {"Line Infantry", "Pikeman", "Crossbowman", "Longbowman", "Knight", "Lancer", "Shield Bearer", "Mounted Archer", "Siege Engine", "Elite Infantry"},
        {"Musketeer", "Pike and Shot", "Dragoon", "Cuirassier", "Grenadier", "Hussar", "Rifleman", "Carbineer", "Field Artillery", "Marine"},
        {"Infantry", "Cavalry", "Artillery", "Early Tank", "Tank", "Howitzer", "Anti-Tank Gun", "Fighter", "Bomber", "Engineer"},
        {"Mechanized Infantry", "Main Battle Tank", "Armored Car", "Rocket Artillery", "SAM Battery", "Attack Helicopter", "Drone", "Stealth Fighter", "Special Forces", "Composite Brigade"}
    };

    private static final int[][] CATEGORIES = {
        {0, 0, 0, 0, 0, 0, 1, 1, 0, 0},
        {0, 0, 0, 0, 1, 1, 0, 1, 2, 0},
        {0, 0, 1, 1, 0, 1, 0, 1, 2, 0},
        {0, 1, 2, 3, 3, 2, 2, 4, 4, 0},
        {3, 3, 3, 2, 2, 4, 4, 4, 0, 3}
    };

    private static final UnitType[] TYPES = new UnitType[TYPE_COUNT];

    static {
        for (int era = 0; era < ERA_COUNT; ++era) {
            float eraTech = era * 0.6f;
            for (int k = 0; k < TYPES_PER_ERA; ++k) {
                int id = era * TYPES_PER_ERA + k;
                int cat = CATEGORIES[era][k];
                float attack = 1.0f + era * 0.22f + (cat == CATEGORY_ARTILLERY || cat == CATEGORY_AIR ? 0.18f : 0.0f)
                        + (k % 3) * 0.03f;
                float defense = 1.0f + era * 0.20f + (cat == CATEGORY_INFANTRY || cat == CATEGORY_ARMOR ? 0.10f : -0.04f)
                        + (k % 4) * 0.02f;
                float recruit = 1.0f + era * 0.35f + (cat == CATEGORY_ARMOR || cat == CATEGORY_AIR ? 0.35f : 0.0f);
                float upkeep = 1.0f + era * 0.30f + (cat == CATEGORY_AIR ? 0.25f : 0.0f);
                TYPES[id] = new UnitType(id, NAMES[era][k], era, eraTech, cat, attack, defense, recruit, upkeep);
            }
        }
    }

    private UnitCatalog() {}

    public static UnitType get(int id) {
        return id >= 0 && id < TYPE_COUNT ? TYPES[id] : null;
    }

    /** Highest unlocked type matching the requested recruitment policy (0..3). */
    public static UnitType choose(int[] unlocked, float techLevel, int policy) {
        UnitType best = null;
        for (int i = 0; i < TYPE_COUNT; ++i) {
            UnitType t = TYPES[i];
            if (t.minTech > techLevel + 0.001f) continue;
            if (unlocked != null && unlocked.length > 0 && !isUnlocked(unlocked, i)) continue;
            if (best == null) { best = t; continue; }
            switch (policy) {
                case 1: if (t.attack > best.attack) best = t; break;
                case 2: if (t.defense > best.defense) best = t; break;
                case 3: if (t.recruitCost < best.recruitCost) best = t; break;
                default: if (t.id > best.id) best = t; break;
            }
        }
        return best;
    }

    public static boolean isUnlocked(int[] unlocked, int id) {
        if (unlocked == null) return id == 0;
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
}
