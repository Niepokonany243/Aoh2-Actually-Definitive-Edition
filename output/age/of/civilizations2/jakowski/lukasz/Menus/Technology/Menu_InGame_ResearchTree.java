package age.of.civilizations2.jakowski.lukasz.Menus.Technology;

import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.BetterUI_Manager;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.GameCalendar;
import age.of.civilizations2.jakowski.lukasz.Civilization;
import age.of.civilizations2.jakowski.lukasz.BuildingCatalog;
import age.of.civilizations2.jakowski.lukasz.ExperimentalResearchSystem;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.ModernUI;
import age.of.civilizations2.jakowski.lukasz.Province;
import age.of.civilizations2.jakowski.lukasz.TechEraPolicy;
import age.of.civilizations2.jakowski.lukasz.Title.TitleM;
import age.of.civilizations2.jakowski.lukasz.UnitCatalog;
import age.of.civilizations2.jakowski.lukasz.View;
import java.util.ArrayList;

/**
 * Modern HOI4-style Research Tree & Unit/Building configurator (R13.95).
 *
 * Category tabs (Units / Buildings / Province / Controls), era section headers,
 * theme-aware flat cards with status badges and live research progress bars,
 * guaranteed-fit labels and rich hover breakdowns. Clicking a locked entry
 * focuses research without wiping progress on repeat clicks; unlocked unit
 * cards set the recruited type; province cards construct only in player-owned
 * provinces. Returns to View.eINGAME on Back.
 */
