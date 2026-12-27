
package age.of.civilizations2.jakowski.lukasz.Save;

import age.of.civilizations2.jakowski.lukasz.AI.AI_ImproveRelations;
import age.of.civilizations2.jakowski.lukasz.AI.AI_Rival;
import age.of.civilizations2.jakowski.lukasz.CivBonus_GameData;
import age.of.civilizations2.jakowski.lukasz.CivInvest;
import age.of.civilizations2.jakowski.lukasz.CivInvest_Development;
import age.of.civilizations2.jakowski.lukasz.CivPersonality;
import age.of.civilizations2.jakowski.lukasz.CivPlans;
import age.of.civilizations2.jakowski.lukasz.CivTask;
import age.of.civilizations2.jakowski.lukasz.Civilization_Colonies;
import age.of.civilizations2.jakowski.lukasz.Civilization_Diplomacy_GameData;
import age.of.civilizations2.jakowski.lukasz.Civilization_Friends_GameData;
import age.of.civilizations2.jakowski.lukasz.Civilization_Hated_GameData;
import age.of.civilizations2.jakowski.lukasz.Civilization_Sanctions;
import age.of.civilizations2.jakowski.lukasz.Civilization_SentMessages;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Civ_Gift_GameData;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Civ_Mission_ChangeTypeOfGovernment;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Construction.BuildingsConstruction;
import age.of.civilizations2.jakowski.lukasz.Civilizations.LoanCiv_GameData;
import age.of.civilizations2.jakowski.lukasz.Civilizations.Loan_GameData;
import age.of.civilizations2.jakowski.lukasz.GameValues.GameValues;
import age.of.civilizations2.jakowski.lukasz.LeaderOfCiv_GameData;
import age.of.civilizations2.jakowski.lukasz.RecruitArmy;
import age.of.civilizations2.jakowski.lukasz.RegroupArmy.RegroupArmy;
import age.of.civilizations2.jakowski.lukasz.TechPoints;
import age.of.civilizations2.jakowski.lukasz.Vassal_GameData;
import age.of.civilizations2.jakowski.lukasz.WarReparations;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class Save_Civ_GameData
implements Serializable {
    private static final long serialVersionUID = 0L;

    private void readObject(java.io.ObjectInputStream in) throws java.io.IOException, ClassNotFoundException {
        in.defaultReadObject();
        if (this.unlockedBuildingTypes == null) this.unlockedBuildingTypes = new int[0];
        if (this.buildingBuildOrders == null) this.buildingBuildOrders = new ArrayList<age.of.civilizations2.jakowski.lukasz.BuildingBuildOrder>();
        if (this.governmentIntensity < 0 || this.governmentIntensity > 100) this.governmentIntensity = age.of.civilizations2.jakowski.lukasz.IdeologiesManager.INTENSITY_DEFAULT;
        int cats = age.of.civilizations2.jakowski.lukasz.IdeologiesManager.CATEGORY_COUNT;
        if (this.governmentCategoryIntensity == null || this.governmentCategoryIntensity.length != cats) {
            int[] next = new int[cats];
            for (int i = 0; i < cats; ++i) {
                next[i] = (this.governmentCategoryIntensity != null && i < this.governmentCategoryIntensity.length)
                        ? this.governmentCategoryIntensity[i] : -1;
            }
            this.governmentCategoryIntensity = next;
        }
        for (int i = 0; i < cats; ++i) {
            if (this.governmentCategoryIntensity[i] < 0 || this.governmentCategoryIntensity[i] > 100) this.governmentCategoryIntensity[i] = -1;
        }
    }
    /** R14.32: 0-100 overall government intensity; -1 (old saves) resolves to default 50. */
    public int governmentIntensity = -1;
    /** R14.33: per-category intensities (Economy, Research, Military, Civic, Infrastructure); -1 = inherit overall. */
    public int[] governmentCategoryIntensity = new int[]{-1, -1, -1, -1, -1};
    public int getGovernmentIntensity() {
        return this.governmentIntensity < 0 || this.governmentIntensity > 100
                ? age.of.civilizations2.jakowski.lukasz.IdeologiesManager.INTENSITY_DEFAULT : this.governmentIntensity;
    }
    public void setGovernmentIntensity(int intensity) {
        this.governmentIntensity = Math.max(0, Math.min(100, intensity));
        // Overall setter resets per-category overrides so all categories follow the overall value.
        int cats = age.of.civilizations2.jakowski.lukasz.IdeologiesManager.CATEGORY_COUNT;
        this.governmentCategoryIntensity = new int[cats];
        for (int i = 0; i < cats; ++i) this.governmentCategoryIntensity[i] = -1;
    }
    public int getGovernmentCategoryIntensity(int category) {
        int cats = age.of.civilizations2.jakowski.lukasz.IdeologiesManager.CATEGORY_COUNT;
        if (category < 0 || category >= cats) return this.getGovernmentIntensity();
        int[] a = this.governmentCategoryIntensity;
        if (a != null && category < a.length && a[category] >= 0 && a[category] <= 100) return a[category];
        return this.getGovernmentIntensity();
    }
    public void setGovernmentCategoryIntensity(int category, int intensity) {
        int cats = age.of.civilizations2.jakowski.lukasz.IdeologiesManager.CATEGORY_COUNT;
        if (category < 0 || category >= cats) return;
        if (this.governmentCategoryIntensity == null || this.governmentCategoryIntensity.length != cats) {
            int[] next = new int[cats];
            for (int i = 0; i < cats; ++i) next[i] = -1;
            this.governmentCategoryIntensity = next;
        }
        this.governmentCategoryIntensity[category] = Math.max(0, Math.min(100, intensity));
    }
    public void setGovernmentIntensityAndCategories(int overall, int[] categories) {
        this.governmentIntensity = Math.max(0, Math.min(100, overall));
        int cats = age.of.civilizations2.jakowski.lukasz.IdeologiesManager.CATEGORY_COUNT;
        int[] next = new int[cats];
        for (int i = 0; i < cats; ++i) {
            next[i] = (categories != null && i < categories.length && categories[i] >= 0 && categories[i] <= 100)
                    ? categories[i] : this.governmentIntensity;
        }
        this.governmentCategoryIntensity = next;
    }
    public int[] getGovernmentCategoryIntensitiesCopy() {
        int cats = age.of.civilizations2.jakowski.lukasz.IdeologiesManager.CATEGORY_COUNT;
        int[] out = new int[cats];
        for (int i = 0; i < cats; ++i) out[i] = this.getGovernmentCategoryIntensity(i);
        return out;
    }
    public int iReligionID = 0;
    public int iGroupID = 0;
    public int puppetOfCivID;
    public float fVassalLibertyDesire = 0.0f;
    public LeaderOfCiv_GameData leaderData;
    public List<Vassal_GameData> vassals = new ArrayList<Vassal_GameData>();
    public int iVassalsSize = 0;
    public int iAIStyleID = 0;
    public CivPersonality civPers = new CivPersonality();
    public CivPlans civPlans = new CivPlans();
    public int iRegroupArmyAtPeace_CheckTurnID = 0;
    public String sCivTag;
    public String sCivName;
    public String sCivDescription = "";
    public boolean isPartOfHolyRomaEmpire = false;
    public List<AI_Rival> civRivals = new ArrayList<AI_Rival>();
    public int civRivalsSize = 0;
    public int declareWarCheckNextTurnID = 0;
    public int nextArmyRestRegroupment_TurnID = 0;
    public int numOfUnions = 0;
    public float civAggressionLevel = 0.0f;
    public int resumeAllianceCheckAtTurnID = 0;
    public int allianceUpdate_TurnID = 0;
    public int circledVassals_TurnID = 0;
    public int iTurnsSinceLastAttack = 100;
    public int checkFormCiv_TurnID = 0;
    public List<String> lEvents_DecisionsTaken = new ArrayList<String>();
    public Civilization_Diplomacy_GameData civDiploGD;
    public short iR;
    public short iG;
    public short iB;
    public List<RegroupArmy> lRegroupArmy;
    public int iRegroupArmySize;
    public List<Civilization_Colonies> coloniesFounded = new ArrayList<Civilization_Colonies>();
    public int resumeColonizationCheckAtTurnID = 1;
    public Civ_Mission_ChangeTypeOfGovernment changeTypeOfGovernment = null;
    public int expandNeutralProvinces_RangeCheck = 6;
    public int capitalProvinceID;
    public int coreCapitalProvinceID = -1;
    public int capitalMoved_LastTurnID;
    public int iNextPossibleNavalInvasionTurnID;
    public int nextBuildCivsInRange_TurnID;
    public int resumeLookingForRivalAtTurnID;
    public int resumeLookingForFriendsAtTurnID;
    public List<AI_ImproveRelations> civsToImproveRelationsWith;
    public int civsToImproveRelationsWithSize;
    public int policyID;
    public int mobilizationLevel;
    public int mobilizationLastChangeTurnID;
    public int mobilizationManualLevel;
    public int iNukes;
    public List<Integer> nukesConstruction;
    public int iMissiles;
    public int iMissiles_T2;
    public int iMissiles_T3;
    public int iMissileTier;
    public int iMissileResearchProgress;
    public List<Integer> missilesConstruction;
    public long iGE;
    public long iGEG;
    public long iGD;
    public int aACS;
    public long aACSG;
    public int fE;
    public long fECG;
    public int armyExpertiseLevel;
    public int armyExpertiseAttack;
    public int armyExpertiseDefense;
    public float armyExperience;
    public long ttWC;
    public int iPlunder_LastTurnID;
    public int iNextCheckMilitaryAccessTurnID;
    public int iNextCheckMilitaryAccessSeaTurnID;
    public int numOfConqueredProvinces;
    public int numOfBuildingsConstructed;
    public float recruitedArmy;
    public int iLockTreasury;
    public long startingPopulation;
    public long startingEconomy;
    public long targetPopulation;
    public long targetEconomy;
    public int iNumOfRevolutions;
    public boolean moveAtWar_ArmyFullyRecruitedLastTurn;
    public int moveAtWar_ProvincesLostAndConquered_LastTurn;
    public TechPoints techPoints;
    public float modifier_PopGrowth;
    public float modifier_EconomyGrowth;
    public float modifier_IncomeTaxation;
    public float modifier_IncomeProduction;
    public float modifier_Administration;
    public float modifier_Research;
    public float modifier_MilitaryUpkeep;
    public float modifier_AttackBonus;
    public float modifier_DefenseBonus;
    public float modifier_MovementPoints;
    public float modifier_ColonizationCost;
    public List<CivBonus_GameData> bonusesCiv;
    public int goldenAge_Prosperity;
    public int goldenAge_Military;
    public int goldenAge_Science;
    public int iNumOfTurnsAtWar;
    public int iLastWarTurnID = -100;
    public float warWeariness;
    public long iGold;
    public List<Loan_GameData> loansTaken;
    public List<LoanCiv_GameData> lLoansTakenFromCiv;
    public List<WarReparations> warReparationsPay;
    public List<WarReparations> lWarReparationsGets;
    public int diploPoints;
    public int techLevel;
    public boolean aiGroup = false;
    public boolean autoHappiness = false;
    public int autoHappinessTurns = 5;
    public float autoHappinessMaxMoney = 0.5f;
    public float autoHappinessThreshold = 0.7f;
    public int iBattleStrategy = 0;
    public boolean autoAssimilation = false;
    public float autoAssimilationThreshold = 0.95f;
    public boolean autoInvest = false;
    public int autoInvestTurns = 5;
    public float autoInvestMaxMoney = 0.25f;
    public boolean autoBuild = false;
    public int autoBuildTurns = 1;
    public boolean autoBuild_Farm = true;
    public boolean autoBuild_Workshop = true;
    public boolean autoBuild_Port = true;
    public boolean autoBuild_Library = true;
    /** R14.23: vanilla tech-level building system + real brush queue (additive, legacy-safe). */
    public int[] unlockedBuildingTypes = new int[0];
    public List<age.of.civilizations2.jakowski.lukasz.BuildingBuildOrder> buildingBuildOrders = new ArrayList<age.of.civilizations2.jakowski.lukasz.BuildingBuildOrder>();
    public int massBuildTypeId = -1;
    public int aiNoDisbandUntilTurnID = 0;
    public float sandboxMilitarySpendTarget = 0.0f;
    public boolean sandboxMilitarySpendInfinite = false;
    public boolean sandboxMilitarise = false;
    public boolean sandboxBuildAtWar = false;
    public boolean sandboxNoDisband = false;
    public int sandboxForeignInvestSpend = 0;
    public int sandboxForeignBuildSpend = 0;
    public float sandboxGoodsSpendTarget = -1.0f;
    public float sandboxResearchSpendTarget = -1.0f;
    public float sandboxInvestmentsSpendTarget = -1.0f;
    public int sandboxBuildingSpend = 0;
    public int sandboxDevelopmentSpend = 0;
    public int sandboxMissileSpend = 0;
    public int sandboxRegroupTargetProvinceID = -1;
    public List<Integer> sandboxRegroupTargetProvinceIDs = new ArrayList<Integer>();
    public int sandboxRegroupUntilTurnID = 0;
    public float spendingsResearch;
    public float spendingsInvestments;
    public float spendingsGoods;
    public float researchProgress;
    public float fTaxationLevel;
    public List<CivTask> festivals;
    public List<CivTask> assimilates;
    public List<CivInvest> investsEco;
    public List<CivInvest_Development> investsDev;
    public float numberOfInvestments;
    public List<BuildingsConstruction> lConstructions;
    public int allianceID;
    public ConcurrentHashMap<Integer, Float> relation;
    public int iRevolt_SinceTurn;
    public int iRevolt_LastTurnLostProvince;
    public List<Civilization_Hated_GameData> lHatedCivs;
    public int iHatedCivsSize;
    public List<Integer> lHatedCivs_By;
    public int iHatedCivs_BySize;
    public List<Civilization_Friends_GameData> friendlyCivs;
    public List<Civilization_SentMessages> sentMessages;
    public List<Civ_Gift_GameData> lGifts_Received;
    public List<Civilization_Sanctions> lSanctions;
    public List<RecruitArmy> recruitArmy = new ArrayList<RecruitArmy>();
    public int recruitArmySize = 0;

    public final void addVassal(int iCivID) {
        for (int i = 0; i < this.iVassalsSize; ++i) {
            if (this.vassals.get(i).iCivID != iCivID) continue;
            return;
        }
        this.vassals.add(new Vassal_GameData(iCivID));
        this.iVassalsSize = this.vassals.size();
    }

    public final void removeVassal(int iCivID) {
        for (int i = 0; i < this.iVassalsSize; ++i) {
            if (this.vassals.get(i).iCivID != iCivID) continue;
            this.vassals.remove(i);
            this.iVassalsSize = this.vassals.size();
            return;
        }
    }

    public Save_Civ_GameData() {
        this.capitalMoved_LastTurnID = -GameValues.gvMoveCapital.MOVE_CAPITAL_LOCK_MOVING_FOR_X_TURNS;
        this.iNextPossibleNavalInvasionTurnID = 0;
        this.nextBuildCivsInRange_TurnID = 0;
        this.resumeLookingForRivalAtTurnID = 0;
        this.resumeLookingForFriendsAtTurnID = 1;
        this.civsToImproveRelationsWith = new ArrayList<AI_ImproveRelations>();
        this.civsToImproveRelationsWithSize = 0;
        this.policyID = 0;
        this.mobilizationLevel = 0;
        this.mobilizationLastChangeTurnID = 0;
        this.mobilizationManualLevel = 0;
        this.iNukes = 0;
        this.nukesConstruction = new ArrayList<Integer>();
        this.iMissiles = 0;
        this.iMissiles_T2 = 0;
        this.iMissiles_T3 = 0;
        this.iMissileTier = 1;
        this.missilesConstruction = new ArrayList<Integer>();
        this.iGE = 0L;
        this.iGEG = 0L;
        this.iGD = 0L;
        this.aACS = 0;
        this.aACSG = 0L;
        this.fE = 0;
        this.fECG = 0L;
        this.armyExpertiseLevel = 0;
        this.armyExpertiseAttack = 0;
        this.armyExpertiseDefense = 0;
        this.armyExperience = 0.0f;
        this.ttWC = 0L;
        this.iPlunder_LastTurnID = 0;
        this.iNextCheckMilitaryAccessTurnID = 0;
        this.iNextCheckMilitaryAccessSeaTurnID = 0;
        this.numOfConqueredProvinces = 0;
        this.numOfBuildingsConstructed = 0;
        this.recruitedArmy = 0.0f;
        this.iLockTreasury = 1;
        this.startingPopulation = 0L;
        this.startingEconomy = 0L;
        this.targetPopulation = 0L;
        this.targetEconomy = 0L;
        this.iNumOfRevolutions = 0;
        this.moveAtWar_ArmyFullyRecruitedLastTurn = false;
        this.moveAtWar_ProvincesLostAndConquered_LastTurn = 0;
        this.techPoints = new TechPoints();
        this.modifier_PopGrowth = 0.0f;
        this.modifier_EconomyGrowth = 0.0f;
        this.modifier_IncomeTaxation = 0.0f;
        this.modifier_IncomeProduction = 0.0f;
        this.modifier_Administration = 0.0f;
        this.modifier_Research = 0.0f;
        this.modifier_MilitaryUpkeep = 0.0f;
        this.modifier_AttackBonus = 0.0f;
        this.modifier_DefenseBonus = 0.0f;
        this.modifier_MovementPoints = 0.0f;
        this.modifier_ColonizationCost = 0.0f;
        this.bonusesCiv = new ArrayList<CivBonus_GameData>();
        this.goldenAge_Prosperity = 0;
        this.goldenAge_Military = 0;
        this.goldenAge_Science = 0;
        this.iNumOfTurnsAtWar = 0;
        this.warWeariness = 0.0f;
        this.spendingsResearch = 0.0f;
        this.spendingsInvestments = 0.16f;
        this.spendingsGoods = 0.2f;
        this.researchProgress = 0.0f;
        this.fTaxationLevel = 0.1f;
        this.festivals = new ArrayList<CivTask>();
        this.assimilates = new ArrayList<CivTask>();
        this.investsEco = new ArrayList<CivInvest>();
        this.investsDev = new ArrayList<CivInvest_Development>();
        this.numberOfInvestments = 0.0f;
        this.lConstructions = new ArrayList<BuildingsConstruction>();
        this.allianceID = 0;
        this.relation = new ConcurrentHashMap();
        this.iRevolt_SinceTurn = 1;
        this.iRevolt_LastTurnLostProvince = 1;
        this.lHatedCivs = new ArrayList<Civilization_Hated_GameData>();
        this.iHatedCivsSize = 0;
        this.lHatedCivs_By = new ArrayList<Integer>();
        this.iHatedCivs_BySize = 0;
        this.friendlyCivs = new ArrayList<Civilization_Friends_GameData>();
        this.sentMessages = new ArrayList<Civilization_SentMessages>();
        this.lGifts_Received = new ArrayList<Civ_Gift_GameData>();
        this.lSanctions = new ArrayList<Civilization_Sanctions>();
        this.recruitArmy = new ArrayList<RecruitArmy>();
        this.recruitArmySize = 0;
        this.autoBuild = false;
        this.autoBuild_Farm = true;
        this.autoBuild_Workshop = true;
        this.autoBuild_Port = true;
        this.autoBuild_Library = true;
    }
}

