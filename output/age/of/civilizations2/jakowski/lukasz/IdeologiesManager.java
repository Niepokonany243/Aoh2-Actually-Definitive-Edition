
package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.Files.FileManager;
import age.of.civilizations2.jakowski.lukasz.GameCalendar;
import age.of.civilizations2.jakowski.lukasz.GameValues.GameValues;
import age.of.civilizations2.jakowski.lukasz.Ideology;
import age.of.civilizations2.jakowski.lukasz.Images;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.MEHover_2E;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Flag_Big;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Ideology_Big;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Image;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Image_Big;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Space;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Text;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_TextDesc;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_Text_Big;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_v2;
import age.of.civilizations2.jakowski.lukasz.Z_Other.ST.sUM;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.Json;
import java.util.ArrayList;
import java.util.List;

public class IdeologiesManager {
    private List<Ideology> lIdeologies = null;
    public int REBELS_ID = 0;
    public static int MAX_CROWN_WIDTH = 0;

    // ===== R14.32: government intensity (0-100, default 50) =====
    public static final int INTENSITY_MIN = 0;
    public static final int INTENSITY_MAX = 100;
    public static final int INTENSITY_DEFAULT = 50;

    // R14.33: per-category government intensity (each 0-100, independent extremes).
    public static final int CATEGORY_ECONOMY = 0;
    public static final int CATEGORY_RESEARCH = 1;
    public static final int CATEGORY_MILITARY = 2;
    public static final int CATEGORY_CIVIC = 3;
    public static final int CATEGORY_INFRASTRUCTURE = 4;
    public static final int CATEGORY_COUNT = 5;
    public static final String[] CATEGORY_NAMES = {"Economy", "Research", "Military", "Civic", "Infrastructure"};
    public static int[] defaultCategoryIntensities(int intensity) {
        int v = Math.max(INTENSITY_MIN, Math.min(INTENSITY_MAX, intensity));
        int[] out = new int[CATEGORY_COUNT];
        for (int i = 0; i < CATEGORY_COUNT; ++i) out[i] = v;
        return out;
    }

    /** 0.4x effect at intensity 0, 1.0x at 50, 1.6x at 100. */
    public static float intensityFactor(int intensity) {
        float t = (float)Math.max(INTENSITY_MIN, Math.min(INTENSITY_MAX, intensity)) / 100.0f;
        return 0.4f + 1.2f * t;
    }
    private static float scaleRatioValue(float base, float factor) {
        return Math.max(0.05f, Math.min(10.0f, 1.0f + (base - 1.0f) * factor));
    }
    private static int scaleAddValue(int base, float factor) {
        return Math.round((float)base * factor);
    }
    private static int scaleCostValue(int base, float factor) {
        return Math.max(1, Math.round((float)base * (0.75f + 0.25f * factor)));
    }
    private static float scaleLimitValue(float base, float factor) {
        return Math.max(0.01f, Math.min(0.99f, base * (0.7f + 0.3f * factor)));
    }
    public static String getIntensityTier(int intensity) {
        int v = Math.max(INTENSITY_MIN, Math.min(INTENSITY_MAX, intensity));
        if (v < 20) return "Mild";
        if (v < 40) return "Moderate";
        if (v < 60) return "Balanced";
        if (v < 80) return "Hardline";
        return "Extreme";
    }
    public int getIntensityOfCiv(int nCivID) {
        try {
            if (nCivID > 0 && nCivID < CFG.core.getCivsSize() && CFG.core.getCiv(nCivID) != null) {
                return CFG.core.getCiv(nCivID).getGovernmentIntensity();
            }
        } catch (Throwable ignore) {}
        return INTENSITY_DEFAULT;
    }
    public int getIntensityOfCiv(Civilization civ) {
        return civ == null ? INTENSITY_DEFAULT : civ.getGovernmentIntensity();
    }
    public float factorOfCiv(int nCivID) {
        return intensityFactor(this.getIntensityOfCiv(nCivID));
    }
    public int getCategoryIntensityOfCiv(int nCivID, int category) {
        try {
            if (nCivID > 0 && nCivID < CFG.core.getCivsSize() && CFG.core.getCiv(nCivID) != null) {
                return CFG.core.getCiv(nCivID).getGovernmentCategoryIntensity(category);
            }
        } catch (Throwable ignore) {}
        return INTENSITY_DEFAULT;
    }
    public int getCategoryIntensityOfCiv(Civilization civ, int category) {
        return civ == null ? INTENSITY_DEFAULT : civ.getGovernmentCategoryIntensity(category);
    }
    public float factorOfCiv(int nCivID, int category) {
        return intensityFactor(this.getCategoryIntensityOfCiv(nCivID, category));
    }
    public int[] getCategoryIntensitiesOfCiv(int nCivID) {
        try {
            if (nCivID > 0 && nCivID < CFG.core.getCivsSize() && CFG.core.getCiv(nCivID) != null) {
                return CFG.core.getCiv(nCivID).getGovernmentCategoryIntensities();
            }
        } catch (Throwable ignore) {}
        return defaultCategoryIntensities(INTENSITY_DEFAULT);
    }
    public void setCategoryIntensityOfCiv(int nCivID, int category, int intensity) {
        try {
            if (nCivID > 0 && nCivID < CFG.core.getCivsSize()) CFG.core.getCiv(nCivID).setGovernmentCategoryIntensity(category, intensity);
        } catch (Throwable ignore) {}
    }
    public int getGovernmentIntensity(int nCivID) {
        return this.getIntensityOfCiv(nCivID);
    }
    public void setGovernmentIntensity(int nCivID, int intensity) {
        try {
            if (nCivID > 0 && nCivID < CFG.core.getCivsSize()) CFG.core.getCiv(nCivID).setGovernmentIntensity(intensity);
        } catch (Throwable ignore) {}
    }

