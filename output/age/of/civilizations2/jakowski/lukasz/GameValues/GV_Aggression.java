
package age.of.civilizations2.jakowski.lukasz.GameValues;

/** Balanced tunables for the earnable personal/global aggression and weak-target AI system (R13.87). */
public class GV_Aggression {
    /** Personal aggression ceiling (civGD.civAggressionLevel is the save-compatible store). */
    public float MAX_PERSONAL_AGGRESSION = 8.0f;
    public float WAR_DECLARED_GAIN = 0.35f;
    public float WAR_PREPARATION_GAIN = 0.04f;
    public float INSULT_GAIN = 0.02f;
    public float PROVINCE_CONQUERED_GAIN = 0.06f;
    /** World-wide aggression normalisation ceiling. */
    public float GLOBAL_MAX = 4.0f;
    /** High world aggression dampens further earning (self-limiting balance). */
    public float GLOBAL_DAMPEN = 0.65f;
    public float PEACE_DECAY_BONUS = 0.006f;
    /** Respect (rank position + rank score + diplomatic standing) scales earning. */
    public float RESPECT_RANK_TOP = 10.0f;
    public float RESPECT_RANK_BOTTOM = 100.0f;
    public float RESPECT_MIN = 0.25f;
    public float RESPECT_MAX = 1.0f;
    public float RESPECT_SCORE_WEIGHT = 0.30f;
    public float RESPECT_STANDING_WEIGHT = 0.10f;
    /** Weak-target evaluation. */
    public float EASY_ARMY_RATIO = 1.35f;
    public float EASY_BUDGET_RATIO = 1.15f;
    public float VULNERABILITY_THRESHOLD = 0.55f;
    public float EASY_MAX_RELATION = 60.0f;
    public float EASY_SCORE_BONUS = 0.65f;
    public float AGGRESSION_ROLL_BONUS = 0.30f;
    public float AGGRESSION_WAR_SPEED_BONUS = 0.35f;
    public float AGGRESSION_SCORE_WEIGHT = 0.25f;
    public float TARGET_MOBILIZATION_PENALTY = 0.25f;
    public int MAX_WEAK_TARGET_CANDIDATES = 10;
}
