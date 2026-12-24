package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * Central UI design system: 6 full presets (each changes palette, background
 * pattern, panel, button, slider and text style) plus modular per-element
 * overrides so players can mix and match like a component theme builder.
 *
 * All colours/styles are static and allocation-free; callers only read the
 * shared instances (oSB.setColor(...)).
 */
public class BetterUI_Manager {
    public static final int THEME_CYBER = 0;
    public static final int THEME_PURPLE = 1;
    public static final int THEME_CRIMSON = 2;
    public static final int THEME_GOLD = 3;
    public static final int THEME_EMERALD = 4;
    public static final int THEME_FROST = 5;
    public static final int THEME_COUNT = 6;

    public static final String[] THEME_NAMES = {"Cyber Cyan", "Royal Purple", "Crimson Empire", "Imperial Gold", "Emerald Terminal", "Frost Steel"};
    public static final String[] MODULE_NAMES = {"Palette", "Background", "Panel", "Button", "Slider", "Text"};

    // Per-preset defaults for each visual module (0..5, text 0..2).
    private static final int[] DEFAULT_BG = {0, 1, 2, 3, 4, 5};
    private static final int[] DEFAULT_PANEL = {0, 1, 2, 3, 4, 5};
    private static final int[] DEFAULT_BUTTON = {0, 1, 4, 2, 5, 3};
    private static final int[] DEFAULT_SLIDER = {0, 4, 2, 3, 5, 0};
    private static final int[] DEFAULT_TEXT = {0, 0, 1, 1, 2, 0};

    private static final Color[] PRIMARY = {
        new Color(0.0f, 1.0f, 1.0f, 1.0f),
        new Color(0.7f, 0.2f, 1.0f, 1.0f),
        new Color(1.0f, 0.1f, 0.1f, 1.0f),
        new Color(0.95f, 0.75f, 0.25f, 1.0f),
        new Color(0.1f, 1.0f, 0.35f, 1.0f),
        new Color(0.65f, 0.85f, 1.0f, 1.0f)
    };
    private static final Color[] SECONDARY = {
        new Color(0.0f, 0.6f, 0.8f, 1.0f),
        new Color(0.4f, 0.0f, 0.8f, 1.0f),
        new Color(0.8f, 0.0f, 0.0f, 1.0f),
        new Color(0.65f, 0.45f, 0.12f, 1.0f),
        new Color(0.0f, 0.6f, 0.2f, 1.0f),
        new Color(0.4f, 0.6f, 0.85f, 1.0f)
    };
    private static final Color[] BACKGROUND = {
        new Color(0.01f, 0.05f, 0.12f, 1.0f),
        new Color(0.18f, 0.02f, 0.35f, 1.0f),
        new Color(0.25f, 0.01f, 0.01f, 1.0f),
        new Color(0.14f, 0.10f, 0.04f, 1.0f),
        new Color(0.00f, 0.08f, 0.03f, 1.0f),
        new Color(0.10f, 0.14f, 0.20f, 1.0f)
    };
    private static final Color[] TEXT = {
        new Color(0.95f, 1.0f, 1.0f, 1.0f),
        new Color(0.98f, 0.94f, 1.0f, 1.0f),
        new Color(1.0f, 0.95f, 0.92f, 1.0f),
        new Color(1.0f, 0.96f, 0.85f, 1.0f),
        new Color(0.85f, 1.0f, 0.90f, 1.0f),
        new Color(0.96f, 0.98f, 1.0f, 1.0f)
    };
    private static final Color TEXT_COLOR = new Color();
    private static final Color BACKGROUND_COLOR = new Color();

    private static int clampTheme(int value) {
        return value < 0 ? 0 : (value >= THEME_COUNT ? THEME_COUNT - 1 : value);
    }

    public static int getEffectivePalette() {
        if (CFG.settingsGD.UI_CUSTOM_MIX && CFG.settingsGD.UI_MOD_PALETTE >= 0) {
            return clampTheme(CFG.settingsGD.UI_MOD_PALETTE);
        }
        return clampTheme(CFG.settingsGD.UI_THEME);
    }

