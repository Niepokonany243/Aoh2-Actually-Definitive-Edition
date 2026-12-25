
package age.of.civilizations2.jakowski.lukasz.GameValues;

public class GV_BuildingMarket {
    public String[] MARKET_NAMES = new String[]{"", "LocalMarket", "TownMarket", "TradeCenter", "GrandExchange", "GlobalTradeHub"};
    public float[] MARKET_BUILD_COST = new float[]{0.0f, 0.0525f, 0.0925f, 0.1425f, 0.20f, 0.27f};
    public int[] MARKET_BUILD_MOVEMENT_COST = new int[]{0, 16, 20, 26, 32, 38};
    public float[] MARKET_INCOME_TAXATION = new float[]{0.0f, 0.06f, 0.12f, 0.18f, 0.24f, 0.30f};
    public float[] MARKET_TECHNOLOGY_LEVEL = new float[]{0.0f, 0.3f, 0.5f, 0.75f, 1.05f, 1.4f};
    public int[] MARKET_CONSTRUCTION = new int[]{0, 2, 3, 3, 4, 5};
    public float MARKET_EXTRA_COST_PER_MARKET = 0.002475f;
    public float MARKET_COST_DEVELOPMENT_MODIFIER = 0.02125f;
}
