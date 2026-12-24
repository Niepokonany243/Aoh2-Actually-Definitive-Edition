package age.of.civilizations2.jakowski.lukasz.Menus.Settings;

import age.of.civilizations2.jakowski.lukasz.BetterUI_Manager;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.Button.NewGame.Button_NewGameStyle;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.Title.TitleM;
import age.of.civilizations2.jakowski.lukasz.View;
import java.util.ArrayList;

/**
 * UI Design Studio: 6 complete presets (each restyling palette, background,
 * panel, button, slider and text) plus independent per-module overrides so
 * designs can be freely mixed, like a component theme builder.
 */
public class Menu_Settings_UI_Design
extends Menu {
    public Menu_Settings_UI_Design() {
        int tempW = CFG.CIV_INFO_MENU_WIDTH + CFG.CIV_INFO_MENU_WIDTH * 3 / 4;
        ArrayList<MenuElemUI> menuElements = new ArrayList<MenuElemUI>();
        int tPosY = CFG.PADD;
        int buttonH = (int)((float)CFG.BUTTON_H * 0.75f);
        int w = tempW - CFG.PADD * 2;

        menuElements.add(new Button_NewGameStyle(null, -1, CFG.PADD, tPosY, w, buttonH, true)); // 0 Back
        tPosY += buttonH + CFG.PADD;
        menuElements.add(new Button_NewGameStyle(null, -1, CFG.PADD, tPosY, w, buttonH, true)); // 1 Better UI
        tPosY += buttonH + CFG.PADD;
        for (int i = 0; i < BetterUI_Manager.THEME_COUNT; ++i) { // 2..7 Presets
            menuElements.add(new Button_NewGameStyle(null, -1, CFG.PADD, tPosY, w, buttonH, true));
            tPosY += buttonH + CFG.PADD;
        }
        menuElements.add(new Button_NewGameStyle(null, -1, CFG.PADD, tPosY, w, buttonH, true)); // 8 Custom Mix
        tPosY += buttonH + CFG.PADD;
        for (int i = 0; i < BetterUI_Manager.MODULE_NAMES.length; ++i) { // 9..14 Modules
            menuElements.add(new Button_NewGameStyle(null, -1, CFG.PADD, tPosY, w, buttonH, true));
            tPosY += buttonH + CFG.PADD;
        }
        menuElements.add(new Button_NewGameStyle(null, -1, CFG.PADD, tPosY, w, buttonH, true)); // 15 Reset modules
        tPosY += buttonH + CFG.PADD;
        menuElements.add(new Button_NewGameStyle(null, -1, CFG.PADD, tPosY, w, buttonH, true)); // 16 War view click peace
        tPosY += buttonH + CFG.PADD;

        this.initMenu(new TitleM(null, CFG.BUTTON_H * 3 / 5, false, false), CFG.GAMEWIDTH - tempW, CFG.PADD + CFG.BUTTON_H * 3 / 4, tempW, Math.min(tPosY, CFG.GAMEHEIGHT - (CFG.PADD + CFG.BUTTON_H * 3 / 4)), menuElements);
        this.updateLang();
    }

    private static String moduleLabel(int index, int value) {
        if (value < 0) return "Preset";
        if (index == 5) {
            if (value == 0) return "Default";
            if (value == 1) return "Bright";
            return "Accent";
        }
        return value < BetterUI_Manager.THEME_NAMES.length ? BetterUI_Manager.THEME_NAMES[value] : "Default";
    }

    @Override
    public void updateLang() {
        this.getMenuElem(0).setTextE(CFG.lang.get("Back"));
        this.getMenuElem(1).setTextE("Better UI: " + (CFG.settingsGD.BETTER_UI ? CFG.lang.get("On") : CFG.lang.get("Off")));
        for (int i = 0; i < BetterUI_Manager.THEME_COUNT; ++i) {
            this.getMenuElem(2 + i).setTextE((CFG.settingsGD.UI_THEME == i ? "> " : "") + BetterUI_Manager.THEME_NAMES[i]);
        }
        this.getMenuElem(8).setTextE("Custom Mix Modules: " + (CFG.settingsGD.UI_CUSTOM_MIX ? CFG.lang.get("On") : CFG.lang.get("Off")));
        int[] mods = {
            CFG.settingsGD.UI_MOD_PALETTE, CFG.settingsGD.UI_MOD_BACKGROUND, CFG.settingsGD.UI_MOD_PANEL,
            CFG.settingsGD.UI_MOD_BUTTON, CFG.settingsGD.UI_MOD_SLIDER, CFG.settingsGD.UI_MOD_TEXT
        };
        for (int i = 0; i < BetterUI_Manager.MODULE_NAMES.length; ++i) {
            this.getMenuElem(9 + i).setTextE(BetterUI_Manager.MODULE_NAMES[i] + ": " + moduleLabel(i, mods[i]));
        }
        this.getMenuElem(15).setTextE("Reset Modules To Preset");
        this.getMenuElem(16).setTextE("War View - Click Country Box: " + (CFG.settingsGD.WAR_VIEW_CLICK_PEACE ? CFG.lang.get("PeaceNegotiations") : "Locate Country"));
        this.getTitleM().setText("UI Design Studio");
    }

    @Override
    public final void actionEL(int iID) {
        CFG.menus.getColorPicker().setVisible(false, null);
        switch (iID) {
            case 0: {
                this.onBackPressed();
                return;
            }
            case 1: {
                CFG.settingsGD.BETTER_UI = !CFG.settingsGD.BETTER_UI;
                CFG.applyUITheme();
                break;
            }
            case 8: {
                CFG.settingsGD.UI_CUSTOM_MIX = !CFG.settingsGD.UI_CUSTOM_MIX;
                CFG.applyUITheme();
                break;
            }
            case 15: {
                CFG.settingsGD.UI_CUSTOM_MIX = false;
                CFG.settingsGD.UI_MOD_PALETTE = -1;
                CFG.settingsGD.UI_MOD_BACKGROUND = -1;
                CFG.settingsGD.UI_MOD_PANEL = -1;
                CFG.settingsGD.UI_MOD_BUTTON = -1;
                CFG.settingsGD.UI_MOD_SLIDER = -1;
                CFG.settingsGD.UI_MOD_TEXT = -1;
                CFG.applyUITheme();
                break;
            }
            case 16: {
                CFG.settingsGD.WAR_VIEW_CLICK_PEACE = !CFG.settingsGD.WAR_VIEW_CLICK_PEACE;
                break;
            }
            default: {
                if (iID >= 2 && iID < 2 + BetterUI_Manager.THEME_COUNT) {
                    CFG.settingsGD.UI_THEME = iID - 2;
                    CFG.settingsGD.UI_CUSTOM_MIX = false;
                    CFG.settingsGD.UI_MOD_PALETTE = -1;
                    CFG.settingsGD.UI_MOD_BACKGROUND = -1;
                    CFG.settingsGD.UI_MOD_PANEL = -1;
                    CFG.settingsGD.UI_MOD_BUTTON = -1;
                    CFG.settingsGD.UI_MOD_SLIDER = -1;
                    CFG.settingsGD.UI_MOD_TEXT = -1;
                    CFG.applyUITheme();
                } else if (iID >= 9 && iID < 9 + BetterUI_Manager.MODULE_NAMES.length) {
                    CFG.settingsGD.UI_CUSTOM_MIX = true;
                    int modIndex = iID - 9;
                    int max = modIndex == 5 ? 2 : BetterUI_Manager.THEME_COUNT - 1;
                    switch (modIndex) {
                        case 0: CFG.settingsGD.UI_MOD_PALETTE = nextMod(CFG.settingsGD.UI_MOD_PALETTE, max); break;
                        case 1: CFG.settingsGD.UI_MOD_BACKGROUND = nextMod(CFG.settingsGD.UI_MOD_BACKGROUND, max); break;
                        case 2: CFG.settingsGD.UI_MOD_PANEL = nextMod(CFG.settingsGD.UI_MOD_PANEL, max); break;
                        case 3: CFG.settingsGD.UI_MOD_BUTTON = nextMod(CFG.settingsGD.UI_MOD_BUTTON, max); break;
                        case 4: CFG.settingsGD.UI_MOD_SLIDER = nextMod(CFG.settingsGD.UI_MOD_SLIDER, max); break;
                        case 5: CFG.settingsGD.UI_MOD_TEXT = nextMod(CFG.settingsGD.UI_MOD_TEXT, max); break;
                    }
                    CFG.applyUITheme();
                }
                break;
            }
        }
        this.updateLang();
        CFG.saveSettings();
    }

    private static int nextMod(int current, int max) {
        return current >= max ? -1 : current + 1;
    }

    @Override
    public final void onBackPressed() {
        CFG.menus.setMenuID(View.eSETTINGS);
        CFG.menus.setBackAnimation(true);
    }
}