    // Effective per-civ values (intensity-scaled).
    public int getCostOfMove(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 8;
        return scaleCostValue(this.getIdeologyID(id).COST_OF_MOVE, this.factorOfCiv(nCivID, CATEGORY_INFRASTRUCTURE));
    }
    public int getCostOfMove(Civilization c) { return this.getCostOfMove(c == null ? 0 : c.getCivId()); }
    public int getCostOfMoveSameProvince(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 4;
        return scaleCostValue(this.getIdeologyID(id).COST_OF_MOVE_SAME_PROVINCE, this.factorOfCiv(nCivID, CATEGORY_INFRASTRUCTURE));
    }
    public int getCostOfMoveSameProvince(Civilization c) { return this.getCostOfMoveSameProvince(c == null ? 0 : c.getCivId()); }
    public int getCostOfMoveOwnProvince(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 2;
        return scaleCostValue(this.getIdeologyID(id).COST_OF_MOVE_OWN_PROVINCE, this.factorOfCiv(nCivID, CATEGORY_INFRASTRUCTURE));
    }
    public int getCostOfMoveOwnProvince(Civilization c) { return this.getCostOfMoveOwnProvince(c == null ? 0 : c.getCivId()); }
    public int getCostOfRecruit(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 18;
        return scaleCostValue(this.getIdeologyID(id).COST_OF_RECRUIT, this.factorOfCiv(nCivID, CATEGORY_MILITARY));
    }
    public int getCostOfRecruit(Civilization c) { return this.getCostOfRecruit(c == null ? 0 : c.getCivId()); }
    public int getCostOfDisband(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 16;
        return scaleCostValue(this.getIdeologyID(id).COST_OF_DISBAND, this.factorOfCiv(nCivID, CATEGORY_MILITARY));
    }
    public int getCostOfDisband(Civilization c) { return this.getCostOfDisband(c == null ? 0 : c.getCivId()); }
    public int getCostOfPlunder(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 8;
        return scaleCostValue(this.getIdeologyID(id).COST_OF_PLUNDER, this.factorOfCiv(nCivID, CATEGORY_INFRASTRUCTURE));
    }
    public int getCostOfPlunder(Civilization c) { return this.getCostOfPlunder(c == null ? 0 : c.getCivId()); }
    public float getIncomeTaxationRatio(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 1.0f;
        return scaleRatioValue(this.getIdeologyID(id).INCOME_TAXATION, this.factorOfCiv(nCivID, CATEGORY_ECONOMY));
    }
    public float getIncomeTaxationRatio(Civilization c) { return this.getIncomeTaxationRatio(c == null ? 0 : c.getCivId()); }
    public float getAdministrationCostDistanceRatio(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 1.0f;
        return scaleRatioValue(this.getIdeologyID(id).ADMINISTRATION_COST_DISTANCE, this.factorOfCiv(nCivID, CATEGORY_CIVIC));
    }
    public float getAdministrationCostDistanceRatio(Civilization c) { return this.getAdministrationCostDistanceRatio(c == null ? 0 : c.getCivId()); }
    public int getDefenseBonusPercent(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 0;
        return scaleAddValue(this.getIdeologyID(id).DEFENSE_BONUS, this.factorOfCiv(nCivID, CATEGORY_MILITARY));
    }
    public int getDefenseBonusPercent(Civilization c) { return this.getDefenseBonusPercent(c == null ? 0 : c.getCivId()); }
    public int getAttackBonusPercent(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 0;
        return scaleAddValue(this.getIdeologyID(id).ATTACK_BONUS, this.factorOfCiv(nCivID, CATEGORY_MILITARY));
    }
    public int getAttackBonusPercent(Civilization c) { return this.getAttackBonusPercent(c == null ? 0 : c.getCivId()); }
    /** Stability delta in stability units (0..1 scale). */
    public float getStabilityBonus(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 0.0f;
        return (float)scaleAddValue(this.getIdeologyID(id).STABILITY_BONUS, this.factorOfCiv(nCivID, CATEGORY_CIVIC)) * 0.01f;
    }
    public float getStabilityBonus(Civilization c) { return this.getStabilityBonus(c == null ? 0 : c.getCivId()); }
    public float getResearchSpeed(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 1.0f;
        return scaleRatioValue(this.getIdeologyID(id).RESEARCH_SPEED, this.factorOfCiv(nCivID, CATEGORY_RESEARCH));
    }
    public float getResearchSpeed(Civilization c) { return this.getResearchSpeed(c == null ? 0 : c.getCivId()); }
    public float getBuildingCost(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 1.0f;
        return scaleRatioValue(this.getIdeologyID(id).BUILDING_COST, this.factorOfCiv(nCivID, CATEGORY_INFRASTRUCTURE));
    }
    public float getBuildingCost(Civilization c) { return this.getBuildingCost(c == null ? 0 : c.getCivId()); }
    public float getConstructionSpeed(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 1.0f;
        return scaleRatioValue(this.getIdeologyID(id).CONSTRUCTION_SPEED, this.factorOfCiv(nCivID, CATEGORY_INFRASTRUCTURE));
    }
    public float getConstructionSpeed(Civilization c) { return this.getConstructionSpeed(c == null ? 0 : c.getCivId()); }
    public float getMinGoodsBaseForCiv(int nCivID) {
        int id = this.getIdeologyOfCiv(nCivID);
        if (id < 0) return 0.15f;
        return scaleLimitValue(this.getIdeologyID(id).MIN_GOODS, this.factorOfCiv(nCivID, CATEGORY_ECONOMY));
    }
    private int getIdeologyOfCiv(int nCivID) {
        try {
            if (CFG.core != null && nCivID > 0 && nCivID < CFG.core.getCivsSize() && CFG.core.getCiv(nCivID) != null) {
                int id = CFG.core.getCiv(nCivID).getIdeology();
                if (id >= 0 && this.lIdeologies != null && id < this.lIdeologies.size()) return id;
            }
        } catch (Throwable ignore) {}
        return -1;
    }

