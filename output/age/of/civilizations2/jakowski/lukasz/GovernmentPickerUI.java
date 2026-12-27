package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.Button.Button_GovCard;
import age.of.civilizations2.jakowski.lukasz.Button.Button_GovPanel;
import age.of.civilizations2.jakowski.lukasz.Button.Game.Button_Game;
import age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI;
import age.of.civilizations2.jakowski.lukasz.Sliders.Slider_GovIntensity;
import age.of.civilizations2.jakowski.lukasz.TextB.Texts.Text_GovLabel;
import com.badlogic.gdx.graphics.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * R14.33 shared modern government picker: two-column card list (left) + live
 * effects panel with overall + per-category intensity sliders (Economy,
 * Research, Military, Civic, Infrastructure) and Confirm/Cancel.
 */
public final class GovernmentPickerUI {
    /** Monotonic counter of real picker interactions (clicks/drags) for harness receipts. */
    public static int interactions = 0;

    public interface Listener {
        void onSelectGovernment(int govID);
        void onIntensityChanged(int overall, int[] categories);
        void onConfirm(int govID, int overall, int[] categories);
        void onCancel();
        boolean canConfirm(int govID, int overall, int[] categories);
    }

    public static final class Picker {
        public final List<MenuElemUI> elements;
        public final int width;
        public final int height;
        public final int currentGovID;
        public final int selectedGovID;
        public int selectedIntensity;
        public final int[] selectedCategories = new int[IdeologiesManager.CATEGORY_COUNT];
        private final Text_GovLabel[] effectLabels;
        private final Slider_GovIntensity masterSlider;
        private final Slider_GovIntensity[] categorySliders;
        private final Button_Game confirmButton;
        private final Listener listener;

        Picker(List<MenuElemUI> elements, int width, int height, int currentGovID, int selectedGovID,
               int selectedIntensity, int[] categories, Text_GovLabel[] effectLabels,
               Slider_GovIntensity masterSlider, Slider_GovIntensity[] categorySliders,
               Button_Game confirmButton, Listener listener) {
            this.elements = elements;
            this.width = width;
            this.height = height;
            this.currentGovID = currentGovID;
            this.selectedGovID = selectedGovID;
            this.selectedIntensity = Math.max(IdeologiesManager.INTENSITY_MIN,
                    Math.min(IdeologiesManager.INTENSITY_MAX, selectedIntensity));
            for (int i = 0; i < this.selectedCategories.length; ++i) {
                this.selectedCategories[i] = (categories != null && i < categories.length)
                        ? Math.max(IdeologiesManager.INTENSITY_MIN, Math.min(IdeologiesManager.INTENSITY_MAX, categories[i]))
                        : this.selectedIntensity;
            }
            this.effectLabels = effectLabels;
            this.masterSlider = masterSlider;
            this.categorySliders = categorySliders;
            this.confirmButton = confirmButton;
            this.listener = listener;
        }

        private void applyLabelsAndConfirm() {
            List<IdeologiesManager.EffectLine> lines = CFG.ideologiesMgr.describeEffects(this.selectedGovID, this.selectedCategories);
            for (int i = 0; i < this.effectLabels.length; ++i) {
                if (i >= lines.size() || this.effectLabels[i] == null) continue;
                IdeologiesManager.EffectLine el = lines.get(i);
                this.effectLabels[i].setTextAndColor(el.label + ": " + el.value, kindColor(el.kind));
            }
            boolean can = this.listener.canConfirm(this.selectedGovID, this.selectedIntensity, this.selectedCategories);
            this.confirmButton.setClickable(can);
            if (this.masterSlider != null && this.masterSlider.getCurr() != this.selectedIntensity) {
                this.masterSlider.setCurr(this.selectedIntensity);
            }
            for (int i = 0; i < this.categorySliders.length; ++i) {
                if (this.categorySliders[i] != null && this.categorySliders[i].getCurr() != this.selectedCategories[i]) {
                    this.categorySliders[i].setCurr(this.selectedCategories[i]);
                }
            }
        }

        /** Master intensity sets all 5 categories together. */
        public void refreshOverall(int overall) {
            this.selectedIntensity = Math.max(IdeologiesManager.INTENSITY_MIN,
                    Math.min(IdeologiesManager.INTENSITY_MAX, overall));
            for (int i = 0; i < this.selectedCategories.length; ++i) this.selectedCategories[i] = this.selectedIntensity;
            this.applyLabelsAndConfirm();
        }

