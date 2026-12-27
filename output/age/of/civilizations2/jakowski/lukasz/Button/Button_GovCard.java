package age.of.civilizations2.jakowski.lukasz.Button;

import age.of.civilizations2.jakowski.lukasz.BetterUI_Manager;
import age.of.civilizations2.jakowski.lukasz.Button.Game.Button_Game;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Ideology;
import age.of.civilizations2.jakowski.lukasz.Images;
import age.of.civilizations2.jakowski.lukasz.Renderer;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** R14.32 modern flat card row for the government picker. */
public class Button_GovCard extends Button_Game {
    public final int govID;
    private final boolean selected;
    private final boolean current;
    private final boolean available;

    public Button_GovCard(int govID, String text, int x, int y, int w, int h,
                          boolean selected, boolean current, boolean available) {
        super(text, -1, x, y, w, h, available || current);
        this.govID = govID;
        this.selected = selected;
        this.current = current;
        this.available = available || current;
        this.setClickable(available || current);
        this.fontID = CFG.FONT_REGULAR_SMALL;
    }

    @Override
    public void drawButtonBGE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive) {
        Ideology gov = CFG.ideologiesMgr.getIdeologyID(this.govID);
        Color accent = gov.getColor();
        int x = this.getPosXE() + iTranslateX;
        int y = this.getPosY() + iTranslateY;
        int w = this.getWidthE();
        int h = this.getHeightE();
        if (CFG.settingsGD.BETTER_UI) {
            Color primary = BetterUI_Manager.getPrimaryColor();
            if (this.selected) {
                oSB.setColor(primary.r, primary.g, primary.b, 0.30f);
            } else if (this.getIsHovered()) {
                oSB.setColor(primary.r, primary.g, primary.b, 0.18f);
            } else {
                oSB.setColor(BetterUI_Manager.getBackgroundColor(this.available ? 0.82f : 0.45f));
            }
            Images.pix.draw(oSB, x, y, w, h);
            oSB.setColor(accent.r, accent.g, accent.b, this.available ? 0.95f : 0.35f);
            Images.pix.draw(oSB, x, y, 4, h);
            oSB.setColor(primary.r, primary.g, primary.b, this.selected ? 0.85f : (this.getIsHovered() ? 0.5f : 0.22f));
            Images.pix.draw(oSB, x, y, w, 1);
            Images.pix.draw(oSB, x, y + h - 1, w, 1);
        } else {
            if (this.selected) {
                oSB.setColor(0.20f, 0.34f, 0.48f, 0.95f);
            } else if (this.getIsHovered()) {
                oSB.setColor(0.13f, 0.23f, 0.33f, 0.95f);
            } else {
                oSB.setColor(0.07f, 0.13f, 0.20f, 0.82f);
            }
            Images.pix.draw(oSB, x, y, w, h);
            oSB.setColor(accent.r, accent.g, accent.b, this.available ? 0.95f : 0.35f);
            Images.pix.draw(oSB, x, y, 4, h);
            oSB.setColor(0.24f, 0.38f, 0.52f, this.selected ? 0.9f : 0.45f);
            Images.pix.draw(oSB, x, y, w, 1);
            Images.pix.draw(oSB, x, y + h - 1, w, 1);
        }
        oSB.setColor(Color.WHITE);
    }

    @Override
    public void drawTextE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive) {
        Ideology gov = CFG.ideologiesMgr.getIdeologyID(this.govID);
        int x = this.getPosXE() + iTranslateX;
        int y = this.getPosY() + iTranslateY;
        int h = this.getHeightE();
        int crownW = gov.getCrownImageScaled().getWidth();
        int crownH = gov.getCrownImageScaled().getHeight();
        if (this.available) {
            gov.getCrownImageScaled().drawO(oSB, x + CFG.PADD * 2, y + h / 2 - crownH / 2);
        }
        int textX = x + CFG.PADD * 2 + crownW + CFG.PADD;
        int reserve = (this.current || this.selected) ? 10 : 2;
        int maxW = Math.max(16, this.getWidthE() - (textX - x) - CFG.PADD - reserve);
        Color col;
        if (!this.available) {
            col = new Color(0.55f, 0.58f, 0.62f, 0.65f);
        } else if (this.current) {
            col = CFG.COLOR_TEXT_GREEN;
        } else if (this.selected) {
            col = Color.WHITE;
        } else {
            col = new Color(0.86f, 0.90f, 0.94f, 1.0f);
        }
        Renderer.drawTextFitted(oSB, CFG.FONT_REGULAR_SMALL, this.getTextE(), textX,
                y + h / 2 - CFG.TEXT_HEIGHT_DEFAULT_SMALL / 2, maxW, col, true);
        if (this.selected || this.current) {
            Color badge = this.current ? CFG.COLOR_TEXT_GREEN : BetterUI_Manager.getPrimaryColor();
            oSB.setColor(badge.r, badge.g, badge.b, 0.95f);
            Images.pix.draw(oSB, x + this.getWidthE() - CFG.PADD - 5, y + h / 2 - 3, 4, 6);
            oSB.setColor(Color.WHITE);
        }
    }
}