    public static final class EffectLine {
        public final String label;
        public final String value;
        public final int kind; // 1 = positive, -1 = negative, 0 = neutral
        public EffectLine(String label, String value, int kind) {
            this.label = label;
            this.value = value;
            this.kind = kind;
        }
        public String text() { return this.label + ": " + this.value; }
    }

    private static String fmtSignedPct(float delta, boolean higherIsBetter) {
        int v = Math.round(delta * 100.0f);
        String val = (v >= 0 ? "+" : "") + v + "%";
        int kind = v == 0 ? 0 : ((v > 0) == higherIsBetter ? 1 : -1);
        return val + "|" + kind;
    }

    /** Live effect breakdown for a government at a chosen intensity (0-100), applied to every category. */
    public java.util.List<EffectLine> describeEffects(int nIdeologyID, int intensity) {
        return this.describeEffects(nIdeologyID, defaultCategoryIntensities(intensity));
    }

    /** Live effect breakdown for a government with independent category intensities (5 categories, 0-100). */
    public java.util.List<EffectLine> describeEffects(int nIdeologyID, int[] categories) {
        java.util.ArrayList<EffectLine> out = new java.util.ArrayList<EffectLine>();
        if (nIdeologyID < 0 || this.lIdeologies == null || nIdeologyID >= this.lIdeologies.size()) return out;
        Ideology g = this.getIdeologyID(nIdeologyID);
        int[] cats = defaultCategoryIntensities(INTENSITY_DEFAULT);
        if (categories != null) {
            for (int i = 0; i < CATEGORY_COUNT; ++i) {
                if (i < categories.length && categories[i] >= INTENSITY_MIN && categories[i] <= INTENSITY_MAX) cats[i] = categories[i];
            }
        }
        float fEco = intensityFactor(cats[CATEGORY_ECONOMY]);
        float fRes = intensityFactor(cats[CATEGORY_RESEARCH]);
        float fMil = intensityFactor(cats[CATEGORY_MILITARY]);
        float fCiv = intensityFactor(cats[CATEGORY_CIVIC]);
        float fInf = intensityFactor(cats[CATEGORY_INFRASTRUCTURE]);
        boolean specialUncivilized = g.CAN_BECOME_CIVILIZED >= 0 || g.REVOLUTIONARY;
        float tax = scaleRatioValue(g.INCOME_TAXATION, fEco);
        float prod = scaleRatioValue(g.INCOME_PRODUCTION, fEco);
        float resSpeed = scaleRatioValue(g.RESEARCH_SPEED, fRes);
        float resCost = specialUncivilized ? g.RESEARCH_COST : scaleRatioValue(g.RESEARCH_COST, fRes);
        float upkeep = scaleRatioValue(g.MILITARY_UPKEEP, fMil);
        float admin = scaleRatioValue(g.ADMINISTRATION_COST, fCiv);
        int def = scaleAddValue(g.DEFENSE_BONUS, fMil);
        int atk = scaleAddValue(g.ATTACK_BONUS, fMil);
        int stab = scaleAddValue(g.STABILITY_BONUS, fCiv);
        float conSpeed = scaleRatioValue(g.CONSTRUCTION_SPEED, fInf);
        float buildCost = scaleRatioValue(g.BUILDING_COST, fInf);
        int recruit = scaleCostValue(g.COST_OF_RECRUIT, fMil);
        int move = scaleCostValue(g.COST_OF_MOVE, fInf);
        int plunder = scaleCostValue(g.COST_OF_PLUNDER, fInf);
        int disband = scaleCostValue(g.COST_OF_DISBAND, fMil);
        float maxTax = scaleLimitValue(g.ACCEPTABLE_TAXATION, fEco);
        float minGoods = scaleLimitValue(g.MIN_GOODS, fEco);
        float minInvest = scaleLimitValue(g.MIN_INVESTMENTS, fEco);
        out.add(makeEffect("Tax Income", fmtSignedPct(tax - 1.0f, true)));
        out.add(makeEffect("Production Income", fmtSignedPct(prod - 1.0f, true)));
        out.add(makeEffect("Research Speed", fmtSignedPct(resSpeed - 1.0f, true)));
        out.add(makeEffect("Research Cost", fmtSignedPct(resCost - 1.0f, false)));
        out.add(makeEffect("Military Upkeep", fmtSignedPct(upkeep - 1.0f, false)));
        out.add(makeEffect("Admin Cost", fmtSignedPct(admin - 1.0f, false)));
        out.add(makeEffect("Defense Bonus", (def >= 0 ? "+" : "") + def + "%", def == 0 ? 0 : (def > 0 ? 1 : -1)));
        out.add(makeEffect("Attack Bonus", (atk >= 0 ? "+" : "") + atk + "%", atk == 0 ? 0 : (atk > 0 ? 1 : -1)));
        out.add(makeEffect("Stability", (stab >= 0 ? "+" : "") + stab + "%", stab == 0 ? 0 : (stab > 0 ? 1 : -1)));
        out.add(makeEffect("Construction Speed", fmtSignedPct(conSpeed - 1.0f, true)));
        out.add(makeEffect("Building Cost", fmtSignedPct(buildCost - 1.0f, false)));
        out.add(makeEffect("Recruit Cost", String.format(java.util.Locale.ROOT, "%.1f MP", recruit / 10.0f), 0));
        out.add(makeEffect("Move Cost", String.format(java.util.Locale.ROOT, "%.1f MP", move / 10.0f), 0));
        out.add(makeEffect("Plunder Cost", String.format(java.util.Locale.ROOT, "%.1f MP", plunder / 10.0f), 0));
        out.add(makeEffect("Disband Cost", String.format(java.util.Locale.ROOT, "%.1f MP", disband / 10.0f), 0));
        out.add(makeEffect("Max Tax", Math.round(maxTax * 100.0f) + "%", 0));
        out.add(makeEffect("Min Goods", Math.round(minGoods * 100.0f) + "%", 0));
        out.add(makeEffect("Min Investments", Math.round(minInvest * 100.0f) + "%", 0));
        return out;
    }
    private static EffectLine makeEffect(String label, String value, int kind) {
        return new EffectLine(label, value, kind);
    }
    private static EffectLine makeEffect(String label, String packed) {
        int sep = packed.lastIndexOf('|');
        if (sep < 0) return new EffectLine(label, packed, 0);
        return new EffectLine(label, packed.substring(0, sep), Integer.parseInt(packed.substring(sep + 1)));
    }

