package age.of.civilizations2.jakowski.lukasz.Menus.Build;

import age.of.civilizations2.jakowski.lukasz.Button.Build.Button_Build_Building;
import age.of.civilizations2.jakowski.lukasz.Button.Flag.Button_InGameAction;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.Button2.Text_Desc;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Colors;
import age.of.civilizations2.jakowski.lukasz.Core.Core;
import age.of.civilizations2.jakowski.lukasz.IMGManager;
import age.of.civilizations2.jakowski.lukasz.Images;
import age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.MEHover_2E;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Flag_Big;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Image;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Space;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Text;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Text_Big;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_v2;
import age.of.civilizations2.jakowski.lukasz.Menus.Messages.Diplomacy.Menu_InGame_Message_Alliance;
import age.of.civilizations2.jakowski.lukasz.Menus.Relations.Actions.Menu_InGameOfferAlliance;
import age.of.civilizations2.jakowski.lukasz.Renderer;
import age.of.civilizations2.jakowski.lukasz.SFXManager;
import age.of.civilizations2.jakowski.lukasz.Title.TitleM_TextSmall;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import java.util.ArrayList;

public class Menu_InGame_Build_AirDefense extends Menu {
    private int iProvinceID = -1;

    public final int getElementW2() {
        return this.getWidthM();
    }