    private static int module(int overrideValue, int[] presetDefaults, int palette) {
        if (CFG.settingsGD.UI_CUSTOM_MIX && overrideValue >= 0) {
            return clampTheme(overrideValue);
        }
        return presetDefaults[palette];
    }

    public static int getEffectiveBackgroundStyle() {
        return module(CFG.settingsGD.UI_MOD_BACKGROUND, DEFAULT_BG, getEffectivePalette());
    }

    public static int getEffectivePanelStyle() {
        return module(CFG.settingsGD.UI_MOD_PANEL, DEFAULT_PANEL, getEffectivePalette());
    }

    public static int getEffectiveButtonStyle() {
        return module(CFG.settingsGD.UI_MOD_BUTTON, DEFAULT_BUTTON, getEffectivePalette());
    }

    public static int getEffectiveSliderStyle() {
        return module(CFG.settingsGD.UI_MOD_SLIDER, DEFAULT_SLIDER, getEffectivePalette());
    }

    public static int getEffectiveTextStyle() {
        int palette = getEffectivePalette();
        int style = module(CFG.settingsGD.UI_MOD_TEXT, DEFAULT_TEXT, palette);
        return style > 2 ? 2 : style;
    }

    public static Color getPrimaryColor() {
        if (!CFG.settingsGD.BETTER_UI) return Color.WHITE;
        return PRIMARY[getEffectivePalette()];
    }

    public static Color getSecondaryColor() {
        if (!CFG.settingsGD.BETTER_UI) return Color.GRAY;
        return SECONDARY[getEffectivePalette()];
    }

    public static Color getBackgroundColor(float alpha) {
        if (!CFG.settingsGD.BETTER_UI) return BACKGROUND_COLOR.set(0.0f, 0.0f, 0.0f, alpha);
        Color c = BACKGROUND[getEffectivePalette()];
        return BACKGROUND_COLOR.set(c.r, c.g, c.b, alpha);
    }

    public static Color getTextColor() {
        if (!CFG.settingsGD.BETTER_UI) return Color.WHITE;
        int palette = getEffectivePalette();
        Color c = TEXT[palette];
        if (getEffectiveTextStyle() == 1) return TEXT_COLOR.set(1.0f, 1.0f, 1.0f, 1.0f);
        if (getEffectiveTextStyle() == 2) return TEXT_COLOR.set(PRIMARY[palette].r, PRIMARY[palette].g, PRIMARY[palette].b, 1.0f);
        return TEXT_COLOR.set(c.r, c.g, c.b, 1.0f);
    }