    private Ideology createIdeology(Data_Ideologies t) {
        return new Ideology(CFG.lang.get(t.Name), t.Extra_Tag.length() > 0 ? "_" + t.Extra_Tag : "", t.R, t.G, t.B,
                t.MIN_GOODS, t.MIN_INVESTMENTS, t.COST_OF_MOVE, t.COST_OF_MOVE_TO_THE_SAME_PROV, t.COST_OF_MOVE_OWN_PROV,
                t.RESEARCH_COST, t.ACCEPTABLE_TAXATION, t.DEFENSE_BONUS, t.MILITARY_UPKEEP, t.ADMINISTRATION_COST,
                t.ADMINISTRATION_COST_DISTANCE, t.INCOME_TAXATION, t.INCOME_PRODUCTION, t.COST_OF_RECRUIT, t.COST_OF_DISBAND,
                t.COST_OF_PLUNDER, t.CAN_BECOME_CIVILIZED, t.AVAILABLE_SINCE_AGE_ID, t.ADMINISTRATION_COST_CAPITAL,
                t.CIVILIZE_TECH_LEVEL, t.AI_TYPE, t.REVOLUTIONARY, t.GOV_GROUP_ID, t.DESC,
                t.ATTACK_BONUS, t.STABILITY_BONUS, t.RESEARCH_SPEED, t.BUILDING_COST, t.CONSTRUCTION_SPEED);
    }


    public static final int getChangeGovernmentCost(int nCivID) {
        return (int)((float)CFG.core.getGameScenars().getScenario_StartingPopulation() * (GameValues.gvGovernment.CHANGE_GOV_BASE_COST_MULTIPLIER + GameValues.gvGovernment.CHANGE_GOV_TECH_LEVEL_COST_MULTIPLIER * CFG.core.getCiv(nCivID).getTechLevel() + GameValues.gvGovernment.CHANGE_GOV_PROVINCE_COST_MULTIPLIER * (float)Math.min(CFG.core.getCiv(nCivID).getNumOfProvs(), GameValues.gvGovernment.CHANGE_GOV_MAX_PROVINCES_FOR_COST)));
    }

    public static final int getChangeReligionCost(int nCivID) {
        return (int)((float)CFG.core.getGameScenars().getScenario_StartingPopulation() * (GameValues.gvGovernment.CHANGE_GOV_BASE_COST_MULTIPLIER + GameValues.gvGovernment.CHANGE_GOV_TECH_LEVEL_COST_MULTIPLIER * CFG.core.getCiv(nCivID).getTechLevel() + GameValues.gvGovernment.CHANGE_GOV_PROVINCE_COST_MULTIPLIER * (float)Math.min(CFG.core.getCiv(nCivID).getNumOfProvs(), GameValues.gvGovernment.CHANGE_GOV_MAX_PROVINCES_FOR_COST)) * GameValues.gvGovernment.CHANGE_RELIGION_COST_MODIFIER);
    }