    public Menu_InGame_Build_AirDefense(int nProvinceID) {
        ArrayList<MenuElemUI> menuElements = new ArrayList<MenuElemUI>();
        this.iProvinceID = nProvinceID;
        int tempWidth = CFG.CIV_INFO_MENU_WIDTH * 2;
        int tY = 0;

        int currentLvl = CFG.core.getProv(this.iProvinceID).provGD.iAirDefense;
        int maxLvl = BuildingsManager.getAirDefense_MaxLevel();
        boolean maxLevel = currentLvl >= maxLvl;
        int nextLvl = Math.min(currentLvl + 1, maxLvl);

        menuElements.add(new Button_Build_Building(maxLevel ? CFG.lang.get("MaximumLevel") + ": " : CFG.lang.get("Build") + " " + BuildingsManager.getAirDefense_Name(nextLvl) + ": ", CFG.core.getProv(this.iProvinceID).getName().length() > 0 ? CFG.core.getProv(this.iProvinceID).getName() : CFG.lang.get("Province"), Images.bSupply, maxLevel ? 0 : BuildingsManager.getAirDefense_BuildCost(nextLvl, this.iProvinceID), maxLevel ? 0 : BuildingsManager.getAirDefense_BuildMovementCost(nextLvl), 0, tY, CFG.BUTTON_W * 2){
            {
                if (maxLevel) {
                    this.sCost = "";
                    this.iCostWidth = 0;
                    this.sMovementCost = "";
                    this.iMovementCostWidth = 0;
                    this.sDate = CFG.lang.get("Level") + ": ";
                    CFG.setGlyphLayText(CFG.fontMain.get(this.fontID), this.sDate);
                    this.iDateWidth = (int)CFG.glyphLay.width;
                    this.sEconomy = currentLvl + " / " + maxLvl;
                    this.oColor = CFG.COLOR_TEXT_NUM_OF_PROVINCES;
                    CFG.setGlyphLayText(CFG.fontMain.get(this.fontID), this.sEconomy);
                    this.iEconomyWidth = (int)CFG.glyphLay.width;
                }
            }

            @Override
            public int getWidthE() {
                return Menu_InGame_Build_AirDefense.this.getElementW2();
            }

            @Override
            public boolean getIsClickable() {
                return !maxLevel && super.getIsClickable();
            }

            @Override
            public void buildElemHover() {
                ArrayList<MEHover_2E> nElements = new ArrayList<MEHover_2E>();
                ArrayList<ME_Hover_2Type> nData = new ArrayList<ME_Hover_2Type>();
                if (maxLevel) {
                    nData.add(new ME_Hover_2Type_Text(CFG.lang.get("MaximumLevel"), CFG.COLOR_HOVER_TITLE));
                    nElements.add(new MEHover_2E(nData));
                    nData.clear();
                    nData.add(new ME_Hover_2Type_Text(CFG.lang.get("Level") + ": "));
                    nData.add(new ME_Hover_2Type_Text(currentLvl + " / " + maxLvl, CFG.COLOR_TEXT_NUM_OF_PROVINCES));
                    nElements.add(new MEHover_2E(nData));
                    nData.clear();
                    nData.add(new ME_Hover_2Type_Text(CFG.lang.get("InterceptionChance") + ": "));
                    nData.add(new ME_Hover_2Type_Text("+" + (int)(BuildingsManager.getAirDefense_ProtectionChance(currentLvl) * 100.0f) + "%", CFG.COLOR_POSITIVE));
                    nElements.add(new MEHover_2E(nData));
                    nData.clear();
                    this.menuElemHover = new ME_Hover_v2(nElements);
                    return;
                }
                nData.add(new ME_Hover_2Type_Text(CFG.lang.get("InterceptionChance"), CFG.COLOR_HOVER_TITLE));
                nElements.add(new MEHover_2E(nData));
                nData.clear();
                nData.add(new ME_Hover_2Type_Text(CFG.lang.get("InterceptionChance") + ": "));
                nData.add(new ME_Hover_2Type_Text("+" + (int)(BuildingsManager.getAirDefense_ProtectionChance(currentLvl + 1) * 100.0f) + "%", CFG.COLOR_POSITIVE));
                nElements.add(new MEHover_2E(nData));
                nData.clear();
                this.menuElemHover = new ME_Hover_v2(nElements);
            }
        });

        ((MenuElemUI)menuElements.get(menuElements.size() - 1)).setMin((int)(BuildingsManager.getAirDefense_TechLevel(nextLvl) * 100.0f));

        menuElements.add(new Text_Desc(CFG.lang.get("AirDefenseBDesc"), CFG.PADD, tY += ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD, tempWidth - CFG.PADD * 2){
            @Override
            protected Color getColor(boolean isActive) {
                return Colors.getColorButtonHover2(isActive, this.getIsHovered());
            }

            @Override
            public int getWidthE() {
                return Menu_InGame_Build_AirDefense.this.getElementW2() - CFG.PADD * 2;
            }
        });

        tY += ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE();

        menuElements.add(new Button_InGameAction(CFG.lang.get("Cancel"), -1, 2 + CFG.PADD, tY += CFG.PADD, CFG.BUTTON_W, true){
            @Override
            public int getWidthE() {
                return Menu_InGame_Build_AirDefense.this.getElementW() - CFG.PADD - CFG.PADD / 2;
            }
        });

        menuElements.add(new Button_InGameAction(CFG.lang.get("Construct"), -1, 2, tY, CFG.BUTTON_W, true){
            @Override
            public int getPosXE() {
                return Menu_InGame_Build_AirDefense.this.getElementW() + CFG.PADD / 2;
            }

            @Override
            public int getWidthE() {
                return Menu_InGame_Build_AirDefense.this.getElementW() - CFG.PADD - CFG.PADD / 2;
            }

            @Override
            public void buildElemHover() {
                this.menuElemHover = Menu_InGame_Build_AirDefense.getHoverAirDefense(Menu_InGame_Build_AirDefense.this.iProvinceID);
            }

            @Override
            public boolean getIsClickable() {
                int nProvinceID = Menu_InGame_Build_AirDefense.this.iProvinceID;
                int nLvl = CFG.core.getProv(nProvinceID).provGD.iAirDefense + 1;
                return CFG.core.getProv(nProvinceID).provGD.iAirDefense < BuildingsManager.getAirDefense_MaxLevel() && CFG.core.getCiv(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId()).getMovemPoints() >= BuildingsManager.getAirDefense_BuildMovementCost(nLvl) && CFG.core.getCiv(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId()).getGold() >= (long)BuildingsManager.getAirDefense_BuildCost(nLvl, nProvinceID) && CFG.core.getCiv(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId()).getTechLevel() >= BuildingsManager.getAirDefense_TechLevel(nLvl);
            }

            @Override
            public int getSFXElem() {
                return SFXManager.SFX_BUILD;
            }
        });

        int tempMenuPosY = IMGManager.getIMG(Images.topBar).getHeight() + CFG.PADD * 2 + CFG.BUTTON_H * 3 / 4;
        this.initMenu(new TitleM_TextSmall(BuildingsManager.getAirDefense_Name(nextLvl), CFG.BUTTON_H * 3 / 4, true, true){
            @Override
            public void drawT(SpriteBatch oSB, int iTranslateX, int nPosX, int nPosY, int nWidth, boolean sliderMenuIsActive) {
                IMGManager.getIMG(Images.dialog_title).draw2O(oSB, nPosX - 2 - Core.PADDING + iTranslateX, nPosY - this.getHeightT() - IMGManager.getIMG(Images.dialog_title).getHeight() - Core.PADDING, nWidth + Core.PADDING * 2 + 4 - IMGManager.getIMG(Images.dialog_title).getWidth(), this.getHeightT() + Core.PADDING);
                IMGManager.getIMG(Images.dialog_title).draw2O(oSB, nPosX + nWidth + Core.PADDING + 2 - IMGManager.getIMG(Images.dialog_title).getWidth() + iTranslateX, nPosY - this.getHeightT() - Core.PADDING - IMGManager.getIMG(Images.dialog_title).getHeight(), IMGManager.getIMG(Images.dialog_title).getWidth(), this.getHeightT() + Core.PADDING, true, false);
                oSB.setColor(new Color(0.27450982f, 0.27450982f, 0.27450982f, 0.165f));
                IMGManager.getIMG(Images.line32Off1).drawO(oSB, nPosX + iTranslateX, nPosY - this.getHeightT() + 2 - IMGManager.getIMG(Images.line32Off1).getHeight(), nWidth, this.getHeightT() - 2, false, true);
                oSB.setColor(new Color(0.27450982f, 0.27450982f, 0.27450982f, 0.375f));
                IMGManager.getIMG(Images.gradient).drawO(oSB, nPosX + iTranslateX, nPosY - this.getHeightT() * 2 / 3 - IMGManager.getIMG(Images.gradient).getHeight(), nWidth, this.getHeightT() * 2 / 3, false, true);
                oSB.setColor(new Color(0.0f, 0.0f, 0.0f, 0.65f));
                IMGManager.getIMG(Images.gradient).drawO(oSB, nPosX + iTranslateX, nPosY - CFG.PADD - IMGManager.getIMG(Images.gradient).getHeight(), nWidth, CFG.PADD, false, true);
                oSB.setColor(CFG.COLOR_NEW_GAME_EDGE_LINE);
                IMGManager.getIMG(Images.pix255).drawO(oSB, nPosX + iTranslateX, nPosY - 1 - IMGManager.getIMG(Images.pix255).getHeight(), nWidth, 1);
                oSB.setColor(new Color(0.0f, 0.0f, 0.0f, 0.55f));
                IMGManager.getIMG(Images.line32Off1).drawO(oSB, nPosX + iTranslateX, nPosY - 2 - IMGManager.getIMG(Images.line32Off1).getHeight(), nWidth, 1);
                oSB.setColor(new Color(0.0f, 0.0f, 0.0f, 0.8f));
                IMGManager.getIMG(Images.line32Off1).drawO(oSB, nPosX + iTranslateX, nPosY - 1 - IMGManager.getIMG(Images.line32Off1).getHeight(), nWidth, 1);
                oSB.setColor(new Color(CFG.COLOR_FLAG_FRAME.r, CFG.COLOR_FLAG_FRAME.g, CFG.COLOR_FLAG_FRAME.b, 0.45f));
                IMGManager.getIMG(Images.sliderGradient).drawO(oSB, nPosX + iTranslateX, nPosY - 1 - IMGManager.getIMG(Images.sliderGradient).getHeight(), nWidth / 2, 1);
                IMGManager.getIMG(Images.sliderGradient).drawO(oSB, nPosX + nWidth - nWidth / 2 + iTranslateX, nPosY - 1 - IMGManager.getIMG(Images.sliderGradient).getHeight(), nWidth / 2, 1, true, false);
                oSB.setColor(Color.WHITE);
                Core.drawFlagRect(oSB, Menu_InGame_Build_AirDefense.this.getPosX() + CFG.PADD * 2 + iTranslateX, Menu_InGame_Build_AirDefense.this.getPosY() - this.getHeightT() / 2 - IMGManager.getIMG(Images.flagRect2).getHeight() / 2, CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId());
                int imgID = Images.bSupply;
                IMGManager.getIMG(imgID).drawO(oSB, nPosX + (nWidth - (this.getTextWidth() + IMGManager.getIMG(imgID).getWidth() + CFG.PADD)) / 2 + iTranslateX, Menu_InGame_Build_AirDefense.this.getPosY() - this.getHeightT() / 2 - IMGManager.getIMG(imgID).getHeight() / 2);
                Renderer.drawText(oSB, CFG.FONT_BOLD_SMALL, this.getText(), nPosX + (nWidth - (this.getTextWidth() + IMGManager.getIMG(imgID).getWidth() + CFG.PADD)) / 2 + IMGManager.getIMG(imgID).getWidth() + CFG.PADD + iTranslateX, 2 + nPosY - this.getHeightT() + (this.getHeightT() - this.getTextHeight()) / 2, Color.WHITE);
            }
        }, CFG.GAMEWIDTH / 2 - tempWidth / 2, tempMenuPosY, tempWidth, ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getPosY() + ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD + tempMenuPosY > CFG.GAMEHEIGHT - CFG.BUTTON_H - CFG.PADD * 2 ? Math.max(CFG.GAMEHEIGHT - CFG.BUTTON_H - CFG.PADD * 2 - tempMenuPosY, (CFG.TEXT_HEIGHT_DEFAULT + CFG.PADD * 2) * 6) : ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getPosY() + ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD, menuElements, true, true);
        Menu_InGameOfferAlliance.lTime = System.currentTimeMillis();
    }

