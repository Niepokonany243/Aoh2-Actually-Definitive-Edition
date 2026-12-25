
package age.of.civilizations2.jakowski.lukasz.Menus.Relations.Actions;

import age.of.civilizations2.jakowski.lukasz.Button.Button_Likelihood;
import age.of.civilizations2.jakowski.lukasz.Button.Diplomacy.Button_Diplomacy_OfferAlliance;
import age.of.civilizations2.jakowski.lukasz.Button.Flag.Button_Flag_JustFrame;
import age.of.civilizations2.jakowski.lukasz.Button.Flag.Button_InGameAction;
import age.of.civilizations2.jakowski.lukasz.Button.GameN.ButtonN_Civs;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.Button2.Text_Desc;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Colors;
import age.of.civilizations2.jakowski.lukasz.Core.Core;
import age.of.civilizations2.jakowski.lukasz.GameManager;
import age.of.civilizations2.jakowski.lukasz.GameValues.GameValues;
import age.of.civilizations2.jakowski.lukasz.IMGManager;
import age.of.civilizations2.jakowski.lukasz.Images;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.MEHover_2E;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Flag_Big;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Image;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Image_Big;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Space;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Text;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Text_Big;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_v2;
import age.of.civilizations2.jakowski.lukasz.Menus.Messages.Diplomacy.Menu_InGame_Message_Alliance;
import age.of.civilizations2.jakowski.lukasz.Renderer;
import age.of.civilizations2.jakowski.lukasz.SFXManager;
import age.of.civilizations2.jakowski.lukasz.Title.TitleM;
import age.of.civilizations2.jakowski.lukasz.Title.TitleM_TextSmall;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import java.util.ArrayList;