        /** One category moves independently (can be pushed to Extreme while others stay mild). */
        public void refreshCategory(int category, int intensity) {
            if (category < 0 || category >= this.selectedCategories.length) return;
            this.selectedCategories[category] = Math.max(IdeologiesManager.INTENSITY_MIN,
                    Math.min(IdeologiesManager.INTENSITY_MAX, intensity));
            this.applyLabelsAndConfirm();
        }

        /** Backward-compatible single-intensity live refresh (sets all categories). */
        public void refreshLive(int intensity) {
            this.refreshOverall(intensity);
        }

        public int[] categoriesCopy() {
            int[] out = new int[this.selectedCategories.length];
            System.arraycopy(this.selectedCategories, 0, out, 0, out.length);
            return out;
        }
    }

    private GovernmentPickerUI() {}

    private static Color kindColor(int kind) {
        if (kind > 0) return CFG.COLOR_POSITIVE;
        if (kind < 0) return CFG.COLOR_NEGATIVE_2;
        return new Color(0.82f, 0.86f, 0.90f, 1.0f);
    }

    private static Color brighten(Color c) {
        return new Color(Math.min(1.0f, 0.45f + c.r * 0.55f),
                Math.min(1.0f, 0.45f + c.g * 0.55f),
                Math.min(1.0f, 0.45f + c.b * 0.55f), 1.0f);
    }

    private static String groupLabel(int g) {
        switch (g) {
            case 0: return "Democratic";
            case 1: return "Communist";
            case 2: return CFG.lang.get("Authoritarian");
            case 3: return CFG.lang.get("Uncivilized");
            default: return "Other";
        }
    }

    private static boolean isListed(int govID, List<Integer>[] groups) {
        for (List<Integer> g : groups) {
            for (Integer v : g) if (v.intValue() == govID) return true;
        }
        return false;
    }

    public static Picker build(int currentGovID, int selectedGovID, int selectedIntensity,
                               boolean[] available, boolean includeUncivilized,
                               String statusPrefix, String footerText, final Listener listener) {
        return build(currentGovID, selectedGovID, selectedIntensity, null, available, includeUncivilized,
                statusPrefix, footerText, listener);
    }