    @Override
    public void updateLang() {
    }

    @Override
    public void draw(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean sliderMenuIsActive) {
        if (Menu_InGameOfferAlliance.lTime + (long)Menu_InGame_Message_Alliance.ANIMATION_TIME >= System.currentTimeMillis()) {
            Rectangle clipBounds = new Rectangle(this.getPosX() - 2 - Core.PADDING, CFG.GAMEHEIGHT - this.getPosY(), this.getWidthM() + 4 + Core.PADDING * 2, -((int)((float)(this.getHeightM() + CFG.PADD) * ((float)(System.currentTimeMillis() - Menu_InGameOfferAlliance.lTime) / (float)Menu_InGame_Message_Alliance.ANIMATION_TIME))));
            oSB.flush();
            ScissorStack.pushScissors(clipBounds);
            oSB.setColor(Color.WHITE);
            IMGManager.getIMG(Images.gameTopEdge).draw2O(oSB, this.getPosX() - 2 - Core.PADDING + iTranslateX, this.getPosY() - IMGManager.getIMG(Images.gameTopEdge).getHeight() + iTranslateY, this.getWidthM() + Core.PADDING * 2 - IMGManager.getIMG(Images.gameTopEdge).getWidth() + 4, this.getHeightM() + CFG.PADD + Core.PADDING, false, true);
            IMGManager.getIMG(Images.gameTopEdge).draw2O(oSB, this.getPosX() + 2 + Core.PADDING + this.getWidthM() - IMGManager.getIMG(Images.gameTopEdge).getWidth() + iTranslateX, this.getPosY() - IMGManager.getIMG(Images.gameTopEdge).getHeight() + iTranslateY, IMGManager.getIMG(Images.gameTopEdge).getWidth(), this.getHeightM() + CFG.PADD + Core.PADDING, true, true);
            oSB.setColor(new Color(0.0f, 0.0f, 0.0f, 0.45f));
            IMGManager.getIMG(Images.gradient).drawO(oSB, this.getPosX() + 2 + iTranslateX, this.getPosY() - IMGManager.getIMG(Images.gradient).getHeight() + iTranslateY, this.getWidthM() - 4, this.getHeightM() / 4);
            IMGManager.getIMG(Images.pix255).drawO(oSB, this.getPosX() + 2 + iTranslateX, this.getPosY() - IMGManager.getIMG(Images.pix255).getHeight() + iTranslateY, this.getWidthM() - 4, 1);
            oSB.setColor(Color.WHITE);
            this.drawMenuM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
            oSB.setColor(Color.WHITE);
            CFG.setRenderO(true);
            this.endClipM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
        } else {
            oSB.setColor(Color.WHITE);
            IMGManager.getIMG(Images.gameTopEdge).draw2O(oSB, this.getPosX() - 2 - Core.PADDING + iTranslateX, this.getPosY() - IMGManager.getIMG(Images.gameTopEdge).getHeight() + iTranslateY, this.getWidthM() + Core.PADDING * 2 - IMGManager.getIMG(Images.gameTopEdge).getWidth() + 4, this.getHeightM() + CFG.PADD + Core.PADDING, false, true);
            IMGManager.getIMG(Images.gameTopEdge).draw2O(oSB, this.getPosX() + 2 + Core.PADDING + this.getWidthM() - IMGManager.getIMG(Images.gameTopEdge).getWidth() + iTranslateX, this.getPosY() - IMGManager.getIMG(Images.gameTopEdge).getHeight() + iTranslateY, IMGManager.getIMG(Images.gameTopEdge).getWidth(), this.getHeightM() + CFG.PADD + Core.PADDING, true, true);
            oSB.setColor(new Color(0.0f, 0.0f, 0.0f, 0.45f));
            IMGManager.getIMG(Images.gradient).drawO(oSB, this.getPosX() + 2 + iTranslateX, this.getPosY() - IMGManager.getIMG(Images.gradient).getHeight() + iTranslateY, this.getWidthM() - 4, this.getHeightM() / 4);
            IMGManager.getIMG(Images.pix255).drawO(oSB, this.getPosX() + 2 + iTranslateX, this.getPosY() - IMGManager.getIMG(Images.pix255).getHeight() + iTranslateY, this.getWidthM() - 4, 1);
            oSB.setColor(Color.WHITE);
            this.beginClipM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
            this.drawMenuM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
            oSB.setColor(Color.WHITE);
            this.endClipM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
        }
    }