public class Menu_InGameOfferAlliance
extends Menu {
    public static long lTime = 0L;
    private int iOnCivID = -1;

    public Menu_InGameOfferAlliance() {
        ArrayList<MenuElemUI> menuElements = new ArrayList<MenuElemUI>();
        int tempWidth = CFG.CIV_INFO_MENU_WIDTH * 2;
        int tY = 0;
        menuElements.add(new Button_Flag_JustFrame(CFG.PADD, tY, true));
        tY += ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE();
        int tempMenuPosY = IMGManager.getIMG(Images.topBar).getHeight() + CFG.PADD * 2 + CFG.BUTTON_H * 3 / 5;
        this.initMenu(new TitleM(CFG.lang.get("OfferAlliance"), CFG.BUTTON_H * 3 / 5, true, true), CFG.GAMEWIDTH / 2 - tempWidth / 2, tempMenuPosY, tempWidth, ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getPosY() + ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD + tempMenuPosY > CFG.GAMEHEIGHT - CFG.BUTTON_H - CFG.PADD * 2 ? Math.max(CFG.GAMEHEIGHT - CFG.BUTTON_H - CFG.PADD * 2 - tempMenuPosY, (CFG.TEXT_HEIGHT_DEFAULT + CFG.PADD * 2) * 6) : ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getPosY() + ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD, menuElements, false, true);
        this.updateLang();
    }

    public Menu_InGameOfferAlliance(int onCivID) {
        ArrayList<MenuElemUI> menuElements = new ArrayList<MenuElemUI>();
        this.iOnCivID = onCivID;
        int tempWidth = CFG.CIV_INFO_MENU_WIDTH * 2;
        int tY = 0;
        menuElements.add(new ButtonN_Civs(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId(), this.iOnCivID, 0, tY, tempWidth){

            @Override
            public int getWidthE() {
                return Menu_InGameOfferAlliance.this.getElementW() * 2;
            }
        });
        ((MenuElemUI)menuElements.get(menuElements.size() - 1)).setCurr(1);
        menuElements.add(new Button_Diplomacy_OfferAlliance((CFG.core.getCiv(this.iOnCivID).getAlliance() > 0 ? CFG.lang.get("JoinAlliance") : CFG.lang.get("CreateAlliance")) + ": ", CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId(), this.iOnCivID, 0, tY += ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE(), CFG.BUTTON_W * 2){

            @Override
            public int getWidthE() {
                return Menu_InGameOfferAlliance.this.getElementW() * 2;
            }
        });
        menuElements.add(new Button_Likelihood(GameManager.getLikelihoodScore(GameManager.getAllianceProposal_Positive(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId(), this.iOnCivID) + GameManager.getAllianceProposal_Negative(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId(), this.iOnCivID) + GameManager.getAllianceProposal_Negative_CoalitionOpinion(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId(), this.iOnCivID)), 0, tY += ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD, CFG.BUTTON_W * 2){

            @Override
            public int getWidthE() {
                return Menu_InGameOfferAlliance.this.getElementW() * 2;
            }

            @Override
            public void buildElemHover() {
                this.menuElemHover = Menu_InGameOfferAlliance.getHoverAllianceScore(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId(), Menu_InGameOfferAlliance.this.iOnCivID);
            }
        });
        menuElements.add(new Text_Desc(GameManager.getAllianceMessage(), 2, tY += ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD, tempWidth - 4){

            @Override
            protected Color getColor(boolean isActive) {
                return Colors.getColorButtonHover2(isActive, this.getIsHovered());
            }

            @Override
            public int getWidthE() {
                return Menu_InGameOfferAlliance.this.getElementW() * 2 - 4;
            }
        });
        tY += ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE();
        menuElements.add(new Button_InGameAction(CFG.lang.get("Cancel"), -1, 2 + CFG.PADD, tY += CFG.PADD, CFG.BUTTON_W, true){

            @Override
            public int getWidthE() {
                return Menu_InGameOfferAlliance.this.getElementW() - CFG.PADD - CFG.PADD / 2;
            }
        });
        menuElements.add(new Button_InGameAction(CFG.lang.get("SendProposal"), -1, 2, tY, CFG.BUTTON_W, true){

            @Override
            public int getPosXE() {
                return Menu_InGameOfferAlliance.this.getElementW() + CFG.PADD / 2;
            }

            @Override
            public int getWidthE() {
                return Menu_InGameOfferAlliance.this.getElementW() - CFG.PADD - CFG.PADD / 2;
            }

            @Override
            public void buildElemHover() {
                ArrayList<MEHover_2E> nElements = new ArrayList<MEHover_2E>();
                ArrayList<ME_Hover_2Type> nData = new ArrayList<ME_Hover_2Type>();
                nData.add(new ME_Hover_2Type_Text_Big(CFG.lang.get("SendProposal") + ":", CFG.COLOR_HOVER_TITLE));
                nData.add(new ME_Hover_2Type_Flag_Big(Menu_InGameOfferAlliance.this.iOnCivID, CFG.PADD, CFG.PADD));
                nData.add(new ME_Hover_2Type_Text_Big(CFG.core.getCiv(Menu_InGameOfferAlliance.this.iOnCivID).getCivName()));
                nElements.add(new MEHover_2E(nData));
                nData.clear();
                nData.add(new ME_Hover_2Type_Text(CFG.lang.get("DiplomacyPoints") + ": ", CFG.COLOR_HOVER_TITLE));
                nData.add(new ME_Hover_2Type_Text("-" + (float)GameValues.gvAllianceOffer.COST_OFFER_ALLIANCE_DIPLOMACY_POINTS / 10.0f, CFG.COLOR_NEGATIVE_2));
                nData.add(new ME_Hover_2Type_Image(Images.topDiplomacyPoints, CFG.PADD, 0));
                nElements.add(new MEHover_2E(nData));
                nData.clear();
                this.menuElemHover = new ME_Hover_v2(nElements);
            }

            @Override
            public void drawTextE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive) {
                IMGManager.getIMG(Images.diploAlliance).drawO(oSB, this.getPosXE() + this.getWidthE() / 2 - (this.getTextWidthU() + IMGManager.getIMG(Images.diploAlliance).getWidth() + CFG.PADD) / 2 + iTranslateX, this.getPosY() + this.getHeightE() / 2 - IMGManager.getIMG(Images.diploAlliance).getHeight() / 2 + iTranslateY);
                Renderer.drawText(oSB, this.fontID, this.getTextE(), this.getPosXE() + (this.getTextPosElem() < 0 ? this.getWidthE() / 2 - (this.getTextWidthU() + IMGManager.getIMG(Images.diploAlliance).getWidth() + CFG.PADD) / 2 + IMGManager.getIMG(Images.diploAlliance).getWidth() + CFG.PADD : this.getTextPosElem()) + iTranslateX, this.getPosY() + this.getHeightE() / 2 - this.getTextHeight() / 2 + iTranslateY, this.getColorE(isActive));
            }

            @Override
            public boolean getIsClickable() {
                return CFG.core.getCiv(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId()).getDiploPoints() >= GameValues.gvAllianceOffer.COST_OFFER_ALLIANCE_DIPLOMACY_POINTS;
            }

            @Override
            public int getSFXElem() {
                return SFXManager.getSend();
            }
        });
        int tempMenuPosY = IMGManager.getIMG(Images.topBar).getHeight() + CFG.PADD * 2 + CFG.BUTTON_H * 3 / 4;
        this.initMenu(new TitleM_TextSmall(CFG.lang.get("OfferAlliance"), CFG.BUTTON_H * 3 / 4, true, true){

            @Override
            public void drawT(SpriteBatch oSB, int iTranslateX, int nPosX, int nPosY, int nWidth, boolean sliderMenuIsActive) {
                IMGManager.getIMG(Images.dialog_title).draw2O(oSB, nPosX - 2 - Core.PADDING + iTranslateX, nPosY - this.getHeightT() - IMGManager.getIMG(Images.dialog_title).getHeight() - Core.PADDING, nWidth + Core.PADDING * 2 + 4 - IMGManager.getIMG(Images.dialog_title).getWidth(), this.getHeightT() + Core.PADDING);
                IMGManager.getIMG(Images.dialog_title).draw2O(oSB, nPosX + nWidth + Core.PADDING + 2 - IMGManager.getIMG(Images.dialog_title).getWidth() + iTranslateX, nPosY - this.getHeightT() - Core.PADDING - IMGManager.getIMG(Images.dialog_title).getHeight(), IMGManager.getIMG(Images.dialog_title).getWidth(), this.getHeightT() + Core.PADDING, true, false);
                oSB.setColor(new Color(CFG.diplomacyColors_GameData.COLOR_DIPLOMACY_ALLIANCE.getR(), CFG.diplomacyColors_GameData.COLOR_DIPLOMACY_ALLIANCE.getG(), CFG.diplomacyColors_GameData.COLOR_DIPLOMACY_ALLIANCE.getB(), 0.165f));
                IMGManager.getIMG(Images.line32Off1).drawO(oSB, nPosX + iTranslateX, nPosY - this.getHeightT() + 2 - IMGManager.getIMG(Images.line32Off1).getHeight(), nWidth, this.getHeightT() - 2, false, true);
                oSB.setColor(new Color(CFG.diplomacyColors_GameData.COLOR_DIPLOMACY_ALLIANCE.getR(), CFG.diplomacyColors_GameData.COLOR_DIPLOMACY_ALLIANCE.getG(), CFG.diplomacyColors_GameData.COLOR_DIPLOMACY_ALLIANCE.getB(), 0.375f));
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
                int imgID = Images.diploAlliance;
                IMGManager.getIMG(imgID).drawO(oSB, nPosX + (nWidth - (this.getTextWidth() + IMGManager.getIMG(imgID).getWidth() + CFG.PADD)) / 2 + iTranslateX, Menu_InGameOfferAlliance.this.getPosY() - this.getHeightT() / 2 - IMGManager.getIMG(imgID).getHeight() / 2);
                Renderer.drawText(oSB, CFG.FONT_BOLD_SMALL, this.getText(), nPosX + (nWidth - (this.getTextWidth() + IMGManager.getIMG(imgID).getWidth() + CFG.PADD)) / 2 + IMGManager.getIMG(imgID).getWidth() + CFG.PADD + iTranslateX, 2 + nPosY - this.getHeightT() + (this.getHeightT() - this.getTextHeight()) / 2, Color.WHITE);
            }
        }, CFG.GAMEWIDTH / 2 - tempWidth / 2, tempMenuPosY, tempWidth, ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getPosY() + ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD + tempMenuPosY > CFG.GAMEHEIGHT - CFG.BUTTON_H - CFG.PADD * 2 ? Math.max(CFG.GAMEHEIGHT - CFG.BUTTON_H - CFG.PADD * 2 - tempMenuPosY, (CFG.TEXT_HEIGHT_DEFAULT + CFG.PADD * 2) * 6) : ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getPosY() + ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD, menuElements, true, true);
        this.updateLang();
        lTime = System.currentTimeMillis();
    }

    @Override
    public void updateLang() {
    }

    @Override
    public void draw(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean sliderMenuIsActive) {
        if (lTime + (long)Menu_InGame_Message_Alliance.ANIMATION_TIME >= System.currentTimeMillis()) {
            Rectangle clipBounds = new Rectangle(this.getPosX() - 2 - Core.PADDING, CFG.GAMEHEIGHT - this.getPosY(), this.getWidthM() + 4 + Core.PADDING * 2, -((int)((float)(this.getHeightM() + CFG.PADD) * ((float)(System.currentTimeMillis() - lTime) / (float)Menu_InGame_Message_Alliance.ANIMATION_TIME))));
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
            GameManager.sendAllianceProposal(this.iOnCivID, CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId());
            CFG.menus.updateInGameTopAll(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId());
            CFG.toastM.addM(CFG.lang.get("Sent") + "!", CFG.COLOR_POSITIVE);
            CFG.toastM.setTimeInView(3500);
            this.setVisibleM(false);
            return;
        }
        if (iID == this.getMenuElemsSize() - 2) {
            this.setVisibleM(false);
            return;
        }
        this.getMenuElem(iID).setCheckboxSt(!this.getMenuElem(iID).getCheckboxSt());
    }

    public final int getW() {
        return this.getWidthM();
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

    public static ME_Hover_v2 getHoverAllianceScore(int civA, int iOnCivID) {
        ArrayList<MEHover_2E> nElements = new ArrayList<MEHover_2E>();
        ArrayList<ME_Hover_2Type> nData = new ArrayList<ME_Hover_2Type>();
        nData.add(new ME_Hover_2Type_Flag_Big(civA, 0, CFG.PADD));
        nData.add(new ME_Hover_2Type_Flag_Big(iOnCivID, 0, CFG.PADD));
        nData.add(new ME_Hover_2Type_Text_Big(CFG.lang.get("OfferAlliance"), CFG.COLOR_HOVER_TITLE));
        nData.add(new ME_Hover_2Type_Image_Big(Images.diploAlliance, CFG.PADD, 0));
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        float score = GameManager.getLikelihoodScore(GameManager.getAllianceProposal_Positive(civA, iOnCivID) + GameManager.getAllianceProposal_Negative(civA, iOnCivID) + GameManager.getAllianceProposal_Negative_CoalitionOpinion(civA, iOnCivID));
        boolean strategic = age.of.civilizations2.jakowski.lukasz.DiplomacyCompat.hasStrategicReason(civA, iOnCivID);
        boolean acceptable = age.of.civilizations2.jakowski.lukasz.DiplomacyCompat.allianceAcceptable(civA, iOnCivID);
        nData.add(new ME_Hover_2Type_Text(CFG.lang.get("LikelihoodOfSuccess") + ": "));
        nData.add(new ME_Hover_2Type_Text(acceptable ? CFG.lang.get("High") : CFG.lang.get("Low"), acceptable ? CFG.COLOR_NEUTRAL2 : CFG.COLOR_NEGATIVE_2));
        nData.add(new ME_Hover_2Type_Image(acceptable ? Images.iconTrue : Images.iconFalse, CFG.PADD, 0));
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        nData.add(new ME_Hover_2Type_Text("Shared enemy / strategic tie: "));
        nData.add(new ME_Hover_2Type_Text(strategic ? "Yes" : "No", strategic ? CFG.COLOR_POSITIVE : CFG.COLOR_NEGATIVE_2));
        nData.add(new ME_Hover_2Type_Image(strategic ? Images.iconTrue : Images.iconFalse, CFG.PADD, 0));
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        int tNum = GameManager.getAllianceProposal_Positive(civA, iOnCivID) + GameManager.getAllianceProposal_Negative(civA, iOnCivID) + GameManager.getAllianceProposal_Negative_CoalitionOpinion(civA, iOnCivID);
        nData.add(new ME_Hover_2Type_Text(CFG.lang.get("Score") + ": "));
        nData.add(new ME_Hover_2Type_Text((tNum > 0 ? "+" : "") + tNum, tNum > 0 ? CFG.COLOR_POSITIVE : (tNum == 0 ? CFG.COLOR_NEUTRAL2 : CFG.COLOR_NEGATIVE_2)));
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        nData.add(new ME_Hover_2Type_Space());
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        tNum = GameManager.getAllianceProposal_Negative_EmbassyClosed(civA, iOnCivID);
        if (tNum < 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("DiplomaticRelationsAreSuspended") + ": "));
            nData.add(new ME_Hover_2Type_Text("" + tNum, CFG.COLOR_NEGATIVE_2));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Positive_Opinion(civA, iOnCivID)) > 0) {
            nData.add(new ME_Hover_2Type_Text("Alliance members' relations (" + age.of.civilizations2.jakowski.lukasz.DiplomacyCompat.allianceMemberCount(iOnCivID) + "): "));
            nData.add(new ME_Hover_2Type_Text("+" + tNum, CFG.COLOR_POSITIVE));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Positive_SharedEnemies(civA, iOnCivID)) > 0) {
            nData.add(new ME_Hover_2Type_Text("Shared enemies / border: "));
            nData.add(new ME_Hover_2Type_Text("+" + tNum, CFG.COLOR_POSITIVE));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Positive_Government(civA, iOnCivID)) > 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("Government") + ": "));
            nData.add(new ME_Hover_2Type_Text("+" + tNum, CFG.COLOR_POSITIVE));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Positive_Religion(civA, iOnCivID)) > 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("Religion") + ": "));
            nData.add(new ME_Hover_2Type_Text("+" + tNum, CFG.COLOR_POSITIVE));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Positive_HRE(civA, iOnCivID)) > 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("HolyRomanEmpire") + ": "));
            nData.add(new ME_Hover_2Type_Text("+" + tNum, CFG.COLOR_POSITIVE));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_CivStrength(civA, iOnCivID)) > 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("CivilizationStrength") + ": "));
            nData.add(new ME_Hover_2Type_Text("+" + tNum, CFG.COLOR_POSITIVE));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Negative_Opinion(civA, iOnCivID)) < 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("Relations") + ": "));
            nData.add(new ME_Hover_2Type_Text("" + tNum, CFG.COLOR_NEGATIVE_2));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_CivStrength(civA, iOnCivID)) < 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("CivilizationStrength") + ": "));
            nData.add(new ME_Hover_2Type_Text("" + tNum, CFG.COLOR_NEGATIVE_2));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Negative_PowerfulAllies(civA, iOnCivID) + GameManager.getAllianceProposal_Negative_PowerfulAllies(iOnCivID, civA)) < 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("Allies") + ": "));
            nData.add(new ME_Hover_2Type_Text("" + tNum, CFG.COLOR_NEGATIVE_2));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Negative_Government(civA, iOnCivID)) < 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("Government") + ": "));
            nData.add(new ME_Hover_2Type_Text("" + tNum, CFG.COLOR_NEGATIVE_2));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Negative_Religion(civA, iOnCivID)) < 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("Religion") + ": "));
            nData.add(new ME_Hover_2Type_Text("" + tNum, CFG.COLOR_NEGATIVE_2));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Negative_HRE(civA, iOnCivID)) < 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("HolyRomanEmpire") + ": "));
            nData.add(new ME_Hover_2Type_Text("" + tNum, CFG.COLOR_NEGATIVE_2));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Negative_CivIsAtWar(civA)) < 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("AtWar") + ": "));
            nData.add(new ME_Hover_2Type_Text("" + tNum, CFG.COLOR_NEGATIVE_2));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Negative_HaveACore(civA, iOnCivID)) < 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("WantsYourProvinces") + ": "));
            nData.add(new ME_Hover_2Type_Text("" + tNum, CFG.COLOR_NEGATIVE_2));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Negative_IsAVassal(civA, iOnCivID)) < 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("VassalOfAnotherCivilization") + ": "));
            nData.add(new ME_Hover_2Type_Text("" + tNum, CFG.COLOR_NEGATIVE_2));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        if ((tNum = GameManager.getAllianceProposal_Negative_Distance(civA, iOnCivID)) != 0) {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("DistanceBetweenBorders") + ": "));
            nData.add(new ME_Hover_2Type_Text("" + tNum, CFG.COLOR_NEGATIVE_2));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        return new ME_Hover_v2(nElements);
    }
}

