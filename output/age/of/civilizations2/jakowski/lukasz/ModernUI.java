package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.Button.NewGame.Button_NewGameStyle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * Theme-aware modern flat UI primitives (R13.95): cards, pills/badges,
 * progress bars, category tabs and guaranteed-fit text.
 *
 * Uses only the existing 1x1 white pixel texture and the active BetterUI
 * palette, so it works on desktop + Android with zero new assets and respects
 * all 6 UI Design Studio themes plus modular mixing.
 */
public final class ModernUI {
    public static final Color GOOD = new Color(0.28f, 0.82f, 0.52f, 1.0f);
    public static final Color WARN = new Color(0.98f, 0.74f, 0.24f, 1.0f);
    public static final Color BAD = new Color(0.92f, 0.38f, 0.38f, 1.0f);
    public static final Color INFO = new Color(0.38f, 0.72f, 0.98f, 1.0f);

    private static final Color TMP = new Color();
    private static final Color SHADOW = new Color(0.0f, 0.0f, 0.0f, 0.28f);
    private static final Color HAIRLINE = new Color(1.0f, 1.0f, 1.0f, 0.09f);

    private ModernUI() {}

    /** Truncate with an ellipsis so a label never overflows its container. */
    public static String fitText(String text, int fontID, int maxWidth) {
        if (text == null || text.isEmpty()) return "";
        int max = Math.max(24, maxWidth);
        int full = CFG.getGlyphWidth(CFG.fontMain.get(fontID), text);
        if (full == 0 || full <= max) return text;
        String suffix = "...";
        int lo = 0, hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (CFG.getGlyphWidth(CFG.fontMain.get(fontID), text.substring(0, mid) + suffix) <= max) lo = mid;
            else hi = mid - 1;
        }
        return text.substring(0, Math.max(0, lo)) + suffix;
    }

    public static void rect(SpriteBatch oSB, int x, int y, int w, int h, Color c) {
        if (w <= 0 || h <= 0) return;
        oSB.setColor(c);
        Images.pix.draw(oSB, x, y, w, h);
    }

    /** Modern layered card: shadow, tinted surface, hairline top, accent left rail. */
    public static void drawCard(SpriteBatch oSB, int x, int y, int w, int h,
            boolean selected, boolean hovered, Color accent) {
        int pad = Math.max(2, CFG.PADD / 2);
        rect(oSB, x + 2, y - 2, w, h, SHADOW);
        Color bg = BetterUI_Manager.getBackgroundColor(selected ? 0.92f : (hovered ? 0.86f : 0.74f));
        TMP.set(bg.r + (hovered ? 0.04f : 0.0f), bg.g + (hovered ? 0.04f : 0.0f),
                bg.b + (hovered ? 0.05f : 0.0f), bg.a);
        rect(oSB, x, y, w, h, TMP);
        rect(oSB, x, y + h - 1, w, 1, HAIRLINE);
        if (selected) {
            rect(oSB, x, y, w, 2, accent);
            rect(oSB, x, y, 3, h, accent);
        } else {
            rect(oSB, x, y, 2, h, hovered ? accent : BetterUI_Manager.getSecondaryColor());
        }
        rect(oSB, x + w - 1, y, 1, h, HAIRLINE);
    }

    /** Rounded-looking pill badge (flat center + corner caps), auto-fitted label. */
    public static void drawBadge(SpriteBatch oSB, int x, int y, int w, int h,
            String label, Color color, int fontID) {
        if (w <= 4 || h <= 2) return;
        int cap = Math.min(h / 2, 6);
        oSB.setColor(color);
        Images.pix.draw(oSB, x + cap, y, w - cap * 2, h);
        Images.pix.draw(oSB, x + cap / 2, y + 1, w - cap, h - 2);
        Images.pix.draw(oSB, x, y + cap, cap, h - cap * 2);
        Images.pix.draw(oSB, x + w - cap, y + cap, cap, h - cap * 2);
        String fit = fitText(label, fontID, w - 8);
        int tw = CFG.getGlyphWidth(CFG.fontMain.get(fontID), fit);
        int th = CFG.getGlyphHeight(CFG.fontMain.get(fontID), fit);
        Renderer.drawTextWithShadow(oSB, fontID, fit, x + (w - tw) / 2, y + (h - th) / 2, Color.WHITE);
        oSB.setColor(Color.WHITE);
    }

    /** Smooth progress bar with track, accent fill and percentage caption. */
    public static void drawProgressBar(SpriteBatch oSB, int x, int y, int w, int h, float pct, Color fill) {
        if (w <= 0 || h <= 0) return;
        float f = Math.max(0.0f, Math.min(1.0f, pct));
        rect(oSB, x, y, w, h, new Color(0.0f, 0.0f, 0.0f, 0.45f));
        int fw = (int)(w * f);
        if (fw > 0) rect(oSB, x, y, fw, h, fill);
        rect(oSB, x, y + h - 1, w, 1, HAIRLINE);
    }

    /** Modern card button with auto-fitted label, optional status badge and progress rail. */
    public static class ModernButton extends Button_NewGameStyle {
        private Color accent = BetterUI_Manager.getPrimaryColor();
        private Color badgeColor = null;
        private String badgeText = "";
        private float progress = -1.0f;
        private boolean selected = false;

        public ModernButton(String text, int x, int y, int w, int h, boolean clickable) {
            super(text, CFG.PADD * 2, x, y, w, h, clickable);
            this.setPinnedWidth(true);
        }

        public void setAccent(Color c) { this.accent = c == null ? BetterUI_Manager.getPrimaryColor() : c; }
        public void setBadge(String text, Color color) { this.badgeText = text == null ? "" : text; this.badgeColor = color; }
        public void setProgress(float pct) { this.progress = pct; }
        public void setSelected(boolean sel) { this.selected = sel; }

        @Override
        public void setTextE(String sText) {
            int avail = Math.max(24, this.getWidthE() - CFG.PADD * 4
                    - ((badgeText == null || badgeText.isEmpty()) ? 0 : Math.min(110, Math.max(46, badgeText.length() * 8))));
            super.setTextE(fitText(sText == null ? "" : sText, this.fontID, avail));
        }

        public void setRawText(String sText) {
            super.setTextE(sText == null ? "" : sText);
        }

        @Override
        public void drawButtonBGE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive) {
            int x = this.getPosXE() + iTranslateX;
            int y = this.getPosY() + iTranslateY;
            int w = this.getWidthE();
            int h = this.getHeightE();
            drawCard(oSB, x, y, w, h, selected || isActive, isActive, accent);
            if (progress >= 0.0f) {
                drawProgressBar(oSB, x + 2, y, w - 4, Math.max(2, h / 9), progress, accent);
            }
            if (badgeText != null && !badgeText.isEmpty() && badgeColor != null) {
                int bw = Math.min(104, Math.max(44, CFG.getGlyphWidth(CFG.fontMain.get(CFG.FONT_BOLD_SMALL), badgeText) + 14));
                int bh = Math.max(14, h - CFG.PADD);
                drawBadge(oSB, x + w - bw - CFG.PADD, y + (h - bh) / 2, bw, bh,
                        badgeText, badgeColor, CFG.FONT_BOLD_SMALL);
            }
        }
    }

    /** Modern card button with a native game building/category icon and dimmed locked state. */
    public static class ModernCardButton extends ModernButton {
        private int iconID = -1;
        private float dim = 0.0f;

        public ModernCardButton(String text, int x, int y, int w, int h, boolean clickable, int icon) {
            super(text, x, y, w, h, clickable);
            this.iconID = icon;
        }

        private int iconSlotWidth() {
            return this.iconID >= 0 ? Math.min(32, Math.max(18, this.getHeightE() - CFG.PADD * 2)) + CFG.PADD : 0;
        }

        @Override
        public int getTextPosElem() {
            return CFG.PADD * 2 + iconSlotWidth();
        }

        public void setIcon(int icon) { this.iconID = icon; }

        /** 0 = normal, 0.45 = researching, 0.65 = locked/not researched. */
        public void setDim(float amount) { this.dim = Math.max(0.0f, Math.min(0.8f, amount)); }

        @Override
        public void drawButtonBGE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive) {
            super.drawButtonBGE(oSB, iTranslateX, iTranslateY, isActive);
            int x = this.getPosXE() + iTranslateX;
            int y = this.getPosY() + iTranslateY;
            int h = this.getHeightE();
            if (this.iconID >= 0) {
                try {
                    Image img = IMGManager.getIMG(this.iconID);
                    int ih = Math.min(h - CFG.PADD, Math.max(14, h * 2 / 3));
                    int iw = (int)((float)img.getWidth() * ((float)ih / (float)Math.max(1, img.getHeight())));
                    iw = Math.min(iw, iconSlotWidth() - CFG.PADD);
                    oSB.setColor(1.0f, 1.0f, 1.0f, 1.0f - this.dim);
                    img.drawO(oSB, x + CFG.PADD * 2, y + (h - ih) / 2 - img.getHeight(), iw, ih);
                    oSB.setColor(Color.WHITE);
                } catch (Throwable ignore) { oSB.setColor(Color.WHITE); }
            }
            if (this.dim > 0.0f) {
                TMP.set(0.0f, 0.0f, 0.0f, this.dim * 0.55f);
                rect(oSB, x + 3, y, this.getWidthE() - 6, h, TMP);
            }
        }
    }

    /** Section divider / era header matching the modern card language. */
    public static void drawSectionHeader(SpriteBatch oSB, int x, int y, int w, int h,
            String title, Color accent) {
        rect(oSB, x, y, w, h, new Color(0.0f, 0.0f, 0.0f, 0.45f));
        rect(oSB, x, y, 3, h, accent);
        rect(oSB, x, y + h - 1, w, 1, HAIRLINE);
        Renderer.drawTextFittedCentered(oSB, CFG.FONT_BOLD_SMALL, title, x, y, w,
                y + (h - CFG.TEXT_HEIGHT_DEFAULT) / 2, accent, false);
    }
}
