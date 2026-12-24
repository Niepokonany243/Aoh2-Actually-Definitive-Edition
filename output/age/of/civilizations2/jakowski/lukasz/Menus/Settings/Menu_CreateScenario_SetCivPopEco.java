package age.of.civilizations2.jakowski.lukasz.Menus.Settings;

import age.of.civilizations2.jakowski.lukasz.Button.Game.Button_Game;
import age.of.civilizations2.jakowski.lukasz.Button.Classic.Button_Classic;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Civilization;
import age.of.civilizations2.jakowski.lukasz.IMGManager;
import age.of.civilizations2.jakowski.lukasz.Images;
import age.of.civilizations2.jakowski.lukasz.Menus.Budget.Menu_InGame_FA_Top;
import age.of.civilizations2.jakowski.lukasz.Menus.CreateScenarios.Menu_CreateScenario;
import age.of.civilizations2.jakowski.lukasz.RenderProvince;
import age.of.civilizations2.jakowski.lukasz.Sliders.Slider;
import age.of.civilizations2.jakowski.lukasz.View;
import age.of.civilizations2.jakowski.lukasz.AoCGame;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.ArrayList;

public class Menu_CreateScenario_SetCivPopEco extends Menu_CreateScenario {

    private static final long K = 1000L;
    private static final long M = 1000000L;
    private static final long B = 1000000000L;

    public static long popMultiplier = K;
    public static long ecoMultiplier = K;

    public static String popInputText = "100";
    public static String ecoInputText = "50";

    public static int iState = 0;

    private static final int ELEM_BACK = 0;
    private static final int ELEM_NEXT = 1;
    private static final int ELEM_APPLY = 2;
    private static final int ELEM_CANCEL_EDIT = 3;
    
    private static final int ELEM_POP_TITLE = 4;
    private static final int ELEM_POP_LABEL = 5;
    private static final int ELEM_POP_SLIDER = 6;
    private static final int ELEM_POP_K = 7;
    private static final int ELEM_POP_M = 8;
    private static final int ELEM_POP_B = 9;
    
    private static final int ELEM_ECO_TITLE = 10;
    private static final int ELEM_ECO_LABEL = 11;
    private static final int ELEM_ECO_SLIDER = 12;
    private static final int ELEM_ECO_K = 13;
    private static final int ELEM_ECO_M = 14;
    private static final int ELEM_ECO_B = 15;

