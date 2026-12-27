package age.of.civilizations2.jakowski.lukasz.Menus.Change;

import age.of.civilizations2.jakowski.lukasz.BetterUI_Manager;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Civilization;
import age.of.civilizations2.jakowski.lukasz.GameCalendar;
import age.of.civilizations2.jakowski.lukasz.GameManager;
import age.of.civilizations2.jakowski.lukasz.GameValues.GameValues;
import age.of.civilizations2.jakowski.lukasz.GovernmentPickerUI;
import age.of.civilizations2.jakowski.lukasz.IdeologiesManager;
import age.of.civilizations2.jakowski.lukasz.IMGManager;
import age.of.civilizations2.jakowski.lukasz.Images;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.Menus.ProvinceM.More.Menu_InGame_Province_More;
import age.of.civilizations2.jakowski.lukasz.Title.TitleM;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

/**
 * R14.32 modern government picker: card list + live effects panel + 0-100
 * intensity slider. Confirm changes ideology and intensity together.
 */
public class Menu_InGame_ChangeGovernment extends Menu {
    private int civID = -1;
    private int selectedGovID = -1;
    private int selectedIntensity = IdeologiesManager.INTENSITY_DEFAULT;
    private boolean[] available = new boolean[0];
    private boolean[] canChange = new boolean[0];
    private GovernmentPickerUI.Picker picker;
    private int modalX = 0;
    private int modalY = 0;

    private final GovernmentPickerUI.Listener listener = new GovernmentPickerUI.Listener() {
        @Override
        public void onSelectGovernment(int govID) {
            selectedGovID = govID;
            rebuildMenu();
        }
        @Override
        public void onIntensityChanged(int intensity) {
            selectedIntensity = intensity;
            if (picker != null) picker.refreshLive(intensity);
        }
        @Override
        public void onConfirm(int govID, int intensity) {
            confirmGovernment(govID, intensity);
        }
        @Override
        public void onCancel() {
            Menu_InGame_ChangeGovernment.this.setVisibleM(false);
        }
        @Override
        public boolean canConfirm(int govID, int intensity) {
            return canConfirmState(govID, intensity);
        }
    };

    public Menu_InGame_ChangeGovernment(int nID) {
        this();
    }

    public Menu_InGame_ChangeGovernment() {
        Civilization civ = CFG.core == null || CFG.core.getPlayersSize() <= 0 ? null
                : CFG.core.getCiv(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId());
        if (civ == null || civ.civGD == null) {
            this.initMenu(null, 0, 0, 0, 0, new ArrayList<MenuElemUI>(), false, false);
            return;
        }
        this.civID = civ.getCivId();
        this.selectedGovID = civ.getIdeology();
        this.selectedIntensity = civ.getGovernmentIntensity();
        this.modalY = IMGManager.getIMG(Images.topBar).getHeight() + CFG.PADD * 2;
        rebuildMenu();
    }

    private void rebuildMenu() {
        if (civID < 0 || CFG.core == null || civID >= CFG.core.getCivsSize()) return;
        Civilization civ = CFG.core.getCiv(civID);
        if (civ == null || civ.civGD == null) return;
        int currentIdeology = civ.getIdeology();
        List<Boolean> canChangeTo = CFG.ideologiesMgr.canChangeToIdeology(civID);
        int n = CFG.ideologiesMgr.getIdeologiesSize();
        canChange = new boolean[n];
        available = new boolean[n];
        for (int i = 0; i < n; ++i) {
            boolean ok = i < canChangeTo.size() && canChangeTo.get(i);
            canChange[i] = ok;
            available[i] = i == currentIdeology || ok;
        }
        long govCost = IdeologiesManager.getChangeGovernmentCost(civID);
        String footer;
        if (selectedGovID == currentIdeology) {
            footer = selectedIntensity != civ.getGovernmentIntensity()
                    ? "Intensity adjustment only: free (no gold / movement cost)."
                    : "Select another government or change the intensity.";
        } else {
            footer = "Cost: " + govCost + " " + CFG.lang.get("Gold") + " + "
                    + GameValues.gvGovernment.CHANGE_GOV_MOVEMENT_COST + " " + CFG.lang.get("MovementPoints");
        }
        picker = GovernmentPickerUI.build(currentIdeology, selectedGovID, selectedIntensity,
                available, false, CFG.lang.get("ChangeGovernment"), footer, listener);
        int titleH = CFG.BUTTON_H / 2;
        modalX = CFG.GAMEWIDTH / 2 - picker.width / 2;
        this.initMenu(new TitleM(CFG.lang.get("ChangeGovernment"), titleH, true, true),
                modalX, modalY, picker.width, picker.height, picker.elements, true, true);
    }

