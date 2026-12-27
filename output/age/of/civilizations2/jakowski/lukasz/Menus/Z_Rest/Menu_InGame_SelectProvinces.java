
package age.of.civilizations2.jakowski.lukasz.Menus.Z_Rest;

import age.of.civilizations2.jakowski.lukasz.Button.Button_CivName;
import age.of.civilizations2.jakowski.lukasz.Button.Game.Button_Game;
import age.of.civilizations2.jakowski.lukasz.Button.Game.Button_Game_Checkbox;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Civilization;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.Render;
import age.of.civilizations2.jakowski.lukasz.RenderProvince;
import age.of.civilizations2.jakowski.lukasz.View;
import age.of.civilizations2.jakowski.lukasz.Z_Other.DialogType;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

public class Menu_InGame_SelectProvinces
extends Menu {
    public static TypeOfAction typeOfAction = TypeOfAction.TRADE_LEFT;

    public Menu_InGame_SelectProvinces() {
        ArrayList<MenuElemUI> menuElements = new ArrayList<MenuElemUI>();
        menuElements.add(new Button_Game(null, -1, CFG.PADD, CFG.GAMEHEIGHT - CFG.BUTTON_H - CFG.PADD, true){

            @Override
            public Color getColorE(boolean isActive) {
                return isActive ? CFG.COLOR_BUTTON_GAME_TEXT_IMPORTANT_ACTIVE : (this.getIsClickable() ? (this.getIsHovered() ? CFG.COLOR_BUTTON_GAME_TEXT_IMPORTANT_HOVER : CFG.COLOR_BUTTON_GAME_TEXT_IMPORTANT) : CFG.COLOR_BUTTON_GAME_TEXT_NOT_CLICKABLE);
            }
        });
        menuElements.add(new Button_Game_Checkbox(null, -1, CFG.PADD, CFG.PADD, CFG.BUTTON_W * 2, true, false){

            @Override
            public boolean getCheckboxSt() {
                return CFG.brushMode;
            }
        });
        menuElements.add(new Button_Game_Checkbox(null, -1, CFG.BUTTON_W * 2 + CFG.PADD * 2, CFG.PADD, CFG.BUTTON_W, true, true){

            @Override
            public boolean getCheckboxSt() {
                return CFG.selectMode;
            }
        });
        menuElements.add(new Button_Game(null, -1, CFG.BUTTON_W * 3 + CFG.PADD * 3, CFG.PADD, CFG.BUTTON_W, false){

            @Override
            public boolean getIsClickable() {
                return CFG.core.getProvSelected().getProvSize() > 0;
            }
        });
        menuElements.add(new Button_Game(null, -1, CFG.BUTTON_W * 3 + CFG.PADD * 3, CFG.PADD, CFG.BUTTON_W, false){

            @Override
            public boolean getIsClickable() {
                return CFG.core.getProvSelected().getProvSize() > 0;
            }
        });
        menuElements.add(new Button_Game_Checkbox(null, -1, CFG.BUTTON_W * 2 + CFG.PADD * 2, CFG.PADD, CFG.BUTTON_W, true, true){

            @Override
            public boolean getCheckboxSt() {
                return CFG.VIEW_SHOW_VALUES;
            }
        });
        menuElements.add(new Button_CivName(CFG.MANAGE_DIPLOMACY_CUSTOMIZE_ALLIANCE_ID, 0, CFG.GAMEHEIGHT - CFG.BUTTON_H - CFG.PADD * 3 - Math.max(CFG.TEXT_HEIGHT_DEFAULT + CFG.PADD * 4, CFG.CIV_FLAG_HEIGHT + CFG.PADD * 2), CFG.CIV_INFO_MENU_WIDTH * 3 / 4, Math.max(CFG.TEXT_HEIGHT_DEFAULT + CFG.PADD * 4, CFG.CIV_FLAG_HEIGHT + CFG.PADD * 2), true));
        this.initMenu(null, 0, 0, CFG.GAMEWIDTH, CFG.GAMEHEIGHT, menuElements);
        this.updateLang();
    }

    @Override
    public void updateLang() {
        this.getMenuElem(0).setTextE(CFG.lang.get("Save"));
        this.getMenuElem(1).setTextE(CFG.lang.get("Brush"));
        this.getMenuElem(2).setTextE(CFG.lang.get("Select"));
        this.getMenuElem(3).setTextE(CFG.lang.get("DeselectAll"));
        this.getMenuElem(4).setTextE(CFG.lang.get("Undo"));
        this.getMenuElem(5).setTextE(CFG.lang.get("Map"));
        this.updateButtonWidth(4, CFG.PADD, CFG.BUTTON_W * 2);
        for (int i = 2; i < 6; ++i) {
            this.updateButtonWidth(i, CFG.PADD, CFG.BUTTON_W);
        }
        this.updateButtonWidth(0, CFG.PADD, CFG.BUTTON_W * 2);
        int tempX = CFG.GAMEWIDTH - this.getMenuElem(2).getWidthE() - CFG.PADD;
        this.getMenuElem(2).setPosX(tempX);
        tempX = tempX - this.getMenuElem(1).getWidthE() - CFG.PADD;
        this.getMenuElem(1).setPosX(tempX);
        tempX = tempX - this.getMenuElem(3).getWidthE() - CFG.PADD;
        this.getMenuElem(3).setPosX(tempX);
        tempX = tempX - this.getMenuElem(4).getWidthE() - CFG.PADD;
        this.getMenuElem(4).setPosX(tempX);
        tempX = tempX - this.getMenuElem(5).getWidthE() - CFG.PADD;
        this.getMenuElem(5).setPosX(tempX);
    }

    @Override
    public void draw(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean sliderMenuIsActive) {
        CFG.drawEditorButtons_Top_Edge_R_Reflected(oSB, this.getMenuElem(5).getPosXE() - CFG.PADD + iTranslateX, this.getMenuPosY() + iTranslateY, CFG.GAMEWIDTH - (this.getMenuElem(5).getPosXE() - CFG.PADD), CFG.BUTTON_H + CFG.PADD * 2);
        CFG.drawEditorButtons_Bot_Edge_R(oSB, this.getMenuElem(0).getPosXE() - CFG.PADD + iTranslateX, this.getMenuPosY() + this.getMenuElem(0).getPosY() - CFG.PADD + iTranslateY, this.getMenuElem(0).getPosXE() + this.getMenuElem(0).getWidthE() + CFG.PADD, this.getMenuElem(0).getHeightE() + CFG.PADD * 2);
        super.draw(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
    }

    @Override
    public final void actionEL(int iID) {
        switch (iID) {
            case 0: {
                this.onBackPressed();
                return;
            }
            case 1: {
                CFG.brushMode = !CFG.brushMode;
                this.updateSelectProvinceModeButtons();
                break;
            }
            case 2: {
                CFG.selectMode = !CFG.selectMode;
                this.updateSelectProvinceModeButtons();
                break;
            }
            case 3: {
                CFG.setDialogType(DialogType.DESELET_ALL_SELECTED_PROVINCES);
                this.updateSelectProvinceModeButtons();
                break;
            }
            case 4: {
                CFG.core.getProvSelected().popProvince();
                if (CFG.core.getProvSelected().getProvSize() != 0) break;
                CFG.selectMode = true;
                CFG.brushMode = false;
                this.updateSelectProvinceModeButtons();
                break;
            }
            case 5: {
                CFG.VIEW_SHOW_VALUES = !CFG.VIEW_SHOW_VALUES;
            }
        }
    }

    private final void updateSelectProvinceModeButtons() {
        this.getMenuElem(1).setCheckboxSt(CFG.brushMode);
        this.getMenuElem(2).setCheckboxSt(CFG.selectMode);
    }

    public static void openForCiv(TypeOfAction action, int civID, List<Integer> selectedProvinces) {
        CFG.MANAGE_DIPLOMACY_CUSTOMIZE_ALLIANCE_ID = civID;
        CFG.core.getPlayer((int)CFG.PLAYER_TURN_ID).iACTIVE_VIEW_MODE = CFG.mapModesManager.getActiveMapModeID();
        CFG.mapModesManager.disableAllViews();
        CFG.core.setActiveProvID(-1);
        typeOfAction = action;
        CFG.VIEW_SHOW_VALUES = false;
        CFG.selectMode = true;
        CFG.brushMode = false;
        CFG.core.getProvSelected().clearSelectedProvinces();
        if (selectedProvinces != null) {
            for (int i = 0; i < selectedProvinces.size(); ++i) {
                CFG.core.getProvSelected().addProv(selectedProvinces.get(i));
            }
        }
        CFG.menus.setMenuID(View.eINGAME_SELECT_PROVINCES);
        Render.updateRenderer();
        RenderProvince.updateDrawProvinces();
    }

    @Override
    public void onBackPressed() {
        CFG.brushMode = false;
        CFG.menus.setMenuID(View.eINGAME);
        RenderProvince.updateDrawProvinces();
        if (isWarSelectionType(typeOfAction)) {
            applyWarSelection();
            CFG.menus.rebuildInGame_TradeRequest_Just();
        } else if (typeOfAction == TypeOfAction.TRADE_LEFT) {
            CFG.tradeRequest.listLEFT.lProvinces.clear();
            for (int i = 0; i < CFG.core.getProvSelected().getProvSize(); ++i) {
                CFG.tradeRequest.listLEFT.lProvinces.add(CFG.core.getProvSelected().getProv(i));
            }
            CFG.menus.rebuildInGame_TradeRequest_Just();
        } else if (typeOfAction == TypeOfAction.TRADE_RIGHT) {
            CFG.tradeRequest.listRight.lProvinces.clear();
            for (int i = 0; i < CFG.core.getProvSelected().getProvSize(); ++i) {
                CFG.tradeRequest.listRight.lProvinces.add(CFG.core.getProvSelected().getProv(i));
            }
            CFG.menus.rebuildInGame_TradeRequest_Just();
        } else if (typeOfAction == TypeOfAction.ULTIMATUM) {
            CFG.ultimatum.demandProvinces.clear();
            for (int i = 0; i < CFG.core.getProvSelected().getProvSize(); ++i) {
                CFG.ultimatum.demandProvinces.add(CFG.core.getProvSelected().getProv(i));
            }
        }
        CFG.mapModesManager.setActiveMapModeID(CFG.core.getPlayer((int)CFG.PLAYER_TURN_ID).iACTIVE_VIEW_MODE);
    }

    /** War/prepare-war selections may target many countries via the area brush. */
    public static boolean isWarSelectionType(TypeOfAction t) {
        return t == TypeOfAction.TRADE_LEFT_DECLAREWAR || t == TypeOfAction.TRADE_RIGHT_DECLAREWAR
                || t == TypeOfAction.TRADE_LEFT_PREPAREFORWAR || t == TypeOfAction.TRADE_RIGHT_PREPAREFORWAR;
    }

    public static boolean isLeftWarSelection(TypeOfAction t) {
        return t == TypeOfAction.TRADE_LEFT_DECLAREWAR || t == TypeOfAction.TRADE_LEFT_PREPAREFORWAR;
    }

    public static boolean isPrepareWarSelection(TypeOfAction t) {
        return t == TypeOfAction.TRADE_LEFT_PREPAREFORWAR || t == TypeOfAction.TRADE_RIGHT_PREPAREFORWAR;
    }

    /** Adds a province to the selection. In war/prepare-war mode the whole owner
     *  country is added as well, so hovering over any part of a country selects it. */
    public static void addProvinceToWarSelection(int provinceID) {
        if (!CFG.core.getProvSelected().addProv(provinceID)) {
            return;
        }
        if (!isWarSelectionType(typeOfAction)) {
            return;
        }
        int owner = CFG.core.getProv(provinceID).getCivId();
        if (owner <= 0 || owner == CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId()) {
            return;
        }
        Civilization civ = CFG.core.getCiv(owner);
        for (int i = 0; i < civ.getNumOfProvs(); ++i) {
            int pid = civ.getProvID(i);
            if (CFG.FOG_OF_WAR == 2 && !CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getMetProv(pid)) continue;
            CFG.core.getProvSelected().addProv(pid);
        }
    }

    /** Applies the brushed provinces to the trade-request war/prepare target lists. */
    public static void applyWarSelection() {        if (CFG.tradeRequest == null) return;
        List<Integer> targets;
        if (isLeftWarSelection(typeOfAction)) {
            targets = isPrepareWarSelection(typeOfAction) ? CFG.tradeRequest.listLEFT.lPrepareForWarCivID : CFG.tradeRequest.listLEFT.lDeclareWarOnCivID;
        } else {
            targets = isPrepareWarSelection(typeOfAction) ? CFG.tradeRequest.listRight.lPrepareForWarCivID : CFG.tradeRequest.listRight.lDeclareWarOnCivID;
        }
        targets.clear();
        for (int i = 0; i < CFG.core.getProvSelected().getProvSize(); ++i) {
            int pid = CFG.core.getProvSelected().getProv(i);
            if (pid < 0 || pid >= CFG.core.getProvinSize()) continue;
            int owner = CFG.core.getProv(pid).getCivId();
            if (owner <= 0) owner = CFG.core.getProv(pid).getTrueOwnerOfProv();
            if (owner <= 0 || owner == CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId() || targets.contains(owner)) continue;
            targets.add(owner);
        }
        if (isPrepareWarSelection(typeOfAction)) {
            if (isLeftWarSelection(typeOfAction)) {
                CFG.tradeRequest.listLEFT.iPrepareForWarTurns = age.of.civilizations2.jakowski.lukasz.TradeRequest_List.DEFAULT_PREPARE_FOR_WAR_TURNS;
            } else {
                CFG.tradeRequest.listRight.iPrepareForWarTurns = age.of.civilizations2.jakowski.lukasz.TradeRequest_List.DEFAULT_PREPARE_FOR_WAR_TURNS;
            }
        }
    }

    public enum TypeOfAction {
        TRADE_LEFT,
        TRADE_RIGHT,
        TRADE_LEFT_DECLAREWAR,
        TRADE_RIGHT_DECLAREWAR,
        TRADE_LEFT_COALITION,
        TRADE_RIGHT_COALITION,
        TRADE_LEFT_PREPAREFORWAR,
        TRADE_RIGHT_PREPAREFORWAR,
        TRADE_LEFT_SANCTION,
        TRADE_RIGHT_SANCTION,
        TRADE_LEFT_ALLIANCE,
        TRADE_RIGHT_ALLIANCE,
        TRADE_LEFT_UNION,
        TRADE_RIGHT_UNION,
        ULTIMATUM;

    }
}

