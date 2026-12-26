package age.of.civilizations2.jakowski.lukasz.Menus.Build;

import age.of.civilizations2.jakowski.lukasz.BetterUI_Manager;
import age.of.civilizations2.jakowski.lukasz.BuildingBrush;
import age.of.civilizations2.jakowski.lukasz.BuildingCatalog;
import age.of.civilizations2.jakowski.lukasz.BuildingResearchSystem;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Civilization;
import age.of.civilizations2.jakowski.lukasz.GameCalendar;
import age.of.civilizations2.jakowski.lukasz.Images;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.ModernUI;
import age.of.civilizations2.jakowski.lukasz.Province;
import age.of.civilizations2.jakowski.lukasz.Title.TitleM;
import age.of.civilizations2.jakowski.lukasz.View;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;

/**
 * Modern themed Buildings & Research menu matched to the game chrome (R13.99).
 *
 * 5 sorted category tabs (10 buildings each = 50), era section dividers, native
 * game building icons, distinct visual states for Unlocked / Researching /
 * Available-to-research / Blocked, a dedicated Active Research panel with
 * progress bars, era upgrades and a Mass Build Brush toolbar.
 */
public class Menu_InGame_Buildings
extends Menu {
    private static final int BACK = 0;
    private static final int TABS = 1;        // 1..5
    private static final int BRUSH = 6;
    private static final int HEADER = 7;
    private static final int ERA_HEADERS = 8; // 8..12
    private static final int ROWS = 13;       // 13..22 (10 sorted buildings)
    private static final int RESEARCH_HEADER = 23;
    private static final int SLOTS = 24;      // 24..27
    private static final int UPGRADE = 28;
    private static final int HINT = 29;
    public static final int ELEMENT_COUNT = 30;

    private int activeCategory = 0;
    private int selectedType = -1;
    private final int[] visibleIds = new int[10];

    public Menu_InGame_Buildings() {
        int tempW = Math.min(CFG.GAMEWIDTH - CFG.PADD * 4, CFG.CIV_INFO_MENU_WIDTH * 2 + CFG.PADD * 4);
        int w = tempW - CFG.PADD * 2;
        int h = Math.max(26, (int)((float)CFG.BUTTON_H * 0.62f));
        int tY = CFG.PADD;
        ArrayList<MenuElemUI> elems = new ArrayList<MenuElemUI>();

        elems.add(new ModernUI.ModernButton("<  BACK", CFG.PADD, tY, w, h, true));
        tY += h + CFG.PADD;
        int tabW = (w - CFG.PADD * 4) / 5;
        for (int c = 0; c < 5; ++c) {
            elems.add(new ModernUI.ModernButton(BuildingCatalog.CATEGORY_NAMES[c], CFG.PADD + c * (tabW + CFG.PADD), tY, tabW, h, true));
            ((ModernUI.ModernButton)elems.get(elems.size() - 1)).setAccent(BetterUI_Manager.getPrimaryColor());
        }
        tY += h + CFG.PADD;
        elems.add(new ModernUI.ModernButton("MASS BUILD BRUSH", CFG.PADD, tY, w, h, true));
        tY += h + CFG.PADD;
        elems.add(new ModernUI.ModernButton("", CFG.PADD, tY, w, h, true));
        tY += h + CFG.PADD;
        for (int i = 0; i < 5; ++i) {
            elems.add(new ModernUI.ModernButton("", CFG.PADD, tY, w, h * 3 / 4, false));
            tY += h * 3 / 4 + CFG.PADD;
        }
        for (int r = 0; r < 10; ++r) {
            elems.add(new ModernUI.ModernCardButton("", CFG.PADD, tY, w, h, true, iconForBuilding(r)));
            tY += h + CFG.PADD;
        }
        elems.add(new ModernUI.ModernButton("ACTIVE RESEARCH  (" + BuildingResearchSystem.MAX_CONCURRENT + " CONCURRENT PROJECTS)", CFG.PADD, tY, w, h * 3 / 4, false));
        ((ModernUI.ModernButton)elems.get(elems.size() - 1)).setAccent(ModernUI.WARN);
        tY += h * 3 / 4 + CFG.PADD;
        for (int s = 0; s < BuildingResearchSystem.MAX_CONCURRENT; ++s) {
            elems.add(new ModernUI.ModernButton("", CFG.PADD, tY, w, h * 3 / 4, true));
            tY += h * 3 / 4 + CFG.PADD;
        }
        elems.add(new ModernUI.ModernButton("UPGRADE SELECTED", CFG.PADD, tY, w, h, true));
        tY += h + CFG.PADD;
        elems.add(new ModernUI.ModernButton("", CFG.PADD, tY, w, h * 3 / 4, false));
        tY += h * 3 / 4 + CFG.PADD;

        this.initMenu(new TitleM("Buildings & Research  |  50 Types", CFG.BUTTON_H * 3 / 5, false, false),
                CFG.GAMEWIDTH / 2 - tempW / 2, CFG.PADD + CFG.BUTTON_H * 3 / 4, tempW,
                Math.min(tY, CFG.GAMEHEIGHT - (CFG.PADD + CFG.BUTTON_H * 3 / 4)), elems);
        this.updateLang();
    }

    @Override
    public void draw(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean sliderMenuIsActive) {
        if (CFG.settingsGD.BETTER_UI) {
            BetterUI_Manager.drawBetterMenuBG(oSB, iTranslateX + this.getPosX(), iTranslateY + this.getPosY(), this.getWidthM(), this.getHeightM());
            super.beginClipM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
            this.drawMenuM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
            super.endClipM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
            oSB.setColor(Color.WHITE);
            return;
        }
        super.draw(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
    }

    private ModernUI.ModernButton button(int idx) { return (ModernUI.ModernButton)this.getMenuElem(idx); }
    private ModernUI.ModernCardButton card(int idx) { return (ModernUI.ModernCardButton)this.getMenuElem(idx); }

    private static Civilization playerCiv() {
        return CFG.core == null ? null : CFG.core.getCiv(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId());
    }

    private static Province activeProvince() {
        if (CFG.core == null || CFG.core.getActiveProvID() < 0 || CFG.core.getActiveProvID() >= CFG.core.getProvinSize()) return null;
        return CFG.core.getProv(CFG.core.getActiveProvID());
    }

    private static int iconForBuilding(int id) {
        switch (id) {
            case 0: return Images.bPort;
            case 1: return Images.bTower;
            case 2: return Images.bFort;
            case 3: return Images.bFarm;
            case 4: return Images.bLibrary;
            case 5: return Images.bArmoury;
            case 6: return Images.bWorkshop;
            case 7: return Images.bSupply;
            case 8: return Images.bMarket;
            case 9: return Images.bFort;
            default:
                int cat = BuildingCatalog.get(id).category;
                if (cat == 0) return Images.bFarm;
                if (cat == 1) return Images.bFort;
                if (cat == 2) return Images.bLibrary;
                if (cat == 3) return Images.bWorkshop;
                return Images.bMarket;
        }
    }

    private void setHover(int idx, String title, String desc) {
        ArrayList<age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.MEHover_2E> nE = new ArrayList<age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.MEHover_2E>();
        ArrayList<age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type> nD = new ArrayList<age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type>();
        nD.add(new age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Text_Big(title, CFG.COLOR_HOVER_TITLE));
        nE.add(new age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.MEHover_2E(nD));
        nD.clear();
        nD.add(new age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_TextDesc(desc));
        nE.add(new age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.MEHover_2E(nD));
        this.getMenuElem(idx).menuElemHover = new age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_v2(nE);
    }

    private static String effectLabel(int effect) {
        switch (effect) {
            case BuildingCatalog.EFFECT_TAX: return "Tax";
            case BuildingCatalog.EFFECT_PRODUCTION: return "Production";
            case BuildingCatalog.EFFECT_GROWTH: return "Growth";
            case BuildingCatalog.EFFECT_RESEARCH: return "Research";
            case BuildingCatalog.EFFECT_RECRUIT_DISCOUNT: return "Recruit Discount";
            case BuildingCatalog.EFFECT_UPKEEP_REDUCTION: return "Upkeep Reduction";
            default: return "Defense";
        }
    }

    /** Sort the 10 buildings of the active category by era -> required tech -> id. */
    private void sortVisible() {
        int n = 0;
        for (int id = 0; id < BuildingCatalog.TYPE_COUNT; ++id) {
            if (BuildingCatalog.get(id).category == activeCategory) visibleIds[n++] = id;
        }
        for (int i = 1; i < n; ++i) {
            int key = visibleIds[i];
            BuildingCatalog.BuildingType kb = BuildingCatalog.get(key);
            int j = i - 1;
            while (j >= 0) {
                BuildingCatalog.BuildingType prev = BuildingCatalog.get(visibleIds[j]);
                if (prev.era < kb.era || (prev.era == kb.era && prev.minTech <= kb.minTech)) break;
                visibleIds[j + 1] = visibleIds[j];
                j--;
            }
            visibleIds[j + 1] = key;
        }
        for (int i = n; i < 10; ++i) visibleIds[i] = -1;
    }

    @Override
    public void updateLang() {
        Civilization civ = playerCiv();
        if (civ == null || civ.civGD == null) return;
        sortVisible();
        button(BACK).setRawText("<  BACK   |   Year " + GameCalendar.currYear);
        for (int c = 0; c < 5; ++c) {
            button(TABS + c).setRawText(BuildingCatalog.CATEGORY_NAMES[c]);
            button(TABS + c).setSelected(activeCategory == c);
        }
        button(BRUSH).setRawText("MASS BUILD BRUSH: " + (BuildingBrush.enabled ? "ON" : "OFF")
                + (BuildingBrush.enabled && BuildingBrush.typeId >= 0 ? "  [" + BuildingCatalog.get(BuildingBrush.typeId).name + "]" : ""));
        button(BRUSH).setBadge(BuildingBrush.enabled ? "ACTIVE" : "SELECT", BuildingBrush.enabled ? ModernUI.GOOD : ModernUI.INFO);
        button(BRUSH).setSelected(BuildingBrush.enabled);
        setHover(BRUSH, "Mass Build Brush", "Select an unlocked building, then middle-click or middle-drag across your provinces to construct it.");

        Province p = activeProvince();
        int unlocked = civ.civGD.unlockedBuildingTypes == null ? 0 : civ.civGD.unlockedBuildingTypes.length;
        button(HEADER).setRawText("Research Points: " + BuildingResearchSystem.availablePoints(civ)
                + "  |  Unlocked: " + unlocked + "/" + BuildingCatalog.TYPE_COUNT
                + "  |  Province: " + (p == null ? "none" : p.getName())
                + "  |  Era: " + BuildingCatalog.get(visibleIds[0] >= 0 ? visibleIds[0] : 0).era + "+");
        button(HEADER).setAccent(ModernUI.INFO);

        String[] eraNames = {"ANCIENT", "MEDIEVAL", "EARLY MODERN", "INDUSTRIAL", "CONTEMPORARY"};
        boolean[] eraHas = new boolean[5];
        for (int i = 0; i < 10; ++i) if (visibleIds[i] >= 0) eraHas[BuildingCatalog.get(visibleIds[i]).era] = true;
        for (int e = 0; e < 5; ++e) {
            String label = "ERA " + e + "  -  " + eraNames[e];
            this.getMenuElem(ERA_HEADERS + e).setVisibleE(eraHas[e]);
            this.getMenuElem(ERA_HEADERS + e).setClickable(false);
            ModernUI.ModernButton eh = button(ERA_HEADERS + e);
            eh.setRawText(label);
            eh.setAccent(BetterUI_Manager.getPrimaryColor());
            eh.setBadge("", null);
        }

        for (int r = 0; r < 10; ++r) {
            int id = visibleIds[r];
            ModernUI.ModernCardButton row = card(ROWS + r);
            if (id < 0) { row.setVisibleE(false); row.setClickable(false); continue; }
            row.setVisibleE(true);
            row.setIcon(iconForBuilding(id));
            BuildingCatalog.BuildingType b = BuildingCatalog.get(id);
            boolean unlockedB = BuildingResearchSystem.isUnlocked(civ, id);
            int slot = BuildingResearchSystem.progressSlot(civ, id);
            int lvl = p == null ? 0 : BuildingCatalog.getLevel(p, id);
            int cost = p == null ? 0 : BuildingCatalog.getBuildCost(p, id, lvl);
            int pts = BuildingResearchSystem.costPoints(id);
            boolean techOK = b.minTech <= civ.getTechLevel() + BuildingResearchSystem.TECH_UNLOCK_LEAD;
            boolean ptsOK = BuildingResearchSystem.availablePoints(civ) >= pts;
            String status, reason;
            Color accent;
            float dim;
            float progress = -1.0f;
            boolean clickable = true;
            if (unlockedB) {
                status = lvl >= b.maxLevel ? "MAX" : "BUILD " + cost + "g";
                accent = ModernUI.GOOD;
                dim = 0.0f;
                progress = lvl > 0 ? (float)lvl / b.maxLevel : -1.0f;
                reason = "Unlocked. Click to construct in the active province, or select for the Mass Build Brush.";
            } else if (slot >= 0) {
                long c = BuildingResearchSystem.costProgress(id);
                status = "RESEARCH " + Math.round(100.0f * civ.civGD.activeBuildingResearchProgress[slot] / Math.max(1L, c)) + "%";
                accent = ModernUI.WARN;
                dim = 0.2f;
                progress = (float)civ.civGD.activeBuildingResearchProgress[slot] / Math.max(1L, c);
                reason = "Research in progress: " + civ.civGD.activeBuildingResearchProgress[slot] + "/" + c
                        + " progress from economy + research points. Click to cancel and refund the slot.";
            } else if (techOK && ptsOK) {
                status = "STUDY " + pts + "pts";
                accent = ModernUI.INFO;
                dim = 0.45f;
                reason = "Not researched yet. Click to spend " + pts + " building research points and start this project.";
            } else {
                status = !techOK ? "NEED TECH " + b.minTech : "NEED " + pts + "PTS";
                accent = ModernUI.BAD;
                dim = 0.65f;
                clickable = false;
                reason = !techOK ? "Requires technology " + b.minTech + " before research can begin."
                        : "Requires " + pts + " building research points (earned one per tech level).";
            }
            row.setRawText(b.name + "   |   Lv " + lvl + "/" + b.maxLevel
                    + "   |   " + effectLabel(b.effect) + " +" + b.effectPerLevel + "/lvl   |   Tech " + b.minTech);
            row.setBadge(status, accent);
            row.setAccent(selectedType == id ? ModernUI.GOOD : accent);
            row.setSelected(selectedType == id);
            row.setDim(dim);
            row.setProgress(progress);
            row.setClickable(clickable);
            setHover(ROWS + r, b.name + "  [Era " + b.era + " / " + BuildingCatalog.CATEGORY_NAMES[b.category] + "]",
                    effectLabel(b.effect) + " +" + b.effectPerLevel + " per level, max " + b.maxLevel
                    + " | Required Tech " + b.minTech + " | Study Cost " + pts + " building points + "
                    + BuildingResearchSystem.costProgress(id) + " progress"
                    + (slot >= 0 ? " | Research Progress " + civ.civGD.activeBuildingResearchProgress[slot] : "")
                    + "\n" + reason);
        }

        button(RESEARCH_HEADER).setRawText("ACTIVE RESEARCH  (" + BuildingResearchSystem.MAX_CONCURRENT + " CONCURRENT PROJECTS)");
        for (int s = 0; s < BuildingResearchSystem.MAX_CONCURRENT; ++s) {
            int id = civ.civGD.activeBuildingResearch[s];
            ModernUI.ModernButton row = button(SLOTS + s);
            row.setRawText(id >= 0
                    ? "Project " + (s + 1) + ": " + BuildingCatalog.get(id).name + "  "
                        + civ.civGD.activeBuildingResearchProgress[s] + "/" + BuildingResearchSystem.costProgress(id)
                    : "Project " + (s + 1) + ": EMPTY SLOT");
            row.setProgress(id >= 0
                    ? (float)civ.civGD.activeBuildingResearchProgress[s] / Math.max(1L, BuildingResearchSystem.costProgress(id)) : 0.0f);
            row.setBadge(id >= 0 ? "ACTIVE" : "", id >= 0 ? ModernUI.WARN : null);
            row.setAccent(id >= 0 ? ModernUI.WARN : ModernUI.INFO);
        }
        int upTo = selectedType >= 0 ? BuildingResearchSystem.upgradeTo(civ, selectedType) : -1;
        button(UPGRADE).setRawText(upTo >= 0 ? "UPGRADE: " + BuildingCatalog.get(selectedType).name + " -> " + BuildingCatalog.get(upTo).name
                : "UPGRADE SELECTED  (pick an older building first)");
        button(UPGRADE).setBadge(upTo >= 0 ? "UPGRADE" : "", upTo >= 0 ? ModernUI.WARN : null);
        button(HINT).setRawText("Tip: Building research points = +1 per tech level. Earned points + economy research advance all active projects.");
        button(HINT).setAccent(ModernUI.INFO);
    }

    @Override
    public final void actionEL(int iID) {
        Civilization civ = playerCiv();
        if (civ == null || civ.civGD == null) return;
        if (iID == BACK) { this.onBackPressed(); return; }
        if (iID >= TABS && iID < BRUSH) {
            activeCategory = iID - TABS;
            this.updateLang();
            return;
        }
        if (iID == BRUSH) {
            if (BuildingBrush.enabled) BuildingBrush.endStroke();
            BuildingBrush.setEnabled(!BuildingBrush.enabled, selectedType >= 0 && BuildingResearchSystem.isUnlocked(civ, selectedType) ? selectedType : -1);
            this.updateLang();
            return;
        }
        if (iID >= ROWS && iID < RESEARCH_HEADER) {
            int id = visibleIds[iID - ROWS];
            if (id < 0) return;
            selectedType = id;
            int slot = BuildingResearchSystem.progressSlot(civ, id);
            if (slot >= 0) {
                civ.civGD.activeBuildingResearch[slot] = -1;
                civ.civGD.activeBuildingResearchProgress[slot] = 0L;
            } else if (!BuildingResearchSystem.isUnlocked(civ, id)) {
                BuildingResearchSystem.startResearch(civ, id);
            } else {
                Province p = activeProvince();
                if (p != null && BuildingBrush.enabled) BuildingBrush.setEnabled(true, id);
                else if (p != null) BuildingBrush.constructInProvince(p.getProvID(), id, civ.getCivId());
            }
            this.updateLang();
            return;
        }
        if (iID >= SLOTS && iID < UPGRADE) {
            int slot = iID - SLOTS;
            if (slot < BuildingResearchSystem.MAX_CONCURRENT && civ.civGD.activeBuildingResearch[slot] >= 0) {
                civ.civGD.activeBuildingResearch[slot] = -1;
                civ.civGD.activeBuildingResearchProgress[slot] = 0L;
            }
            this.updateLang();
            return;
        }
        if (iID == UPGRADE) {
            Province p = activeProvince();
            if (p != null && selectedType >= 0) BuildingResearchSystem.upgrade(p, civ, selectedType);
            this.updateLang();
        }
    }

    @Override
    public final void onBackPressed() {
        if (BuildingBrush.enabled) { BuildingBrush.endStroke(); BuildingBrush.setEnabled(false, -1); }
        CFG.menus.setMenuID(View.eINGAME);
        CFG.menus.setBackAnimation(true);
    }

    @Override
    public final void onMenuPressed() {
        this.onBackPressed();
    }

    public static int expectedElementCount() { return ELEMENT_COUNT; }
}
