
package age.of.civilizations2.jakowski.lukasz.Menus.Settings;

import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.Button.NewGame.Button_NewGameStyle;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.Title.TitleM;
import age.of.civilizations2.jakowski.lukasz.View;
import java.util.ArrayList;

public class Menu_Settings_UI
extends Menu {
    public Menu_Settings_UI() {
        int tempW = CFG.CIV_INFO_MENU_WIDTH + CFG.CIV_INFO_MENU_WIDTH * 3 / 4;
        ArrayList<MenuElemUI> menuElements = new ArrayList<MenuElemUI>();
        int tPosY = CFG.PADD;
        float buttonH_Mod = 0.75f;

        menuElements.add(new Button_NewGameStyle(null, -1, CFG.PADD, tPosY, tempW - CFG.PADD * 2, (int)((float)CFG.BUTTON_H * buttonH_Mod), true));
        tPosY += ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD;
        menuElements.add(new Button_NewGameStyle(null, -1, CFG.PADD, tPosY, tempW - CFG.PADD * 2, true, CFG.settingsGD.WAR_VIEW_CLICK_PEACE){

            @Override
            public boolean getCheckboxSt() {
                return CFG.settingsGD.WAR_VIEW_CLICK_PEACE;
            }
        });
        tPosY += ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD;

        this.initMenu(new TitleM(null, CFG.BUTTON_H * 3 / 5, false, false), CFG.GAMEWIDTH - tempW, CFG.PADD + CFG.BUTTON_H * 3 / 4, tempW, Math.min(tPosY, CFG.GAMEHEIGHT - (CFG.PADD + CFG.BUTTON_H * 3 / 4)), menuElements);
        this.updateLang();
    }

    @Override
    public void updateLang() {
        this.getMenuElem(0).setTextE(CFG.lang.get("Back"));
        this.getMenuElem(1).setTextE("War View - Click Country Box: " + (CFG.settingsGD.WAR_VIEW_CLICK_PEACE ? CFG.lang.get("PeaceNegotiations") : "Locate Country"));
        this.getTitleM().setText("UI Config");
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
                CFG.settingsGD.WAR_VIEW_CLICK_PEACE = !CFG.settingsGD.WAR_VIEW_CLICK_PEACE;
                this.updateLang();
                break;
            }
        }
        CFG.saveSettings();
    }

    @Override
    public final void onBackPressed() {
        CFG.menus.setMenuID(View.eSETTINGS);
        CFG.menus.setBackAnimation(true);
    }
}
