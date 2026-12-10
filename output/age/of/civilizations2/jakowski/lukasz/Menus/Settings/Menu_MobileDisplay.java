package age.of.civilizations2.jakowski.lukasz.Menus.Settings;

import age.of.civilizations2.jakowski.lukasz.BetterUI_Manager;
import age.of.civilizations2.jakowski.lukasz.Button.Classic.Button_Classic;
import age.of.civilizations2.jakowski.lukasz.Button.Classic.Button_Classic_LR_Main;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Core.Core;
import age.of.civilizations2.jakowski.lukasz.Images;
import age.of.civilizations2.jakowski.lukasz.Menu;
import age.of.civilizations2.jakowski.lukasz.Renderer;
import age.of.civilizations2.jakowski.lukasz.TextB.Text;
import age.of.civilizations2.jakowski.lukasz.View;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;

/**
 * Mobile-first display settings.
 *
 * Instead of raw "UI Scale 1x-5x" values this screen shows two friendly segmented
 * controls (Interface size / Text size) with plain-language names and a live
 * description of the selected option. It is only ever opened on Android; all
 * presets flow through {@link CFG#setMobileUIScalePreset(int)} and
 * {@link CFG#setMobileTextScalePreset(int)}, which are no-ops on desktop, so the
 * PC layout stays exactly as it was.
 */