    public static Picker build(int currentGovID, int selectedGovID, int selectedIntensity,
                               int[] selectedCategories, boolean[] available, boolean includeUncivilized,
                               String statusPrefix, String footerText, final Listener listener) {
        final int outer = 8;
        final int gap = 8;
        final int width = Math.min(CFG.GAMEWIDTH - outer * 2, 960);
        final int innerW = width - outer * 2;
        final int leftW = (innerW - gap) * 54 / 100;
        final int rightW = innerW - gap - leftW;
        final int colGap = 6;
        final int leftPad = 8;
        final int colW = (leftW - leftPad * 2 - colGap) / 2;
        final int rowH = 30;
        final int rowGap = 2;
        final int headerH = 20;
        final int groupGap = 6;

        List<MenuElemUI> leftElems = new ArrayList<MenuElemUI>();
        List<MenuElemUI> rightElems = new ArrayList<MenuElemUI>();
        int ideologyCount = CFG.ideologiesMgr.getIdeologiesSize();

        @SuppressWarnings("unchecked")
        List<Integer>[] groupGovs = new List[4];
        for (int g = 0; g < 4; ++g) groupGovs[g] = new ArrayList<Integer>();
        int fallbackSelected = -1;
        for (int i = 0; i < ideologyCount; ++i) {
            Ideology gov = CFG.ideologiesMgr.getIdeologyID(i);
            if (gov == null || gov.REVOLUTIONARY) continue;
            if (!includeUncivilized && gov.CAN_BECOME_CIVILIZED >= 0) continue;
            int g = gov.GOV_GROUP_ID >= 0 && gov.GOV_GROUP_ID < 4 ? gov.GOV_GROUP_ID : 0;
            groupGovs[g].add(Integer.valueOf(i));
            if (fallbackSelected < 0) fallbackSelected = i;
        }
        if (selectedGovID < 0 || selectedGovID >= ideologyCount || !isListed(selectedGovID, groupGovs)) {
            selectedGovID = (currentGovID >= 0 && currentGovID < ideologyCount && isListed(currentGovID, groupGovs))
                    ? currentGovID : fallbackSelected;
        }
        if (selectedGovID < 0) selectedGovID = 0;
        final int selID = selectedGovID;
        final int intensity = Math.max(IdeologiesManager.INTENSITY_MIN, Math.min(IdeologiesManager.INTENSITY_MAX, selectedIntensity));
        final int[] cats = new int[IdeologiesManager.CATEGORY_COUNT];
        for (int c = 0; c < cats.length; ++c) {
            cats[c] = (selectedCategories != null && c < selectedCategories.length)
                    ? Math.max(IdeologiesManager.INTENSITY_MIN, Math.min(IdeologiesManager.INTENSITY_MAX, selectedCategories[c]))
                    : intensity;
        }

        // Balance the four groups into two columns by height.
        int[] colHeight = new int[]{0, 0};
        int[] groupCol = new int[]{0, 1, 0, 1};
        for (int g = 0; g < 4; ++g) {
            if (groupGovs[g].isEmpty()) continue;
            int col = colHeight[0] <= colHeight[1] ? 0 : 1;
            groupCol[g] = col;
            colHeight[col] += headerH + groupGovs[g].size() * (rowH + rowGap) + groupGap;
        }
        int[] colY = new int[]{outer + leftPad, outer + leftPad};
        int leftBottom = outer + leftPad;
        for (int g = 0; g < 4; ++g) {
            if (groupGovs[g].isEmpty()) continue;
            int col = groupCol[g];
            int x = outer + leftPad + col * (colW + colGap);
            int y = colY[col];
            Color headCol = CFG.settingsGD.BETTER_UI ? BetterUI_Manager.getPrimaryColor() : CFG.COLOR_HOVER_TITLE;
            leftElems.add(new Text_GovLabel(groupLabel(g).toUpperCase(), x + 2, y, colW - 4, headerH,
                    CFG.FONT_BOLD_SMALL, headCol, false));
            y += headerH;
            for (Integer boxed : groupGovs[g]) {
                final int govID = boxed.intValue();
                boolean avail = available != null && govID < available.length ? available[govID] : true;
                final boolean isCurrent = govID == currentGovID;
                Button_GovCard card = new Button_GovCard(govID, CFG.ideologiesMgr.getIdeologyID(govID).getName(),
                        x, y, colW, rowH, govID == selID, isCurrent, avail) {
                    @Override
                    public void actionElem(int iID) {
                        GovernmentPickerUI.interactions++;
                        if (listener != null) listener.onSelectGovernment(govID);
                    }
                };
                leftElems.add(card);
                y += rowH + rowGap;
            }
            y += groupGap;
            colY[col] = y;
            if (y > leftBottom) leftBottom = y;
        }
        leftBottom -= groupGap;

        // Right detail panel.
        final int rx = outer + leftW + gap + 12;
        final int rightInnerW = rightW - 24;
        int ry = outer + 10;
        Ideology selGov = CFG.ideologiesMgr.getIdeologyID(selID);
        rightElems.add(new Text_GovLabel(selGov.getName(), rx, ry, rightInnerW, 30,
                CFG.FONT_BOLD_SMALL, brighten(selGov.getColor()), false));
        ry += 30;
        rightElems.add(new Text_GovLabel(statusPrefix + "  |  " + groupLabel(selGov.GOV_GROUP_ID),
                rx, ry, rightInnerW, 18, CFG.FONT_REGULAR_SMALL,
                new Color(0.78f, 0.83f, 0.88f, 1.0f), false));
        ry += 22;

        final Picker[] pickerRef = new Picker[1];
        final Slider_GovIntensity masterSlider = new Slider_GovIntensity("Intensity", rx, ry, rightInnerW, 30, intensity) {
            @Override
            public void actionElem(int iID) {
                int v = this.getCurr();
                GovernmentPickerUI.interactions++;
                if (pickerRef[0] != null) pickerRef[0].refreshOverall(v);
                if (listener != null) listener.onIntensityChanged(v,
                        pickerRef[0] == null ? IdeologiesManager.defaultCategoryIntensities(v) : pickerRef[0].categoriesCopy());
            }
        };
        rightElems.add(masterSlider);
        ry += 34;
        // Per-category sliders: each category can go Extreme independently.
        final Slider_GovIntensity[] categorySliders = new Slider_GovIntensity[IdeologiesManager.CATEGORY_COUNT];
        final int catH = 26;
        final int catGap = 2;
        for (int c = 0; c < IdeologiesManager.CATEGORY_COUNT; ++c) {
            final int categoryIndex = c;
            Slider_GovIntensity sl = new Slider_GovIntensity(IdeologiesManager.CATEGORY_NAMES[c], rx, ry,
                    rightInnerW, catH, cats[c]) {
                @Override
                public void actionElem(int iID) {
                    int v = this.getCurr();
                    GovernmentPickerUI.interactions++;
                    if (pickerRef[0] != null) pickerRef[0].refreshCategory(categoryIndex, v);
                    if (listener != null) {
                        listener.onIntensityChanged(pickerRef[0] == null ? 50 : pickerRef[0].selectedIntensity,
                                pickerRef[0] == null ? IdeologiesManager.defaultCategoryIntensities(v) : pickerRef[0].categoriesCopy());
                    }
                }
            };
            categorySliders[c] = sl;
            rightElems.add(sl);
            ry += catH + catGap;
        }
        ry += 4;
        rightElems.add(new Text_GovLabel("Mild 0 | Balanced 50 | Extreme 100  -  master sets all, category sliders can diverge",
                rx, ry, rightInnerW, 18, CFG.FONT_REGULAR_SMALL,
                new Color(0.62f, 0.69f, 0.76f, 1.0f), false));
        ry += 22;

        List<IdeologiesManager.EffectLine> lines = CFG.ideologiesMgr.describeEffects(selID, cats);
        int effCols = 2;
        int rows = (Math.max(18, lines.size()) + effCols - 1) / effCols;
        int effColW = (rightInnerW - 8) / effCols;
        int effRowH = 20;
        Text_GovLabel[] effectLabels = new Text_GovLabel[lines.size()];
        for (int i = 0; i < lines.size(); ++i) {
            int col = i / rows;
            int row = i % rows;
            IdeologiesManager.EffectLine el = lines.get(i);
            Text_GovLabel lbl = new Text_GovLabel(el.label + ": " + el.value,
                    rx + col * (effColW + 8), ry + row * effRowH, effColW, 18,
                    CFG.FONT_REGULAR_SMALL, kindColor(el.kind), false);
            effectLabels[i] = lbl;
            rightElems.add(lbl);
        }
        ry += rows * effRowH + 4;
        rightElems.add(new Text_GovLabel(footerText == null ? "" : footerText, rx, ry, rightInnerW, 18,
                CFG.FONT_REGULAR_SMALL, new Color(0.86f, 0.80f, 0.55f, 1.0f), false));
        ry += 20;
        rightElems.add(new Text_GovLabel("Each category scales its own effects 0.4x (Mild) to 1.6x (Extreme); 50 = standard.",
                rx, ry, rightInnerW, 18, CFG.FONT_REGULAR_SMALL, new Color(0.62f, 0.69f, 0.76f, 1.0f), false));
        ry += 24;

        int btnW = (rightInnerW - 8) / 2;
        Button_Game cancelBtn = new Button_Game(CFG.lang.get("Cancel"), -1, rx, ry, btnW, 38, true) {
            @Override
            public void actionElem(int iID) {
                GovernmentPickerUI.interactions++;
                if (listener != null) listener.onCancel();
            }
        };
        rightElems.add(cancelBtn);
        Button_Game confirmBtn = new Button_Game(CFG.lang.get("Confirm"), -1, rx + btnW + 8, ry, btnW, 38, true) {
            @Override
            public void actionElem(int iID) {
                GovernmentPickerUI.interactions++;
                if (listener != null) {
                    int live = pickerRef[0] == null ? intensity : pickerRef[0].selectedIntensity;
                    int[] liveCats = pickerRef[0] == null ? cats : pickerRef[0].categoriesCopy();
                    listener.onConfirm(selID, live, liveCats);
                }
            }
        };
        confirmBtn.setClickable(listener.canConfirm(selID, intensity, cats));
        rightElems.add(confirmBtn);
        int rightBottom = ry + 38;

        int contentBottom = Math.max(leftBottom, rightBottom);
        int menuHeight = contentBottom + outer;
        int panelY = outer;
        int panelH = Math.max(1, contentBottom - outer + 2);
        List<MenuElemUI> elements = new ArrayList<MenuElemUI>();
        elements.addAll(leftElems);
        elements.addAll(rightElems);
        elements.add(new Button_GovPanel(outer, panelY, leftW, panelH));
        elements.add(new Button_GovPanel(outer + leftW + gap, panelY, rightW, panelH));

        Picker picker = new Picker(elements, width, menuHeight, currentGovID, selID, intensity, cats,
                effectLabels, masterSlider, categorySliders, confirmBtn, listener);
        pickerRef[0] = picker;
        return picker;
    }
}