    public static void drawAdvancedBackground(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean clearBG) {
        if (!CFG.settingsGD.BETTER_UI) return;
        if (clearBG) {
            oSB.setColor(getBackgroundColor(1.0f));
            Images.pix.draw(oSB, iTranslateX, iTranslateY, CFG.GAMEWIDTH, CFG.GAMEHEIGHT);
        }
        Color primary = getPrimaryColor();
        Color secondary = getSecondaryColor();
        int style = getEffectiveBackgroundStyle();
        switch (style) {
            case 1: { // diagonal royal stripes
                oSB.setColor(primary.r, primary.g, primary.b, 0.04f);
                for (int i = -CFG.GAMEHEIGHT; i < CFG.GAMEWIDTH; i += 96) {
                    IMGManager.getIMG(Images.arrow).drawO(oSB, iTranslateX + i, iTranslateY, 1, CFG.GAMEHEIGHT);
                }
                oSB.setColor(secondary.r, secondary.g, secondary.b, 0.09f);
                IMGManager.getIMG(Images.gradient).drawO(oSB, iTranslateX, iTranslateY, CFG.GAMEWIDTH, CFG.GAMEHEIGHT);
                break;
            }
            case 2: { // crimson vignette + banner lines
                oSB.setColor(primary.r, primary.g, primary.b, 0.06f);
                IMGManager.getIMG(Images.gradient).drawO(oSB, iTranslateX, iTranslateY, CFG.GAMEWIDTH, CFG.GAMEHEIGHT);
                oSB.setColor(primary.r, primary.g, primary.b, 0.22f);
                Images.pix.draw(oSB, iTranslateX, iTranslateY, CFG.GAMEWIDTH, 4);
                Images.pix.draw(oSB, iTranslateX, iTranslateY + CFG.GAMEHEIGHT - 4, CFG.GAMEWIDTH, 4);
                break;
            }
            case 3: { // imperial parchment rules
                oSB.setColor(primary.r, primary.g, primary.b, 0.03f);
                Images.pix.draw(oSB, iTranslateX, iTranslateY, CFG.GAMEWIDTH, CFG.GAMEHEIGHT);
                oSB.setColor(secondary.r, secondary.g, secondary.b, 0.10f);
                for (int i = 24; i < CFG.GAMEHEIGHT; i += 48) {
                    Images.pix.draw(oSB, iTranslateX, iTranslateY + i, CFG.GAMEWIDTH, 1);
                }
                oSB.setColor(primary.r, primary.g, primary.b, 0.12f);
                Images.pix.draw(oSB, iTranslateX + 12, iTranslateY + 12, CFG.GAMEWIDTH - 24, 2);
                Images.pix.draw(oSB, iTranslateX + 12, iTranslateY + CFG.GAMEHEIGHT - 14, CFG.GAMEWIDTH - 24, 2);
                break;
            }
            case 4: { // terminal scanlines + dot grid
                oSB.setColor(primary.r, primary.g, primary.b, 0.035f);
                for (int i = 0; i < CFG.GAMEHEIGHT; i += 6) {
                    Images.pix.draw(oSB, iTranslateX, iTranslateY + i, CFG.GAMEWIDTH, 1);
                }
                oSB.setColor(primary.r, primary.g, primary.b, 0.16f);
                for (int x = 20; x < CFG.GAMEWIDTH; x += 60) {
                    for (int y = 20; y < CFG.GAMEHEIGHT; y += 60) {
                        Images.pix.draw(oSB, iTranslateX + x, iTranslateY + y, 2, 2);
                    }
                }
                break;
            }
            case 5: { // minimal frost: soft single wash
                oSB.setColor(primary.r, primary.g, primary.b, 0.025f);
                Images.pix.draw(oSB, iTranslateX, iTranslateY, CFG.GAMEWIDTH, CFG.GAMEHEIGHT);
                oSB.setColor(primary.r, primary.g, primary.b, 0.06f);
                IMGManager.getIMG(Images.gradient).drawO(oSB, iTranslateX, iTranslateY, CFG.GAMEWIDTH, CFG.GAMEHEIGHT);
                break;
            }
            default: { // cyber grid
                oSB.setColor(primary.r, primary.g, primary.b, 0.05f);
                Images.pix.draw(oSB, iTranslateX, iTranslateY, CFG.GAMEWIDTH, CFG.GAMEHEIGHT);
                int gridSize = 100;
                oSB.setColor(primary.r, primary.g, primary.b, 0.03f);
                for (int i = 0; i < CFG.GAMEWIDTH; i += gridSize) {
                    IMGManager.getIMG(Images.line32Vertical).drawO(oSB, i + iTranslateX, iTranslateY, 1, CFG.GAMEHEIGHT);
                }
                for (int i = 0; i < CFG.GAMEHEIGHT; i += gridSize) {
                    IMGManager.getIMG(Images.line32Off1).drawO(oSB, iTranslateX, i + iTranslateY, CFG.GAMEWIDTH, 1);
                }
                oSB.setColor(primary.r, primary.g, primary.b, 0.15f);
                IMGManager.getIMG(Images.gradient).drawO(oSB, iTranslateX, iTranslateY, CFG.GAMEWIDTH, CFG.GAMEHEIGHT);
                break;
            }
        }
        CFG.setRenderO(true);
    }