    public final void loadIdeologies() {
        List<Ideology> tempIdeologies = new ArrayList<Ideology>();
        com.badlogic.gdx.files.FileHandle fileList = null;
        String fileContent;
        Json json;
        ConfigIdeologiesData data;
        Data_Ideologies tempData;
        int i;
        int z;
        boolean add;
        String tempTag;

        try {
            fileList = null;
            if (CFG.getIsDesktop()) {
                for (i = 0; i < sUM.sUFS; ++i) {
                    if (FileManager.IS_MAC) {
                        if (!Gdx.files.external(sUM.sUF.get(i) + "game/" + "Governments" + ".json").exists()) continue;
                        fileList = Gdx.files.absolute(sUM.sUF.get(i) + "game/" + "Governments" + ".json");
                        break;
                    }
                    if (!Gdx.files.internal(sUM.sUF.get(i) + "game/" + "Governments" + ".json").exists()) continue;
                    fileList = Gdx.files.absolute(sUM.sUF.get(i) + "game/" + "Governments" + ".json");
                    break;
                }
                if (fileList == null) {
                    for (i = 0; i < sUM.sUII.size(); ++i) {
                        if (!Gdx.files.absolute(sUM.sUII.get(i).getFolder() + "/" + "game/" + "Governments" + ".json").exists()) continue;
                        fileList = Gdx.files.absolute(sUM.sUII.get(i).getFolder() + "/" + "game/" + "Governments" + ".json");
                        break;
                    }
                }
            }
            if (fileList == null) {
                fileList = FileManager.loadFile("game/Governments.json");
            }
            fileContent = fileList.readString();
            json = new Json();
            json.setElementType(ConfigIdeologiesData.class, "Government", Data_Ideologies.class);
            data = json.fromJson(ConfigIdeologiesData.class, fileContent);
            for (Object e : data.Government) {
                tempData = (Data_Ideologies)e;
                tempIdeologies.add(this.createIdeology(tempData));
            }
        }
        catch (Exception ex) {
            CFG.exceptionStack(ex);
        }

        try {
            for (i = 0; i < sUM.sUFS; ++i) {
                if (FileManager.IS_MAC) {
                    if (!Gdx.files.external(sUM.sUF.get(i) + "game/" + "Governments" + ".json").exists()) continue;
                    fileList = Gdx.files.external(sUM.sUF.get(i) + "game/" + "Governments" + ".json");
                } else {
                    if (!Gdx.files.internal(sUM.sUF.get(i) + "game/" + "Governments" + ".json").exists()) continue;
                    fileList = Gdx.files.internal(sUM.sUF.get(i) + "game/" + "Governments" + ".json");
                }
                fileContent = fileList.readString();
                json = new Json();
                json.setElementType(ConfigIdeologiesData.class, "Government", Data_Ideologies.class);
                data = json.fromJson(ConfigIdeologiesData.class, fileContent);
                for (Object e : data.Government) {
                    tempData = (Data_Ideologies)e;
                    tempTag = tempData.Extra_Tag.length() > 0 ? "_" + tempData.Extra_Tag : "";
                    add = true;
                    for (z = tempIdeologies.size() - 1; z >= 0; --z) {
                        if (!tempIdeologies.get(z).extraTag.equals(tempTag)) continue;
                        add = false;
                        break;
                    }
                    if (!add) continue;
                    tempIdeologies.add(this.createIdeology(tempData));
                }
            }
        }
        catch (Exception ex) {
            CFG.exceptionStack(ex);
        }
        try {
            for (i = 0; i < sUM.sUII.size(); ++i) {
                if (!Gdx.files.absolute(sUM.sUII.get(i).getFolder() + "/" + "game/" + "Governments" + ".json").exists()) continue;
                fileList = Gdx.files.absolute(sUM.sUII.get(i).getFolder() + "/" + "game/" + "Governments" + ".json");
                fileContent = fileList.readString();
                json = new Json();
                json.setElementType(ConfigIdeologiesData.class, "Government", Data_Ideologies.class);
                data = json.fromJson(ConfigIdeologiesData.class, fileContent);
                for (Object e : data.Government) {
                    tempData = (Data_Ideologies)e;
                    tempTag = tempData.Extra_Tag.length() > 0 ? "_" + tempData.Extra_Tag : "";
                    add = true;
                    for (z = tempIdeologies.size() - 1; z >= 0; --z) {
                        if (!tempIdeologies.get(z).extraTag.equals(tempTag)) continue;
                        add = false;
                        break;
                    }
                    if (!add) continue;
                    tempIdeologies.add(this.createIdeology(tempData));
                }
            }
        }
        catch (Exception ex) {
            CFG.exceptionStack(ex);
        }
        try {
            fileList = FileManager.loadFile("game/Governments.json");
            fileContent = fileList.readString();
            json = new Json();
            json.setElementType(ConfigIdeologiesData.class, "Government", Data_Ideologies.class);
            data = json.fromJson(ConfigIdeologiesData.class, fileContent);
            for (Object e : data.Government) {
                tempData = (Data_Ideologies)e;
                tempTag = tempData.Extra_Tag.length() > 0 ? "_" + tempData.Extra_Tag : "";
                add = true;
                for (z = tempIdeologies.size() - 1; z >= 0; --z) {
                    if (!tempIdeologies.get(z).extraTag.equals(tempTag)) continue;
                    add = false;
                    break;
                }
                if (!add) continue;
                tempIdeologies.add(this.createIdeology(tempData));
            }
        }
        catch (Exception ex) {
            CFG.exceptionStack(ex);
        }
        this.lIdeologies = tempIdeologies;
        for (i = 0; i < this.getIdeologiesSize(); ++i) {
            if (!this.getIdeologyID(i).REVOLUTIONARY) continue;
            this.REBELS_ID = i;
            break;
        }
        IdeologiesManager.MAX_CROWN_WIDTH = 0;
        for (i = 0; i < this.getIdeologiesSize(); ++i) {
            if (this.getIdeologyID(i).getCrownImageScaled().getWidth() <= IdeologiesManager.MAX_CROWN_WIDTH) continue;
            IdeologiesManager.MAX_CROWN_WIDTH = this.getIdeologyID(i).getCrownImageScaled().getWidth();
        }
    }

