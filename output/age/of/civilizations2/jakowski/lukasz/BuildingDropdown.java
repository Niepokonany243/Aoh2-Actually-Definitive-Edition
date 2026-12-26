package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.Button.Build.Button_Build_Dropdown;
import age.of.civilizations2.jakowski.lukasz.Button.Build.Button_Build_Text;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import java.util.ArrayList;

/**
 * R14.22 in-flow native dropdown: trigger + option rows inserted directly
 * beneath it, pushing all later controls down (zero overlap with sibling rows).
 * Returns total vertical height consumed so the caller can advance its cursor.
 */
public final class BuildingDropdown {
    private BuildingDropdown() {}

    public static int add(ArrayList<MenuElemUI> elems, String label, String[] options, int selected,
                          int posX, int posY, int width, int height,
                          int toggleAction, int selectAction, int[] optionArgs) {
        String text = label + ": " + (selected >= 0 && selected < options.length ? options[selected] : "-");
        elems.add(new Button_Build_Dropdown(text, posX, posY, width, height, true, -1) {
            @Override
            public void actionElem(int iID) {
                BuildingMenuState.dispatch(toggleAction, 0);
            }
        });
        elems.get(elems.size() - 1).setHeightE(height);
        if (BuildingMenuState.openDropdown != toggleAction) return height;
        appendOptions(elems, options, selected, posX, posY + height, width, height, selectAction, optionArgs);
        return height * (1 + options.length);
    }

    public static void appendOptions(ArrayList<MenuElemUI> elems, String[] options, int selected,
                                     int posX, int posY, int width, int height,
                                     int selectAction, int[] optionArgs) {
        for (int i = 0; i < options.length; ++i) {
            final int arg = optionArgs != null && i < optionArgs.length ? optionArgs[i] : i;
            final String optText = (i == selected ? "> " : "  ") + options[i];
            elems.add(new Button_Build_Text(optText, posX, posY + height * i, width, height, true, -1, true) {
                @Override
                public void actionElem(int iID) {
                    BuildingMenuState.dispatch(selectAction, arg);
                }
            });
            elems.get(elems.size() - 1).setHeightE(height);
        }
    }
}