    public static void drawBetterMenuBG(SpriteBatch oSB, int posX, int posY, int width, int height) {
        if (!CFG.settingsGD.BETTER_UI) return;
        Color bg = getBackgroundColor(0.92f);
        Color primary = getPrimaryColor();
        Color secondary = getSecondaryColor();
        oSB.setColor(bg);
        Images.pix.draw(oSB, posX, posY, width, height);
        switch (getEffectivePanelStyle()) {
            case 1: // solid with top accent
                oSB.setColor(primary.r, primary.g, primary.b, 0.35f);
                Images.pix.draw(oSB, posX, posY, width, 3);
                break;
            case 2: // framed double border
                oSB.setColor(primary.r, primary.g, primary.b, 0.65f);
                Images.pix.draw(oSB, posX, posY, width, 2);
                Images.pix.draw(oSB, posX, posY + height - 2, width, 2);
                Images.pix.draw(oSB, posX, posY, 2, height);
                Images.pix.draw(oSB, posX + width - 2, posY, 2, height);
                oSB.setColor(secondary.r, secondary.g, secondary.b, 0.35f);
                Images.pix.draw(oSB, posX + 5, posY + 5, width - 10, 1);
                Images.pix.draw(oSB, posX + 5, posY + height - 6, width - 10, 1);
                break;
            case 3: // parchment paper with rules
                oSB.setColor(secondary.r, secondary.g, secondary.b, 0.14f);
                for (int i = 40; i < height; i += 80) Images.pix.draw(oSB, posX + 8, posY + i, width - 16, 1);
                oSB.setColor(primary.r, primary.g, primary.b, 0.55f);
                Images.pix.draw(oSB, posX, posY, width, 2);
                Images.pix.draw(oSB, posX, posY + height - 2, width, 2);
                break;
            case 4: // terminal panel with left accent + scanlines
                oSB.setColor(primary.r, primary.g, primary.b, 0.7f);
                Images.pix.draw(oSB, posX, posY, 3, height);
                oSB.setColor(primary.r, primary.g, primary.b, 0.05f);
                for (int i = 8; i < height; i += 12) Images.pix.draw(oSB, posX + 3, posY + i, width - 3, 1);
                break;
            case 5: // glass panel: thin 1px frame + subtle top wash
                oSB.setColor(primary.r, primary.g, primary.b, 0.25f);
                Images.pix.draw(oSB, posX, posY, width, 1);
                Images.pix.draw(oSB, posX, posY + height - 1, width, 1);
                Images.pix.draw(oSB, posX, posY, 1, height);
                Images.pix.draw(oSB, posX + width - 1, posY, 1, height);
                oSB.setColor(primary.r, primary.g, primary.b, 0.05f);
                Images.pix.draw(oSB, posX, posY, width, Math.min(32, height));
                break;
            default: // cyber striped
                oSB.setColor(primary.r, primary.g, primary.b, 0.03f);
                for (int i = 40; i < height; i += 80) Images.pix.draw(oSB, posX, posY + i, width, 1);
                break;
        }
    }