    public final String getRealTag(String sIn) {
        try {
            if (sIn.indexOf(95) > 0) {
                return sIn.substring(0, sIn.indexOf(95));
            }
        }
        catch (IndexOutOfBoundsException indexOutOfBoundsException) {
            
        }
        return sIn;
    }

    public final int getIdeologyID(String nCivTag) {
        try {
            int lastUnderscore = nCivTag.lastIndexOf(95);
            if (lastUnderscore > 0 && lastUnderscore + 1 < nCivTag.length()) {
                String ideologyTag = nCivTag.substring(lastUnderscore);
                for (int i = 0; i < CFG.ideologiesMgr.getIdeologiesSize(); ++i) {
                    if (!ideologyTag.equals(CFG.ideologiesMgr.getIdeologyID(i).getExtraTag())) continue;
                    return i;
                }
            }
        }
        catch (Exception ex) {
            CFG.exceptionStack(ex);
        }
        return 0;
    }

    public final ME_Hover_v2 getIdeologyHover(int nCivID) {
        int govID = 0;
        try { govID = CFG.core.getCiv(nCivID).getIdeology(); } catch (Throwable ignore) {}
        return buildIdeologyHover(nCivID, govID, this.getIntensityOfCiv(nCivID));
    }

    public final ME_Hover_v2 getIdeologyHover_Just(int nIdeologyID) {
        return getIdeologyHover_Just(nIdeologyID, INTENSITY_DEFAULT);
    }

    public final ME_Hover_v2 getIdeologyHover_Just(int nIdeologyID, int intensity) {
        return buildIdeologyHover(-1, nIdeologyID, intensity);
    }