    @Override
    public void drawScrollPos(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean sliderMenuIsActive) {
        if (sliderMenuIsActive) {
            super.drawScrollPos(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
        }
    }

    @Override
    public final void actionEL(int iID) {
        if (iID == this.getMenuElemsSize() - 1) {
            if (BuildingsManager.constructAirDefense(this.iProvinceID, CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId())) {
                CFG.toastM.addM(CFG.lang.get("Ok") + "!", CFG.COLOR_POSITIVE);
                CFG.toastM.setTimeInView(3500);
                CFG.gameAction.updateInGame_ProvinceInfo();
                if (CFG.menus.getInGame_ProvincemMore_Visible()) {
                    CFG.menus.setVisible_InGame_ProvinceMore(true, true);
                }
            }
            CFG.menus.updateInGameTopAll(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId());
            this.setVisibleM(false);
            return;
        }
        if (iID == this.getMenuElemsSize() - 2) {
            this.setVisibleM(false);
            return;
        }
        CFG.core.setActiveProvID(this.iProvinceID);
        CFG.map.getMpC().centerToProvID(CFG.core.getActiveProvID());
    }

    public final int getW() {
        return this.getWidthM() - 4;
    }

    public final int getElementW() {
        return this.getW() / 2;
    }

    @Override
    public void setVisibleM(boolean visible) {
        super.setVisibleM(visible);
        if (!visible) {
            for (int i = 0; i < this.getMenuElemsSize(); ++i) {
                this.getMenuElem(i).setVisibleE(false);
            }
        }
    }

    public static ME_Hover_v2 getHoverAirDefense(int provinceID) {
        ArrayList<MEHover_2E> nElements = new ArrayList<MEHover_2E>();
        ArrayList<ME_Hover_2Type> nData = new ArrayList<ME_Hover_2Type>();
        int currentLvl = CFG.core.getProv(provinceID).provGD.iAirDefense;
        int maxLvl = BuildingsManager.getAirDefense_MaxLevel();
        boolean maxLevel = currentLvl >= maxLvl;
        int nextLvl = Math.min(currentLvl + 1, maxLvl);
        int nCivID = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
        nData.add(new ME_Hover_2Type_Text_Big((maxLevel ? CFG.lang.get("MaximumLevel") : CFG.lang.get("Build") + " " + BuildingsManager.getAirDefense_Name(nextLvl)) + ": ", CFG.COLOR_TEXT_NUM_OF_PROVINCES));
        nData.add(new ME_Hover_2Type_Text_Big(CFG.core.getProv(provinceID).getName().length() > 0 ? CFG.core.getProv(provinceID).getName() : CFG.lang.get("Province")));
        nData.add(new ME_Hover_2Type_Flag_Big(CFG.core.getProv(provinceID).getCivId(), CFG.PADD, 0));
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        if (maxLevel) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("Level") + ": "));
            nData.add(new ME_Hover_2Type_Text(currentLvl + " / " + maxLvl, CFG.COLOR_TEXT_NUM_OF_PROVINCES));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("InterceptionChance") + ": "));
            nData.add(new ME_Hover_2Type_Text("+" + (int)(BuildingsManager.getAirDefense_ProtectionChance(currentLvl) * 100.0f) + "%", CFG.COLOR_POSITIVE));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
            return new ME_Hover_v2(nElements);
        }
        nData.add(new ME_Hover_2Type_Text(" - "));
        nData.add(new ME_Hover_2Type_Text(CFG.lang.get("InterceptionChance") + ": "));
        nData.add(new ME_Hover_2Type_Text("+" + (int)(BuildingsManager.getAirDefense_ProtectionChance(nextLvl) * 100.0f) + "%", CFG.COLOR_POSITIVE));
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        nData.add(new ME_Hover_2Type_Space());
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        nData.add(new ME_Hover_2Type_Text(CFG.lang.get("Cost") + ": "));
        nData.add(new ME_Hover_2Type_Text("" + BuildingsManager.getAirDefense_BuildCost(nextLvl, provinceID), CFG.core.getCiv(nCivID).getGold() >= (long)BuildingsManager.getAirDefense_BuildCost(nextLvl, provinceID) ? CFG.COLOR_GOLD : CFG.COLOR_NEGATIVE_2));
        nData.add(new ME_Hover_2Type_Image(Images.topGold(), CFG.PADD, 0));
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        nData.add(new ME_Hover_2Type_Text(CFG.lang.get("MovementPoints") + ": "));
        nData.add(new ME_Hover_2Type_Text("" + (float)BuildingsManager.getAirDefense_BuildMovementCost(nextLvl) / 10.0f, CFG.core.getCiv(nCivID).getMovemPoints() >= BuildingsManager.getAirDefense_BuildMovementCost(nextLvl) ? CFG.COLOR_MOVEMENT : CFG.COLOR_NEGATIVE_2));
        nData.add(new ME_Hover_2Type_Image(Images.topMovementPoints, CFG.PADD, 0));
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        nData.add(new ME_Hover_2Type_Text(CFG.lang.get("ConstructionWillTakeXurns", BuildingsManager.getAirDefense_Construction(nextLvl))));
        nData.add(new ME_Hover_2Type_Image(Images.time, CFG.PADD, 0));
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        nData.add(new ME_Hover_2Type_Text(CFG.lang.get("RequiredTechnologyLevel") + ": "));
        nData.add(new ME_Hover_2Type_Text("" + (float)((int)(BuildingsManager.getAirDefense_TechLevel(nextLvl) * 100.0f)) / 100.0f, CFG.core.getCiv(nCivID).getTechLevel() >= BuildingsManager.getAirDefense_TechLevel(nextLvl) ? CFG.COLOR_TECHNOLOGY : CFG.COLOR_NEGATIVE_2));
        nData.add(new ME_Hover_2Type_Image(Images.technology, CFG.PADD, 0));
        nData.add(new ME_Hover_2Type_Image(CFG.core.getCiv(nCivID).getTechLevel() >= BuildingsManager.getAirDefense_TechLevel(nextLvl) ? Images.iconTrue : Images.iconFalse, CFG.PADD, 0));
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        return new ME_Hover_v2(nElements);
    }
}
