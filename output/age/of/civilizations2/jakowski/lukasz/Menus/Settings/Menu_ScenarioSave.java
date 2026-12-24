package age.of.civilizations2.jakowski.lukasz.Menus.Settings;

import age.of.civilizations2.jakowski.lukasz.Button.Game.Button_Game;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.MEHover_2E;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Text;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_v2;
import age.of.civilizations2.jakowski.lukasz.Renderer;
import age.of.civilizations2.jakowski.lukasz.View;
import age.of.civilizations2.jakowski.lukasz.Menus.Z_Rest.Menu_Dialog;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;

public class Menu_ScenarioSave extends Menu {
    private String sTitle;
    private int iTitleWidth;

    public Menu_ScenarioSave() {
        ArrayList<MenuElemUI> menuElements = new ArrayList<MenuElemUI>();
        
        int tempMenuW = CFG.BUTTON_W * 2 + CFG.PADD * 3;
        int tempMenuH = CFG.BUTTON_H * 2 + CFG.PADD * 4 + CFG.TEXT_HEIGHT_DEFAULT;
        int tempPosX = CFG.GAMEWIDTH / 2 - tempMenuW / 2;
        int tempPosY = CFG.GAMEHEIGHT / 2 - tempMenuH / 2;

        menuElements.add(new Button_Game(CFG.lang.get("Default"), -1, CFG.PADD, CFG.PADD * 2 + CFG.TEXT_HEIGHT_DEFAULT, CFG.BUTTON_W, true) {
            @Override
            public void actionElem(int iID) {
                CFG.menus.saveScenario_DefaultJSON();
                CFG.toastM.addM(CFG.lang.get("Saved"), CFG.COLOR_POSITIVE);
                CFG.menus.setMenuID(View.eMAINMENU);
            }
        });

        menuElements.add(new Button_Game(CFG.lang.get("Custom"), -1, CFG.PADD * 2 + CFG.BUTTON_W, CFG.PADD * 2 + CFG.TEXT_HEIGHT_DEFAULT, CFG.BUTTON_W, true) {
            @Override
            public void actionElem(int iID) {
                CFG.menus.saveScenario_CustomJSON();
                CFG.toastM.addM(CFG.lang.get("Saved"), CFG.COLOR_POSITIVE);
                CFG.menus.setMenuID(View.eMAINMENU);
            }
        });

        menuElements.add(new Button_Game(CFG.lang.get("Cancel"), -1, CFG.PADD, CFG.PADD * 3 + CFG.TEXT_HEIGHT_DEFAULT + CFG.BUTTON_H, tempMenuW - CFG.PADD * 2, true) {
            @Override
            public void actionElem(int iID) {
                CFG.menus.setMenuID(View.eCREATE_SCENARIO_SETTINGS);
            }
        });

        this.initMenu(null, tempPosX, tempPosY, tempMenuW, tempMenuH, menuElements, true, false);
        this.updateLang();
    }

    @Override
    public void updateLang() {
        this.sTitle = CFG.lang.get("SaveScenario");
        CFG.setGlyphLayText(CFG.fontMain.get(0), this.sTitle);
        this.iTitleWidth = (int)CFG.glyphLay.width;
    }

    @Override
    public void draw(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean sliderMenuIsActive) {
        CFG.drawEditorTitle_Edge_LR(oSB, this.getPosX() + iTranslateX, this.getPosY() + iTranslateY, this.getWidthM(), this.getHeightM());
        CFG.drawTextDefaultWithShadow(oSB, this.sTitle, this.getPosX() + this.getWidthM() / 2 - this.iTitleWidth / 2 + iTranslateX, this.getPosY() + CFG.PADD + iTranslateY, Color.WHITE);
        super.drawMenuM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
    }
}
