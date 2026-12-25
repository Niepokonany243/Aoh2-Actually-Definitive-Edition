package age.of.civilizations2.jakowski.lukasz.Menus.Technology;

import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.Button.NewGame.Button_NewGameStyle;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Civilization;
import age.of.civilizations2.jakowski.lukasz.BuildingCatalog;
import age.of.civilizations2.jakowski.lukasz.ExperimentalResearchSystem;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.Province;
import age.of.civilizations2.jakowski.lukasz.Title.TitleM;
import age.of.civilizations2.jakowski.lukasz.UnitCatalog;
import age.of.civilizations2.jakowski.lukasz.View;
import java.util.ArrayList;

/**
 * HOI4-style unified Research Tree + Unit/Building catalogue (R13.94).
 *
 * All 50 unit types and all 15 era-gated building types are listed with
 * cost, bonuses, era/tech requirements and unlock status; clicking a locked
 * entry focuses economy-driven research, clicking an unlocked unit selects it
 * for recruitment, and province building rows construct unlocked structures.
 * Back returns to View.eINGAME; no existing View ordinals are shifted.
 */
public class Menu_InGame_ResearchTree
extends Menu {
    private static final int HEADER_COUNT = 5;
    private static final int UNIT_ROWS = UnitCatalog.TYPE_COUNT;
    private static final int BUILDING_ROWS = BuildingCatalog.TYPE_COUNT;
    private static final int UNIT_START = HEADER_COUNT;
    private static final int BUILDING_START = UNIT_START + UNIT_ROWS;
    private static final int PROVINCE_START = BUILDING_START + BUILDING_ROWS;

    public Menu_InGame_ResearchTree() {
        int tempW = Math.min(CFG.GAMEWIDTH - CFG.PADD * 4, CFG.CIV_INFO_MENU_WIDTH * 2);
        int w = tempW - CFG.PADD * 2;
        int buttonH = (int)((float)CFG.BUTTON_H * 0.65f);
        int tY = CFG.PADD;
        ArrayList<MenuElemUI> menuElements = new ArrayList<MenuElemUI>();

        for (int i = 0; i < HEADER_COUNT + UNIT_ROWS + BUILDING_ROWS + BUILDING_ROWS; ++i) {
            menuElements.add(new Button_NewGameStyle(null, CFG.PADD * 2, CFG.PADD, tY, w, buttonH, true));
            tY += buttonH + CFG.PADD;
        }
        this.initMenu(new TitleM("Research Tree / Unit & Building Catalogue", CFG.BUTTON_H * 3 / 5, false, false),
                CFG.GAMEWIDTH / 2 - tempW / 2, CFG.PADD + CFG.BUTTON_H * 3 / 4, tempW,
                Math.min(tY, CFG.GAMEHEIGHT - (CFG.PADD + CFG.BUTTON_H * 3 / 4)), menuElements);
        this.updateLang();
    }

    private static Civilization playerCiv() {
        return CFG.core == null ? null : CFG.core.getCiv(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId());
    }

    private static Province activeProvince() {
        if (CFG.core == null || CFG.core.getActiveProvID() < 0 || CFG.core.getActiveProvID() >= CFG.core.getProvinSize()) return null;
        return CFG.core.getProv(CFG.core.getActiveProvID());
    }

    @Override
    public void updateLang() {
        Civilization civ = playerCiv();
        if (civ == null || civ.civGD == null) return;
        this.getMenuElem(0).setTextE("Back to Game");
        this.getMenuElem(1).setTextE("Research All Tech: " + (civ.civGD.researchAllEnabled ? "ON" : "OFF")
                + " | Share: " + Math.round(civ.civGD.researchSharePerc) + "% of research spending");
        this.getMenuElem(2).setTextE("Auto-Recruit Policy: " + policyName(civ.civGD.autoRecruitPolicy)
                + " | Active Unit: " + ExperimentalResearchSystem.activeUnit(civ).name);
        this.getMenuElem(3).setTextE("Selected Recruit Unit: " + selectedUnitLabel(civ));
        this.getMenuElem(4).setTextE("Unlocked: " + (civ.civGD.unlockedUnitTypes == null ? 0 : civ.civGD.unlockedUnitTypes.length)
                + "/" + UnitCatalog.TYPE_COUNT + " units, "
                + (civ.civGD.unlockedBuildingTypes == null ? 0 : civ.civGD.unlockedBuildingTypes.length)
                + "/" + BuildingCatalog.TYPE_COUNT + " buildings | Active Province: "
                + (activeProvince() != null ? activeProvince().getName() + " (" + BuildingCatalog.getProvinceBuildingTotal(activeProvince()) + " extra bldgs)" : "none"));

        for (int i = 0; i < UNIT_ROWS; ++i) {
            UnitCatalog.UnitType t = UnitCatalog.get(i);
            boolean unlocked = ExperimentalResearchSystem.isUnitUnlocked(civ, i);
            boolean researching = civ.civGD.experimentalResearchTarget == i;
            String status = unlocked ? "UNLOCKED" : (researching ? "RESEARCHING "
                    + civ.civGD.experimentalResearchProgress + "/" + ExperimentalResearchSystem.costForUnitType(i) : "LOCKED");
            this.getMenuElem(UNIT_START + i).setTextE("[U" + t.id + " Era " + t.era + "] " + t.name
                    + " | ATK " + t.attack + " DEF " + t.defense
                    + " REC x" + t.recruitCost + " | Tech " + t.minTech + " | " + status);
        }
        for (int i = 0; i < BUILDING_ROWS; ++i) {
            BuildingCatalog.BuildingType b = BuildingCatalog.get(i);
            boolean unlocked = ExperimentalResearchSystem.isBuildingUnlocked(civ, i);
            boolean researching = civ.civGD.buildingResearchTarget == i;
            String status = unlocked ? "UNLOCKED" : (researching ? "RESEARCHING "
                    + civ.civGD.buildingResearchProgress + "/" + ExperimentalResearchSystem.costForBuildingType(i) : "LOCKED");
            this.getMenuElem(BUILDING_START + i).setTextE("[B" + b.id + " Era " + b.era + "] " + b.name
                    + " | " + effectLabel(b.effect) + " +" + b.effectPerLevel + "/lvl (max " + b.maxLevel + ")"
                    + " | Tech " + b.minTech + " | " + status);
        }
        Province p = activeProvince();
        for (int i = 0; i < BUILDING_ROWS; ++i) {
            BuildingCatalog.BuildingType b = BuildingCatalog.get(i);
            int lvl = p == null ? 0 : BuildingCatalog.getLevel(p, i);
            int cost = p == null ? 0 : BuildingCatalog.getBuildCost(p, i, lvl);
            String avail = !ExperimentalResearchSystem.isBuildingUnlocked(civ, i) ? "RESEARCH FIRST"
                    : (lvl >= b.maxLevel ? "MAX LEVEL" : (civ.getGold() >= cost ? "BUILD " + cost + "g" : "NEED " + cost + "g"));
            this.getMenuElem(PROVINCE_START + i).setTextE("[Province " + b.name + "] Lv " + lvl + "/" + b.maxLevel
                    + " | " + effectLabel(b.effect) + " | " + avail);
        }
    }

    private static String policyName(int policy) {
        switch (policy) {
            case 1: return "Max Attack";
            case 2: return "Max Defense";
            case 3: return "Cheapest";
            default: return "Latest Unlocked";
        }
    }

    private static String selectedUnitLabel(Civilization civ) {
        int sel = civ.civGD.selectedRecruitUnitType;
        if (sel < 0) return "AUTO (" + policyName(civ.civGD.autoRecruitPolicy) + ")";
        UnitCatalog.UnitType t = UnitCatalog.get(sel);
        return t != null && ExperimentalResearchSystem.isUnitUnlocked(civ, sel) ? t.name : "AUTO";
    }

    private static String effectLabel(int effect) {
        switch (effect) {
            case BuildingCatalog.EFFECT_TAX: return "Tax Income";
            case BuildingCatalog.EFFECT_PRODUCTION: return "Production";
            case BuildingCatalog.EFFECT_GROWTH: return "Growth";
            case BuildingCatalog.EFFECT_RESEARCH: return "Research";
            case BuildingCatalog.EFFECT_RECRUIT_DISCOUNT: return "Recruit Discount";
            case BuildingCatalog.EFFECT_UPKEEP_REDUCTION: return "Upkeep Reduction";
            default: return "Defense";
        }
    }

    @Override
    public final void actionEL(int iID) {
        Civilization civ = playerCiv();
        if (civ == null || civ.civGD == null) return;
        if (iID == 0) { this.onBackPressed(); return; }
        if (iID == 1) {
            civ.civGD.researchAllEnabled = !civ.civGD.researchAllEnabled;
        } else if (iID == 2) {
            civ.civGD.autoRecruitPolicy = (civ.civGD.autoRecruitPolicy + 1) % 4;
        } else if (iID == 3) {
            int[] unlocked = civ.civGD.unlockedUnitTypes;
            int count = unlocked == null ? 0 : unlocked.length;
            int cur = civ.civGD.selectedRecruitUnitType;
            int pos = -1;
            for (int i = 0; i < count; ++i) if (unlocked[i] == cur) pos = i;
            civ.civGD.selectedRecruitUnitType = pos + 1 >= count ? -1 : unlocked[pos + 1];
        } else if (iID == 4) {
            // Status line: refresh view.
        } else if (iID >= UNIT_START && iID < BUILDING_START) {
            int u = iID - UNIT_START;
            if (ExperimentalResearchSystem.isUnitUnlocked(civ, u)) {
                civ.civGD.selectedRecruitUnitType = civ.civGD.selectedRecruitUnitType == u ? -1 : u;
            } else {
                ExperimentalResearchSystem.setUnitResearchTarget(civ, u);
            }
        } else if (iID >= BUILDING_START && iID < PROVINCE_START) {
            int b = iID - BUILDING_START;
            if (!ExperimentalResearchSystem.isBuildingUnlocked(civ, b)) {
                ExperimentalResearchSystem.setBuildingResearchTarget(civ, b);
            }
        } else if (iID >= PROVINCE_START) {
            int b = iID - PROVINCE_START;
            Province p = activeProvince();
            BuildingCatalog.BuildingType bt = BuildingCatalog.get(b);
            if (p != null && bt != null && ExperimentalResearchSystem.isBuildingUnlocked(civ, b)) {
                int lvl = BuildingCatalog.getLevel(p, b);
                int cost = BuildingCatalog.getBuildCost(p, b, lvl);
                if (lvl < bt.maxLevel && civ.getGold() >= cost) {
                    civ.setGold(civ.getGold() - cost);
                    BuildingCatalog.setLevel(p, b, lvl + 1);
                }
            }
        }
        this.updateLang();
    }

    @Override
    public final void onBackPressed() {
        CFG.menus.setMenuID(View.eINGAME);
        CFG.menus.setBackAnimation(true);
    }

    @Override
    public final void onMenuPressed() {
        this.onBackPressed();
    }

    /** Element count for zero-touch selftests. */
    public static int expectedElementCount() {
        return HEADER_COUNT + UNIT_ROWS + BUILDING_ROWS + BUILDING_ROWS;
    }
}
