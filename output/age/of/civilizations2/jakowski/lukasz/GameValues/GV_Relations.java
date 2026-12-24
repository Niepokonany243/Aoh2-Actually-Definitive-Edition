
package age.of.civilizations2.jakowski.lukasz.GameValues;

public class GV_Relations {
    public int MAX_RELATION_VALUE = 100;
    public int MIN_RELATION_VALUE = -100;
    public int RELATIONS_DECAY_MAX = 30;
    public int RELATIONS_DECAY_MIN = -20;
    public int UPDATE_RELATIONS_DECAY_X_TURNS = 4;
    public float RELATIONS_DECAY_IF_POSITIVE = -0.295f;
    public float RELATIONS_DECAY_IF_NEGATIVE = 0.0145f;
    public int FRIENDLY_MIN_RELATION = 44;
    public int HATED_MIN_RELATION = -25;
    /** Asymmetric inertia: slow to win over an enemy, slow to erode a friendship. */
    public float RELATION_STABILITY_ENEMY_UP = 0.35f;
    public float RELATION_STABILITY_FRIEND_DOWN = 0.35f;
}

