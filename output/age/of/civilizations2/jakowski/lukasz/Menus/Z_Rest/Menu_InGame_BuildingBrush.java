package age.of.civilizations2.jakowski.lukasz.Menus.Z_Rest;

import age.of.civilizations2.jakowski.lukasz.BuildingBrush;
import age.of.civilizations2.jakowski.lukasz.BuildingCatalog;
import age.of.civilizations2.jakowski.lukasz.BuildingDropdown;
import age.of.civilizations2.jakowski.lukasz.BuildingMenuState;
import age.of.civilizations2.jakowski.lukasz.Button.Build.Button_Build_Text;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.GameCalendar;
import age.of.civilizations2.jakowski.lukasz.Menu;
import java.util.ArrayList;

/**
 * R14.25 compact native toolbar for the single real province-selection brush.
 * Upgrade level is automatic (current level + 1 per province); no level dropdown.
 */
public class Menu_InGame_BuildingBrush extends Menu {
    public Menu_InGame_BuildingBrush() {
        ArrayList<MenuElemUI> elems = new ArrayList<MenuElemUI>();
        int h = CFG.BUTTON_H * 4 / 5;
        int w = CFG.BUTTON_W * 3;
        int y = 0;
        int selected = BuildingBrush.selectedProvinceCount();

        elems.add(new age.of.civilizations2.jakowski.lukasz.TextB.Texts.TextBuildTitle(
                "BRUSH  |  Turn " + GameCalendar.TURNID + "  |  Selected: " + selected,
                -1, 0, y, w, CFG.TEXT_HEIGHT_DEFAULT + CFG.PADD * 4){});
        y += ((MenuElemUI)elems.get(elems.size() - 1)).getHeightE();

        String[] cats = BuildingCatalog.CATEGORY_NAMES;
        int[] catArgs = {0, 1, 2, 3, 4};
        y += BuildingDropdown.add(elems, "Category", cats, BuildingBrush.brushCategory, 0, y, w, h,
                BuildingMenuState.ACT_BRUSH_DROPDOWN_CATEGORY, BuildingMenuState.ACT_SELECT_BRUSH_CATEGORY, catArgs);

        // R14.31: only the CATEGORY selector remains; buildings are chosen from the
        // visible category list below (native Button_Build_Level rows with icons).
        for (int i = 0; i < 10; ++i) {
            final int bid = BuildingMenuState.sortedBuilding(BuildingBrush.brushCategory, i);
            if (bid < 0) continue;
            final boolean sel = bid == BuildingBrush.brushBuilding;
            String label = (sel ? "> " : "  ") + BuildingCatalog.get(bid).name
                    + "  [" + BuildingCatalog.effectLabel(bid) + "]";
            elems.add(new age.of.civilizations2.jakowski.lukasz.Button.Build.Button_Build_Level(
                    label, BuildingCatalog.iconOf(bid), "", 0, 0, 0, y, w, true, false, 0, 0.0f){
                @Override
                public void actionElem(int iID) {
                    BuildingMenuState.dispatch(BuildingMenuState.ACT_SELECT_BRUSH_BUILDING, bid);
                }
            });
            ((MenuElemUI)elems.get(elems.size() - 1)).setHeightE(h);
            y += h;
        }

        String eff = BuildingCatalog.effectLabel(BuildingBrush.brushBuilding);
        elems.add(new age.of.civilizations2.jakowski.lukasz.TextB.Texts.TextBuildTitle(
                "Selected: " + BuildingCatalog.get(BuildingBrush.brushBuilding).name + " | " + eff + "  |  Auto next Lv",
                -1, 0, y, w, CFG.TEXT_HEIGHT_DEFAULT + CFG.PADD * 4){});
        y += ((MenuElemUI)elems.get(elems.size() - 1)).getHeightE();

        elems.add(new Button_Build_Text("QUEUE & BUILD (" + selected + ")", 0, y, w, true, -1){
            @Override
            public void actionElem(int iID) { BuildingMenuState.dispatch(BuildingMenuState.ACT_QUEUE, 0); }
        });
        ((MenuElemUI)elems.get(elems.size() - 1)).setHeightE(h);
        y += h;
        elems.add(new Button_Build_Text("CLEAR SELECTION", 0, y, w, true, -1){
            @Override
            public void actionElem(int iID) { BuildingMenuState.dispatch(BuildingMenuState.ACT_CLEAR_SELECTION, 0); }
        });
        ((MenuElemUI)elems.get(elems.size() - 1)).setHeightE(h);
        y += h;
        elems.add(new Button_Build_Text("DONE", 0, y, w, true, -1){
            @Override
            public void actionElem(int iID) { BuildingMenuState.dispatch(BuildingMenuState.ACT_CLOSE_BRUSH, 0); }
        });
        ((MenuElemUI)elems.get(elems.size() - 1)).setHeightE(h);
        y += h;

        this.initMenu(null, CFG.PADD, CFG.BUTTON_H + CFG.PADD * 2, w, y, elems, false, false);
    }

    @Override
    public void actionEL(int iID) {
        this.getMenuElem(iID).actionElem(iID);
    }
}
