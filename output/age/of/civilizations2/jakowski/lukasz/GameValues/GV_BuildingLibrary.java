
package age.of.civilizations2.jakowski.lukasz.GameValues;

public class GV_BuildingLibrary {
    public String[] LIBRARY_NAMES = new String[]{"", "Library", "University", "ResearchLab", "Academy", "NationalResearchInstitute"};
    public float[] LIBRARY_BUILD_COST = new float[]{0.0f, 0.03f, 0.061f, 0.11f, 0.16f, 0.23f};
    public int[] LIBRARY_BUILD_MOVEMENT_COST = new int[]{0, 8, 12, 16, 20, 24};
    public int[] LIBRARY_RESEARCH_PER_POPULATION = new int[]{0, 500, 250, 125, 100, 75};
    public float[] LIBRARY_TECH_LEVEL = new float[]{0.0f, 0.25f, 0.5f, 0.85f, 1.15f, 1.5f};
    public int[] LIBRARY_CONSTRUCTION = new int[]{0, 2, 3, 4, 5, 6};
    public float LIBRARY_EXTRA_COST_PER_LIBRARY = 0.00425f;
    public float LIBRARY_COST_DEVELOPMENT_MODIFIER = 0.135f;
}
