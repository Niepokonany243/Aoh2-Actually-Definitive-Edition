package age.of.civilizations2.jakowski.lukasz.GameValues;

import age.of.civilizations2.jakowski.lukasz.CFG;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.OutputStream;
import java.util.Properties;

/**
 * R14.29: single source of truth for which components count toward the world
 * ranking (rank 1 = strongest). The Ranking Settings menu toggles these flags
 * and immediately rebuilds scores + positions; GameAction.buildRank_Score reads
 * them directly. Component order: 0 Military, 1 Prestige, 2 Population,
 * 3 Economy, 4 Happiness.
 */
public class RankingSettings {
    public static boolean RANKING_MILITARY = true;
    public static boolean RANKING_PRESTIGE = true;
    public static boolean RANKING_POPULATION = false;
    public static boolean RANKING_ECONOMY = false;
    public static boolean RANKING_HAPPINESS = false;

    private static final String FILE_NAME = "game/RankingSettings.properties";

    public static int countEnabled() {
        int n = 0;
        if (RANKING_MILITARY) ++n;
        if (RANKING_PRESTIGE) ++n;
        if (RANKING_POPULATION) ++n;
        if (RANKING_ECONOMY) ++n;
        if (RANKING_HAPPINESS) ++n;
        return n;
    }

    /**
     * Toggles one ranking component. Refuses to disable the last remaining
     * component (a ranking with zero components is meaningless). Returns true
     * when the flag changed.
     */
    public static boolean toggleComponent(int idx) {
        boolean cur;
        switch (idx) {
            case 0: cur = RANKING_MILITARY; break;
            case 1: cur = RANKING_PRESTIGE; break;
            case 2: cur = RANKING_POPULATION; break;
            case 3: cur = RANKING_ECONOMY; break;
            case 4: cur = RANKING_HAPPINESS; break;
            default: return false;
        }
        if (cur && countEnabled() <= 1) return false;
        switch (idx) {
            case 0: RANKING_MILITARY = !cur; break;
            case 1: RANKING_PRESTIGE = !cur; break;
            case 2: RANKING_POPULATION = !cur; break;
            case 3: RANKING_ECONOMY = !cur; break;
            case 4: RANKING_HAPPINESS = !cur; break;
            default: return false;
        }
        save();
        return true;
    }

    private static void syncGameValues() {
        try {
            GameValues.gvRankingSystem.MILITARY = RANKING_MILITARY;
            GameValues.gvRankingSystem.PRESTIGE = RANKING_PRESTIGE;
            GameValues.gvRankingSystem.POPULATION = RANKING_POPULATION;
            GameValues.gvRankingSystem.ECONOMY = RANKING_ECONOMY;
            GameValues.gvRankingSystem.HAPPINESS = RANKING_HAPPINESS;
        } catch (Throwable ignore) {}
    }

    public static void save() {
        syncGameValues();
        try {
            Properties properties = new Properties();
            properties.setProperty("RANKING_MILITARY", String.valueOf(RANKING_MILITARY));
            properties.setProperty("RANKING_PRESTIGE", String.valueOf(RANKING_PRESTIGE));
            properties.setProperty("RANKING_POPULATION", String.valueOf(RANKING_POPULATION));
            properties.setProperty("RANKING_ECONOMY", String.valueOf(RANKING_ECONOMY));
            properties.setProperty("RANKING_HAPPINESS", String.valueOf(RANKING_HAPPINESS));

            FileHandle file = Gdx.files.local(FILE_NAME);
            OutputStream out = file.write(false);
            properties.store(out, "Ranking System Settings");
            out.close();
        } catch (Exception ex) {
            CFG.exceptionStack(ex);
        }
    }

    public static void load() {
        try {
            FileHandle file = Gdx.files.local(FILE_NAME);
            if (file.exists()) {
                Properties properties = new Properties();
                properties.load(file.read());
                RANKING_MILITARY = Boolean.parseBoolean(properties.getProperty("RANKING_MILITARY", "true"));
                RANKING_PRESTIGE = Boolean.parseBoolean(properties.getProperty("RANKING_PRESTIGE", "true"));
                RANKING_POPULATION = Boolean.parseBoolean(properties.getProperty("RANKING_POPULATION", "false"));
                RANKING_ECONOMY = Boolean.parseBoolean(properties.getProperty("RANKING_ECONOMY", "false"));
                RANKING_HAPPINESS = Boolean.parseBoolean(properties.getProperty("RANKING_HAPPINESS", "false"));
            }
            // Corrupt/empty settings must never disable ranking entirely.
            if (countEnabled() <= 0) {
                RANKING_MILITARY = true;
                RANKING_PRESTIGE = true;
            }
            syncGameValues();
        } catch (Exception ex) {
            CFG.exceptionStack(ex);
        }
    }
}
