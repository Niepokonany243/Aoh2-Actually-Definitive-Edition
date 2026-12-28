package age.of.civilizations2.jakowski.lukasz.Menus.Buildings;

import age.of.civilizations2.jakowski.lukasz.AoCGame;
import age.of.civilizations2.jakowski.lukasz.BuildingCatalog;
import age.of.civilizations2.jakowski.lukasz.Button.Build.Button_Build3;
import age.of.civilizations2.jakowski.lukasz.Button.Diplomacy.Action.Button_DiplomacyAction;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.Button2.Button_NS_Population_Buildings;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.IMGManager;
import age.of.civilizations2.jakowski.lukasz.Images;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.Menus.Civilization.Menu_InGame_Civ_Decisions;
import age.of.civilizations2.jakowski.lukasz.Province;
import age.of.civilizations2.jakowski.lukasz.TextB.Texts.TextBuildTitle;
import age.of.civilizations2.jakowski.lukasz.Title.TitleM_TextSmall;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;

/**
 * R14.34: Buildings "Top Civilizations" view covers all 50 building types
 * (legacy 0..9 + additional 10..49), grouped by catalog category.
 */
public class Menu_InGame_View_BuildingsTop extends Menu {
    public static long lTime = 0L;
    public static boolean hideAnimation = true;
    public static int lastListedTypes = 0;
    public static int lastTotalBuildings = 0;

    public Menu_InGame_View_BuildingsTop() {
        int tempW = CFG.CIV_INFO_MENU_WIDTH + CFG.BUTTON_W * 3 / 4;
        int tY = 0;
        ArrayList<MenuElemUI> menuElements = new ArrayList<MenuElemUI>();
        int civsSize = CFG.core.getCivsSize();
        int types = BuildingCatalog.TYPE_COUNT;
        // totals[type] and per-type per-civ levels (sparse list of BData).
        @SuppressWarnings("unchecked")
        ArrayList<BData>[] byType = new ArrayList[types];
        int[] totals = new int[types];
        int grandTotal = 0;
        for (int t = 0; t < types; ++t) byType[t] = new ArrayList<BData>();
        for (int civIndex = 1; civIndex < civsSize; ++civIndex) {
            if (CFG.core.getCiv(civIndex) == null || CFG.core.getCiv(civIndex).getNumOfProvs() <= 0) continue;
            int civID = civIndex;
            int provSize = CFG.core.getCiv(civID).getNumOfProvs();
            int[] perCiv = new int[types];
            for (int pi = 0; pi < provSize; ++pi) {
                Province prov = CFG.core.getProv(CFG.core.getCiv(civID).getProvID(pi));
                if (prov == null || prov.getSeaProv()) continue;
                for (int t = 0; t < types; ++t) {
                    int lvl = BuildingCatalog.getLevel(prov, t);
                    if (lvl > 0) perCiv[t] += lvl;
                }
            }
            for (int t = 0; t < types; ++t) {
                if (perCiv[t] <= 0) continue;
                addBData(byType[t], civID, perCiv[t]);
                totals[t] += perCiv[t];
                grandTotal += perCiv[t];
            }
        }
        lastListedTypes = 0;
        for (int t = 0; t < types; ++t) if (totals[t] > 0) lastListedTypes++;
        lastTotalBuildings = grandTotal;
        menuElements.add(new Button_DiplomacyAction(Images.buildAll, CFG.lang.get("Buildings") + ": " + CFG.getNumberWthSpaces("" + grandTotal), 0, 0, tY, tempW, Menu_InGame_Civ_Decisions.getButtonH(), true){
            @Override public void actionElem(int iID) { CFG.menus.setVisible_InGame_View_Buildings(true); }
        });
        tY += menuElements.get(0).getHeightE();
        // List every type that has at least one built level, grouped by category.
        for (int cat = 0; cat < BuildingCatalog.CATEGORY_COUNT; ++cat) {
            boolean headerAdded = false;
            for (int t = 0; t < types; ++t) {
                BuildingCatalog.BuildingType bt = BuildingCatalog.get(t);
                if (bt == null || bt.category != cat || totals[t] <= 0) continue;
                if (!headerAdded) {
                    menuElements.add(new TextBuildTitle(CFG.lang.get(BuildingCatalog.CATEGORY_NAMES[cat]) + ": Top", -1, 0, tY, tempW, CFG.TEXT_HEIGHT_DEFAULT + CFG.PADD * 4));
                    tY += menuElements.get(menuElements.size() - 1).getHeightE();
                    headerAdded = true;
                }
                String name = CFG.lang.get(bt.name);
                int imageID = BuildingCatalog.iconOf(t);
                tY = addType(menuElements, byType[t], name, imageID, totals[t], tempW, tY);
            }
        }
        this.initMenu(new TitleM_TextSmall(CFG.lang.get("Buildings"), CFG.BUTTON_H * 3 / 5, false, false), AoCGame.LEFT, IMGManager.getIMG(Images.topFlagBG).getHeight() + CFG.PADD * 3 + CFG.BUTTON_H * 3 / 5, tempW, CFG.GAMEHEIGHT - (IMGManager.getIMG(Images.topFlagBG).getHeight() + CFG.PADD * 3 + CFG.BUTTON_H * 3 / 4), menuElements, false, true);
    }

    private void addBData(ArrayList<BData> list, int civID, int num) {
        if (num <= 0) return;
        for (BData item : list) {
            if (item.id == civID) { item.num += num; return; }
        }
        list.add(new BData(civID, num));
    }

    private int addType(ArrayList<MenuElemUI> menuElements, ArrayList<BData> list, String name, int imageID, int total, int tempW, int tY) {
        if (total <= 0) return tY;
        menuElements.add(new TextBuildTitle(CFG.lang.get(name) + ": Top", -1, 0, tY, tempW, CFG.TEXT_HEIGHT_DEFAULT + CFG.PADD * 3));
        tY += menuElements.get(menuElements.size() - 1).getHeightE();
        menuElements.add(new Button_Build3(name, imageID, 0, tY, tempW, total));
        tY += menuElements.get(menuElements.size() - 1).getHeightE();
        java.util.Collections.sort(list, new java.util.Comparator<BData>() {
            @Override public int compare(BData a, BData b) { return Integer.compare(b.num, a.num); }
        });
        for (int i = 0; i < Math.min(list.size(), 5); i++) {
            BData data = list.get(i);
            menuElements.add(new Button_NS_Population_Buildings(new Color((float)CFG.core.getCiv(data.id).getR() / 255.0f, (float)CFG.core.getCiv(data.id).getG() / 255.0f, (float)CFG.core.getCiv(data.id).getB() / 255.0f, 1.0f), (i + 1) + ". " + CFG.core.getCiv(data.id).getCivName(), data.id, CFG.getNumberWthSpaces("" + data.num), "", imageID, CFG.COLOR_TEXT_NUM_OF_PROVINCES, 0, tY, tempW, CFG.core.getCiv(data.id).getNumOfProvs()));
            tY += menuElements.get(menuElements.size() - 1).getHeightE();
        }
        return tY;
    }

    @Override public void draw(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean sliderMenuIsActive) { super.draw(oSB, iTranslateX, iTranslateY, sliderMenuIsActive); }
    @Override public void updateLang() {}
    @Override public void setVisibleM(boolean visible) { super.setVisibleM(visible); hideAnimation = !visible; }

    public static class BData {
        int id, num;
        BData(int id, int num) { this.id = id; this.num = num; }
    }
}