    public static void drawBetterButtonBorder(SpriteBatch oSB, int posX, int posY, int width, int height, boolean isHovered, boolean isActive, boolean isClickable) {
        if (!isClickable) return;
        Color primary = getPrimaryColor();
        Color secondary = getSecondaryColor();
        float a = (isHovered || isActive) ? 1.0f : 0.75f;
        switch (getEffectiveButtonStyle()) {
            case 1: // thick frame
                oSB.setColor(primary.r, primary.g, primary.b, a);
                Images.pix.draw(oSB, posX, posY, width, 3);
                Images.pix.draw(oSB, posX, posY + height - 3, width, 3);
                Images.pix.draw(oSB, posX, posY, 3, height);
                Images.pix.draw(oSB, posX + width - 3, posY, 3, height);
                if (isHovered || isActive) {
                    oSB.setColor(secondary.r, secondary.g, secondary.b, 0.18f);
                    Images.pix.draw(oSB, posX + 3, posY + 3, width - 6, height - 6);
                }
                break;
            case 2: // corner brackets
                int c = Math.min(18, Math.min(width, height) / 3);
                oSB.setColor(primary.r, primary.g, primary.b, a);
                Images.pix.draw(oSB, posX, posY, c, 2);
                Images.pix.draw(oSB, posX, posY, 2, c);
                Images.pix.draw(oSB, posX + width - c, posY, c, 2);
                Images.pix.draw(oSB, posX + width - 2, posY, 2, c);
                Images.pix.draw(oSB, posX, posY + height - 2, c, 2);
                Images.pix.draw(oSB, posX, posY + height - c, 2, c);
                Images.pix.draw(oSB, posX + width - c, posY + height - 2, c, 2);
                Images.pix.draw(oSB, posX + width - 2, posY + height - c, 2, c);
                break;
            case 3: // underline only
                oSB.setColor(primary.r, primary.g, primary.b, a);
                Images.pix.draw(oSB, posX, posY + height - 2, width, 2);
                if (isHovered || isActive) {
                    oSB.setColor(primary.r, primary.g, primary.b, 0.12f);
                    Images.pix.draw(oSB, posX, posY, width, height);
                }
                break;
            case 4: // double frame
                oSB.setColor(primary.r, primary.g, primary.b, a);
                Images.pix.draw(oSB, posX, posY, width, 2);
                Images.pix.draw(oSB, posX, posY + height - 2, width, 2);
                Images.pix.draw(oSB, posX, posY, 2, height);
                Images.pix.draw(oSB, posX + width - 2, posY, 2, height);
                oSB.setColor(secondary.r, secondary.g, secondary.b, a * 0.6f);
                Images.pix.draw(oSB, posX + 4, posY + 4, width - 8, 1);
                Images.pix.draw(oSB, posX + 4, posY + height - 5, width - 8, 1);
                Images.pix.draw(oSB, posX + 4, posY + 4, 1, height - 8);
                Images.pix.draw(oSB, posX + width - 5, posY + 4, 1, height - 8);
                break;
            case 5: // terminal left accent
                oSB.setColor(primary.r, primary.g, primary.b, a);
                Images.pix.draw(oSB, posX, posY, 4, height);
                oSB.setColor(secondary.r, secondary.g, secondary.b, 0.2f);
                Images.pix.draw(oSB, posX + 4, posY + height - 1, width - 4, 1);
                if (isHovered || isActive) {
                    oSB.setColor(primary.r, primary.g, primary.b, 0.14f);
                    Images.pix.draw(oSB, posX + 4, posY, width - 4, height);
                }
                break;
            default: // cyber thin frame
                oSB.setColor(primary.r, primary.g, primary.b, a);
                Images.pix.draw(oSB, posX, posY, width, 2);
                Images.pix.draw(oSB, posX, posY + height - 2, width, 2);
                Images.pix.draw(oSB, posX, posY, 2, height);
                Images.pix.draw(oSB, posX + width - 2, posY, 2, height);
                if (isHovered || isActive) {
                    oSB.setColor(primary.r, primary.g, primary.b, 0.15f);
                    Images.pix.draw(oSB, posX + 2, posY + 2, width - 4, height - 4);
                }
                break;
        }
    }

