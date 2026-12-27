
package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.GameCalendar;
import age.of.civilizations2.jakowski.lukasz.GameValues.GameValues;
import age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager;
import age.of.civilizations2.jakowski.lukasz.Province;
import age.of.civilizations2.jakowski.lukasz.Messages.Info.Message_TechResearched;

public class TechManager {
    public static float fAverageTechLevel = 0.5f;

    public static final void updateAverageTechLevel() {
        fAverageTechLevel = 1.0f;
        int numOfCivs = 1;
        for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
            if (CFG.core.getCiv(i).getNumOfProvs() <= 0) continue;
            fAverageTechLevel += CFG.core.getCiv(i).getTechLevel();
            ++numOfCivs;
        }
        fAverageTechLevel /= (float)numOfCivs;
    }

    public static final int getResearchNextLevel(int nCivID) {
        return (int)(Math.pow((float)GameValues.gvResearch.POINTS_REQUIRED_PER_LEVEL_BASE + GameValues.gvResearch.POINTS_REQUIRED_PER_LEVEL_PER_PROVINCE * (float)CFG.core.getCiv(nCivID).getNumOfProvs() + (float)CFG.core.getGameScenars().getScenario_StartingPopulation() * GameValues.gvResearch.POINTS_REQUIRED_STARTING_POPULATION_MODIFIER * (CFG.core.getCiv(nCivID).getTechLevel() + GameValues.gvResearch.POINTS_REQUIRED_TECH_LEVEL_BASE + GameValues.gvResearch.POINTS_REQUIRED_TECH_LEVEL_BASE_MODIFIER * CFG.core.getCiv(nCivID).getTechLevel()), GameValues.gvResearch.POINTS_REQUIRED_POWER_BASE + GameValues.gvResearch.POINTS_REQUIRED_POWER_TECH_MODIFIER * CFG.core.getCiv(nCivID).getTechLevel() + (CFG.core.getCiv(nCivID).getTechLevel() * GameValues.gvResearch.POINTS_REQUIRED_POWER_NUMERATOR_TECH_LEVEL_MULTIPLIER + 0.01f) / GameValues.gvResearch.POINTS_REQUIRED_POWER_TECH_LEVEL_DIVISOR) * (double)CFG.core.getCiv(nCivID).getTechLevel() / (double)fAverageTechLevel * (double)CFG.ideologiesMgr.getResearch(CFG.core.getCiv(nCivID).getIdeology(), nCivID));
    }

    public static final void updateResearch() {
        int i;
        for (i = 1 + GameCalendar.TURNID % GameValues.gvUpdate.GAME_UPDATE_RESEARCH_AI; i < CFG.core.getCivsSize(); i += GameValues.gvUpdate.GAME_UPDATE_RESEARCH_AI) {
            if (CFG.ideologiesMgr.getIdeologyID((int)CFG.core.getCiv((int)i).getIdeology()).CAN_BECOME_CIVILIZED >= 0 && CFG.core.getCiv(i).getTechLevel() < CFG.ideologiesMgr.getIdeologyID((int)CFG.core.getCiv((int)i).getIdeology()).CIVILIZE_TECH_LEVEL) {
                CFG.core.getCiv(i).addResearchProgressT((float)TechManager.getResearchNextLevel(i) * (GameValues.gvResearch.BASE_TRIBAL_RESEARCH_GAIN_MIN + (float)CFG.oR.nextInt(GameValues.gvResearch.BASE_TRIBAL_RESEARCH_GAIN_RANDOM_10000) / 10000.0f) * (GameValues.gvResearch.TRIBAL_RESEARCH_SCALING_FACTOR_TECH_BASE + GameValues.gvResearch.TRIBAL_RESEARCH_SCALING_FACTOR_TECH_MODIFIER * (1.0f - CFG.core.getCiv(i).getTechLevel() / CFG.ideologiesMgr.getIdeologyID((int)CFG.core.getCiv((int)i).getIdeology()).CIVILIZE_TECH_LEVEL)) * (float)GameValues.gvUpdate.GAME_UPDATE_RESEARCH_AI);
            }
            TechManager.updateResearch(i);
        }
        if (!CFG.SPECTATOR_MODE) {
            for (i = 0; i < CFG.core.getPlayersSize(); ++i) {
                if (CFG.ideologiesMgr.getIdeologyID((int)CFG.core.getCiv((int)CFG.core.getPlayer((int)i).getCivId()).getIdeology()).CAN_BECOME_CIVILIZED >= 0 && CFG.core.getCiv(CFG.core.getPlayer(i).getCivId()).getTechLevel() < CFG.ideologiesMgr.getIdeologyID((int)CFG.core.getCiv((int)CFG.core.getPlayer((int)i).getCivId()).getIdeology()).CIVILIZE_TECH_LEVEL) {
                    CFG.core.getCiv(CFG.core.getPlayer(i).getCivId()).addResearchProgressT((float)TechManager.getResearchNextLevel(CFG.core.getPlayer(i).getCivId()) * (GameValues.gvResearch.BASE_TRIBAL_RESEARCH_GAIN_MIN + (float)CFG.oR.nextInt(GameValues.gvResearch.BASE_TRIBAL_RESEARCH_GAIN_RANDOM_10000) / 10000.0f) * (GameValues.gvResearch.TRIBAL_RESEARCH_SCALING_FACTOR_TECH_BASE + GameValues.gvResearch.TRIBAL_RESEARCH_SCALING_FACTOR_TECH_MODIFIER * (1.0f - CFG.core.getCiv(CFG.core.getPlayer(i).getCivId()).getTechLevel() / CFG.ideologiesMgr.getIdeologyID((int)CFG.core.getCiv((int)CFG.core.getPlayer((int)i).getCivId()).getIdeology()).CIVILIZE_TECH_LEVEL)));
                }
                TechManager.updateResearch(CFG.core.getPlayer(i).getCivId());
            }
        }
        if (GameCalendar.TURNID % 6 == 2) {
            TechManager.updateAverageTechLevel();
        }
    }

    public static void updateResearch(int nCivID) {
        TechManager.updateResearchOfCiv(nCivID, 0);
    }

    private static void updateResearchOfCiv(int i, int iterration) {
        if (CFG.core.getCiv(i).getNumOfProvs() > 0 && CFG.core.getCiv(i).getResearchProgressT() > (float)TechManager.getResearchNextLevel(i)) {
            int tID;
            CFG.core.getCiv(i).setResearchProgressT(CFG.core.getCiv(i).getResearchProgressT() - (float)TechManager.getResearchNextLevel(i));
            CFG.core.getCiv(i).setTechLevel_INT(CFG.core.getCiv(i).getTechLevelINT() + 1);
            CFG.core.getCiv(i).setGoldenAge_Science(CFG.core.getCiv(i).getGoldenAge_Science() + GameValues.gvGoldenAgeScience.RESEARCHED_TECHNOLOGY_GOLDEN_AGE_SCIENCE_SCORE);
            CFG.core.getCiv((int)i).getCivDiploGD().messageBox.addMessage(new Message_TechResearched(i));
            if (CFG.core.getCiv(i).getIsPlayer() && (tID = CFG.core.getPlayerIDbyCivID(i)) >= 0 && tID < CFG.core.getPlayersSize()) {
                CFG.core.getPlayer(tID).buildMetProvinces_BasedOnDistance();
            }
            for (int a = 0; a < CFG.core.getCiv(i).getNumOfProvs(); ++a) {
                CFG.core.getProv(CFG.core.getCiv(i).getProvID(a)).setHappi(CFG.core.getProv(CFG.core.getCiv(i).getProvID(a)).getHappi() + GameValues.gvTechnology.TECH_RESEARCHED_HAPPINESS_ALL_PROVINCES_BONUS);
            }
            if (CFG.ideologiesMgr.getIdeologyID((int)CFG.core.getCiv((int)i).getIdeology()).CAN_BECOME_CIVILIZED >= 0 && CFG.core.getCiv(i).getCapitalProvID() >= 0 && i == CFG.core.getProv(CFG.core.getCiv(i).getCapitalProvID()).getCivId()) {
                CFG.core.getProv(CFG.core.getCiv(i).getCapitalProvID()).setEco(CFG.core.getProv(CFG.core.getCiv(i).getCapitalProvID()).getEco() + GameValues.gvTribal.TECH_RESEARCHED_ECONOMY_CAPITAL + CFG.oR.nextInt(GameValues.gvTribal.TECH_RESEARCHED_ECONOMY_RANDOM_CAPITAL));
                CFG.core.getProv(CFG.core.getCiv(i).getCapitalProvID()).setDevLvl(CFG.core.getProv(CFG.core.getCiv(i).getCapitalProvID()).getDeveLvl() + GameValues.gvTribal.TECH_RESEARCHED_DEVELOPMENT_CAPITAL);
                CFG.core.getProv(CFG.core.getCiv(i).getCapitalProvID()).setHappi(CFG.core.getProv(CFG.core.getCiv(i).getCapitalProvID()).getHappi() + GameValues.gvTribal.TECH_RESEARCHED_HAPPINESS_CAPITAL);
            }
            if (iterration++ < 5) {
                TechManager.updateResearchOfCiv(i, iterration);
            }
        }
    }

    /**
     * R14.32: one real research step for a civ (budget spending + effort-gated province research),
     * scaled by government intensity research speed and time period (AI stagger).
     */
    public static float applyResearchForCiv(int nCivID, int period) {
        try {
            Civilization civ = CFG.core.getCiv(nCivID);
            if (civ == null || civ.getNumOfProvs() <= 0) return 0.0f;
            float speed = researchSpeed(nCivID);
            float budget = CFG.gameUpdate.getResearchSpending(nCivID, civ.iBudget)
                    * (1.0f + civ.getModifier_Research()) * speed * (float)Math.max(1, period);
            float prov = provinceResearchGain(nCivID, period);
            if (!Float.isFinite(budget)) budget = 0.0f;
            float gain = Math.max(0.0f, budget) + prov;
            if (gain > 0.0f) civ.addResearchProgressT(gain);
            return gain;
        } catch (Throwable t) {
            return 0.0f;
        }
    }

    /** R14.32: government intensity research speed multiplier. */
    public static float researchSpeed(int nCivID) {
        float v = CFG.ideologiesMgr == null ? 1.0f : CFG.ideologiesMgr.getResearchSpeed(nCivID);
        return Math.max(0.25f, Math.min(2.5f, v));
    }

    /**
     * R14.32: libraries/universities/research buildings amplify funded research, never grant
     * free research. Zero when spendingResearchB <= 0; capped at 30% of the next tech per
     * turn at full effort (>=10% budget). Clamps library level lookup so Lv6-20 never divides by 0.
     */
    private static float provinceResearchGain(int nCivID, int period) {
        try {
            Civilization civ = CFG.core.getCiv(nCivID);
            if (civ == null || civ.civGD == null || civ.getNumOfProvs() <= 0) return 0.0f;
            float share = civ.getSpendingResearchB();
            if (share <= 0.0f || Float.isNaN(share)) return 0.0f;
            float effort = Math.min(1.0f, share / 0.10f);
            if (effort <= 0.0f) return 0.0f;
            float raw = 0.0f;
            int maxLibLvl = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBuildingLibrary.LIBRARY_RESEARCH_PER_POPULATION.length - 1;
            for (int j = 0; j < civ.getNumOfProvs(); ++j) {
                Province p = CFG.core.getProv(civ.getProvID(j));
                if (p == null || p.isOccupied()) continue;
                float extraResearch = Math.max(0.0f, BuildingCatalog.getEffect(p, BuildingCatalog.EFFECT_RESEARCH));
                int libLvl = p.getLvlOfLibrary();
                if (libLvl > 0) {
                    int perPop = BuildingsManager.getLibrary_ResearchPerPopulation(Math.min(libLvl, maxLibLvl));
                    if (perPop > 0) {
                        float libraryPart = (float)p.getPop().getPops() / (float)perPop * Math.max(0.01f, p.getProviStability());
                        if (Float.isFinite(libraryPart)) raw += libraryPart * (1.0f + extraResearch);
                    }
                }
                if (extraResearch > 0.0f) {
                    float extraPart = extraResearch * (float)p.getEco() * 0.01f;
                    if (Float.isFinite(extraPart)) raw += extraPart;
                }
            }
            if (raw <= 0.0f || !Float.isFinite(raw)) return 0.0f;
            float nextReq = Math.max(1.0f, (float)getResearchNextLevel(nCivID));
            int per = Math.max(1, period);
            float gain = Math.min(raw * (float)per, nextReq * 0.30f * effort * (float)per);
            gain *= researchSpeed(nCivID);
            return Float.isFinite(gain) ? Math.max(0.0f, gain) : 0.0f;
        } catch (Throwable t) {
            return 0.0f;
        }
    }

    public static final void updateCivs_ResearchProgress() {
        int j;
        int i;
        for (i = 1 + GameCalendar.TURNID % GameValues.gvUpdate.GAME_UPDATE_RESEARCH_AI; i < CFG.core.getCivsSize(); i += GameValues.gvUpdate.GAME_UPDATE_RESEARCH_AI) {
            if (CFG.core.getCiv(i).getIsPlayer() || CFG.core.getCiv(i).getNumOfProvs() <= 0) continue;
            applyResearchForCiv(i, GameValues.gvUpdate.GAME_UPDATE_RESEARCH_AI);
        }
        for (i = 1 + GameCalendar.TURNID % GameValues.gvUpdate.GAME_UPDATE_RESEARCH_AI_PROVINCES; i < CFG.core.getCivsSize(); i += GameValues.gvUpdate.GAME_UPDATE_RESEARCH_AI_PROVINCES) {
            if (CFG.core.getCiv(i).getIsPlayer() || CFG.core.getCiv(i).getNumOfProvs() <= 0) continue;
            // R14.32: province/library research is effort-gated + capped (no free/infinite progress for big-pop civs).
            CFG.core.getCiv(i).addResearchProgressT(provinceResearchGain(i, GameValues.gvUpdate.GAME_UPDATE_RESEARCH_AI_PROVINCES));
        }
        if (!CFG.SPECTATOR_MODE) {
            for (i = 0; i < CFG.core.getPlayersSize(); ++i) {
                if (CFG.core.getCiv(CFG.core.getPlayer(i).getCivId()).getNumOfProvs() <= 0) continue;
                applyResearchForCiv(CFG.core.getPlayer(i).getCivId(), 1);
            }
        }
        BuildingBrush.tickAllConstruction();
        for (int bi = 1; bi < CFG.core.getCivsSize(); ++bi) {
            if (CFG.core.isAlive(bi)) BuildingBrush.processOrders(CFG.core.getCiv(bi));
        }
        TechManager.updateResearch();
    }

    public static final void updateCivs_ResearchProgress_Migrate(int nCivID, int nProvinceID) {
        if (CFG.core.getCiv(nCivID).getNumOfProvs() > 0) {
            CFG.core.getCiv(nCivID).addResearchProgressT((float)TechManager.getResearchNextLevel(nCivID) * (CFG.core.getProv(nProvinceID).isCapital() ? GameValues.gvMigrate.MIGRATE_RESEARCH_PROGRESS : GameValues.gvMigrate.MIGRATE_RESEARCH_PROGRESS_NOT_CAPITAL));
        }
        TechManager.updateResearch(nCivID);
    }
}

