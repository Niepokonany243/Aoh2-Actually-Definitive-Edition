
package age.of.civilizations2.jakowski.lukasz.MapA;

import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Civilization;
import age.of.civilizations2.jakowski.lukasz.Province;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.BuildingsConstruction;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.BuildingsConstruction__Armoury;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.BuildingsConstruction__Farm;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.BuildingsConstruction__Fort;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.BuildingsConstruction__Library;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.BuildingsConstruction__Market;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.BuildingsConstruction__Supply;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.BuildingsConstruction__Tower;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.BuildingsConstruction__Workshop;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.ConstructionType;
import age.of.civilizations2.jakowski.lukasz.Colors;
import age.of.civilizations2.jakowski.lukasz.Core.Core;
import age.of.civilizations2.jakowski.lukasz.Civilization;
import age.of.civilizations2.jakowski.lukasz.GameCalendar;
import age.of.civilizations2.jakowski.lukasz.GameValues.GameValues;
import age.of.civilizations2.jakowski.lukasz.Messages.Built.Message_Built_Library;
import age.of.civilizations2.jakowski.lukasz.Messages.Built.Message_Bulit_Armoury;
import age.of.civilizations2.jakowski.lukasz.Messages.Built.Message_Bulit_Farm;
import age.of.civilizations2.jakowski.lukasz.Messages.Built.Message_Bulit_Fort;
import age.of.civilizations2.jakowski.lukasz.Messages.Built.Message_Bulit_Market;
import age.of.civilizations2.jakowski.lukasz.Messages.Built.Message_Bulit_Port;
import age.of.civilizations2.jakowski.lukasz.Messages.Built.Message_Bulit_Supply;
import age.of.civilizations2.jakowski.lukasz.Messages.Built.Message_Bulit_Tower;
import age.of.civilizations2.jakowski.lukasz.Messages.Built.Message_Bulit_Workshop;

public class BuildingsManager {
    public static int iBuildInProvinceID = 0;
    public static boolean buildBySelectingProvinceOnMap = false;
    private static final int BUILDING_COUNT_FORT = 0;
    private static final int BUILDING_COUNT_TOWER = 1;
    private static final int BUILDING_COUNT_PORT = 2;
    private static final int BUILDING_COUNT_FARM = 3;
    private static final int BUILDING_COUNT_LIBRARY = 4;
    private static final int BUILDING_COUNT_ARMOURY = 5;
    private static final int BUILDING_COUNT_WORKSHOP = 6;
    private static final int BUILDING_COUNT_MARKET = 7;
    private static final int BUILDING_COUNT_SUPPLY = 8;
    private static final int BUILDING_COUNT_AIR_DEFENSE = 9;
    private static final int BUILDING_COUNT_TYPES = 10;
    private static int[][] civBuildingCountCache = new int[0][BUILDING_COUNT_TYPES];
    private static int[] civBuildingCountCacheTurn = new int[0];
    private static int[] civBuildingCountCacheProvs = new int[0];
    private static int[] civBuildingCountCacheGen = new int[0];
    private static int buildingCountGeneration = 0;

    private static void ensureBuildingCountCache() {
        int civsSize = CFG.core.getCivsSize();
        if (civBuildingCountCache.length >= civsSize) {
            return;
        }
        int[][] nCache = new int[civsSize][BUILDING_COUNT_TYPES];
        int[] nTurn = new int[civsSize];
        int[] nProvs = new int[civsSize];
        int[] nGen = new int[civsSize];
        for (int i = 0; i < civsSize; ++i) {
            java.util.Arrays.fill(nCache[i], -1);
            nTurn[i] = -1;
            nProvs[i] = -1;
            nGen[i] = -1;
        }
        for (int i = 0; i < civBuildingCountCache.length; ++i) {
            System.arraycopy(civBuildingCountCache[i], 0, nCache[i], 0, BUILDING_COUNT_TYPES);
            nTurn[i] = civBuildingCountCacheTurn[i];
            nProvs[i] = civBuildingCountCacheProvs[i];
            nGen[i] = civBuildingCountCacheGen[i];
        }
        civBuildingCountCache = nCache;
        civBuildingCountCacheTurn = nTurn;
        civBuildingCountCacheProvs = nProvs;
        civBuildingCountCacheGen = nGen;
    }

    private static synchronized void invalidateBuildingCountCache(int civID) {
        buildingCountGeneration++;
        if (civID >= 0 && civID < civBuildingCountCache.length) {
            java.util.Arrays.fill(civBuildingCountCache[civID], -1);
        }
    }

    /** Call on any province ownership change so all civs' cached building counts refresh. */
    public static synchronized void invalidateBuildingCountCacheAll() {
        buildingCountGeneration++;
        for (int i = 0; i < civBuildingCountCache.length; ++i) {
            java.util.Arrays.fill(civBuildingCountCache[i], -1);
        }
    }

