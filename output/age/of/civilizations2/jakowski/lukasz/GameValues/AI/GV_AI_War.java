
package age.of.civilizations2.jakowski.lukasz.GameValues.AI;

public class GV_AI_War {
    public int STATUS_QUO_SINCE_LAST_ATTACK_TURNS = 34;
    public int STATUS_QUO_TURNS_NO_ONE_ATTACKED = 19;
    public int STATUS_QUO_NO_PROGRESS = 44;
    public int STATUS_QUO_WAR_IS_TOO_LONG = 479;
    public int PLUNDER_AT_WAR_CHANCE_100 = 7;
    public boolean USE_NEW_NAVAL_INVASION = true;
    // No cap on concurrent naval invasions: an island nation must be able to
    // assault every reachable island target, not stop after N missions.
    public int NAVAL_INVASION_LIMIT = Integer.MAX_VALUE;
    public int NAVAL_INVASION_FROM_OCCUPIED_ONLY_EVERY_X_TURNS = 4;
    public int NAVAL_INVASION_DELAY_HIGHER_RANK_CHANCE = 0;
    public int NAVAL_INVASION_DELAY_HIGHER_RANK_MIN_TURNS = 0;
    public int NAVAL_INVASION_DELAY_HIGHER_RANK_RANDOM_TURNS = 0;
    public int NAVAL_INVASION_RETAKE_OCCUPIED_PROVINCE_CHANCE_100 = 100;
    public int NAVAL_INVASION_DELAY_MIN_TURNS = 0;
    public int NAVAL_INVASION_DELAY_RANDOM_TURNS = 0;
    public boolean ENABLE_NAVAL_INVASION_DELAY_DISTANCE = false;
    // Maximum concurrent invasions for a civ with no land enemy (island war).
    public int NAVAL_INVASION_SEA_ONLY_LIMIT = Integer.MAX_VALUE;
    // Sea-only wars keep trying every turn instead of waiting out rank delays.
    public boolean NAVAL_INVASION_SEA_ONLY_SKIP_RANK_DELAY = true;
    // Bonus to targets not already receiving one of our invasion missions,
    // so remaining islands are not starved by a single high-score target.
    public float NAVAL_INVASION_UNTARGETED_BONUS = 1.35f;
    public boolean ALWAYS_JOIN_WAR = false;
    public int DENY_JOIN_WAR_IF_GOLD_BELOW = -500;
    public int DENY_JOIN_WAR_IF_RELATIONS_BELOW = -20;
    public boolean DENY_JOIN_WAR_IF_AGAINST_FRIENDLY_CIV = true;
    public boolean DENY_JOIN_WAR_IF_IS_ALREADY_AT_WAR = false;
    public int AI_LORD_MAX_WARS_JOINED_WHEN_PLAYER_IS_VASSAL = 2;
}