    public static void drawBetterSlider(SpriteBatch oSB, int posX, int posY, int width, int height, int currentPosX, int diffX, boolean isHovered, boolean isActive, Color colorLeft) {
        if (!CFG.settingsGD.BETTER_UI) return;
        Color primary = getPrimaryColor();
        Color bg = getBackgroundColor(0.8f);
        oSB.setColor(bg);
        Images.pix.draw(oSB, posX, posY, width, height);
        int fillW = Math.max(0, Math.min(width, currentPosX + diffX));
        int style = getEffectiveSliderStyle();
        if (style != 3) {
            oSB.setColor(colorLeft.r, colorLeft.g, colorLeft.b, style == 4 ? 0.75f : 0.6f);
            Images.pix.draw(oSB, posX, posY, fillW, height);
        }
        switch (style) {
            case 1: // thick frame + solid handle
                oSB.setColor(primary.r, primary.g, primary.b, (isHovered || isActive) ? 1.0f : 0.75f);
                Images.pix.draw(oSB, posX, posY, width, 3);
                Images.pix.draw(oSB, posX, posY + height - 3, width, 3);
                Images.pix.draw(oSB, posX + fillW - 3, posY - 2, 6, height + 4);
                break;
            case 2: // segmented ticks
                oSB.setColor(primary.r, primary.g, primary.b, (isHovered || isActive) ? 1.0f : 0.65f);
                Images.pix.draw(oSB, posX, posY, width, 2);
                for (int i = 0; i < width; i += 16) {
                    Images.pix.draw(oSB, posX + i, posY + height - 6, 1, 6);
                }
                Images.pix.draw(oSB, posX + fillW - 2, posY, 4, height);
                break;
            case 3: // underline slider
                oSB.setColor(primary.r, primary.g, primary.b, 0.3f);
                Images.pix.draw(oSB, posX, posY + height - 2, width, 2);
                oSB.setColor(primary.r, primary.g, primary.b, 1.0f);
                Images.pix.draw(oSB, posX, posY + height - 3, fillW, 3);
                Images.pix.draw(oSB, posX + fillW - 3, posY + height - 8, 6, 8);
                break;
            case 4: // glowing fill
                oSB.setColor(primary.r, primary.g, primary.b, 0.2f);
                Images.pix.draw(oSB, posX, posY - 2, fillW, height + 4);
                oSB.setColor(primary.r, primary.g, primary.b, 1.0f);
                Images.pix.draw(oSB, posX, posY, width, 1);
                Images.pix.draw(oSB, posX, posY + height - 1, width, 1);
                Images.pix.draw(oSB, posX + fillW - 2, posY - 3, 4, height + 6);
                break;
            case 5: // flat minimal
                oSB.setColor(primary.r, primary.g, primary.b, 0.9f);
                Images.pix.draw(oSB, posX + fillW - 2, posY, 4, height);
                break;
            default: // cyber bordered bar
                oSB.setColor(primary.r, primary.g, primary.b, (isHovered || isActive) ? 1.0f : 0.75f);
                Images.pix.draw(oSB, posX, posY, width, 2);
                Images.pix.draw(oSB, posX, posY + height - 2, width, 2);
                Images.pix.draw(oSB, posX, posY, 2, height);
                Images.pix.draw(oSB, posX + width - 2, posY, 2, height);
                oSB.setColor(primary.r, primary.g, primary.b, 1.0f);
                Images.pix.draw(oSB, posX + fillW - 2, posY - 2, 4, height + 4);
                break;
        }
        if (isHovered || isActive) {
            oSB.setColor(primary.r, primary.g, primary.b, 0.16f);
            Images.pix.draw(oSB, posX, posY, fillW, height);
        }
    }

    public static void drawBetterArrow(SpriteBatch oSB, int posX, int posY, int width, int height, boolean isHovered, boolean isActive, boolean right) {
        if (!CFG.settingsGD.BETTER_UI) return;
        Color primary = getPrimaryColor();
        oSB.setColor(primary.r, primary.g, primary.b, (isHovered || isActive) ? 1.0f : 0.6f);
        IMGManager.getIMG(Images.arrow).drawO(oSB, posX + width / 2 - IMGManager.getIMG(Images.arrow).getWidth() / 2, posY + height / 2 - IMGManager.getIMG(Images.arrow).getHeight() / 2, right, false);
        if (isActive) {
            oSB.setColor(primary.r, primary.g, primary.b, 0.3f);
            Images.pix.draw(oSB, posX, posY, width, height);
        }
    }
}
