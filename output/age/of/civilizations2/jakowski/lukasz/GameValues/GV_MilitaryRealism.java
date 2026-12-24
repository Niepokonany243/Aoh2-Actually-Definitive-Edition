package age.of.civilizations2.jakowski.lukasz.GameValues;

public class GV_MilitaryRealism {
    public String[] MOBILIZATION_NAME = {"Peace", "Alert", "PartialMobilization", "FullMobilization", "TotalMobilization", "EmergencyLevy", "AdvancedArmy", "ProfessionalArmy", "EliteArmy"};
    public float[] MOBILIZATION_RECRUIT_COST = {1.0f, 0.9f, 0.75f, 0.55f, 0.4f, 0.25f, 1.0f, 0.95f, 0.9f};
    public float[] MOBILIZATION_UPKEEP = {1.0f, 0.9f, 0.8f, 0.7f, 0.6f, 0.5f, 0.95f, 0.9f, 0.85f};
    public float[] MOBILIZATION_ATTACK_BONUS = {0.0f, -2.0f, -6.0f, -12.0f, -20.0f, -35.0f, 5.0f, 12.0f, 22.0f};
    public float[] MOBILIZATION_DEFENSE_BONUS = {0.0f, -1.0f, -4.0f, -8.0f, -15.0f, -25.0f, 4.0f, 10.0f, 18.0f};
    public int DEMOBILIZATION_TURNS = 10;
    /** Graded tiers for summed neighbour relations (negative = threat, positive = peace dividend). */
    public float MOBILIZATION_EMERGENCY_RELATION_SUM = -150.0f;
    public float MOBILIZATION_TOTAL_RELATION_SUM = -100.0f;
    public float MOBILIZATION_FULL_RELATION_SUM = -50.0f;
    public float MOBILIZATION_PARTIAL_RELATION_SUM = -30.0f;
    public float MOBILIZATION_ALERT_RELATION_SUM = -10.0f;
    public float MOBILIZATION_PEACE_RELATION_SUM = 10.0f;
    public float MOBILIZATION_ADVANCED_RELATION_SUM = 40.0f;
    public float MOBILIZATION_PROFESSIONAL_RELATION_SUM = 80.0f;
    public float LOW_ECONOMY_RECRUIT_COST_REDUCTION_MAX = 0.55f;
    public float HIGH_ECONOMY_RECRUIT_COST_INCREASE = 0.15f;
    public float HIGH_ECONOMY_RECRUIT_COST_INCREASE_MAX = 0.4f;
    public float LOGISTICS_ARMY_POPULATION_THRESHOLD = 0.08f;
    public float LOGISTICS_UPKEEP_PER_OVER_THRESHOLD = 3.0f;
    public float LOGISTICS_UPKEEP_MAX = 0.75f;
}
