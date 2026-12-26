package age.of.civilizations2.jakowski.lukasz;

/**
 * Scenario-year / world-tech-aware automatic tech & unit selection (R13.95).
 *
 * Maps the current scenario year to a historical era and blends it with the
 * world's average technology level, so a modern-date scenario does not hand
 * tanks to a civilization still in the ancient era, and an ancient scenario
 * does not stall modern research once its tech catches up.
 *
 * Stateless, allocation-free, deterministic; no save fields.
 */
public final class TechEraPolicy {
    private TechEraPolicy() {}

    /** 0 Ancient (<500), 1 Medieval (500..1499), 2 Early Modern (1500..1799),
     *  3 Industrial (1800..1944), 4 Contemporary (>=1945). */
    public static int eraFromYear(int year) {
        if (year < 500) return 0;
        if (year < 1500) return 1;
        if (year < 1800) return 2;
        if (year < 1945) return 3;
        return 4;
    }

    public static int currentEra() {
        return eraFromYear(GameCalendar.currYear);
    }

    /** Tech ceiling suggested by the current year and the world's average tech. */
    public static float expectedTech() {
        float eraTech = currentEra() * 0.6f;
        float worldTech = age.of.civilizations2.jakowski.lukasz.TechManager.fAverageTechLevel;
        return Math.max(0.0f, Math.min(age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvTechnology.MAX_TECHNOLOGY_LEVEL,
                Math.max(eraTech * 0.75f, Math.min(eraTech + 0.55f, worldTech + 0.20f))));
    }

    /** Best unlocked unit type appropriate for the scenario year and average tech. */
    public static UnitCatalog.UnitType autoUnit(Civilization civ, int policy) {
        if (civ == null || civ.civGD == null) return UnitCatalog.get(0);
        float ceiling = Math.max(civ.getTechLevel(), expectedTech()) + 0.001f;
        UnitCatalog.UnitType best = null;
        int[] unlocked = civ.civGD.unlockedUnitTypes;
        for (int i = 0; i < UnitCatalog.TYPE_COUNT; ++i) {
            UnitCatalog.UnitType t = UnitCatalog.get(i);
            if (t.minTech > ceiling || !UnitCatalog.isUnlocked(unlocked, i)) continue;
            if (best == null) { best = t; continue; }
            switch (policy) {
                case 1: if (t.attack > best.attack) best = t; break;
                case 2: if (t.defense > best.defense) best = t; break;
                case 3: if (t.recruitCost < best.recruitCost) best = t; break;
                default: if (t.id > best.id) best = t; break;
            }
        }
        return best != null ? best : UnitCatalog.get(0);
    }

    /** Effective battlefield power from active unit era: era0=1x, era3(Tank)=5.36x,
     *  era4(MBT)=9.38x. Legacy type-0-only civs are exactly 1.0x (baseline identity). */
    public static float unitEraPower(int civID) {
        if (civID <= 0 || civID >= CFG.core.getCivsSize()) return 1.0f;
        Civilization c = CFG.core.getCiv(civID);
        if (c == null || c.civGD == null) return 1.0f;
        UnitCatalog.UnitType t = ExperimentalResearchSystem.activeUnit(c);
        if (t == null || t.id <= 0 || t.era <= 0) return 1.0f;
        return Math.min(12.0f, (float)Math.pow(1.75, t.era));
    }

    /** Attacker-vs-defender era power ratio, clamped to [0.25, 8]. */
    public static float eraGapFactor(int attackerCivID, int defenderCivID) {
        return Math.max(0.25f, Math.min(8.0f, unitEraPower(attackerCivID) / unitEraPower(defenderCivID)));
    }

    /** Seed era-appropriate unlocked types on a NEW scenario (never on old saves). */
    public static void seedScenarioTech() {
        int size = CFG.core.getCivsSize();
        float ceiling = expectedTech() + ExperimentalResearchSystem.UNLOCK_LEAD_TECH;
        for (int i = 1; i < size; ++i) {
            if (!CFG.core.isAlive(i)) continue;
            Civilization c = CFG.core.getCiv(i);
            if (c.civGD == null) continue;
            for (int u = 0; u < UnitCatalog.TYPE_COUNT; ++u) {
                if (UnitCatalog.get(u).minTech <= ceiling && !UnitCatalog.isUnlocked(c.civGD.unlockedUnitTypes, u)) {
                    c.civGD.unlockedUnitTypes = UnitCatalog.unlock(c.civGD.unlockedUnitTypes, u);
                }
            }
            for (int b = 0; b < BuildingCatalog.TYPE_COUNT; ++b) {
                if (BuildingCatalog.get(b).minTech <= ceiling && !BuildingCatalog.isUnlocked(c.civGD.unlockedBuildingTypes, b)) {
                    c.civGD.unlockedBuildingTypes = BuildingCatalog.unlock(c.civGD.unlockedBuildingTypes, b);
                }
            }
        }
    }

    public static String diagnosticsJson() {
        return "\"scenarioYear\":" + GameCalendar.currYear
                + ",\"yearEra\":" + currentEra()
                + ",\"expectedTech\":" + Math.round(expectedTech() * 100.0f) / 100.0f
                + ",\"avgWorldTech\":" + Math.round(age.of.civilizations2.jakowski.lukasz.TechManager.fAverageTechLevel * 100.0f) / 100.0f
                + ",\"sampleEraPower\":" + Math.round(unitEraPower(1) * 100.0f) / 100.0f;
    }
}