    private ME_Hover_v2 buildIdeologyHover(int nCivID, int nIdeologyID, int intensity) {
        ArrayList<MEHover_2E> nElements = new ArrayList<MEHover_2E>();
        ArrayList<ME_Hover_2Type> nData = new ArrayList<ME_Hover_2Type>();
        if (nIdeologyID < 0 || this.lIdeologies == null || nIdeologyID >= this.lIdeologies.size()) return new ME_Hover_v2(nElements);
        Ideology gov = this.getIdeologyID(nIdeologyID);
        if (nCivID > 0) {
            nData.add(new ME_Hover_2Type_Flag_Big(nCivID));
        }
        nData.add(new ME_Hover_2Type_Text_Big(CFG.lang.get("Government") + ": ", CFG.COLOR_TEXT_NUM_OF_PROVINCES));
        nData.add(new ME_Hover_2Type_Text_Big(gov.getName(), gov.getColor()));
        nData.add(new ME_Hover_2Type_Ideology_Big(nIdeologyID, CFG.PADD, gov.CAN_BECOME_CIVILIZED >= 0 ? CFG.PADD : 0));
        if (gov.CAN_BECOME_CIVILIZED >= 0) {
            nData.add(new ME_Hover_2Type_Text_Big(CFG.lang.get("Uncivilized").toUpperCase(), CFG.COLOR_NEGATIVE_2));
        }
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        nData.add(new ME_Hover_2Type_Space());
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        nData.add(new ME_Hover_2Type_Text("Intensity: "));
        nData.add(new ME_Hover_2Type_Text(getIntensityTier(intensity) + " (" + Math.max(0, Math.min(100, intensity)) + ")", CFG.COLOR_HOVER_TITLE));
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        nData.add(new ME_Hover_2Type_Space());
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        for (EffectLine el : this.describeEffects(nIdeologyID, intensity)) {
            nData.add(new ME_Hover_2Type_Text(el.label + ": "));
            Color col = el.kind > 0 ? CFG.COLOR_POSITIVE : (el.kind < 0 ? CFG.COLOR_NEGATIVE_2 : CFG.COLOR_NEUTRAL2);
            nData.add(new ME_Hover_2Type_Text(el.value, col));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        return new ME_Hover_v2(nElements);
    }

    public float getAcceptableTaxation(int ideologyID, int civID) {
        float f = this.factorOfCiv(civID, CATEGORY_ECONOMY);
        return Math.max(0.01f, scaleLimitValue(this.getIdeologyID((int)ideologyID).ACCEPTABLE_TAXATION, f)
                + scaleLimitValue(CFG.religionManager.getReligion((int)CFG.core.getCiv((int)civID).getReligionID()).ACCEPTABLE_TAXATION, f)
                + GameValues.gvAdministrationPolicy.POLICY_ACCEPTABLE_TAXATION[CFG.core.getCiv((int)civID).civGD.policyID]
                + CFG.gameAction.modifierAcceptableTaxation_CivID(civID));
    }

    public float getInvestments(int ideologyID, int civID) {
        float f = this.factorOfCiv(civID, CATEGORY_ECONOMY);
        return Math.max(0.01f, scaleLimitValue(this.getIdeologyID((int)ideologyID).MIN_INVESTMENTS, f)
                + scaleLimitValue(CFG.religionManager.getReligion((int)CFG.core.getCiv((int)civID).getReligionID()).MIN_INVESTMENTS, f)
                + GameValues.gvAdministrationPolicy.POLICY_MIN_INVESTMENTS[CFG.core.getCiv((int)civID).civGD.policyID]);
    }

    public float getResearch(int ideologyID, int civID) {
        Ideology g = this.getIdeologyID((int)ideologyID);
        float f = this.factorOfCiv(civID, CATEGORY_RESEARCH);
        float gov = (g.CAN_BECOME_CIVILIZED >= 0 || g.REVOLUTIONARY) ? g.RESEARCH_COST : scaleRatioValue(g.RESEARCH_COST, f);
        return gov + CFG.religionManager.getReligion((int)CFG.core.getCiv((int)civID).getReligionID()).RESEARCH_COST + GameValues.gvAdministrationPolicy.POLICY_RESEARCH_COST[CFG.core.getCiv((int)civID).civGD.policyID];
    }

    public float getAdministration(int ideologyID, int civID) {
        float f = this.factorOfCiv(civID, CATEGORY_CIVIC);
        return scaleRatioValue(this.getIdeologyID((int)ideologyID).ADMINISTRATION_COST, f)
                + GameValues.gvAdministrationPolicy.POLICY_ADMINISTRATION_COST[CFG.core.getCiv((int)civID).civGD.policyID];
    }

    public float getIncomeProduction(int ideologyID, int civID) {
        float f = this.factorOfCiv(civID, CATEGORY_ECONOMY);
        return scaleRatioValue(this.getIdeologyID((int)ideologyID).INCOME_PRODUCTION, f)
                + GameValues.gvAdministrationPolicy.POLICY_INCOME_PRODUCTION[CFG.core.getCiv((int)civID).civGD.policyID];
    }

    public float getMilitaryUpkeep(int ideologyID, int civID) {
        float f = this.factorOfCiv(civID, CATEGORY_MILITARY);
        return scaleRatioValue(this.getIdeologyID((int)ideologyID).MILITARY_UPKEEP, f)
                + scaleRatioValue(CFG.religionManager.getReligion((int)CFG.core.getCiv((int)civID).getReligionID()).MILITARY_UPKEEP, f)
                + GameValues.gvAdministrationPolicy.POLICY_MILITARY_UPKEEP[CFG.core.getCiv((int)civID).civGD.policyID];
    }

    public int getChangeAdministrationPolicyCost(int civID) {
        return (int)((float)CFG.core.getCiv((int)civID).incomeTaxation * GameValues.gvAdministrationPolicy.CHANGE_COST_INCOME_TAXATION_PERC + (float)CFG.core.getCiv((int)civID).incomeProduction * GameValues.gvAdministrationPolicy.CHANGE_COST_INCOME_PRODUCTION_PERC);
    }

    public final ME_Hover_v2 getHover_AdministrationPolicy(int policyID, int civID) {
        ArrayList<MEHover_2E> nElements = new ArrayList<MEHover_2E>();
        ArrayList<ME_Hover_2Type> nData = new ArrayList<ME_Hover_2Type>();
        if (civID > 0) {
            nData.add(new ME_Hover_2Type_Flag_Big(civID, 0, CFG.PADD));
        }
        nData.add(new ME_Hover_2Type_Text_Big(CFG.lang.get("AdministrationPolicy") + ": "));
        nData.add(new ME_Hover_2Type_Text_Big(CFG.lang.get(GameValues.gvAdministrationPolicy.POLICY_NAME[policyID]), CFG.COLOR_HOVER_TITLE));
        nData.add(new ME_Hover_2Type_Image_Big(Images.gov, CFG.PADD, 0));
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        nData.add(new ME_Hover_2Type_Space());
        nElements.add(new MEHover_2E(nData));
        nData.clear();
        try {
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("AcceptableTaxation") + ": "));
            nData.add(new ME_Hover_2Type_Text((GameValues.gvAdministrationPolicy.POLICY_ACCEPTABLE_TAXATION[policyID] > 0.0f ? "+" : "") + (int)(GameValues.gvAdministrationPolicy.POLICY_ACCEPTABLE_TAXATION[policyID] * 100.0f) + "%", CFG.COLOR_NEUTRAL2));
            nData.add(new ME_Hover_2Type_Image(Images.topGold(), CFG.PADD, 0));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("Goods") + ": "));
            nData.add(new ME_Hover_2Type_Text((GameValues.gvAdministrationPolicy.POLICY_MIN_GOODS[policyID] > 0.0f ? "+" : "") + (int)(GameValues.gvAdministrationPolicy.POLICY_MIN_GOODS[policyID] * 100.0f) + "%", CFG.COLOR_NEUTRAL2));
            nData.add(new ME_Hover_2Type_Image(Images.goods, CFG.PADD, 0));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("Investments") + ": "));
            nData.add(new ME_Hover_2Type_Text((GameValues.gvAdministrationPolicy.POLICY_MIN_INVESTMENTS[policyID] > 0.0f ? "+" : "") + (int)(GameValues.gvAdministrationPolicy.POLICY_MIN_INVESTMENTS[policyID] * 100.0f) + "%", CFG.COLOR_NEUTRAL2));
            nData.add(new ME_Hover_2Type_Image(Images.development, CFG.PADD, 0));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("ResearchCost") + ": "));
            nData.add(new ME_Hover_2Type_Text((GameValues.gvAdministrationPolicy.POLICY_RESEARCH_COST[policyID] > 0.0f ? "+" : "") + (int)(GameValues.gvAdministrationPolicy.POLICY_RESEARCH_COST[policyID] * 100.0f) + "%", CFG.COLOR_NEUTRAL2));
            nData.add(new ME_Hover_2Type_Image(Images.research, CFG.PADD, 0));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("AdministrationCost") + ": "));
            nData.add(new ME_Hover_2Type_Text((GameValues.gvAdministrationPolicy.POLICY_ADMINISTRATION_COST[policyID] > 0.0f ? "+" : "") + (int)(GameValues.gvAdministrationPolicy.POLICY_ADMINISTRATION_COST[policyID] * 100.0f) + "%", CFG.COLOR_NEUTRAL2));
            nData.add(new ME_Hover_2Type_Image(Images.administration, CFG.PADD, 0));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("IncomeProduction") + ": "));
            nData.add(new ME_Hover_2Type_Text((GameValues.gvAdministrationPolicy.POLICY_INCOME_PRODUCTION[policyID] > 0.0f ? "+" : "") + (int)(GameValues.gvAdministrationPolicy.POLICY_INCOME_PRODUCTION[policyID] * 100.0f) + "%", CFG.COLOR_NEUTRAL2));
            nData.add(new ME_Hover_2Type_Image(Images.economy, CFG.PADD, 0));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
            nData.add(new ME_Hover_2Type_Text(CFG.lang.get("MilitaryUpkeep") + ": "));
            nData.add(new ME_Hover_2Type_Text((GameValues.gvAdministrationPolicy.POLICY_MILITARY_UPKEEP[policyID] > 0.0f ? "+" : "") + (int)(GameValues.gvAdministrationPolicy.POLICY_MILITARY_UPKEEP[policyID] * 100.0f) + "%", CFG.COLOR_NEUTRAL2));
            nData.add(new ME_Hover_2Type_Image(Images.diploArmy, CFG.PADD, 0));
            nElements.add(new MEHover_2E(nData));
            nData.clear();
        }
        catch (Exception ex) {
            CFG.exceptionStack(ex);
        }
        return new ME_Hover_v2(nElements);
    }

    public boolean canBeAdded(int nCivID, int nIdeologyID) {
        String tTag = CFG.ideologiesMgr.getRealTag(CFG.core.getCiv(nCivID).getCivTag()) + CFG.ideologiesMgr.getIdeologyID(nIdeologyID).getExtraTag();
        for (int i = 0; i < CFG.core.getCivsSize(); ++i) {
            if (CFG.core.getCiv(i).getCivTag().equals(tTag)) {
                return false;
            }
            for (int j = 0; j < CFG.core.getCiv(i).getTagsCanFormCSize(); ++j) {
                if (!CFG.core.getCiv(i).getTagsCanFormC(j).equals(tTag)) continue;
                return false;
            }
        }
        return true;
    }

    public List<Boolean> canChangeToIdeology(int nCivID) {
        ArrayList<Boolean> out = new ArrayList<Boolean>();
        for (int i = 0; i < this.getIdeologiesSize(); ++i) {
            if (i == CFG.core.getCiv(nCivID).getIdeology()) {
                out.add(false);
                continue;
            }
            if (GameCalendar.CURRENT_AGEID < CFG.ideologiesMgr.getIdeologyID((int)i).AVAILABLE_SINCE_AGE_ID) {
                out.add(false);
                continue;
            }
            if (!this.canBeAdded(nCivID, i)) {
                out.add(false);
                continue;
            }
            if (i == this.REBELS_ID) {
                out.add(false);
                continue;
            }
            out.add(true);
        }
        return out;
    }

    public List<Boolean> canChangeToIdeology_All() {
        ArrayList<Boolean> out = new ArrayList<Boolean>();
        for (int i = 0; i < this.getIdeologiesSize(); ++i) {
            out.add(true);
        }
        return out;
    }

    public final int getIdeologiesSize() {
        return this.lIdeologies.size();
    }

    public final Ideology getIdeologyID(int i) {
        return this.lIdeologies.get(i);
    }

    public static class ConfigIdeologiesData {
        public String Age_of_Civilizations;
        public ArrayList Government;
    }

    public static class Data_Ideologies {
        public String Name;
        public String Extra_Tag;
        public int GOV_GROUP_ID;
        public float ACCEPTABLE_TAXATION;
        public float MIN_GOODS;
        public float MIN_INVESTMENTS;
        public float RESEARCH_COST;
        public int COST_OF_MOVE;
        public int COST_OF_MOVE_TO_THE_SAME_PROV;
        public int COST_OF_MOVE_OWN_PROV;
        public int COST_OF_RECRUIT;
        public int COST_OF_DISBAND;
        public int COST_OF_PLUNDER;
        public int DEFENSE_BONUS;
        public int ATTACK_BONUS = 0;
        public int STABILITY_BONUS = 0;
        public float RESEARCH_SPEED = 1.0f;
        public float BUILDING_COST = 1.0f;
        public float CONSTRUCTION_SPEED = 1.0f;
        public float MILITARY_UPKEEP;
        public float ADMINISTRATION_COST;
        public float ADMINISTRATION_COST_DISTANCE;
        public float ADMINISTRATION_COST_CAPITAL;
        public float INCOME_TAXATION;
        public float INCOME_PRODUCTION;
        public int CAN_BECOME_CIVILIZED;
        public float CIVILIZE_TECH_LEVEL;
        public int AVAILABLE_SINCE_AGE_ID;
        public boolean REVOLUTIONARY;
        public String DESC = "";
        public String AI_TYPE;
        public int R;
        public int G;
        public int B;
    }
}