    public Menu_CreateScenario_SetCivPopEco() {
        if (CFG.MANAGE_DIPLOMACY_CUSTOMIZE_ALLIANCE_ID > 0) {
            long pop = CFG.core.getCiv(CFG.MANAGE_DIPLOMACY_CUSTOMIZE_ALLIANCE_ID).civGD.targetPopulation;
            long eco = CFG.core.getCiv(CFG.MANAGE_DIPLOMACY_CUSTOMIZE_ALLIANCE_ID).civGD.targetEconomy;
            if (pop > 0) {
                if (pop >= B) { popMultiplier = B; popInputText = "" + (pop / B); }
                else if (pop >= M) { popMultiplier = M; popInputText = "" + (pop / M); }
                else { popMultiplier = K; popInputText = "" + (pop / K); }
            }
            if (eco > 0) {
                if (eco >= B) { ecoMultiplier = B; ecoInputText = "" + (eco / B); }
                else if (eco >= M) { ecoMultiplier = M; ecoInputText = "" + (eco / M); }
                else { ecoMultiplier = K; ecoInputText = "" + (eco / K); }
            }
        }
        iState = 0;
        ArrayList<MenuElemUI> menuElements = new ArrayList<MenuElemUI>();

        int tY = CFG.PADD;
        int menuW = CFG.GAMEWIDTH;

        menuElements.add(new Button_Game(CFG.lang.get("Back"), -1, CFG.PADD + AoCGame.LEFT, tY, CFG.BUTTON_W, true)); 
        menuElements.add(new Button_Game(CFG.lang.get("Next"), -1, menuW - CFG.BUTTON_W - CFG.PADD - AoCGame.RIGHT, tY, CFG.BUTTON_W, true)); 
        menuElements.add(new Button_Game(CFG.lang.get("Next"), -1, menuW - CFG.BUTTON_W - CFG.PADD - AoCGame.RIGHT, tY, CFG.BUTTON_W, true)); 
        menuElements.add(new Button_Game(CFG.lang.get("Cancel"), -1, CFG.PADD + AoCGame.LEFT, tY, CFG.BUTTON_W, true)); 

        tY += CFG.BUTTON_H + CFG.PADD * 6;
        int innerW = Menu_InGame_FA_Top.getWindowWidth();
        int innerX = CFG.PADD * 2 + AoCGame.LEFT;

        
        menuElements.add(new Button_Classic(null, -1, innerX, tY, innerW - CFG.PADD * 4, CFG.BUTTON_H / 2, false) {
            @Override public String getTextToDrawElem() { return CFG.lang.get("Population").toUpperCase(); }
            @Override public void drawButtonBGE(SpriteBatch oSB, int tx, int ty, boolean isActive) {
                oSB.setColor(new Color(1f, 0.8f, 0.4f, 0.3f));
                IMGManager.getIMG(Images.pix255).draw2O(oSB, getPosXE() + tx, getPosY() - IMGManager.getIMG(Images.pix255).getHeight() + ty, getWidthE(), getHeightE());
                oSB.setColor(Color.WHITE);
            }
        });
        tY += CFG.BUTTON_H / 2 + CFG.PADD;

        menuElements.add(new Button_Classic(null, -1, innerX, tY, innerW - CFG.PADD * 4, CFG.BUTTON_H, true) {
            @Override public String getTextToDrawElem() { return formatValue(parseLong(popInputText) * popMultiplier); }
        });
        tY += CFG.BUTTON_H + CFG.PADD;

        menuElements.add(new Slider(innerX, tY, innerW - CFG.PADD * 4, CFG.BUTTON_H, 0, 2500, Integer.parseInt(popInputText)) {
            @Override public void setCurr(int nCurrent) { super.setCurr(nCurrent); popInputText = String.valueOf(this.getCurr()); }
            @Override public void updateSlider(int nX) { super.updateSlider(nX); popInputText = String.valueOf(this.getCurr()); }
        });
        tY += CFG.BUTTON_H + CFG.PADD;

        int buttonW = (innerW - CFG.PADD * 8) / 3;
        menuElements.add(new Button_Classic("K", -1, innerX, tY, buttonW, CFG.BUTTON_H, true) {
            @Override public void drawButtonBGE(SpriteBatch oSB, int tx, int ty, boolean isActive) {
                oSB.setColor(popMultiplier == K ? CFG.COLOR_BUTTON_MENU_ACTIVE_BG : new Color(0.15f, 0.15f, 0.15f, 0.8f));
                IMGManager.getIMG(Images.pix255).draw2O(oSB, getPosXE() + tx, getPosY() - IMGManager.getIMG(Images.pix255).getHeight() + ty, getWidthE(), getHeightE());
                oSB.setColor(Color.WHITE);
            }
        });
        menuElements.add(new Button_Classic("M", -1, innerX + CFG.PADD + buttonW, tY, buttonW, CFG.BUTTON_H, true) {
            @Override public void drawButtonBGE(SpriteBatch oSB, int tx, int ty, boolean isActive) {
                oSB.setColor(popMultiplier == M ? CFG.COLOR_BUTTON_MENU_ACTIVE_BG : new Color(0.15f, 0.15f, 0.15f, 0.8f));
                IMGManager.getIMG(Images.pix255).draw2O(oSB, getPosXE() + tx, getPosY() - IMGManager.getIMG(Images.pix255).getHeight() + ty, getWidthE(), getHeightE());
                oSB.setColor(Color.WHITE);
            }
        });
        menuElements.add(new Button_Classic("B", -1, innerX + (CFG.PADD + buttonW) * 2, tY, buttonW, CFG.BUTTON_H, true) {
            @Override public void drawButtonBGE(SpriteBatch oSB, int tx, int ty, boolean isActive) {
                oSB.setColor(popMultiplier == B ? CFG.COLOR_BUTTON_MENU_ACTIVE_BG : new Color(0.15f, 0.15f, 0.15f, 0.8f));
                IMGManager.getIMG(Images.pix255).draw2O(oSB, getPosXE() + tx, getPosY() - IMGManager.getIMG(Images.pix255).getHeight() + ty, getWidthE(), getHeightE());
                oSB.setColor(Color.WHITE);
            }
        });

        tY += CFG.BUTTON_H + CFG.PADD * 8;

        
        menuElements.add(new Button_Classic(null, -1, innerX, tY, innerW - CFG.PADD * 4, CFG.BUTTON_H / 2, false) {
            @Override public String getTextToDrawElem() { return CFG.lang.get("Economy").toUpperCase(); }
            @Override public void drawButtonBGE(SpriteBatch oSB, int tx, int ty, boolean isActive) {
                oSB.setColor(new Color(0.4f, 0.8f, 1f, 0.3f));
                IMGManager.getIMG(Images.pix255).draw2O(oSB, getPosXE() + tx, getPosY() - IMGManager.getIMG(Images.pix255).getHeight() + ty, getWidthE(), getHeightE());
                oSB.setColor(Color.WHITE);
            }
        });
        tY += CFG.BUTTON_H / 2 + CFG.PADD;

        menuElements.add(new Button_Classic(null, -1, innerX, tY, innerW - CFG.PADD * 4, CFG.BUTTON_H, true) {
            @Override public String getTextToDrawElem() { return formatValue(parseLong(ecoInputText) * ecoMultiplier); }
        });
        tY += CFG.BUTTON_H + CFG.PADD;

        menuElements.add(new Slider(innerX, tY, innerW - CFG.PADD * 4, CFG.BUTTON_H, 0, 2500, Integer.parseInt(ecoInputText)) {
            @Override public void setCurr(int nCurrent) { super.setCurr(nCurrent); ecoInputText = String.valueOf(this.getCurr()); }
            @Override public void updateSlider(int nX) { super.updateSlider(nX); ecoInputText = String.valueOf(this.getCurr()); }
        });
        tY += CFG.BUTTON_H + CFG.PADD;

        menuElements.add(new Button_Classic("K", -1, innerX, tY, buttonW, CFG.BUTTON_H, true) {
            @Override public void drawButtonBGE(SpriteBatch oSB, int tx, int ty, boolean isActive) {
                oSB.setColor(ecoMultiplier == K ? CFG.COLOR_BUTTON_MENU_ACTIVE_BG : new Color(0.15f, 0.15f, 0.15f, 0.8f));
                IMGManager.getIMG(Images.pix255).draw2O(oSB, getPosXE() + tx, getPosY() - IMGManager.getIMG(Images.pix255).getHeight() + ty, getWidthE(), getHeightE());
                oSB.setColor(Color.WHITE);
            }
        });
        menuElements.add(new Button_Classic("M", -1, innerX + CFG.PADD + buttonW, tY, buttonW, CFG.BUTTON_H, true) {
            @Override public void drawButtonBGE(SpriteBatch oSB, int tx, int ty, boolean isActive) {
                oSB.setColor(ecoMultiplier == M ? CFG.COLOR_BUTTON_MENU_ACTIVE_BG : new Color(0.15f, 0.15f, 0.15f, 0.8f));
                IMGManager.getIMG(Images.pix255).draw2O(oSB, getPosXE() + tx, getPosY() - IMGManager.getIMG(Images.pix255).getHeight() + ty, getWidthE(), getHeightE());
                oSB.setColor(Color.WHITE);
            }
        });
        menuElements.add(new Button_Classic("B", -1, innerX + (CFG.PADD + buttonW) * 2, tY, buttonW, CFG.BUTTON_H, true) {
            @Override public void drawButtonBGE(SpriteBatch oSB, int tx, int ty, boolean isActive) {
                oSB.setColor(ecoMultiplier == B ? CFG.COLOR_BUTTON_MENU_ACTIVE_BG : new Color(0.15f, 0.15f, 0.15f, 0.8f));
                IMGManager.getIMG(Images.pix255).draw2O(oSB, getPosXE() + tx, getPosY() - IMGManager.getIMG(Images.pix255).getHeight() + ty, getWidthE(), getHeightE());
                oSB.setColor(Color.WHITE);
            }
        });

        this.initMenu(null, 0, 0, CFG.GAMEWIDTH, CFG.GAMEHEIGHT, menuElements);
        this.updateLang();
        this.setUIState(0);
    }