    private static synchronized int getCivBuildingCount(int civID, int buildingType) {
        try {
            BuildingsManager.ensureBuildingCountCache();
            int provsSize = CFG.core.getCiv(civID).getNumOfProvs();
            if (civBuildingCountCacheTurn[civID] != GameCalendar.TURNID
                    || civBuildingCountCacheProvs[civID] != provsSize
                    || civBuildingCountCacheGen[civID] != buildingCountGeneration) {
                java.util.Arrays.fill(civBuildingCountCache[civID], -1);
                civBuildingCountCacheTurn[civID] = GameCalendar.TURNID;
                civBuildingCountCacheProvs[civID] = provsSize;
                civBuildingCountCacheGen[civID] = buildingCountGeneration;
            }
            if (civBuildingCountCache[civID][buildingType] >= 0) {
                return civBuildingCountCache[civID][buildingType];
            }
            int out = 0;
            for (int i = 0; i < provsSize; ++i) {
                int provID = CFG.core.getCiv(civID).getProvID(i);
                // R13.97: skip stale/invalid province IDs after conquest instead of
                // aborting the whole count and returning 0 for every building type.
                if (provID < 0 || provID >= CFG.core.getProvinSize()) continue;
                switch (buildingType) {
                    case BUILDING_COUNT_FORT: {
                        out += CFG.core.getProv(provID).getLvlOfFort();
                        break;
                    }
                    case BUILDING_COUNT_TOWER: {
                        if (CFG.core.getProv(provID).getLvlOfWatchTower() <= 0) break;
                        ++out;
                        break;
                    }
                    case BUILDING_COUNT_PORT: {
                        if (CFG.core.getProv(provID).getLvlOfPort() <= 0) break;
                        ++out;
                        break;
                    }
                    case BUILDING_COUNT_FARM: {
                        out += CFG.core.getProv(provID).getLvlOfFarm();
                        break;
                    }
                    case BUILDING_COUNT_LIBRARY: {
                        out += CFG.core.getProv(provID).getLvlOfLibrary();
                        break;
                    }
                    case BUILDING_COUNT_ARMOURY: {
                        if (CFG.core.getProv(provID).getLvlOfArmoury() <= 0) break;
                        ++out;
                        break;
                    }
                    case BUILDING_COUNT_WORKSHOP: {
                        out += CFG.core.getProv(provID).getLvlOfWorkshop();
                        break;
                    }
                    case BUILDING_COUNT_MARKET: {
                        out += CFG.core.getProv(provID).getLvlOfMarket();
                        break;
                    }
                    case BUILDING_COUNT_SUPPLY: {
                        if (CFG.core.getProv(provID).getLvlOfSupply() <= 0) break;
                        ++out;
                        break;
                    }
                    case BUILDING_COUNT_AIR_DEFENSE: {
                        out += CFG.core.getProv(provID).provGD.iAirDefense;
                        break;
                    }
                }
            }
            return civBuildingCountCache[civID][buildingType] = out;
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final String getMissileProgram_Name(int nLevel) {
        return "Missile Program";
    }

    public static final int getMissileProgram_BuildCost(int nLevel, int nProvinceID) {
        return 15000;
    }

    public static final int getMissileProgram_BuildMovementCost(int nLevel) {
        return 4;
    }

    public static final float getMissileProgram_TechLevel(int nLevel) {
        return 0.85f;
    }

    public static final int getFort_MaxLevel() {
        return GameValues.gvBuildingFort.FORT_NAMES.length - 1;
    }

    public static final int getFort_MaxLevel_CanBuild(int nCivID) {
        for (int i = 0; i < GameValues.gvBuildingFort.FORT_TECH_LEVEL.length; ++i) {
            if (!(GameValues.gvBuildingFort.FORT_TECH_LEVEL[i] > CFG.core.getCiv(nCivID).getTechLevel())) continue;
            return i - 1;
        }
        return BuildingsManager.getFort_MaxLevel();
    }

    public static final String getFort_Name(int nLevel) {
        try {
            return GameValues.gvBuildingFort.FORT_NAMES[nLevel];
        }
        catch (Exception e) {
            try {
                return GameValues.gvBuildingFort.FORT_NAMES[GameValues.gvBuildingFort.FORT_NAMES.length - 1];
            }
            catch (Exception exr) {
                return "Fort";
            }
        }
    }

    public static final int getFort_BuildCost(int nLevel, int nProvinceID) {
        try {
            int iNumOfBuildigns = BuildingsManager.getCivBuildingCount(CFG.core.getProv(nProvinceID).getCivId(), BUILDING_COUNT_FORT);
            return BuildingsManager.getBalancedBuildCost(GameValues.gvBuildingFort.FORT_BUILD_COST[nLevel], GameValues.gvBuildingFort.FORT_EXTRA_COST_PER_FORT, GameValues.gvBuildingFort.FORT_COST_DEVELOPMENT_MODIFIER, BUILDING_COUNT_FORT, nLevel, nProvinceID);
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getFort_BuildMovementCost(int nLevel) {
        try {
            return GameValues.gvBuildingFort.FORT_BUILD_MOVEMENT_COST[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getFort_DefenseBonus(int nLevel) {
        try {
            return GameValues.gvBuildingFort.FORT_DEFENSE_BONUS[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final float getFort_TechLevel(int nLevel) {
        try {
            return GameValues.gvBuildingFort.FORT_TECH_LEVEL[nLevel];
        }
        catch (Exception e) {
            return 0.0f;
        }
    }

    public static final int getFort_Construction(int nLevel) {
        try {
            return GameValues.gvBuildingFort.FORT_CONSTRUCTION_TURNS[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final boolean canBuildFort(int nProvinceID) {
        return CFG.core.getProv(nProvinceID).getLvlOfFort() < BuildingsManager.getFort_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getFort_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1) && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getMovemPoints() >= BuildingsManager.getFort_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1);
    }

    public static final boolean constructFort(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfFort() < BuildingsManager.getFort_MaxLevel() && CFG.core.getCiv(nCivID).getTechLevel() >= BuildingsManager.getFort_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1)) {
            if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.FORT) > 0) {
                return false;
            }
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= BuildingsManager.getFort_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1) && CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getFort_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1, nProvinceID)) {
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - BuildingsManager.getFort_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1));
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getFort_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Fort(nProvinceID, BuildingsManager.getFort_Construction(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_FORT);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean constructFort_Foreign(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfFort() < BuildingsManager.getFort_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getFort_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1)) {
            if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.FORT) > 0) {
                return false;
            }
            if (CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getFort_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1, nProvinceID)) {
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getFort_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Fort(nProvinceID, BuildingsManager.getFort_Construction(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_FORT);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean buildFort(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfFort() < BuildingsManager.getFort_MaxLevel()) {
            CFG.core.getProv(nProvinceID).setLvlOfFort(CFG.core.getProv(nProvinceID).getLvlOfFort() + 1);
            BuildingsManager.invalidateBuildingCountCache(nCivID);
            ++CFG.core.getCiv((int)nCivID).civGD.numOfBuildingsConstructed;
            for (int i = 0; i < CFG.core.getPlayersSize(); ++i) {
                if (CFG.core.getCiv(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId()).getNumOfProvs() <= 0) continue;
                CFG.core.getProv(nProvinceID).updateFogOfWar(i);
            }
            if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                CFG.core.getCiv((int)nCivID).getCivDiploGD().messageBox.addMessage(new Message_Bulit_Fort(nCivID, nProvinceID));
            }
            return true;
        }
        return false;
    }

    public static final boolean destroyFort(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfFort() > 0) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= GameValues.gvBuildings.DESTROY_MOVEMENT_COST) {
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - GameValues.gvBuildings.DESTROY_MOVEMENT_COST);
                CFG.core.getProv(nProvinceID).setLvlOfFort(0);
                BuildingsManager.invalidateBuildingCountCache(CFG.core.getProv(nProvinceID).getCivId());
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_TEXT_MODIFIER_NEGATIVE);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean destroyTower(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfWatchTower() > 0) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= GameValues.gvBuildings.DESTROY_MOVEMENT_COST) {
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - GameValues.gvBuildings.DESTROY_MOVEMENT_COST);
                CFG.core.getProv(nProvinceID).setLvlOfWatchTower(0);
                BuildingsManager.invalidateBuildingCountCache(CFG.core.getProv(nProvinceID).getCivId());
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    CFG.core.getProv(nProvinceID).updateFogOfWar(CFG.core.getPlayerIDbyCivID(nCivID));
                }
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_TEXT_MODIFIER_NEGATIVE);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean destroyPort(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfPort() > 0) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= GameValues.gvBuildings.DESTROY_MOVEMENT_COST) {
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - GameValues.gvBuildings.DESTROY_MOVEMENT_COST);
                CFG.core.getProv(nProvinceID).setLvlOfPort(0);
                BuildingsManager.invalidateBuildingCountCache(CFG.core.getProv(nProvinceID).getCivId());
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_TEXT_MODIFIER_NEGATIVE);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean destroyFarm(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfFarm() > 0) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= GameValues.gvBuildings.DESTROY_MOVEMENT_COST) {
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - GameValues.gvBuildings.DESTROY_MOVEMENT_COST);
                CFG.core.getProv(nProvinceID).setLvlOfFarm(0);
                BuildingsManager.invalidateBuildingCountCache(CFG.core.getProv(nProvinceID).getCivId());
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_TEXT_MODIFIER_NEGATIVE);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean destroyWorkshop(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfWorkshop() > 0) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= GameValues.gvBuildings.DESTROY_MOVEMENT_COST) {
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - GameValues.gvBuildings.DESTROY_MOVEMENT_COST);
                CFG.core.getProv(nProvinceID).setLvlOfWorkshop(0);
                BuildingsManager.invalidateBuildingCountCache(CFG.core.getProv(nProvinceID).getCivId());
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_TEXT_MODIFIER_NEGATIVE);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean destroyMarket(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfMarket() > 0) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= GameValues.gvBuildings.DESTROY_MOVEMENT_COST) {
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - GameValues.gvBuildings.DESTROY_MOVEMENT_COST);
                CFG.core.getProv(nProvinceID).setLvlOfMarket(0);
                BuildingsManager.invalidateBuildingCountCache(CFG.core.getProv(nProvinceID).getCivId());
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_TEXT_MODIFIER_NEGATIVE);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean destroyLibrary(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfLibrary() > 0) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= GameValues.gvBuildings.DESTROY_MOVEMENT_COST) {
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - GameValues.gvBuildings.DESTROY_MOVEMENT_COST);
                CFG.core.getProv(nProvinceID).setLvlOfLibrary(0);
                BuildingsManager.invalidateBuildingCountCache(CFG.core.getProv(nProvinceID).getCivId());
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_TEXT_MODIFIER_NEGATIVE);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean destroyArmoury(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfArmoury() > 0) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= GameValues.gvBuildings.DESTROY_MOVEMENT_COST) {
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - GameValues.gvBuildings.DESTROY_MOVEMENT_COST);
                CFG.core.getProv(nProvinceID).setLvlOfArmoury(0);
                BuildingsManager.invalidateBuildingCountCache(CFG.core.getProv(nProvinceID).getCivId());
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_TEXT_MODIFIER_NEGATIVE);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean destroySupply(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfSupply() > 0) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= GameValues.gvBuildings.DESTROY_MOVEMENT_COST) {
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - GameValues.gvBuildings.DESTROY_MOVEMENT_COST);
                CFG.core.getProv(nProvinceID).setLvlOfSupply(0);
                BuildingsManager.invalidateBuildingCountCache(CFG.core.getProv(nProvinceID).getCivId());
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_TEXT_MODIFIER_NEGATIVE);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final int getTower_MaxLevel() {
        return GameValues.gvBuildingWatchTower.TOWER_NAMES.length - 1;
    }

    public static final int getTower_MaxLevel_CanBuild(int nCivID) {
        for (int i = 0; i < GameValues.gvBuildingWatchTower.TOWER_TECHNOLOGY_LEVEL.length; ++i) {
            if (!(GameValues.gvBuildingWatchTower.TOWER_TECHNOLOGY_LEVEL[i] > CFG.core.getCiv(nCivID).getTechLevel())) continue;
            return i - 1;
        }
        return BuildingsManager.getTower_MaxLevel();
    }

    public static final String getTower_Name(int nLevel) {
        try {
            return GameValues.gvBuildingWatchTower.TOWER_NAMES[nLevel];
        }
        catch (Exception e) {
            return GameValues.gvBuildingWatchTower.TOWER_NAMES[GameValues.gvBuildingWatchTower.TOWER_NAMES.length - 1];
        }
    }

    public static final int getTower_BuildCost(int nLevel, int nProvinceID) {
        try {
            int iNumOfBuildigns = BuildingsManager.getCivBuildingCount(CFG.core.getProv(nProvinceID).getCivId(), BUILDING_COUNT_TOWER);
            return BuildingsManager.getBalancedBuildCost(GameValues.gvBuildingWatchTower.TOWER_BUILD_COST[nLevel], GameValues.gvBuildingWatchTower.TOWER_EXTRA_COST_PER_TOWER, GameValues.gvBuildingWatchTower.TOWER_COST_DEVELOPMENT_MODIFIER, BUILDING_COUNT_TOWER, nLevel, nProvinceID);
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getTower_BuildMovementCost(int nLevel) {
        try {
            return GameValues.gvBuildingWatchTower.TOWER_BUILD_MOVEMENT_COST[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final float getTower_TechLevel(int nLevel) {
        try {
            return GameValues.gvBuildingWatchTower.TOWER_TECHNOLOGY_LEVEL[nLevel];
        }
        catch (Exception e) {
            return 0.0f;
        }
    }

    public static final int getTower_DefenseBonus(int nLevel) {
        try {
            return GameValues.gvBuildingWatchTower.TOWER_DEFENSE_BONUS[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getTower_Construction(int nLevel) {
        try {
            return GameValues.gvBuildingWatchTower.TOWER_CONSTRUCTION[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final boolean canBuildTower(int nProvinceID) {
        return CFG.core.getProv(nProvinceID).getLvlOfWatchTower() < BuildingsManager.getTower_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getTower_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1) && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getMovemPoints() >= BuildingsManager.getTower_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1);
    }

    public static final boolean constructTower(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfWatchTower() < BuildingsManager.getTower_MaxLevel() && CFG.core.getCiv(nCivID).getTechLevel() >= BuildingsManager.getTower_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1)) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= BuildingsManager.getTower_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1) && CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getTower_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.TOWER) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - BuildingsManager.getTower_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1));
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getTower_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Tower(nProvinceID, BuildingsManager.getTower_Construction(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_TOWER);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean constructTower_Foreign(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfWatchTower() < BuildingsManager.getTower_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getTower_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1)) {
            if (CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getTower_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.TOWER) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getTower_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Tower(nProvinceID, BuildingsManager.getTower_Construction(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_TOWER);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean buildTower(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfWatchTower() < BuildingsManager.getTower_MaxLevel()) {
            CFG.core.getProv(nProvinceID).setLvlOfWatchTower(CFG.core.getProv(nProvinceID).getLvlOfWatchTower() + 1);
            BuildingsManager.invalidateBuildingCountCache(nCivID);
            ++CFG.core.getCiv((int)nCivID).civGD.numOfBuildingsConstructed;
            for (int i = 0; i < CFG.core.getPlayersSize(); ++i) {
                if (CFG.core.getCiv(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId()).getNumOfProvs() <= 0) continue;
                for (int j = 0; j < CFG.core.getProv(nProvinceID).getNeighProvincesSize(); ++j) {
                    CFG.core.getProv(CFG.core.getProv(nProvinceID).getNeighProvinces(j)).updateFogOfWar(i);
                }
            }
            if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                CFG.core.getCiv((int)nCivID).getCivDiploGD().messageBox.addMessage(new Message_Bulit_Tower(nCivID, nProvinceID));
            }
            return true;
        }
        return false;
    }

    public static final int getPort_MaxLevel() {
        return GameValues.gvBuildingPort.PORT_NAMES.length - 1;
    }

    public static final String getPort_Name(int nLevel) {
        try {
            return GameValues.gvBuildingPort.PORT_NAMES[nLevel];
        }
        catch (Exception e) {
            return GameValues.gvBuildingPort.PORT_NAMES[GameValues.gvBuildingPort.PORT_NAMES.length - 1];
        }
    }

    public static final int getPort_BuildCost(int nLevel, int nProvinceID) {
        try {
            int iNumOfBuildigns = BuildingsManager.getCivBuildingCount(CFG.core.getProv(nProvinceID).getCivId(), BUILDING_COUNT_PORT);
            return BuildingsManager.getBalancedBuildCost(GameValues.gvBuildingPort.PORT_BUILD_COST[nLevel], GameValues.gvBuildingPort.PORT_EXTRA_COST_PER_PORT, GameValues.gvBuildingPort.PORT_COST_DEVELOPMENT_MODIFIER, BUILDING_COUNT_PORT, nLevel, nProvinceID);
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getPort_BuildMovementCost(int nLevel) {
        try {
            return GameValues.gvBuildingPort.PORT_BUILD_MOVEMENT_COST[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getPort_Construction(int nLevel) {
        try {
            return GameValues.gvBuildingPort.PORT_CONSTRUCTION[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final float getPort_TechLevel(int nLevel) {
        try {
            return GameValues.gvBuildingPort.PORT_TECHNOLOGY_LEVEL[nLevel];
        }
        catch (Exception e) {
            return 0.0f;
        }
    }

    public static final float getPort_IncomeProduction(int nLevel) {
        // Called once per province per income update (and nLevel is -1 for most
        // provinces), so an out-of-range index must not throw: building and
        // throwing an exception here dominated the budget update.
        float[] values = GameValues.gvBuildingPort.PORT_INCOME_PRODUCTION;
        if (nLevel < 0 || nLevel >= values.length) return 0.0f;
        return values[nLevel];
    }

    public static final boolean canBuildPort(int nProvinceID) {
        return CFG.core.getProv(nProvinceID).getLvlOfPort() < BuildingsManager.getPort_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getPort_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1) && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getMovemPoints() >= BuildingsManager.getPort_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1) && CFG.core.getProv(nProvinceID).getNeighSeaProvincesSize() > 0;
    }

    public static final boolean constructPort(int nProvinceID, int nCivID) {
        if (CFG.core.getProv(nProvinceID).getLvlOfPort() >= 0 && CFG.core.getProv(nProvinceID).getLvlOfPort() < BuildingsManager.getPort_MaxLevel() && CFG.core.getCiv(nCivID).getTechLevel() >= BuildingsManager.getPort_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1)) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= BuildingsManager.getPort_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1) && (CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getPort_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1, nProvinceID) || age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.hasSeaOnlyWar(nCivID))) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.PORT) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - BuildingsManager.getPort_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1));
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getPort_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction(nProvinceID, BuildingsManager.getPort_Construction(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_PORT);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean constructPort_Foreign(int nProvinceID, int nCivID) {
        if (CFG.core.getProv(nProvinceID).getLvlOfPort() >= 0 && CFG.core.getProv(nProvinceID).getLvlOfPort() < BuildingsManager.getPort_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getPort_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1)) {
            if (CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getPort_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.PORT) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getPort_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction(nProvinceID, BuildingsManager.getPort_Construction(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_PORT);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean buildPort(int nProvinceID, int nCivID) {
        if (CFG.core.getProv(nProvinceID).getLvlOfPort() >= 0 && CFG.core.getProv(nProvinceID).getLvlOfPort() < BuildingsManager.getPort_MaxLevel()) {
            CFG.core.getProv(nProvinceID).setLvlOfPort(CFG.core.getProv(nProvinceID).getLvlOfPort() + 1);
            BuildingsManager.invalidateBuildingCountCache(nCivID);
            ++CFG.core.getCiv((int)nCivID).civGD.numOfBuildingsConstructed;
            if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                CFG.core.getCiv((int)nCivID).getCivDiploGD().messageBox.addMessage(new Message_Bulit_Port(nCivID, nProvinceID));
            }
            return true;
        }
        return false;
    }

    public static final int getFarm_MaxLevel() {
        return GameValues.gvBuildingFarm.FARM_NAMES.length - 1;
    }

    public static final int getFarm_MaxLevel_CanBuild(int nCivID) {
        for (int i = 0; i < GameValues.gvBuildingFarm.FARM_TECHNOLOGY_LEVEL.length; ++i) {
            if (!(GameValues.gvBuildingFarm.FARM_TECHNOLOGY_LEVEL[i] > CFG.core.getCiv(nCivID).getTechLevel())) continue;
            return i - 1;
        }
        return BuildingsManager.getFarm_MaxLevel();
    }

    public static final String getFarm_Name(int nLevel) {
        try {
            return GameValues.gvBuildingFarm.FARM_NAMES[nLevel];
        }
        catch (Exception e) {
            return GameValues.gvBuildingFarm.FARM_NAMES[GameValues.gvBuildingFarm.FARM_NAMES.length - 1];
        }
    }

    /** Balanced, income-anchored construction cost (R13.90).
     *  Anchored to the province's live income + civ income per province + economy,
     *  with bounded sqrt escalation by civ building count. Never tied to the
     *  global scenario starting population (which made farm/workshop eat decades
     *  of national income in large-population scenarios). */
    /** Legacy building ID adapters (0..9 match ConstructionType ordinals). */
    public static final int getBuildingLegacyMaxLevel(int id) {
        switch (id) {
            case 0: return getPort_MaxLevel();
            case 1: return getTower_MaxLevel();
            case 2: return getFort_MaxLevel();
            case 3: return getFarm_MaxLevel();
            case 4: return getLibrary_MaxLevel();
            case 5: return getArmoury_MaxLevel();
            case 6: return getWorkshop_MaxLevel();
            case 7: return getSupply_MaxLevel();
            case 8: return getMarket_MaxLevel();
            case 9: return getAirDefense_MaxLevel();
            default: return 0;
        }
    }

    public static final int getLegacyLevel(Province prov, int id) {
        switch (id) {
            case 0: return prov.getLvlOfPort();
            case 1: return prov.getLvlOfWatchTower();
            case 2: return prov.getLvlOfFort();
            case 3: return prov.getLvlOfFarm();
            case 4: return prov.getLvlOfLibrary();
            case 5: return prov.getLvlOfArmoury();
            case 6: return prov.getLvlOfWorkshop();
            case 7: return prov.getLvlOfSupply();
            case 8: return prov.getLvlOfMarket();
            case 9: return prov.provGD.iAirDefense;
            default: return 0;
        }
    }

    public static final void setLegacyLevel(Province prov, int id, int level) {
        switch (id) {
            case 0: prov.setLvlOfPort(level); break;
            case 1: prov.setLvlOfWatchTower(level); break;
            case 2: prov.setLvlOfFort(level); break;
            case 3: prov.setLvlOfFarm(level); break;
            case 4: prov.setLvlOfLibrary(level); break;
            case 5: prov.setLvlOfArmoury(level); break;
            case 6: prov.setLvlOfWorkshop(level); break;
            case 7: prov.setLvlOfSupply(level); break;
            case 8: prov.setLvlOfMarket(level); break;
            case 9: prov.provGD.iAirDefense = level; break;
            default: break;
        }
    }

    public static final int getLegacyBuildCost(Province prov, int id, int level) {
        int p = prov.getProvID();
        switch (id) {
            case 0: return getPort_BuildCost(level, p);
            case 1: return getTower_BuildCost(level, p);
            case 2: return getFort_BuildCost(level, p);
            case 3: return getFarm_BuildCost(level, p);
            case 4: return getLibrary_BuildCost(level, p);
            case 5: return getArmoury_BuildCost(level, p);
            case 6: return getWorkshop_BuildCost(level, p);
            case 7: return getSupply_BuildCost(level, p);
            case 8: return getMarket_BuildCost(level, p);
            case 9: return getAirDefense_BuildCost(level, p);
            default: return Integer.MAX_VALUE;
        }
    }

    public static final int getBalancedBuildCost(float baseCost, float extraPerBuilding, float devModifier,
            int buildingType, int nLevel, int nProvinceID) {
        try {
            Province prov = CFG.core.getProv(nProvinceID);
            int civID = prov.getCivId();
            float provIncome = Math.max(0.0f, prov.incomeTaxation + prov.incomeProduction);
            float civIncomePerProv = 0.0f;
            if (civID > 0 && civID < CFG.core.getCivsSize()) {
                Civilization civ = CFG.core.getCiv(civID);
                civIncomePerProv = Math.max(0.0f, (float)civ.iBudget / (float)Math.max(1, civ.getNumOfProvs()));
            }
            // Anchor strictly to live income (province + civ income per province),
            // never to economy stock or scenario starting population.
            float anchor = Math.max(25.0f, provIncome + 0.5f * civIncomePerProv);
            int count = BuildingsManager.getCivBuildingCount(civID, buildingType);
            float escalation = 1.0f + Math.min(1.5f, Math.max(0.0f, extraPerBuilding) * 1000.0f * (float)Math.sqrt(Math.max(0, count)));
            float dev = 1.0f + Math.max(0.0f, devModifier) * 8.0f * (1.0f - prov.getDeveLvl());
            float terrain = 1.0f + CFG.terrainTypesManager.getBuildCost(prov.getTerrainTypeID());
            float raw = anchor * (baseCost * 3.5f * escalation * dev + Math.max(0.0f, devModifier)) * terrain;
            if (raw > (float)Integer.MAX_VALUE) return Integer.MAX_VALUE;
            return Math.max(50, (int)raw);
        } catch (Exception e) {
            return 0;
        }
    }

    /** Approximate historical era in which a building level becomes relevant (0..11). */
    /** R13.97 fallback for mass-build map modes: covers ALL owned provinces
     *  (including newly captured ones missing from the visible PIV index) and
     *  single-click boxes on the active province. */
    public static final int massBuildFallback(int mapModeID, int minX, int minY, int maxX, int maxY, int activeProvID) {
        ConstructionType type = null;
        if (mapModeID == age.of.civilizations2.jakowski.lukasz.MapA.Mode.MapModesManager.VIEW_LEVEL_OF_SUPPLY_MODE) type = ConstructionType.SUPPLY;
        else if (mapModeID == age.of.civilizations2.jakowski.lukasz.MapA.Mode.MapModesManager.VIEW_LEVEL_OF_FARM_MODE) type = ConstructionType.FARM;
        else if (mapModeID == age.of.civilizations2.jakowski.lukasz.MapA.Mode.MapModesManager.VIEW_LEVEL_OF_WORKSHOP_MODE) type = ConstructionType.WORKSHOP;
        else if (mapModeID == age.of.civilizations2.jakowski.lukasz.MapA.Mode.MapModesManager.VIEW_LEVEL_OF_MARKET_MODE) type = ConstructionType.MARKET;
        else if (mapModeID == age.of.civilizations2.jakowski.lukasz.MapA.Mode.MapModesManager.VIEW_LEVEL_OF_LIBRARY_MODE) type = ConstructionType.LIBRARY;
        else if (mapModeID == age.of.civilizations2.jakowski.lukasz.MapA.Mode.MapModesManager.VIEW_LEVEL_OF_ARMOURY_MODE) type = ConstructionType.ARMOURY;
        else if (mapModeID == age.of.civilizations2.jakowski.lukasz.MapA.Mode.MapModesManager.VIEW_LEVEL_OF_PORT_MODE) type = ConstructionType.PORT;
        else if (mapModeID == age.of.civilizations2.jakowski.lukasz.MapA.Mode.MapModesManager.VIEW_LEVEL_OF_FORTIFICATIONS_MODE) type = ConstructionType.FORT;
        else if (mapModeID == age.of.civilizations2.jakowski.lukasz.MapA.Mode.MapModesManager.VIEW_LEVEL_OF_WATCH_TOWER_MODE) type = ConstructionType.TOWER;
        if (type == null) return 0;
        int playerCiv = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
        boolean tinyBox = Math.abs(maxX - minX) <= CFG.PADD && Math.abs(maxY - minY) <= CFG.PADD;
        int done = 0;
        int size = CFG.core.getProvinSize();
        for (int p = 0; p < size; ++p) {
            if (tinyBox) {
                if (p != activeProvID) continue;
            } else if (!age.of.civilizations2.jakowski.lukasz.TouchManager.aUSMIIBXC(p, minX, minY, maxX, maxY)) continue;
            Province prov = CFG.core.getProv(p);
            if (prov.getCivId() != playerCiv || prov.isOccupied() || prov.getWastelandLvl() >= 0) continue;
            boolean built = false;
            switch (type) {
                case SUPPLY: built = BuildingsManager.constructSupply(p, playerCiv); break;
                case FARM: built = BuildingsManager.constructFarm(p, playerCiv); break;
                case WORKSHOP: built = BuildingsManager.constructWorkshop(p, playerCiv); break;
                case MARKET: built = BuildingsManager.constructMarket(p, playerCiv); break;
                case LIBRARY: built = BuildingsManager.constructLibrary(p, playerCiv); break;
                case ARMOURY: built = BuildingsManager.constructArmoury(p, playerCiv); break;
                case PORT: built = BuildingsManager.constructPort(p, playerCiv); break;
                case FORT: built = BuildingsManager.constructFort(p, playerCiv); break;
                case TOWER: built = BuildingsManager.constructTower(p, playerCiv); break;
                default: break;
            }
            if (built) done++;
        }
        if (done > 0) {
            CFG.gameAction.updateInGame_ProvinceInfo();
            CFG.menus.updateInGameTopAll(playerCiv);
        }
        return done;
    }

    public static final int getBuildingLevelEra(float techRequirement) {
        return Math.max(0, Math.min(11, (int)(techRequirement * 6.0f)));
    }

    public static final int getFarm_BuildCost(int nLevel, int nProvinceID) {
        try {
            int iNumOfBuildigns = BuildingsManager.getCivBuildingCount(CFG.core.getProv(nProvinceID).getCivId(), BUILDING_COUNT_FARM);
            return BuildingsManager.getBalancedBuildCost(GameValues.gvBuildingFarm.FARM_BUILD_COST[nLevel], GameValues.gvBuildingFarm.FARM_EXTRA_COST_PER_FARM, GameValues.gvBuildingFarm.FARM_COST_DEVELOPMENT_MODIFIER, BUILDING_COUNT_FARM, nLevel, nProvinceID);
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getFarm_Construction(int nLevel) {
        try {
            return GameValues.gvBuildingFarm.FARM_CONSTRUCTION[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getFarm_BuildMovementCost(int nLevel) {
        try {
            return GameValues.gvBuildingFarm.FARM_BUILD_MOVEMENT_COST[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final float getFarm_TechLevel(int nLevel) {
        try {
            return GameValues.gvBuildingFarm.FARM_TECHNOLOGY_LEVEL[nLevel];
        }
        catch (Exception e) {
            return 0.0f;
        }
    }

    public static final float getFarm_GrowthRateBonus(int nLevel) {
        try {
            return GameValues.gvBuildingFarm.FARM_GROWTH_RATE_BONUS[nLevel];
        }
        catch (Exception e) {
            return GameValues.gvBuildingFarm.FARM_GROWTH_RATE_BONUS[GameValues.gvBuildingFarm.FARM_GROWTH_RATE_BONUS.length - 1];
        }
    }

    public static final boolean constructFarm(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfFarm() < BuildingsManager.getFarm_MaxLevel() && CFG.core.getCiv(nCivID).getTechLevel() >= BuildingsManager.getFarm_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1)) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= BuildingsManager.getFarm_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1) && CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getFarm_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.FARM) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - BuildingsManager.getFarm_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1));
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getFarm_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Farm(nProvinceID, BuildingsManager.getFarm_Construction(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_FARM);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean constructFarm_Foreign(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfFarm() < BuildingsManager.getFarm_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getFarm_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1)) {
            if (CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getFarm_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.FARM) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getFarm_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Farm(nProvinceID, BuildingsManager.getFarm_Construction(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_FARM);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean buildFarm(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfFarm() < BuildingsManager.getFarm_MaxLevel()) {
            CFG.core.getProv(nProvinceID).setLvlOfFarm(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1);
            BuildingsManager.invalidateBuildingCountCache(nCivID);
            ++CFG.core.getCiv((int)nCivID).civGD.numOfBuildingsConstructed;
            if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                CFG.core.getCiv((int)nCivID).getCivDiploGD().messageBox.addMessage(new Message_Bulit_Farm(nCivID, nProvinceID));
            }
            return true;
        }
        return false;
    }

    public static boolean canBuildFarm_Terrain(int nProvinceID) {
        return CFG.terrainTypesManager.getPopulationGrowth(CFG.core.getProv(nProvinceID).getTerrainTypeID()) >= (float)GameValues.gvBuildings.FARM_MIN_TERRAIN_GROWTH_RATE_REQUIRED;
    }

    public static final boolean canBuildFarm(int nProvinceID) {
        return CFG.core.getProv(nProvinceID).getLvlOfFarm() < BuildingsManager.getFarm_MaxLevel() && BuildingsManager.canBuildFarm_Terrain(nProvinceID) && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getFarm_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1) && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getMovemPoints() >= BuildingsManager.getFarm_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfFarm() + 1);
    }

    public static final int getLibrary_MaxLevel() {
        return GameValues.gvBuildingLibrary.LIBRARY_NAMES.length - 1;
    }

    public static final int getLibrary_MaxLevel_CanBuild(int nCivID) {
        for (int i = 0; i < GameValues.gvBuildingLibrary.LIBRARY_TECH_LEVEL.length; ++i) {
            if (!(GameValues.gvBuildingLibrary.LIBRARY_TECH_LEVEL[i] > CFG.core.getCiv(nCivID).getTechLevel())) continue;
            return i - 1;
        }
        return BuildingsManager.getLibrary_MaxLevel();
    }

    public static final String getLibrary_Name(int nLevel) {
        try {
            return GameValues.gvBuildingLibrary.LIBRARY_NAMES[nLevel];
        }
        catch (Exception e) {
            return GameValues.gvBuildingLibrary.LIBRARY_NAMES[GameValues.gvBuildingLibrary.LIBRARY_NAMES.length - 1];
        }
    }

    public static final int getLibrary_BuildCost(int nLevel, int nProvinceID) {
        try {
            int iNumOfBuildigns = BuildingsManager.getCivBuildingCount(CFG.core.getProv(nProvinceID).getCivId(), BUILDING_COUNT_LIBRARY);
            return BuildingsManager.getBalancedBuildCost(GameValues.gvBuildingLibrary.LIBRARY_BUILD_COST[nLevel], GameValues.gvBuildingLibrary.LIBRARY_EXTRA_COST_PER_LIBRARY, GameValues.gvBuildingLibrary.LIBRARY_COST_DEVELOPMENT_MODIFIER, BUILDING_COUNT_LIBRARY, nLevel, nProvinceID);
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getLibrary_BuildMovementCost(int nLevel) {
        try {
            return GameValues.gvBuildingLibrary.LIBRARY_BUILD_MOVEMENT_COST[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getLibrary_ResearchPerPopulation(int nLevel) {
        try {
            return GameValues.gvBuildingLibrary.LIBRARY_RESEARCH_PER_POPULATION[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final float getLibrary_TechLevel(int nLevel) {
        try {
            return GameValues.gvBuildingLibrary.LIBRARY_TECH_LEVEL[nLevel];
        }
        catch (Exception e) {
            return 0.0f;
        }
    }

    public static final int getLibrary_Construction(int nLevel) {
        try {
            return GameValues.gvBuildingLibrary.LIBRARY_CONSTRUCTION[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final boolean constructLibrary(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfLibrary() < BuildingsManager.getLibrary_MaxLevel() && CFG.core.getCiv(nCivID).getTechLevel() >= BuildingsManager.getLibrary_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1)) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= BuildingsManager.getLibrary_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1) && CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getLibrary_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.LIBRARY) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - BuildingsManager.getLibrary_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1));
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getLibrary_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Library(nProvinceID, BuildingsManager.getLibrary_Construction(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_LIBRARY);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean constructLibrary_Foreign(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfLibrary() < BuildingsManager.getLibrary_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getLibrary_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1)) {
            if (CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getLibrary_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.LIBRARY) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getLibrary_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Library(nProvinceID, BuildingsManager.getLibrary_Construction(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_LIBRARY);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean buildLibrary(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfLibrary() < BuildingsManager.getLibrary_MaxLevel()) {
            CFG.core.getProv(nProvinceID).setLvlOfLibrary(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1);
            BuildingsManager.invalidateBuildingCountCache(nCivID);
            ++CFG.core.getCiv((int)nCivID).civGD.numOfBuildingsConstructed;
            if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                CFG.core.getCiv((int)nCivID).getCivDiploGD().messageBox.addMessage(new Message_Built_Library(nCivID, nProvinceID));
            }
            return true;
        }
        return false;
    }

    public static final boolean canBuildLibrary(int nProvinceID) {
        return CFG.core.getProv(nProvinceID).getLvlOfLibrary() < BuildingsManager.getLibrary_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getLibrary_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1) && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getMovemPoints() >= BuildingsManager.getLibrary_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfLibrary() + 1);
    }

    public static final int getArmoury_MaxLevel() {
        return GameValues.gvBuildingArmoury.ARMOURY_NAMES.length - 1;
    }

    public static final String getArmoury_Name(int nLevel) {
        try {
            return GameValues.gvBuildingArmoury.ARMOURY_NAMES[nLevel];
        }
        catch (Exception e) {
            return GameValues.gvBuildingArmoury.ARMOURY_NAMES[GameValues.gvBuildingArmoury.ARMOURY_NAMES.length - 1];
        }
    }

    public static final int getArmoury_BuildCost(int nLevel, int nProvinceID) {
        try {
            int iNumOfBuildigns = BuildingsManager.getCivBuildingCount(CFG.core.getProv(nProvinceID).getCivId(), BUILDING_COUNT_ARMOURY);
            return BuildingsManager.getBalancedBuildCost(GameValues.gvBuildingArmoury.ARMOURY_BUILD_COST[nLevel], GameValues.gvBuildingArmoury.ARMOURY_EXTRA_COST_PER_ARMOURY, GameValues.gvBuildingArmoury.ARMOURY_COST_DEVELOPMENT_MODIFIER, BUILDING_COUNT_ARMOURY, nLevel, nProvinceID);
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getArmoury_BuildMovementCost(int nLevel) {
        try {
            return GameValues.gvBuildingArmoury.ARMOURY_BUILD_MOVEMENT_COST[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final float getArmoury_TechLevel(int nLevel) {
        try {
            return GameValues.gvBuildingArmoury.ARMOURY_TECH_LEVEL[nLevel];
        }
        catch (Exception e) {
            return 0.0f;
        }
    }

    public static final int getArmoury_Construction(int nLevel) {
        try {
            return GameValues.gvBuildingArmoury.ARMOURY_CONSTRUCTION[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final boolean constructArmoury(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfArmoury() < BuildingsManager.getArmoury_MaxLevel() && CFG.core.getCiv(nCivID).getTechLevel() >= BuildingsManager.getArmoury_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1)) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= BuildingsManager.getArmoury_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1) && CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getArmoury_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.ARMOURY) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - BuildingsManager.getArmoury_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1));
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getArmoury_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Armoury(nProvinceID, BuildingsManager.getArmoury_Construction(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_ARMOURY);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean constructArmoury_Foreign(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfArmoury() < BuildingsManager.getArmoury_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getArmoury_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1)) {
            if (CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getArmoury_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.ARMOURY) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getArmoury_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Armoury(nProvinceID, BuildingsManager.getArmoury_Construction(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_ARMOURY);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean buildArmoury(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfArmoury() < BuildingsManager.getArmoury_MaxLevel()) {
            CFG.core.getProv(nProvinceID).setLvlOfArmoury(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1);
            BuildingsManager.invalidateBuildingCountCache(nCivID);
            ++CFG.core.getCiv((int)nCivID).civGD.numOfBuildingsConstructed;
            if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                CFG.core.getCiv((int)nCivID).getCivDiploGD().messageBox.addMessage(new Message_Bulit_Armoury(nCivID, nProvinceID));
            }
            return true;
        }
        return false;
    }

    public static final boolean canBuildArmoury(int nProvinceID) {
        return CFG.core.getProv(nProvinceID).getLvlOfArmoury() < BuildingsManager.getArmoury_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getArmoury_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1) && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getMovemPoints() >= BuildingsManager.getArmoury_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfArmoury() + 1);
    }

    public static final int getWorkshop_MaxLevel() {
        return GameValues.gvBuildingWorkshop.WORKSHOP_NAMES.length - 1;
    }

    public static final int getWorkshop_MaxLevel_CanBuild(int nCivID) {
        for (int i = 0; i < GameValues.gvBuildingWorkshop.WORKSHOP_TECHNOLOGY_LEVEL.length; ++i) {
            if (!(GameValues.gvBuildingWorkshop.WORKSHOP_TECHNOLOGY_LEVEL[i] > CFG.core.getCiv(nCivID).getTechLevel())) continue;
            return i - 1;
        }
        return BuildingsManager.getWorkshop_MaxLevel();
    }

    public static final String getWorkshop_Name(int nLevel) {
        try {
            return GameValues.gvBuildingWorkshop.WORKSHOP_NAMES[nLevel];
        }
        catch (Exception e) {
            return GameValues.gvBuildingWorkshop.WORKSHOP_NAMES[GameValues.gvBuildingWorkshop.WORKSHOP_NAMES.length - 1];
        }
    }

    public static final int getWorkshop_BuildCost(int nLevel, int nProvinceID) {
        try {
            int iNumOfBuildigns = BuildingsManager.getCivBuildingCount(CFG.core.getProv(nProvinceID).getCivId(), BUILDING_COUNT_WORKSHOP);
            return BuildingsManager.getBalancedBuildCost(GameValues.gvBuildingWorkshop.WORKSHOP_BUILD_COST[nLevel], GameValues.gvBuildingWorkshop.WORKSHOP_EXTRA_COST_PER_WORKSHOP, GameValues.gvBuildingWorkshop.WORKSHOP_COST_DEVELOPMENT_MODIFIER, BUILDING_COUNT_WORKSHOP, nLevel, nProvinceID);
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getWorkshop_Construction(int nLevel) {
        try {
            return GameValues.gvBuildingWorkshop.WORKSHOP_CONSTRUCTION[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getWorkshop_BuildMovementCost(int nLevel) {
        try {
            return GameValues.gvBuildingWorkshop.WORKSHOP_BUILD_MOVEMENT_COST[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final float getWorkshop_TechLevel(int nLevel) {
        try {
            return GameValues.gvBuildingWorkshop.WORKSHOP_TECHNOLOGY_LEVEL[nLevel];
        }
        catch (Exception e) {
            return 0.0f;
        }
    }

    public static final float getWorkshop_IncomeProduction(int nLevel) {
        float[] values = GameValues.gvBuildingWorkshop.WORKSHOP_INCOME_PRODUCTION;
        if (nLevel < 0 || nLevel >= values.length) return values[values.length - 1];
        return values[nLevel];
    }

    public static final boolean constructWorkshop(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfWorkshop() < BuildingsManager.getWorkshop_MaxLevel() && CFG.core.getCiv(nCivID).getTechLevel() >= BuildingsManager.getWorkshop_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1)) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= BuildingsManager.getWorkshop_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1) && CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getWorkshop_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.WORKSHOP) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - BuildingsManager.getWorkshop_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1));
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getWorkshop_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Workshop(nProvinceID, BuildingsManager.getWorkshop_Construction(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_WORKSHOP);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean constructWorkshop_Foreign(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfWorkshop() < BuildingsManager.getWorkshop_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getWorkshop_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1)) {
            if (CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getWorkshop_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.WORKSHOP) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getWorkshop_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Workshop(nProvinceID, BuildingsManager.getWorkshop_Construction(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_WORKSHOP);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean buildWorkshop(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfWorkshop() < BuildingsManager.getWorkshop_MaxLevel()) {
            CFG.core.getProv(nProvinceID).setLvlOfWorkshop(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1);
            BuildingsManager.invalidateBuildingCountCache(nCivID);
            ++CFG.core.getCiv((int)nCivID).civGD.numOfBuildingsConstructed;
            if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                CFG.core.getCiv((int)nCivID).getCivDiploGD().messageBox.addMessage(new Message_Bulit_Workshop(nCivID, nProvinceID));
            }
            return true;
        }
        return false;
    }

    public static final boolean canBuildWorkshop(int nProvinceID) {
        return CFG.core.getProv(nProvinceID).getLvlOfWorkshop() < BuildingsManager.getWorkshop_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getWorkshop_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1) && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getMovemPoints() >= BuildingsManager.getWorkshop_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfWorkshop() + 1);
    }

    public static final int getMarket_MaxLevel() {
        return GameValues.gvBuildingMarket.MARKET_NAMES.length - 1;
    }

    public static final int getMarket_MaxLevel_CanBuild(int nCivID) {
        for (int i = 0; i < GameValues.gvBuildingMarket.MARKET_TECHNOLOGY_LEVEL.length; ++i) {
            if (!(GameValues.gvBuildingMarket.MARKET_TECHNOLOGY_LEVEL[i] > CFG.core.getCiv(nCivID).getTechLevel())) continue;
            return i - 1;
        }
        return BuildingsManager.getMarket_MaxLevel();
    }

    public static final String getMarket_Name(int nLevel) {
        try {
            return GameValues.gvBuildingMarket.MARKET_NAMES[nLevel];
        }
        catch (Exception e) {
            return GameValues.gvBuildingMarket.MARKET_NAMES[GameValues.gvBuildingMarket.MARKET_NAMES.length - 1];
        }
    }

    public static final int getMarket_BuildCost(int nLevel, int nProvinceID) {
        try {
            int iNumOfBuildigns = BuildingsManager.getCivBuildingCount(CFG.core.getProv(nProvinceID).getCivId(), BUILDING_COUNT_MARKET);
            return BuildingsManager.getBalancedBuildCost(GameValues.gvBuildingMarket.MARKET_BUILD_COST[nLevel], GameValues.gvBuildingMarket.MARKET_EXTRA_COST_PER_MARKET, GameValues.gvBuildingMarket.MARKET_COST_DEVELOPMENT_MODIFIER, BUILDING_COUNT_MARKET, nLevel, nProvinceID);
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getMarket_Construction(int nLevel) {
        try {
            return GameValues.gvBuildingMarket.MARKET_CONSTRUCTION[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getMarket_BuildMovementCost(int nLevel) {
        try {
            return GameValues.gvBuildingMarket.MARKET_BUILD_MOVEMENT_COST[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final float getMarket_TechLevel(int nLevel) {
        try {
            return GameValues.gvBuildingMarket.MARKET_TECHNOLOGY_LEVEL[nLevel];
        }
        catch (Exception e) {
            return 0.0f;
        }
    }

    public static final float getMarket_IncomeTaxation(int nLevel) {
        float[] values = GameValues.gvBuildingMarket.MARKET_INCOME_TAXATION;
        if (nLevel < 0 || nLevel >= values.length) return values[values.length - 1];
        return values[nLevel];
    }

    public static final boolean constructMarket(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfMarket() < BuildingsManager.getMarket_MaxLevel() && CFG.core.getCiv(nCivID).getTechLevel() >= BuildingsManager.getMarket_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1)) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= BuildingsManager.getMarket_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1) && CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getMarket_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.MARKET) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - BuildingsManager.getMarket_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1));
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getMarket_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Market(nProvinceID, BuildingsManager.getMarket_Construction(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_MARKET);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean constructMarket_Foreign(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfMarket() < BuildingsManager.getMarket_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getMarket_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1)) {
            if (CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getMarket_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.MARKET) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getMarket_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Market(nProvinceID, BuildingsManager.getMarket_Construction(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_MARKET);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean buildMarket(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfMarket() < BuildingsManager.getMarket_MaxLevel()) {
            CFG.core.getProv(nProvinceID).setLvlOfMarket(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1);
            BuildingsManager.invalidateBuildingCountCache(nCivID);
            ++CFG.core.getCiv((int)nCivID).civGD.numOfBuildingsConstructed;
            if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                CFG.core.getCiv((int)nCivID).getCivDiploGD().messageBox.addMessage(new Message_Bulit_Market(nCivID, nProvinceID));
            }
            return true;
        }
        return false;
    }

    public static final boolean canBuildMarket(int nProvinceID) {
        return CFG.core.getProv(nProvinceID).getLvlOfMarket() < BuildingsManager.getMarket_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getMarket_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1) && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getMovemPoints() >= BuildingsManager.getMarket_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfMarket() + 1);
    }

    public static final int getSupply_MaxLevel() {
        return GameValues.gvBuildingSupplyCamp.SUPPLY_NAMES.length - 1;
    }

    public static final String getSupply_Name(int nLevel) {
        try {
            return GameValues.gvBuildingSupplyCamp.SUPPLY_NAMES[nLevel];
        }
        catch (Exception e) {
            return GameValues.gvBuildingSupplyCamp.SUPPLY_NAMES[GameValues.gvBuildingSupplyCamp.SUPPLY_NAMES.length - 1];
        }
    }

    public static final int getSupply_BuildCost(int nLevel, int nProvinceID) {
        try {
            int iNumOfBuildigns = BuildingsManager.getCivBuildingCount(CFG.core.getProv(nProvinceID).getCivId(), BUILDING_COUNT_SUPPLY);
            return BuildingsManager.getBalancedBuildCost(GameValues.gvBuildingSupplyCamp.SUPPLY_BUILD_COST[nLevel], GameValues.gvBuildingSupplyCamp.SUPPLY_EXTRA_COST_PER_SUPPLY, GameValues.gvBuildingSupplyCamp.SUPPLY_COST_DEVELOPMENT_MODIFIER, BUILDING_COUNT_SUPPLY, nLevel, nProvinceID);
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final float getSupply_Bonus(int nLevel) {
        float[] values = GameValues.gvBuildingSupplyCamp.SUPPLY_BONUS;
        if (nLevel < 0 || nLevel >= values.length) return values[values.length - 1];
        return values[nLevel];
    }

    public static final int getSupply_BuildMovementCost(int nLevel) {
        try {
            return GameValues.gvBuildingSupplyCamp.SUPPLY_BUILD_MOVEMENT_COST[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final float getSupply_TechLevel(int nLevel) {
        try {
            return GameValues.gvBuildingSupplyCamp.SUPPLY_TECH_LEVEL[nLevel];
        }
        catch (Exception e) {
            return 0.0f;
        }
    }

    public static final int getSupply_Construction(int nLevel) {
        try {
            return GameValues.gvBuildingSupplyCamp.SUPPLY_CONSTRUCTION[nLevel];
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final boolean constructSupply(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfSupply() < BuildingsManager.getSupply_MaxLevel() && CFG.core.getCiv(nCivID).getTechLevel() >= BuildingsManager.getSupply_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1)) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= BuildingsManager.getSupply_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1) && CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getSupply_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.SUPPLY) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - BuildingsManager.getSupply_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1));
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getSupply_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Supply(nProvinceID, BuildingsManager.getSupply_Construction(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_SUPPLY);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean constructSupply_Foreign(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfSupply() < BuildingsManager.getSupply_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getSupply_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1)) {
            if (CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getSupply_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1, nProvinceID)) {
                if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, ConstructionType.SUPPLY) > 0) {
                    return false;
                }
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getSupply_BuildCost(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new BuildingsConstruction__Supply(nProvinceID, BuildingsManager.getSupply_Construction(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    Core.addProvinceDot(nProvinceID, Colors.COLOR_SUPPLY);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean canBuildSupply(int nProvinceID) {
        return CFG.core.getProv(nProvinceID).getLvlOfSupply() < BuildingsManager.getSupply_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getSupply_TechLevel(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1) && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getMovemPoints() >= BuildingsManager.getSupply_BuildMovementCost(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1);
    }

    public static final boolean buildSupply(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).getLvlOfSupply() < BuildingsManager.getSupply_MaxLevel()) {
            CFG.core.getProv(nProvinceID).setLvlOfSupply(CFG.core.getProv(nProvinceID).getLvlOfSupply() + 1);
            BuildingsManager.invalidateBuildingCountCache(nCivID);
            ++CFG.core.getCiv((int)nCivID).civGD.numOfBuildingsConstructed;
            if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                CFG.core.getCiv((int)nCivID).getCivDiploGD().messageBox.addMessage(new Message_Bulit_Supply(nCivID, nProvinceID));
            }
            return true;
        }
        return false;
    }

    public static final boolean buildMissile(int nCivID) {
        Civilization civ = CFG.core.getCiv(nCivID);
        if (civ.civGD.iMissileResearchProgress >= age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvMissiles.MISSILE_RESEARCH_COST && civ.getGold() >= (long)age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvMissiles.MISSILE_COST && civ.civGD.iMissiles < age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvMissiles.MISSILE_MAX_QUANTITY) {
            civ.setGold(civ.getGold() - (long)age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvMissiles.MISSILE_COST);
            synchronized(civ.civGD.missilesConstruction) {
                civ.civGD.missilesConstruction.add(age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvMissiles.MISSILE_PRODUCTION_TURNS);
            }
            if (civ.getIsPlayer()) {
                CFG.menus.updateInGameTopAll(nCivID);
            }
            return true;
        }
        return false;
    }

    public static final int getAirDefense_MaxLevel() {
        return age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAirDefense.AIR_DEFENSE_TECH_LEVEL.length - 1;
    }

    public static final int getAirDefense_MaxLevel_CanBuild(int nCivID) {
        for (int i = 0; i < age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAirDefense.AIR_DEFENSE_TECH_LEVEL.length; ++i) {
            if (!(age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAirDefense.AIR_DEFENSE_TECH_LEVEL[i] > CFG.core.getCiv(nCivID).getTechLevel())) continue;
            return i - 1;
        }
        return BuildingsManager.getAirDefense_MaxLevel();
    }

                public static final String getAirDefense_Name(int nLevel) {
        try {
            return age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAirDefense.AIR_DEFENSE_NAMES[nLevel];
        } catch (Exception e) {
            return "Air Defense";
        }
    }

    public static final int getAirDefense_BuildCost(int nLevel, int nProvinceID) {
        try {
            int iNumOfBuildigns = BuildingsManager.getCivBuildingCount(CFG.core.getProv(nProvinceID).getCivId(), BUILDING_COUNT_AIR_DEFENSE);
            return BuildingsManager.getBalancedBuildCost(GameValues.gvAirDefense.AIR_DEFENSE_BUILD_COST[nLevel], GameValues.gvAirDefense.AIR_DEFENSE_EXTRA_COST_PER_BUILDING, GameValues.gvAirDefense.AIR_DEFENSE_COST_DEVELOPMENT_MODIFIER, BUILDING_COUNT_AIR_DEFENSE, nLevel, nProvinceID);
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static final int getAirDefense_BuildMovementCost(int nLevel) {
        try {
            return age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAirDefense.AIR_DEFENSE_BUILD_MOVEMENT_COST[nLevel];
        } catch (Exception e) {
            return 10;
        }
    }

    public static final float getAirDefense_TechLevel(int nLevel) {
        try {
            return age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAirDefense.AIR_DEFENSE_TECH_LEVEL[nLevel];
        } catch (Exception e) {
            return 0.5f;
        }
    }

    public static final float getAirDefense_ProtectionChance(int nLevel) {
        try {
            return age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAirDefense.AIR_DEFENSE_PROTECTION_CHANCE[nLevel];
        } catch (Exception e) {
            return 0.0f;
        }
    }

    public static final int getAirDefense_Construction(int nLevel) {
        try {
            return age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAirDefense.AIR_DEFENSE_CONSTRUCTION_TURNS[nLevel];
        } catch (Exception e) {
            return 3;
        }
    }

    public static final boolean canBuildAirDefense(int nProvinceID) {
        return CFG.core.getProv(nProvinceID).provGD.iAirDefense < BuildingsManager.getAirDefense_MaxLevel() && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getTechLevel() >= BuildingsManager.getAirDefense_TechLevel(CFG.core.getProv(nProvinceID).provGD.iAirDefense + 1) && CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).getMovemPoints() >= BuildingsManager.getAirDefense_BuildMovementCost(CFG.core.getProv(nProvinceID).provGD.iAirDefense + 1);
    }

    public static final boolean constructAirDefense(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).provGD.iAirDefense < BuildingsManager.getAirDefense_MaxLevel() && CFG.core.getCiv(nCivID).getTechLevel() >= BuildingsManager.getAirDefense_TechLevel(CFG.core.getProv(nProvinceID).provGD.iAirDefense + 1)) {
            if (CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).isInConstruction(nProvinceID, age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.ConstructionType.AIR_DEFENSE) > 0) {
                return false;
            }
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= BuildingsManager.getAirDefense_BuildMovementCost(CFG.core.getProv(nProvinceID).provGD.iAirDefense + 1) && CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getAirDefense_BuildCost(CFG.core.getProv(nProvinceID).provGD.iAirDefense + 1, nProvinceID)) {
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - BuildingsManager.getAirDefense_BuildMovementCost(CFG.core.getProv(nProvinceID).provGD.iAirDefense + 1));
                CFG.core.getCiv(nCivID).setGold(CFG.core.getCiv(nCivID).getGold() - (long)BuildingsManager.getAirDefense_BuildCost(CFG.core.getProv(nProvinceID).provGD.iAirDefense + 1, nProvinceID));
                CFG.core.getCiv(CFG.core.getProv(nProvinceID).getCivId()).addNewConstruction(new age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.BuildingsConstruction__AirDefense(nProvinceID, BuildingsManager.getAirDefense_Construction(CFG.core.getProv(nProvinceID).provGD.iAirDefense + 1)));
                if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                    CFG.menus.updateInGameTopAll(nCivID);
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static final boolean buildAirDefense(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).provGD.iAirDefense < BuildingsManager.getAirDefense_MaxLevel()) {
            CFG.core.getProv(nProvinceID).provGD.iAirDefense++;
            BuildingsManager.invalidateBuildingCountCache(nCivID);
            ++CFG.core.getCiv((int)nCivID).civGD.numOfBuildingsConstructed;
            if (CFG.core.getCiv(nCivID).getIsPlayer()) {
                CFG.core.getCiv((int)nCivID).getCivDiploGD().messageBox.addMessage(new age.of.civilizations2.jakowski.lukasz.Messages.Built.Message_Built_AirDefense(nCivID, nProvinceID));
            }
            return true;
        }
        return false;
    }

    public static final boolean destroyAirDefense(int nProvinceID, int nCivID) {
        if (!CFG.core.getProv(nProvinceID).getSeaProv() && CFG.core.getProv(nProvinceID).provGD.iAirDefense > 0) {
            if (CFG.core.getCiv(nCivID).getMovemPoints() >= age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBuildings.DESTROY_MOVEMENT_COST) {
                CFG.core.getCiv(nCivID).setMovementPoints(CFG.core.getCiv(nCivID).getMovemPoints() - age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBuildings.DESTROY_MOVEMENT_COST);
                CFG.core.getProv(nProvinceID).provGD.iAirDefense = 0;
                BuildingsManager.invalidateBuildingCountCache(CFG.core.getProv(nProvinceID).getCivId());
                return true;
            }
            return false;
        }
        return false;
    }
}

