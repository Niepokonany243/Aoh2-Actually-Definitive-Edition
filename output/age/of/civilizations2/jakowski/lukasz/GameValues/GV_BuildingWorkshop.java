
package age.of.civilizations2.jakowski.lukasz.GameValues;

public class GV_BuildingWorkshop {
    public String[] WORKSHOP_NAMES = new String[]{"", "SmallWorkshop", "Workshop", "ManufacturingHall", "IndustrialPlant", "AssemblyComplex", "AutomationPlant"};
    public float[] WORKSHOP_BUILD_COST = new float[]{0.0f, 0.0515f, 0.1f, 0.15f, 0.21f, 0.28f, 0.36f};
    public int[] WORKSHOP_BUILD_MOVEMENT_COST = new int[]{0, 18, 24, 30, 36, 42, 48};
    public float[] WORKSHOP_INCOME_PRODUCTION = new float[]{0.0f, 0.06f, 0.1f, 0.15f, 0.21f, 0.27f, 0.34f};
    public float[] WORKSHOP_TECHNOLOGY_LEVEL = new float[]{0.0f, 0.4f, 0.65f, 0.8f, 1.05f, 1.35f, 1.7f};
    public int[] WORKSHOP_CONSTRUCTION = new int[]{0, 2, 3, 3, 4, 4, 5};
    public float WORKSHOP_EXTRA_COST_PER_WORKSHOP = 0.002675f;
    public float WORKSHOP_COST_DEVELOPMENT_MODIFIER = 0.025f;
}
