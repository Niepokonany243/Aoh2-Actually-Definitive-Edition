package age.of.civilizations2.jakowski.lukasz.Sliders;

import age.of.civilizations2.jakowski.lukasz.BetterUI_Manager;
import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.IdeologiesManager;
import com.badlogic.gdx.graphics.Color;

/** R14.32 0-100 government intensity slider with tier label (Mild -> Extreme). */
public class Slider_GovIntensity extends Slider {
    public Slider_GovIntensity(String sText, int x, int y, int w, int h, int current) {
        this.initSlider(sText, x, y, w, h, IdeologiesManager.INTENSITY_MIN, IdeologiesManager.INTENSITY_MAX,
                Math.max(IdeologiesManager.INTENSITY_MIN, Math.min(IdeologiesManager.INTENSITY_MAX, current)));
        this.fontID = CFG.FONT_BOLD_SMALL;
        this.updateTextWidth();
    }

    @Override
    public String getDrawText() {
        String label = this.getTextE() == null || this.getTextE().isEmpty() ? "Intensity" : this.getTextE();
        return label + ": " + IdeologiesManager.getIntensityTier(this.getCurr())
                + " (" + this.getCurr() + ")  x" + String.format(java.util.Locale.ROOT, "%.2f", IdeologiesManager.intensityFactor(this.getCurr()));
    }

    @Override
    public Color getColorLEFT() {
        if (CFG.settingsGD.BETTER_UI) return BetterUI_Manager.getPrimaryColor();
        return new Color(0.18f, 0.46f, 0.72f, 0.85f);
    }
}