public class Menu_InGame_ResearchTree
extends Menu {
    public static final int TAB_UNITS = 0;
    public static final int TAB_BUILDINGS = 1;
    public static final int TAB_PROVINCE = 2;
    public static final int TAB_CONTROLS = 3;
    private static final int HEADER_COUNT = 5; // 0 Back + 4 category tabs
    private static final int ERAS = 5;
    private static final int MAX_ROWS = ERAS + UnitCatalog.TYPE_COUNT; // 55
    private static final int ROW_START = HEADER_COUNT;
    private static final int TOTAL_ELEMENTS = ROW_START + MAX_ROWS; // 60

    private int activeTab = TAB_UNITS;
    private int eraFilter = -1; // -1 = all eras

    public Menu_InGame_ResearchTree() {
        int tempW = Math.min(CFG.GAMEWIDTH - CFG.PADD * 4, CFG.CIV_INFO_MENU_WIDTH * 2 + CFG.PADD * 4);
        int w = tempW - CFG.PADD * 2;
        int buttonH = Math.max(26, (int)((float)CFG.BUTTON_H * 0.62f));
        int tY = CFG.PADD;
        ArrayList<MenuElemUI> menuElements = new ArrayList<MenuElemUI>();

        menuElements.add(new ModernUI.ModernButton("Back to Game", CFG.PADD, tY, w, buttonH, true));
        tY += buttonH + CFG.PADD;
        String[] tabs = {"UNITS", "BUILDINGS", "PROVINCE", "CONTROLS"};
        int tabW = (w - CFG.PADD * (tabs.length - 1)) / tabs.length;
        for (int t = 0; t < tabs.length; ++t) {
            menuElements.add(new ModernUI.ModernButton(tabs[t], CFG.PADD + t * (tabW + CFG.PADD), tY, tabW, buttonH, true));
        }
        tY += buttonH + CFG.PADD;
        for (int r = 0; r < MAX_ROWS; ++r) {
            menuElements.add(new ModernUI.ModernButton("", CFG.PADD, tY, w, buttonH, true));
            tY += buttonH + CFG.PADD;
        }
        this.initMenu(new TitleM("Research Tree  |  Units & Buildings", CFG.BUTTON_H * 3 / 5, false, false),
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

    private ModernUI.ModernButton card(int idx) {
        return (ModernUI.ModernButton)this.getMenuElem(idx);
    }

    private void showRow(int idx, boolean visible) {
        MenuElemUI e = this.getMenuElem(idx);
        e.setVisibleE(visible);
        e.setClickable(visible);
    }

    private void setHover(int idx, String title, String desc) {
        ArrayList<age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.MEHover_2E> nElements = new ArrayList<age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.MEHover_2E>();
        ArrayList<age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type> nData = new ArrayList<age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type>();
        nData.add(new age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Text_Big(title, CFG.COLOR_HOVER_TITLE));
        nElements.add(new age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.MEHover_2E(nData));
        nData.clear();
        nData.add(new age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_TextDesc(desc));
        nElements.add(new age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.MEHover_2E(nData));
        card(idx).menuElemHover = new age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_v2(nElements);
    }

    @Override
    public void updateLang() {
        Civilization civ = playerCiv();
        if (civ == null || civ.civGD == null) return;
        card(0).setRawText("<  BACK   |   Year " + GameCalendar.currYear + "  |  Era " + TechEraPolicy.currentEra()
                + "  |  Expected Tech " + TechEraPolicy.expectedTech());
        String[] tabs = {"UNITS (" + (civ.civGD.unlockedUnitTypes == null ? 0 : civ.civGD.unlockedUnitTypes.length) + "/" + UnitCatalog.TYPE_COUNT + ")",
                "BUILDINGS (" + (civ.civGD.unlockedBuildingTypes == null ? 0 : civ.civGD.unlockedBuildingTypes.length) + "/" + BuildingCatalog.TYPE_COUNT + ")",
                "PROVINCE", "CONTROLS"};
        for (int t = 0; t < 4; ++t) {
            ModernUI.ModernButton b = card(1 + t);
            b.setRawText(tabs[t]);
            b.setSelected(activeTab == t);
            b.setAccent(ModernUI.INFO);
            setHover(1 + t, tabs[t], "Switch category tab to browse available research and configuration.");
        }
        for (int r = ROW_START; r < TOTAL_ELEMENTS; ++r) showRow(r, false);
        if (activeTab == TAB_UNITS) renderUnits(civ);
        else if (activeTab == TAB_BUILDINGS) renderBuildings(civ);
        else if (activeTab == TAB_PROVINCE) renderProvince(civ);
        else renderControls(civ);
    }

    private void eraHeader(int slot, int era, String label) {
        int idx = ROW_START + slot;
        showRow(idx, true);
        ModernUI.ModernButton b = card(idx);
        b.setRawText("ERA " + era + "  —  " + label + (eraFilter == era ? "   [FILTERED]" : "   (click to filter)"));
        b.setAccent(BetterUI_Manager.getPrimaryColor());
        b.setBadge("", null);
        b.setProgress(-1.0f);
        b.setSelected(false);
        setHover(idx, "Era " + era, "Click to show only Era " + era + " entries, or click again to show all eras.");
    }

    private void renderUnits(Civilization civ) {
        int slot = 0;
        String[] eraNames = {"Ancient", "Medieval", "Early Modern", "Industrial", "Contemporary"};
        for (int era = 0; era < ERAS; ++era) {
            eraHeader(slot++, era, eraNames[era]);
            for (int u = 0; u < UnitCatalog.TYPE_COUNT; ++u) {
                UnitCatalog.UnitType t = UnitCatalog.get(u);
                if (t.era != era || (eraFilter >= 0 && eraFilter != era)) continue;
                int idx = ROW_START + slot++;
                showRow(idx, true);
                ModernUI.ModernButton b = card(idx);
                boolean unlocked = ExperimentalResearchSystem.isUnitUnlocked(civ, u);
                boolean researching = civ.civGD.experimentalResearchTarget == u;
                long cost = ExperimentalResearchSystem.costForUnitType(u);
                float pct = researching ? (float)civ.civGD.experimentalResearchProgress / Math.max(1L, cost) : -1.0f;
                String status = unlocked ? "READY" : (researching ? "RESEARCHING" : (t.minTech > TechEraPolicy.expectedTech() + ExperimentalResearchSystem.UNLOCK_LEAD_TECH ? "FUTURE" : "LOCKED"));
                b.setRawText(t.name + "   |   ATK x" + t.attack + "  DEF x" + t.defense
                        + "  COST x" + t.recruitCost + "  UPKEEP " + t.upkeep + "  |  Tech " + t.minTech);
                b.setAccent(unlocked ? ModernUI.GOOD : (researching ? ModernUI.WARN : ModernUI.INFO));
                b.setBadge(status, unlocked ? ModernUI.GOOD : (researching ? ModernUI.WARN : (status.equals("FUTURE") ? ModernUI.BAD : ModernUI.INFO)));
                b.setProgress(pct);
                b.setSelected(civ.civGD.selectedRecruitUnitType == u);
                setHover(idx, t.name + "  [Era " + t.era + " / " + categoryName(t.category) + "]",
                        "Attack x" + t.attack + " | Defense x" + t.defense + " | Recruit Cost x" + t.recruitCost
                        + " | Upkeep x" + t.upkeep + " | Required Tech " + t.minTech + " | Research Cost " + cost
                        + (researching ? " | Progress " + civ.civGD.experimentalResearchProgress + "/" + cost : "")
                        + "\nClick to " + (unlocked ? "select as recruited unit type" : "focus research on this unit type") + ".");
            }
        }
    }

    private void renderBuildings(Civilization civ) {
        int slot = 0;
        String[] eraNames = {"Ancient", "Medieval", "Early Modern", "Industrial", "Contemporary"};
        for (int era = 0; era < ERAS; ++era) {
            eraHeader(slot++, era, eraNames[era]);
            for (int bId = 0; bId < BuildingCatalog.TYPE_COUNT; ++bId) {
                BuildingCatalog.BuildingType b = BuildingCatalog.get(bId);
                if (b.era != era || (eraFilter >= 0 && eraFilter != era)) continue;
                int idx = ROW_START + slot++;
                showRow(idx, true);
                ModernUI.ModernButton row = card(idx);
                boolean unlocked = ExperimentalResearchSystem.isBuildingUnlocked(civ, bId);
                boolean researching = civ.civGD.buildingResearchTarget == bId;
                long cost = ExperimentalResearchSystem.costForBuildingType(bId);
                float pct = researching ? (float)civ.civGD.buildingResearchProgress / Math.max(1L, cost) : -1.0f;
                String status = unlocked ? "UNLOCKED" : (researching ? "RESEARCHING" : "LOCKED");
                row.setRawText(b.name + "   |   " + effectLabel(b.effect) + " +" + b.effectPerLevel + "/lvl (max " + b.maxLevel + ")   |   Tech " + b.minTech);
                row.setAccent(unlocked ? ModernUI.GOOD : (researching ? ModernUI.WARN : ModernUI.INFO));
                row.setBadge(status, unlocked ? ModernUI.GOOD : (researching ? ModernUI.WARN : ModernUI.INFO));
                row.setProgress(pct);
                row.setSelected(false);
                setHover(idx, b.name + "  [Era " + b.era + "]",
                        effectLabel(b.effect) + " +" + b.effectPerLevel + " per level, max level " + b.maxLevel
                        + " | Required Tech " + b.minTech + " | Research Cost " + cost
                        + (researching ? " | Progress " + civ.civGD.buildingResearchProgress + "/" + cost : "")
                        + "\nOnce unlocked, build it in the PROVINCE tab.");
            }
        }
    }

    private void renderProvince(Civilization civ) {
        Province p = activeProvince();
        int slot = 0;
        eraHeader(slot++, -1, p == null ? "No Active Province" : p.getName()
                + " (" + (p.getCivId() == civ.getCivId() && !p.isOccupied() ? "YOURS" : "FOREIGN — READ ONLY")
                + ", " + BuildingCatalog.getProvinceBuildingTotal(p) + " extra buildings)");
        for (int bId = 0; bId < BuildingCatalog.TYPE_COUNT; ++bId) {
            int idx = ROW_START + slot++;
            showRow(idx, true);
            ModernUI.ModernButton row = card(idx);
            BuildingCatalog.BuildingType b = BuildingCatalog.get(bId);
            boolean unlocked = ExperimentalResearchSystem.isBuildingUnlocked(civ, bId);
            boolean owned = p != null && p.getCivId() == civ.getCivId() && !p.isOccupied();
            int lvl = p == null ? 0 : BuildingCatalog.getLevel(p, bId);
            int cost = p == null ? 0 : BuildingCatalog.getBuildCost(p, bId, lvl);
            String status = !unlocked ? "RESEARCH" : (!owned ? "NOT OWNED" : (lvl >= b.maxLevel ? "MAX" : "BUILD " + cost + "g"));
            row.setRawText(b.name + "   |   Lv " + lvl + "/" + b.maxLevel
                    + "   |   " + effectLabel(b.effect) + " +" + b.effectPerLevel + "/lvl");
            row.setAccent(unlocked && owned ? ModernUI.GOOD : ModernUI.INFO);
            row.setBadge(status, unlocked && owned ? ModernUI.GOOD : ModernUI.WARN);
            row.setProgress(lvl > 0 ? (float)lvl / b.maxLevel : -1.0f);
            row.setSelected(lvl > 0);
            setHover(idx, b.name + "  [Province]", effectLabel(b.effect) + " +" + b.effectPerLevel + " per level"
                    + " | Current level " + lvl + "/" + b.maxLevel + " | Next cost " + cost + " gold"
                    + (owned ? "" : " | Select one of your own provinces to construct")
                    + (unlocked ? "" : " | Unlock this building in the BUILDINGS tab first"));
        }
    }

    private void renderControls(Civilization civ) {
        String[] labels = {
            "Experimental Research  —  " + (civ.civGD.experimentalResearchEnabled ? "ON" : "OFF"),
            "Research All Tech  —  " + (civ.civGD.researchAllEnabled ? "ON" : "OFF"),
            "Economy Research Share  —  " + Math.round(civ.civGD.researchSharePerc) + "%  (click to cycle 10..80%)",
            "Auto-Recruit Policy  —  " + policyName(civ.civGD.autoRecruitPolicy) + "  |  Active: " + ExperimentalResearchSystem.activeUnit(civ).name,
            "Manual Recruit Unit  —  " + selectedUnitLabel(civ),
            "Era / Year Auto-Selection  —  Year " + GameCalendar.currYear + " | Era " + TechEraPolicy.currentEra() + " | Tech " + TechEraPolicy.expectedTech()
        };
        for (int i = 0; i < labels.length; ++i) {
            int idx = ROW_START + i;
            showRow(idx, true);
            ModernUI.ModernButton row = card(idx);
            row.setRawText(labels[i]);
            row.setAccent(ModernUI.INFO);
            row.setBadge(i < 2 && civ.civGD.experimentalResearchEnabled && civ.civGD.researchAllEnabled ? "ON" : "", ModernUI.GOOD);
            row.setProgress(i == 2 ? civ.civGD.researchSharePerc / 80.0f : -1.0f);
            row.setSelected(false);
            setHover(idx, labels[i], "Configure how economy-driven research and unit selection behave across all your cities.");
        }
    }

    private static String categoryName(int cat) {
        switch (cat) {
            case UnitCatalog.CATEGORY_CAVALRY: return "Cavalry";
            case UnitCatalog.CATEGORY_ARTILLERY: return "Artillery";
            case UnitCatalog.CATEGORY_ARMOR: return "Armor";
            case UnitCatalog.CATEGORY_AIR: return "Air";
            default: return "Infantry";
        }
    }

    private static String policyName(int policy) {
        switch (policy) {
            case 1: return "Max Attack";
            case 2: return "Max Defense";
            case 3: return "Cheapest";
            default: return "Era Auto";
        }
    }

    private static String selectedUnitLabel(Civilization civ) {
        int sel = civ.civGD.selectedRecruitUnitType;
        if (sel < 0) return "AUTO";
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
        if (iID >= 1 && iID <= 4) {
            activeTab = iID - 1;
            eraFilter = -1;
            this.updateLang();
            return;
        }
        int row = iID - ROW_START;
        if (row < 0 || row >= MAX_ROWS || !this.getMenuElem(iID).getIsClickable()) return;
        if (activeTab == TAB_UNITS) {
            if (row < ERAS) { eraFilter = eraFilter == row ? -1 : row; this.updateLang(); return; }
            int u = row - ERAS;
            UnitCatalog.UnitType t = UnitCatalog.get(u);
            if (ExperimentalResearchSystem.isUnitUnlocked(civ, u)) {
                civ.civGD.selectedRecruitUnitType = civ.civGD.selectedRecruitUnitType == u ? -1 : u;
            } else if (civ.civGD.experimentalResearchTarget != u && t.minTech <= TechEraPolicy.expectedTech() + ExperimentalResearchSystem.UNLOCK_LEAD_TECH) {
                ExperimentalResearchSystem.setUnitResearchTarget(civ, u);
            }
        } else if (activeTab == TAB_BUILDINGS) {
            if (row < ERAS) { eraFilter = eraFilter == row ? -1 : row; this.updateLang(); return; }
            int b = row - ERAS;
            BuildingCatalog.BuildingType bt = BuildingCatalog.get(b);
            if (!ExperimentalResearchSystem.isBuildingUnlocked(civ, b)
                    && civ.civGD.buildingResearchTarget != b
                    && bt.minTech <= TechEraPolicy.expectedTech() + ExperimentalResearchSystem.UNLOCK_LEAD_TECH) {
                ExperimentalResearchSystem.setBuildingResearchTarget(civ, b);
            }
        } else if (activeTab == TAB_PROVINCE) {
            if (row == 0) { this.updateLang(); return; }
            int b = row - 1;
            Province p = activeProvince();
            BuildingCatalog.BuildingType bt = BuildingCatalog.get(b);
            if (p == null || p.getCivId() != civ.getCivId() || p.isOccupied()) return;
            if (!ExperimentalResearchSystem.isBuildingUnlocked(civ, b)) return;
            int lvl = BuildingCatalog.getLevel(p, b);
            int cost = BuildingCatalog.getBuildCost(p, b, lvl);
            if (lvl < bt.maxLevel && civ.getGold() >= cost) {
                civ.setGold(civ.getGold() - cost);
                BuildingCatalog.setLevel(p, b, lvl + 1);
            }
        } else if (activeTab == TAB_CONTROLS) {
            if (row == 0) civ.civGD.experimentalResearchEnabled = !civ.civGD.experimentalResearchEnabled;
            else if (row == 1) civ.civGD.researchAllEnabled = !civ.civGD.researchAllEnabled;
            else if (row == 2) civ.civGD.researchSharePerc = civ.civGD.researchSharePerc >= 80.0f ? 10.0f : civ.civGD.researchSharePerc + 10.0f;
            else if (row == 3) civ.civGD.autoRecruitPolicy = (civ.civGD.autoRecruitPolicy + 1) % 4;
            else if (row == 4) {
                int[] unlocked = civ.civGD.unlockedUnitTypes;
                int count = unlocked == null ? 0 : unlocked.length;
                int cur = civ.civGD.selectedRecruitUnitType;
                int pos = -1;
                for (int i = 0; i < count; ++i) if (unlocked[i] == cur) pos = i;
                civ.civGD.selectedRecruitUnitType = pos + 1 >= count ? -1 : unlocked[pos + 1];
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

    /** Fixed element count across all category tabs for deterministic selftests. */
    public static int expectedElementCount() {
        return TOTAL_ELEMENTS;
    }
}
