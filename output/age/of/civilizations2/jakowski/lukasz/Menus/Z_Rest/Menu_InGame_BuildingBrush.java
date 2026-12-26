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
import age.of.civilizations2.jakowski.lukasz.TextB.Texts.TextBuildTitle;
import java.util.ArrayList;

/**
 * R14.10 compact native toolbar for the single real province-selection brush.
 *
 * Click-paint or drag-paint owned provinces on the map, choose building type and
 * target level from native dropdowns, then QUEUE & BUILD. Orders persist across
 * turns and are retried until the target level is constructed or canceled.
 */
public class Menu_InGame_BuildingBrush extends Menu {
    public Menu_InGame_BuildingBrush() {
        ArrayList<MenuElemUI> elems = new ArrayList<MenuElemUI>();
        int h = CFG.BUTTON_H * 4 / 5;
        int w = CFG.BUTTON_W * 3;
        int y = 0;
        int selected = BuildingBrush.selectedProvinceCount();

        elems.add(new TextBuildTitle("BRUSH  |  Turn " + GameCalendar.TURNID + "  |  Selected: " + selected,
                -1, 0, y, w, CFG.TEXT_HEIGHT_DEFAULT + CFG.PADD * 4){});
        y += ((MenuElemUI)elems.get(elems.size() - 1)).getHeightE();
        int dropdownY = y;

        String[] cats = BuildingCatalog.CATEGORY_NAMES;
        int[] catArgs = {0, 1, 2, 3, 4};
        BuildingDropdown.add(elems, "Category", cats, BuildingBrush.brushCategory, 0, y, w, h,
                BuildingMenuState.ACT_BRUSH_DROPDOWN_CATEGORY, BuildingMenuState.ACT_SELECT_BRUSH_CATEGORY, catArgs);
        y += h;

        String[] blds = new String[10];
        int[] bldArgs = new int[10];
        for (int i = 0; i < 10; ++i) {
            bldArgs[i] = BuildingMenuState.sortedBuilding(BuildingBrush.brushCategory, i);
            blds[i] = BuildingCatalog.get(bldArgs[i]).name;
        }
        BuildingDropdown.add(elems, "Building", blds, 0, 0, y, w, h,
                BuildingMenuState.ACT_BRUSH_DROPDOWN_BUILDING, BuildingMenuState.ACT_SELECT_BRUSH_BUILDING, bldArgs);
        y += h;

        BuildingCatalog.BuildingType bt = BuildingCatalog.get(BuildingBrush.brushBuilding);
        String[] lvls = new String[bt.maxLevel];
        int[] lvlArgs = new int[bt.maxLevel];
        for (int i = 0; i < bt.maxLevel; ++i) { lvls[i] = "Level " + (i + 1); lvlArgs[i] = i + 1; }
        BuildingDropdown.add(elems, "Target", lvls, BuildingBrush.brushTargetLevel - 1, 0, y, w, h,
                BuildingMenuState.ACT_BRUSH_DROPDOWN_LEVEL, BuildingMenuState.ACT_SELECT_BRUSH_LEVEL, lvlArgs);
        y += h;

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

        // Dropdown options appended last so they draw on top and win hit-testing.
        int dd = BuildingMenuState.openDropdown;
        if (dd == BuildingMenuState.ACT_BRUSH_DROPDOWN_CATEGORY) {
            BuildingDropdown.appendOptions(elems, cats, BuildingBrush.brushCategory, 0, dropdownY + h, w, h,
                    BuildingMenuState.ACT_SELECT_BRUSH_CATEGORY, catArgs);
        } else if (dd == BuildingMenuState.ACT_BRUSH_DROPDOWN_BUILDING) {
            BuildingDropdown.appendOptions(elems, blds, 0, 0, dropdownY + h * 2, w, h,
                    BuildingMenuState.ACT_SELECT_BRUSH_BUILDING, bldArgs);
        } else if (dd == BuildingMenuState.ACT_BRUSH_DROPDOWN_LEVEL) {
            BuildingDropdown.appendOptions(elems, lvls, BuildingBrush.brushTargetLevel - 1, 0, dropdownY + h * 3, w, h,
                    BuildingMenuState.ACT_SELECT_BRUSH_LEVEL, lvlArgs);
        }

        this.initMenu(null, CFG.PADD, CFG.BUTTON_H + CFG.PADD * 2, w, y, elems, false, false);
    }

    @Override
    public void actionEL(int iID) {
        this.getMenuElem(iID).actionElem(iID);
    }
}
