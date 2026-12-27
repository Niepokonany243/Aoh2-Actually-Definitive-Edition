package age.of.civilizations2.jakowski.lukasz.Button;

import age.of.civilizations2.jakowski.lukasz.BetterUI_Manager;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Images;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** R14.32 subtle panel surface behind the government list / detail effect grid. */
public class Button_GovPanel extends MenuElemUI {
    public Button_GovPanel(int x, int y, int w, int h) {
        this.setPosX(x);
        this.setPosY(y);
        this.setWidthE(w);
        this.setHeightE(h);
        this.setClickable(false);
        this.setVisibleE(true);
        this.typeOfMenuElemUI = MenuElemUI.TypeOfMenuElemUI.TEXT;
    }

    @Override
    public void drawE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive, boolean scrollableY) {
        int x = this.getPosXE() + iTranslateX;
        int y = this.getPosY() + iTranslateY;
        int w = this.getWidthE();
        int h = this.getHeightE();
        if (CFG.settingsGD.BETTER_UI) {
            Color bg = BetterUI_Manager.getBackgroundColor(0.55f);
            Color primary = BetterUI_Manager.getPrimaryColor();
            oSB.setColor(bg.r, bg.g, bg.b, 0.72f);
            Images.pix.draw(oSB, x, y, w, h);
            oSB.setColor(primary.r, primary.g, primary.b, 0.28f);
            Images.pix.draw(oSB, x, y, w, 1);
            Images.pix.draw(oSB, x, y + h - 1, w, 1);
            Images.pix.draw(oSB, x, y, 1, h);
            Images.pix.draw(oSB, x + w - 1, y, 1, h);
        } else {
            CFG.drawRectInfoBox_Left_Title(oSB, x, y, w, h);
        }
        oSB.setColor(Color.WHITE);
    }
}
