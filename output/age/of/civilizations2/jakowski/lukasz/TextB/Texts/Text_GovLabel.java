package age.of.civilizations2.jakowski.lukasz.TextB.Texts;

import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Renderer;
import age.of.civilizations2.jakowski.lukasz.TextB.Text;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** R14.32 fixed-box fitted label with explicit color for the government picker. */
public class Text_GovLabel extends Text {
    private Color color;
    private final boolean alignCenter;

    public Text_GovLabel(String sText, int x, int y, int w, int h, int fontID, Color color, boolean alignCenter) {
        super(sText, alignCenter ? -1 : 0, x, y, w, h, fontID);
        this.color = color == null ? Color.WHITE : color;
        this.alignCenter = alignCenter;
        this.setPinnedWidth(true);
        this.setClickable(false);
        this.setHeightE(h);
    }

    public void setTextAndColor(String sText, Color c) {
        this.color = c == null ? Color.WHITE : c;
        this.setTextE(sText);
        this.setPinnedWidth(true);
    }

    @Override
    public Color getColor(boolean isActive) {
        return this.color;
    }

    @Override
    public void drawE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive, boolean scrollableY) {
        String text = this.sText == null ? "" : this.sText;
        int x = this.getPosXE() + iTranslateX;
        int y = this.getPosY() + iTranslateY + Math.max(0, (this.getHeightE() - CFG.TEXT_HEIGHT_DEFAULT_SMALL) / 2);
        if (this.alignCenter) {
            Renderer.drawTextFittedCentered(oSB, this.fontID, text, x, y, this.getWidthE(), y, this.color, true);
        } else {
            Renderer.drawTextFitted(oSB, this.fontID, text, x, y, Math.max(8, this.getWidthE()), this.color, true);
        }
    }
}
