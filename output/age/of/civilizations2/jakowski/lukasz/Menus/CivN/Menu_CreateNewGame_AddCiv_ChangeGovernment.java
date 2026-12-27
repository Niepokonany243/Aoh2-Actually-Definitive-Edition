package age.of.civilizations2.jakowski.lukasz.Menus.CivN;

import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.GovernmentPickerUI;
import age.of.civilizations2.jakowski.lukasz.IdeologiesManager;
import age.of.civilizations2.jakowski.lukasz.IMGManager;
import age.of.civilizations2.jakowski.lukasz.Images;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.Title.TitleM;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;

/** R14.32 modern government picker for the new-game custom civilization editor. */
public class Menu_CreateNewGame_AddCiv_ChangeGovernment extends Menu {
    private int selectedGovID = 0;
    private int selectedIntensity = IdeologiesManager.INTENSITY_DEFAULT;
    private int[] selectedCategories = IdeologiesManager.defaultCategoryIntensities(IdeologiesManager.INTENSITY_DEFAULT);
    private GovernmentPickerUI.Picker picker;
    private boolean built = false;

    private final GovernmentPickerUI.Listener listener = new GovernmentPickerUI.Listener() {
        @Override
        public void onSelectGovernment(int govID) {
            selectedGovID = govID;
            rebuildMenu();
        }
        @Override
        public void onIntensityChanged(int intensity, int[] categories) {
            selectedIntensity = intensity;
            selectedCategories = copyCategories(categories, intensity);
        }
        @Override
        public void onConfirm(int govID, int intensity, int[] categories) {
            if (Menu_CreateNewGame_AddCiv.civTag != null && !Menu_CreateNewGame_AddCiv.civTag.isEmpty()) {
                Menu_CreateNewGame_AddCiv.setCivTag(CFG.ideologiesMgr.getRealTag(Menu_CreateNewGame_AddCiv.civTag)
                        + CFG.ideologiesMgr.getIdeologyID(govID).getExtraTag());
            }
            Menu_CreateNewGame_AddCiv.pendingGovernmentIntensity = intensity;
            Menu_CreateNewGame_AddCiv.pendingGovernmentCategories = copyCategories(categories, intensity);
            CFG.menus.setVisible_CreateNewGame_AddCiv_Gov(false);
        }
        @Override
        public void onCancel() {
            CFG.menus.setVisible_CreateNewGame_AddCiv_Gov(false);
        }
        @Override
        public boolean canConfirm(int govID, int intensity, int[] categories) {
            return govID >= 0 && govID < CFG.ideologiesMgr.getIdeologiesSize()
                    && !CFG.ideologiesMgr.getIdeologyID(govID).REVOLUTIONARY;
        }
    };

    public Menu_CreateNewGame_AddCiv_ChangeGovernment() {
        if (CFG.ideologiesMgr == null || CFG.lang == null || CFG.GAMEWIDTH <= 0) {
            this.initMenu(null, 0, 0, 0, 0, new ArrayList<MenuElemUI>(), false, false);
            return;
        }
        this.selectedGovID = resolveSelected();
        this.selectedIntensity = Math.max(IdeologiesManager.INTENSITY_MIN,
                Math.min(IdeologiesManager.INTENSITY_MAX, Menu_CreateNewGame_AddCiv.pendingGovernmentIntensity));
        this.selectedCategories = copyCategories(Menu_CreateNewGame_AddCiv.pendingGovernmentCategories,
                Menu_CreateNewGame_AddCiv.pendingGovernmentIntensity);
        modalY = IMGManager.getIMG(Images.topBar).getHeight() + CFG.PADD * 2;
        rebuildMenu();
        this.built = true;
    }

    public Menu_CreateNewGame_AddCiv_ChangeGovernment(int nID) {
        this();
    }

    private int modalY = 0;

    private int resolveSelected() {
        if (Menu_CreateNewGame_AddCiv.civTag == null || Menu_CreateNewGame_AddCiv.civTag.isEmpty()) return 0;
        try {
            return CFG.ideologiesMgr.getIdeologyID(Menu_CreateNewGame_AddCiv.civTag);
        } catch (Throwable t) {
            return 0;
        }
    }

    private void rebuildMenu() {
        picker = GovernmentPickerUI.build(-1, selectedGovID, selectedIntensity, selectedCategories, null, true,
                "New civilization", "Government and overall/category intensity are applied when the civilization is created.", listener);
        int titleH = CFG.BUTTON_H * 3 / 5;
        int posX = CFG.GAMEWIDTH / 2 - picker.width / 2;
        if (modalY <= 0) modalY = IMGManager.getIMG(Images.topBar).getHeight() + CFG.PADD * 2;
        this.initMenu(new TitleM(CFG.lang.get("Government"), titleH, true, true),
                posX, modalY, picker.width, picker.height, picker.elements, true, true);
        this.updateLang();
    }

    private static int[] copyCategories(int[] src, int fallback) {
        int[] out = IdeologiesManager.defaultCategoryIntensities(fallback);
        if (src != null) {
            for (int i = 0; i < out.length && i < src.length; ++i) out[i] = Math.max(0, Math.min(100, src[i]));
        }
        return out;
    }

    @Override
    public void updateLang() {}

    @Override
    public void draw(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean sliderMenuIsActive) {
        if (CFG.settingsGD.BETTER_UI) {
            oSB.setColor(0.0f, 0.0f, 0.0f, 0.45f);
            Images.pix.draw(oSB, 0, 0, CFG.GAMEWIDTH, CFG.GAMEHEIGHT);
            oSB.setColor(com.badlogic.gdx.graphics.Color.WHITE);
            age.of.civilizations2.jakowski.lukasz.BetterUI_Manager.drawBetterMenuBG(oSB,
                    iTranslateX + this.getPosX(), iTranslateY + this.getPosY(), this.getWidthM(), this.getHeightM());
        } else {
            CFG.drawRectInfoBox_Left_Title(oSB, this.getPosX() + iTranslateX, this.getPosY() + iTranslateY,
                    this.getWidthM(), this.getHeightM());
        }
        super.beginClipM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
        this.drawMenuM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
        super.endClipM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
        oSB.setColor(com.badlogic.gdx.graphics.Color.WHITE);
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
}
