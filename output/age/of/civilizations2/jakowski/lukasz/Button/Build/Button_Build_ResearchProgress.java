package age.of.civilizations2.jakowski.lukasz.Button.Build;

import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.IMGManager;
import age.of.civilizations2.jakowski.lukasz.Images;
import age.of.civilizations2.jakowski.lukasz.Renderer;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * R14.20 native animated research progress bar for the single active project.
 *
 * Uses only classic native assets (sliderGradient, gradient, line32Off1,
 * pattern) and a real time-driven fill/shimmer animation; no placeholder icons.
 */
public class Button_Build_ResearchProgress extends Button_Build_Text {
    private long lastAnimMs = 0L;
    private float shownFraction = 0.0f;

    public Button_Build_ResearchProgress(String sText, int iPosX, int iPosY, int iWidth, int iHeight, boolean isClickable, int id) {
        super(sText, iPosX, iPosY, iWidth, iHeight, isClickable, id);
    }

    public void setShownFraction(float f) {
        this.shownFraction = Math.max(0.0f, Math.min(1.0f, f));
    }

    @Override
    public void drawButtonBGE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive) {
        super.drawButtonBGE(oSB, iTranslateX, iTranslateY, isActive);
        long now = System.currentTimeMillis();
        float dt = lastAnimMs == 0L ? 0.0f : Math.min(0.1f, (now - lastAnimMs) / 1000.0f);
        lastAnimMs = now;
        // Smooth interpolation gives a visible animated fill even when progress
        // only advances once per turn.
        shownFraction += (targetFraction - shownFraction) * Math.min(1.0f, dt * 6.0f + (dt == 0.0f ? 1.0f : 0.0f));
        if (Math.abs(targetFraction - shownFraction) < 0.001f) shownFraction = targetFraction;

        int barH = Math.max(4, this.getHeightE() / 5);
        int barY = this.getPosY() + this.getHeightE() - CFG.PADD - barH + iTranslateY;
        int barX = this.getPosXE() + CFG.PADD + iTranslateX;
        int barW = Math.max(1, this.getWidthE() - CFG.PADD * 2);
        int fillW = (int)(barW * shownFraction);

        // Native track
        oSB.setColor(new Color(0.0f, 0.0f, 0.0f, 0.55f));
        IMGManager.getIMG(Images.gradient).drawO(oSB, barX, barY, barW, barH);
        oSB.setColor(Color.WHITE);
        if (fillW > 0) {
            // Native gradient fill, animated toward the current target.
            oSB.setColor(CFG.COLOR_POSITIVE);
            IMGManager.getIMG(Images.sliderGradient).drawO(oSB, barX, barY, fillW, barH);
            oSB.setColor(Color.WHITE);
            // Animated shimmer sweeping across the filled bar.
            float sweep = (float)(now % 1400L) / 1400.0f;
            int shimmerX = barX + (int)(fillW * sweep) - CFG.PADD * 2;
            int shimmerW = Math.min(fillW, Math.max(CFG.PADD * 2, fillW / 6));
            if (shimmerX + shimmerW > barX + fillW) shimmerW = Math.max(0, barX + fillW - shimmerX);
            if (shimmerW > 0 && shimmerX >= barX) {
                oSB.setColor(new Color(1.0f, 1.0f, 1.0f, 0.28f));
                IMGManager.getIMG(Images.pattern).drawO(oSB, shimmerX, barY, shimmerW, barH);
            }
        }
        oSB.setColor(new Color(0.0f, 0.0f, 0.0f, 0.7f));
        IMGManager.getIMG(Images.line32Off1).drawO(oSB, barX, barY + barH - 1 - IMGManager.getIMG(Images.line32Off1).getHeight(), barW, 1);
        oSB.setColor(Color.WHITE);
        if (targetFraction > 0.0f && targetFraction < 1.0f) CFG.setRenderO(true);
    }

    @Override
    public void drawTextE(SpriteBatch oSB, int iTranslateX, int iTranslateY, boolean isActive) {
        Renderer.drawTextWithShadow(oSB, this.fontID, this.getTextE(),
                this.getPosXE() + CFG.PADD + iTranslateX,
                this.getPosY() + (this.getHeightE() - barHeight()) / 2 - this.getTextHeight() / 2 + iTranslateY,
                this.getColorE(isActive));
    }

    private int barHeight() {
        return Math.max(4, this.getHeightE() / 5);
    }

    public void setProgress(long progress, long price) {
        this.targetFraction = price > 0 ? Math.min(1.0f, (float)progress / (float)price) : 0.0f;
    }

    private float targetFraction = 0.0f;
}