    public void setUIState(int nState) {
        iState = nState;
        if (iState == 0) {
            getMenuElem(ELEM_BACK).setVisibleE(true);
            getMenuElem(ELEM_NEXT).setVisibleE(true); 
            getMenuElem(ELEM_APPLY).setVisibleE(false);
            getMenuElem(ELEM_CANCEL_EDIT).setVisibleE(false);
            for (int i = ELEM_POP_TITLE; i <= ELEM_ECO_B; i++) getMenuElem(i).setVisibleE(false);
        } else {
            getMenuElem(ELEM_BACK).setVisibleE(false);
            getMenuElem(ELEM_NEXT).setVisibleE(false);
            getMenuElem(ELEM_APPLY).setVisibleE(true);
            getMenuElem(ELEM_CANCEL_EDIT).setVisibleE(true);
            for (int i = ELEM_POP_TITLE; i <= ELEM_ECO_B; i++) getMenuElem(i).setVisibleE(true);
            ((Slider)getMenuElem(ELEM_POP_SLIDER)).setCurr((int)parseLong(popInputText));
            ((Slider)getMenuElem(ELEM_ECO_SLIDER)).setCurr((int)parseLong(ecoInputText));
        }
    }

    @Override
    public void updateLang() {
        super.updateLang();
        this.getMenuElem(ELEM_BACK).setTextE(CFG.lang.get("Back"));
        this.getMenuElem(ELEM_NEXT).setTextE(CFG.lang.get("Next"));
        this.getMenuElem(ELEM_APPLY).setTextE(CFG.lang.get("Next"));
        this.getMenuElem(ELEM_CANCEL_EDIT).setTextE(CFG.lang.get("Cancel"));
    }