    private boolean canConfirmState(int govID, int intensity) {
        if (civID < 0 || govID < 0 || govID >= CFG.core.getCivsSize()) return false;
        Civilization civ = CFG.core.getCiv(civID);
        if (civ == null) return false;
        int currentIdeology = civ.getIdeology();
        if (govID == currentIdeology) {
            return intensity != civ.getGovernmentIntensity();
        }
        if (govID >= canChange.length || !canChange[govID]) return false;
        if (civ.getMovemPoints() < GameValues.gvGovernment.CHANGE_GOV_MOVEMENT_COST) return false;
        if (civ.getGold() < (long)IdeologiesManager.getChangeGovernmentCost(civID)) return false;
        if (civ.getTechLevel() < GameValues.gvGovernment.CHANGE_GOV_REQUIRED_TECH) return false;
        return true;
    }

    private void confirmGovernment(int govID, int intensity) {
        if (!canConfirmState(govID, intensity)) return;
        if (GameManager.changeGovernmentType(civID, govID, intensity)) {
            Civilization civ = CFG.core.getCiv(civID);
            ArrayList<String> tMess = new ArrayList<String>();
            ArrayList<Color> tColor = new ArrayList<Color>();
            tMess.add(civ.getCivName());
            tColor.add(CFG.ideologiesMgr.getIdeologyID(civ.getIdeology()).getColor());
            tMess.add(CFG.ideologiesMgr.getIdeologyID(civ.getIdeology()).getName()
                    + " (" + IdeologiesManager.getIntensityTier(intensity) + ")");
            tColor.add(CFG.COLOR_HOVER_TITLE);
            CFG.toastM.addM(tMess, tColor);
            CFG.menus.rebuildMenu_InGame_Infobox(civ.getCivName() + ": "
                    + CFG.ideologiesMgr.getIdeologyID(civ.getIdeology()).getName()
                    + " [" + IdeologiesManager.getIntensityTier(intensity) + "]",
                    GameCalendar.getCurrDate(), Images.infoDiplomacy);
            CFG.core.getPlayer(CFG.PLAYER_TURN_ID).loadPlayersFlag();
            CFG.setActiveCivInfoId(CFG.getActiveCivInfoId());
            CFG.updateActiveCivilizationInfoInGame();
            CFG.menus.updateInGameTopAll(civID);
            CFG.mapModesManager.disableAllViews();
            for (int i = 0; i < civ.getNumOfProvs(); i++) {
                CFG.core.getProv(civ.getProvID(i)).setFromCivID(0);
            }
            if (civ.getCapitalProvID() >= 0 && CFG.core.isAlive(civID)) {
                CFG.gameAction.updateInGame_ProvinceInfo();
            }
        }
        this.setVisibleM(false);
    }

    @Override
    public void draw(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean sliderMenuIsActive) {
        if (CFG.settingsGD.BETTER_UI) {
            oSB.setColor(0.0f, 0.0f, 0.0f, 0.45f);
            Images.pix.draw(oSB, 0, 0, CFG.GAMEWIDTH, CFG.GAMEHEIGHT);
            oSB.setColor(Color.WHITE);
            BetterUI_Manager.drawBetterMenuBG(oSB, iTranslateX + this.getPosX(), iTranslateY + this.getPosY(),
                    this.getWidthM(), this.getHeightM());
        } else {
            CFG.drawRectInfoBox_Left_Title(oSB, this.getPosX() + iTranslateX, this.getPosY() + iTranslateY,
                    this.getWidthM(), this.getHeightM());
        }
        super.beginClipM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
        this.drawMenuM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
        super.endClipM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
        oSB.setColor(Color.WHITE);
    }

    @Override
    public void updateLang() {}

    @Override
    public void setVisibleM(boolean visible) {
        super.setVisibleM(visible);
        if (!visible) {
            for (int i = 0; i < this.getMenuElemsSize(); i++) {
                this.getMenuElem(i).setVisibleE(false);
            }
        }
    }
}
