package age.of.civilizations2.jakowski.lukasz.Button.Build;

import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.IMGManager;
import age.of.civilizations2.jakowski.lukasz.Images;
import age.of.civilizations2.jakowski.lukasz.Renderer;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * R14.10 classic native dropdown trigger using the game's own arDown sprite.
 * Popup options are appended as native Button_Build_Text elements so they are
 * drawn last (topmost) and win hit-testing through the existing MenuManager.
 */
public class Button_Build_Dropdown extends Button_Build_Text {
    public boolean expanded = false;

    public Button_Build_Dropdown(String sText, int iPosX, int iPosY, int iWidth, int iHeight, boolean isClickable, int id) {
        super(sText, iPosX, iPosY, iWidth, iHeight, isClickable, id);
    }

    @Override
    public void drawTextE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive) {
        Renderer.drawTextWithShadow(oSB, this.fontID, this.getTextE(), this.getPosXE() + CFG.PADD + iTranslateX,
                this.getPosY() + this.getHeightE() / 2 - this.getTextHeight() / 2 + iTranslateY, this.getColorE(isActive));
        oSB.setColor(Color.WHITE);
        IMGManager.getIMG(Images.arDown).drawO(oSB,
                this.getPosXE() + this.getWidthE() - CFG.PADD * 2 - IMGManager.getIMG(Images.arDown).getWidth() + iTranslateX,
                this.getPosY() + this.getHeightE() / 2 - IMGManager.getIMG(Images.arDown).getHeight() / 2 + iTranslateY);
    }
}