    @Override
    public void update() {
        super.update();
        if (iState == 0) {
            getMenuElem(ELEM_NEXT).setClickable(CFG.createScenarioAssignProvsCiv > 0);
        }
    }

    @Override
    public void draw(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean sliderMenuIsActive) {
        CFG.drawEditorTitle_Edge_LR(oSB, iTranslateX, getMenuPosY() + iTranslateY, getWidthM(), CFG.BUTTON_H + CFG.PADD * 2);
        
        if (CFG.createScenarioAssignProvsCiv > 0) {
            String drawTitle = CFG.core.getCiv(CFG.createScenarioAssignProvsCiv).getCivName();
            CFG.drawTextDefaultWithShadow(oSB, drawTitle, CFG.PADD + CFG.BUTTON_W + CFG.PADD * 2 + AoCGame.LEFT + iTranslateX, CFG.BUTTON_H / 2 - CFG.TEXT_HEIGHT_DEFAULT / 2 + CFG.PADD + getMenuPosY() + iTranslateY, Color.WHITE);
        }


        super.draw(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
    }

    @Override
    public final void actionEL(int iID) {
        switch (iID) {
            case ELEM_BACK: onBackPressed(); break;
            case ELEM_NEXT: if (CFG.createScenarioAssignProvsCiv > 0) setUIState(1); break;
            case ELEM_CANCEL_EDIT:
                if (CFG.createScenarioAssignProvsCiv > 0) CFG.core.disableDrawCivilizationRegions(CFG.createScenarioAssignProvsCiv);
                CFG.createScenarioAssignProvsCiv = 0;
                setUIState(0);
                RenderProvince.updateDrawProvinces();
                break;
            case ELEM_APPLY:
                applyValues();
                if (CFG.createScenarioAssignProvsCiv > 0) CFG.core.disableDrawCivilizationRegions(CFG.createScenarioAssignProvsCiv);
                CFG.createScenarioAssignProvsCiv = 0;
                setUIState(0);
                RenderProvince.updateDrawProvinces();
                break;
            case ELEM_POP_K: popMultiplier = K; break;
            case ELEM_POP_M: popMultiplier = M; break;
            case ELEM_POP_B: popMultiplier = B; break;
            case ELEM_ECO_K: ecoMultiplier = K; break;
            case ELEM_ECO_M: ecoMultiplier = M; break;
            case ELEM_ECO_B: ecoMultiplier = B; break;
        }
        super.actionEL(iID);
    }

    private long parseLong(String s) { try { return Long.parseLong(s); } catch (Exception e) { return 0L; } }

    private void applyValues() {
        int civID = CFG.createScenarioAssignProvsCiv;
        if (civID <= 0) return;
        try {
            Civilization civ = CFG.core.getCiv(civID);
            int numProvs = civ.getNumOfProvs();
            if (numProvs <= 0) return;
            long totalPop = parseLong(popInputText) * popMultiplier;
            long totalEco = parseLong(ecoInputText) * ecoMultiplier;
            civ.civGD.targetPopulation = totalPop;
            civ.civGD.targetEconomy = totalEco;
            float totalCivGrowthRate = 0.0f;
            for (int i = 0; i < numProvs; i++) totalCivGrowthRate += CFG.core.getProv(civ.getProvID(i)).getGrowthRate_Pop_WithFarm_WithTerrain();
            for (int i = 0; i < numProvs; i++) {
                int provID = civ.getProvID(i);
                float provinceGrowthRate = CFG.core.getProv(provID).getGrowthRate_Pop_WithFarm_WithTerrain();
                float ratio = totalCivGrowthRate > 0 ? provinceGrowthRate / totalCivGrowthRate : 1.0f / numProvs;
                CFG.core.getProv(provID).getPop().setPopulationOfCivID(civID, (int)Math.max(1, Math.min(totalPop * ratio, Integer.MAX_VALUE)));
                CFG.core.getProv(provID).setEco((int)Math.max(1, Math.min(totalEco * ratio, Integer.MAX_VALUE)));
            }
            RenderProvince.updateDrawProvinces();
            CFG.toastM.addM(civ.getCivName() + ": Updated!");
        } catch (Exception e) { CFG.exceptionStack(e); }
    }

    private String formatValue(long v) {
        if (v >= B) return String.format("%.2fB", (double) v / B);
        if (v >= M) return String.format("%.2fM", (double) v / M);
        if (v >= K) return String.format("%.2fK", (double) v / K);
        return String.valueOf(v);
    }

    @Override
    public void onBackPressed() {
        if (iState == 1) { 
            if (CFG.createScenarioAssignProvsCiv > 0) CFG.core.disableDrawCivilizationRegions(CFG.createScenarioAssignProvsCiv);
            CFG.createScenarioAssignProvsCiv = 0;
            setUIState(0); 
            RenderProvince.updateDrawProvinces();
            return; 
        }
        CFG.menus.setMenuID(View.eCREATE_SCENARIO_SETTINGS);
        if (CFG.createScenarioAssignProvsCiv > 0) CFG.core.disableDrawCivilizationRegions(CFG.createScenarioAssignProvsCiv);
        CFG.createScenarioAssignProvsCiv = 0;
        CFG.core.setActiveProvID(-1);
        RenderProvince.updateDrawProvinces();
    }
}