public class Menu_MobileDisplay
extends Menu {
    private static final int PRESET_COUNT = 5;

    private static final Color ACCENT = new Color(0.42f, 0.78f, 0.38f, 1.0f);
    private static final Color ACCENT_SOFT = new Color(0.42f, 0.78f, 0.38f, 0.16f);

    /** Relative sizes for the text-size preview labels. */
    private static final float[] TEXT_PREVIEW_FACTOR = new float[]{ 1.0f, 0.90f, 1.0f, 1.15f, 1.30f };

    private final int[] uiCellIDs = new int[PRESET_COUNT];
    private final int[] textCellIDs = new int[PRESET_COUNT];
    private int uiDescriptionID = -1;
    private int textDescriptionID = -1;
    private int noteID = -1;
    private int resetID = -1;
    private int restartID = -1;

    public Menu_MobileDisplay() {
        ArrayList<MenuElemUI> menuElements = new ArrayList<MenuElemUI>();
        int menuW = Math.max(CFG.BUTTON_W * 2, Math.min(CFG.GAMEWIDTH - CFG.PADD * 12, (int)(900.0f * CFG.GUI_SCALE)));
        int menuX = CFG.GAMEWIDTH / 2 - menuW / 2;
        int rowH = Math.max(CFG.BUTTON_H * 3 / 4, (int)(44.0f * CFG.DENSITY));
        int cellGap = Math.max(CFG.PADD, (int)(6.0f * CFG.GUI_SCALE));
        int cellW = Math.max(40, (menuW - cellGap * (PRESET_COUNT - 1)) / PRESET_COUNT);
        int tY = 0;

        // 0 - Back bar. initMenuWithBackButton moves it to the bottom of the screen.
        menuElements.add(new Button_Classic_LR_Main("", -1, 0, tY, menuW, CFG.BUTTON_H, true));

        // 1 - Title (drawn where the back bar used to be, before it is moved).
        menuElements.add(new Text("", -1, 0, tY, menuW, CFG.BUTTON_H * 3 / 4){
            @Override
            public void drawE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive, boolean scrollableY) {
                CFG.drawRect_InfoBox_Right_Title(oSB, this.getPosXE() + iTranslateX, this.getPosY() + iTranslateY, this.getWidthE(), this.getHeightE());
                CFG.drawTextDefaultWithShadow(oSB, this.getTextE(), this.getPosXE() + this.getWidthE() / 2 - this.getTextWidthU() / 2 + iTranslateX, this.getPosY() + this.getHeightE() / 2 - this.getTextHeight() / 2 + iTranslateY, CFG.COLOR_TEXT_CIV_INFO_TITLE);
            }
        });
        tY += CFG.BUTTON_H * 3 / 4 + CFG.PADD;

        // 2 - Subtitle
        Text subtitle = new Text("", (int)(CFG.PADD * 3), 0, tY, menuW, CFG.TEXT_HEIGHT_DEFAULT_SMALL + CFG.PADD, CFG.FONT_REGULAR_SMALL);
        subtitle.setPinnedWidth(true);
        menuElements.add(subtitle);
        tY += subtitle.getHeightE() + CFG.PADD;

        // 3 - Interface size section
        menuElements.add(this.buildSectionLabel("", 0, menuW, tY));
        tY += ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD;

        // 4..8 - Interface size segmented control
        for (int i = 0; i < PRESET_COUNT; ++i) {
            final int preset = i;
            Button_Classic cell = new Button_Classic("", -1, i * (cellW + cellGap), tY, cellW, rowH, true){
                @Override
                public void drawButtonBGE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive) {
                    super.drawButtonBGE(oSB, iTranslateX, iTranslateY, isActive);
                    if (CFG.getMobileUIScalePreset() == preset) {
                        drawSelectedFrame(oSB, iTranslateX, iTranslateY);
                    }
                }
            };
            uiCellIDs[i] = menuElements.size();
            menuElements.add(cell);
        }
        tY += rowH + CFG.PADD;

        // 9 - Selected interface-size description
        Text uiDesc = new Text("", (int)(CFG.PADD * 3), 0, tY, menuW, CFG.TEXT_HEIGHT_DEFAULT_SMALL + CFG.PADD / 2, CFG.FONT_REGULAR_SMALL){
            @Override
            public Color getColor(boolean isActive) {
                return ACCENT;
            }
        };
        uiDesc.setPinnedWidth(true);
        uiDescriptionID = menuElements.size();
        menuElements.add(uiDesc);
        tY += uiDesc.getHeightE() + CFG.PADD;

        // 10 - Text size section
        menuElements.add(this.buildSectionLabel("", 0, menuW, tY));
        tY += ((MenuElemUI)menuElements.get(menuElements.size() - 1)).getHeightE() + CFG.PADD;

        // 11..15 - Text size segmented control. Each label is rendered at its target size.
        for (int i = 0; i < PRESET_COUNT; ++i) {
            final int preset = i;
            final float preview = TEXT_PREVIEW_FACTOR[i];
            Button_Classic cell = new Button_Classic("", -1, i * (cellW + cellGap), tY, cellW, rowH, true, CFG.FONT_REGULAR_SMALL){
                @Override
                public void drawButtonBGE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive) {
                    super.drawButtonBGE(oSB, iTranslateX, iTranslateY, isActive);
                    if (CFG.getMobileTextScalePreset() == preset) {
                        drawSelectedFrame(oSB, iTranslateX, iTranslateY);
                    }
                }

                @Override
                public void drawTextE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive) {
                    String text = this.getTextE();
                    if (text == null || text.isEmpty()) {
                        text = " ";
                    }
                    int drawPosX = this.getPosXE() + iTranslateX + this.textPosition.getTextPosition();
                    int scaledHeight = Math.max(1, (int)((float)this.getTextHeight() * preview));
                    int drawPosY = this.getPosY() + iTranslateY + this.getHeightE() / 2 - scaledHeight / 2;
                    if (this.fontID < 0 || this.fontID >= CFG.fontMain.size()) {
                        return;
                    }
                    BitmapFont font = CFG.fontMain.get(this.fontID);
                    float oldScaleX = font.getData().scaleX;
                    float oldScaleY = font.getData().scaleY;
                    try {
                        font.getData().setScale(oldScaleX * preview, oldScaleY * preview);
                        if (isActive) {
                            Renderer.drawText(oSB, this.fontID, text, drawPosX, drawPosY, this.getColorE(isActive));
                        } else {
                            Renderer.drawTextWithShadow(oSB, this.fontID, text, drawPosX, drawPosY, this.getColorE(isActive));
                        }
                    }
                    finally {
                        font.getData().setScale(oldScaleX, oldScaleY);
                    }
                }
            };
            textCellIDs[i] = menuElements.size();
            menuElements.add(cell);
        }
        tY += rowH + CFG.PADD;

        // 16 - Selected text-size description
        Text textDesc = new Text("", (int)(CFG.PADD * 3), 0, tY, menuW, CFG.TEXT_HEIGHT_DEFAULT_SMALL + CFG.PADD / 2, CFG.FONT_REGULAR_SMALL){
            @Override
            public Color getColor(boolean isActive) {
                return ACCENT;
            }
        };
        textDesc.setPinnedWidth(true);
        textDescriptionID = menuElements.size();
        menuElements.add(textDesc);
        tY += textDesc.getHeightE() + CFG.PADD;

        // 17 - One-line explanation
        Text note = new Text("", (int)(CFG.PADD * 3), 0, tY, menuW, CFG.TEXT_HEIGHT_DEFAULT_SMALL + CFG.PADD / 2, CFG.FONT_REGULAR_SMALL);
        note.setPinnedWidth(true);
        noteID = menuElements.size();
        menuElements.add(note);
        tY += note.getHeightE() + CFG.PADD;

        // 18 - Reset  |  19 - Apply & restart
        int half = (menuW - CFG.PADD) / 2;
        menuElements.add(new Button_Classic("", -1, 0, tY, half, rowH, true));
        resetID = menuElements.size() - 1;

        Button_Classic restart = new Button_Classic("", -1, half + CFG.PADD, tY, menuW - half - CFG.PADD, rowH, true);
        restart.setPinnedWidth(true);
        restartID = menuElements.size();
        menuElements.add(restart);

        this.initMenuWithBackButton(null, menuX, 0, menuW, CFG.GAMEHEIGHT, menuElements);
        this.updateLang();
    }

    private Text buildSectionLabel(String text, int x, int width, int y) {
        Text label = new Text(text, (int)(CFG.PADD * 3), x, y, width, CFG.TEXT_HEIGHT_DEFAULT + CFG.PADD / 2){
            @Override
            public Color getColor(boolean isActive) {
                return CFG.COLOR_TEXT_CIV_INFO_TITLE;
            }
        };
        label.setPinnedWidth(true);
        return label;
    }

    private void drawSelectedFrame(SpriteBatch oSB, int iTranslateX, int iTranslateY) {
        int x = this.getPosXE() + iTranslateX;
        int y = this.getPosY() + iTranslateY;
        int w = this.getWidthE();
        int h = this.getHeightE();
        oSB.setColor(ACCENT_SOFT);
        Images.pix.draw(oSB, x, y, w, h);
        oSB.setColor(ACCENT);
        int t = Math.max(2, CFG.PADD / 2);
        Images.pix.draw(oSB, x, y, w, t);
        Images.pix.draw(oSB, x, y + h - t, w, t);
        Images.pix.draw(oSB, x, y, t, h);
        Images.pix.draw(oSB, x + w - t, y, t, h);
        oSB.setColor(Color.WHITE);
    }

    private void restartNow() {
        try {
            Class<?> platform = Class.forName("age.of.civilizations2.jakowski.lukasz.Platform");
            platform.getMethod("restartApp", new Class[0]).invoke(null, new Object[0]);
        }
        catch (Throwable ex) {
            CFG.toastM.addM("Restart the game to apply the new size");
            CFG.toastM.setTimeInView(3500);
        }
    }

    @Override
    public void updateLang() {
        this.getMenuElem(0).setTextE(CFG.lang.get("Back"));
        this.getMenuElem(1).setTextE(CFG.lang.get("UIScale") + " & " + CFG.lang.get("FontSize"));
        this.getMenuElem(2).setTextE("Choose what feels comfortable on this device.");

        this.getMenuElem(3).setTextE(CFG.lang.get("UIScale").toUpperCase());
        for (int i = 0; i < PRESET_COUNT; ++i) {
            this.getMenuElem(uiCellIDs[i]).setTextE(CFG.MOBILE_UI_SCALE_NAMES[i]);
        }
        this.getMenuElem(uiDescriptionID).setTextE(CFG.MOBILE_UI_SCALE_DESC[CFG.getMobileUIScalePreset()]);

        this.getMenuElem(10).setTextE(CFG.lang.get("FontSize").toUpperCase());
        for (int i = 0; i < PRESET_COUNT; ++i) {
            this.getMenuElem(textCellIDs[i]).setTextE(CFG.MOBILE_TEXT_SCALE_NAMES[i]);
        }
        this.getMenuElem(textDescriptionID).setTextE("Applies immediately: " + CFG.MOBILE_TEXT_SCALE_NAMES[CFG.getMobileTextScalePreset()]);

        this.getMenuElem(noteID).setTextE("UI size applies after restart. Text size applies instantly.");
        this.getMenuElem(resetID).setTextE(CFG.lang.get("Reset"));

        boolean inGame = CFG.gameAction != null || CFG.menus.getInGameView();
        this.getMenuElem(restartID).setVisibleE(!inGame);
        this.getMenuElem(restartID).setTextE(CFG.lang.get("Apply"));
    }

    @Override
    public void setVisibleM(boolean visible) {
        super.setVisibleM(visible);
        try {
            if (visible) {
                CFG.map.getMpC().addDisableMovingMapRef();
            } else {
                CFG.map.getMpC().removeDisableMovingMapRef();
            }
        }
        catch (Throwable ignore) {
        }
    }

    @Override
    public void draw(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean sliderMenuIsActive) {
        if (CFG.settingsGD.BETTER_UI) {
            BetterUI_Manager.drawBetterMenuBG(oSB, this.getPosX() + iTranslateX, iTranslateY, this.getWidthM(), this.getHeightM());
        } else {
            Core.drawMenuBG(oSB, this.getPosX() + iTranslateX, iTranslateY, this.getWidthM(), CFG.GAMEHEIGHT);
        }
        oSB.setColor(Color.WHITE);
        super.beginClipM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
        super.drawMenuM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
        super.endClipM(oSB, iTranslateX, iTranslateY, sliderMenuIsActive);
    }

    @Override
    public void actionEL(int iID) {
        if (iID == 0) {
            this.onBackPressed();
            return;
        }
        for (int i = 0; i < PRESET_COUNT; ++i) {
            if (iID == uiCellIDs[i]) {
                CFG.setMobileUIScalePreset(i);
                this.updateLang();
                CFG.toastM.addM("Interface size: " + CFG.MOBILE_UI_SCALE_NAMES[i] + " (restart to apply)");
                CFG.toastM.setTimeInView(3000);
                return;
            }
        }
        for (int i = 0; i < PRESET_COUNT; ++i) {
            if (iID == textCellIDs[i]) {
                CFG.setMobileTextScalePreset(i);
                CFG.loadFontMain();
                CFG.menus.updateLang();
                this.updateLang();
                CFG.toastM.addM("Text size: " + CFG.MOBILE_TEXT_SCALE_NAMES[i]);
                CFG.toastM.setTimeInView(2000);
                return;
            }
        }
        if (iID == resetID) {
            CFG.resetMobileDisplaySettings();
            CFG.loadFontMain();
            CFG.menus.updateLang();
            this.updateLang();
            CFG.toastM.addM("Display settings reset to Auto");
            CFG.toastM.setTimeInView(2500);
            return;
        }
        if (iID == restartID) {
            CFG.saveSettings();
            restartNow();
        }
    }

    @Override
    public void onBackPressed() {
        CFG.menus.setMenuID(View.eSETTINGS_GRAPHICS);
        CFG.menus.setBackAnimation(true);
    }
}
