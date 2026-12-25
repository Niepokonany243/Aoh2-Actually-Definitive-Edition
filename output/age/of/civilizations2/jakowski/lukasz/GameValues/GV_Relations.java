
package age.of.civilizations2.jakowski.lukasz.GameValues;

public class GV_Relations {
    public int MAX_RELATION_VALUE = 100;
    public int MIN_RELATION_VALUE = -100;
    public int RELATIONS_DECAY_MAX = 30;
    public int RELATIONS_DECAY_MIN = -20;
    public int UPDATE_RELATIONS_DECAY_X_TURNS = 4;
    public float RELATIONS_DECAY_IF_POSITIVE = -0.295f;
    public float RELATIONS_DECAY_IF_NEGATIVE = 0.0145f;
    /** Raised from 44: genuine trust is required before a civ is classified as friendly. */
    public int FRIENDLY_MIN_RELATION = 60;
    public int HATED_MIN_RELATION = -25;
    /** Global 10x slowdown applied to every incremental relation change. */
    public float RELATION_CHANGE_GLOBAL_SCALE = 0.1f;
    /** Graded stability: 1.0 near neutral, 0.1 once |relation| >= full (10x harder to shift). */
    public float RELATION_STABILITY_START_ABS = 20.0f;
    public float RELATION_STABILITY_FULL_ABS = 70.0f;
    public float RELATION_STABILITY_HIGH_INERTIA = 0.1f;
    /** Extra asymmetry: slow to win over an enemy, slow to erode a friend. */
    public float RELATION_STABILITY_ENEMY_UP = 0.35f;
    public float RELATION_STABILITY_FRIEND_DOWN = 0.35f;
}
