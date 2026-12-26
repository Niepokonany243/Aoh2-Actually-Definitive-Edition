package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.Button.Build.Button_Build_Dropdown;
import age.of.civilizations2.jakowski.lukasz.Button.Build.Button_Build_Text;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import java.util.ArrayList;

/** R14.10 native dropdown builder: trigger + appended topmost native option rows. */
public final class BuildingDropdown {
    private BuildingDropdown() {}

    public static void add(ArrayList<MenuElemUI> elems, String label, String[] options, int selected,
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
        // Popup options are appended by the caller at the very END of menuElements
        // so they draw topmost and win hit-testing over all underlying rows.
    }

    /** Appends topmost native option rows (call after all other menu elements). */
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
