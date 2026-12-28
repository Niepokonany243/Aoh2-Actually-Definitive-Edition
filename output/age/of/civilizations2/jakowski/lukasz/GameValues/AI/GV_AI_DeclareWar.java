
package age.of.civilizations2.jakowski.lukasz.GameValues.AI;

public class GV_AI_DeclareWar {
    public float PERSONALITY_AI_AGGRESSION_MIN = 0.3f;
    public float PERSONALITY_AI_AGGRESSION_RANDOM = 0.7f;
    public float AI_MAX_RELATION_TO_DECLARE_WAR_WITH_PLAYER = 30.0f;
    public float AI_MAX_RELATION_TO_DECLARE_WAR = 50.0f;
    public boolean AI_PREPARE_FOR_WAR_PRIORITIZE_TRIBAL = true;
    public int AI_PREPARE_FOR_WAR_PRIORITIZE_NEIGHBORS_TRIBAL_CHANCE = 74;
    public int AI_PREPARE_FOR_WAR_CONQUER_TRIBAL_TOP_RANK_CIVS = 4;
    public int AI_PREPARE_FOR_WAR_CONQUER_TRIBAL_TOP_RANK_CIVS_CHANCE = 19;
    public int AI_PREPARE_FOR_WAR_CONQUER_TRIBAL_LIMIT = 10;
    public boolean AI_CONQUER_VASSALS = false;
    public int AI_CONQUER_OWN_VASSALS_IF_OVER = 50;
    public int AI_CONQUER_OWN_VASSALS_CHANCE = 68;
    public int AI_PREPARE_FOR_WAR_AGAINST_OWN_VASSAL_CHANCE = 6;
    public int AI_PREPARE_FOR_WAR_CLOSEST_CIV_CHANCE = 88;
    public int AI_PREPARE_FOR_WAR_CLOSEST_CIV_CIVS_LIMIT = 5;
    public int AI_PREPARE_FOR_WAR_CHECK_LIMIT = 5;
    public int AI_PREPARE_FOR_WAR_CHOOSE_WEAKEST_RANDOM_NUMBER = 100;
    public int AI_PREPARE_FOR_WAR_CHOOSE_WEAKEST_CLOSEST_CIV_ALL_PROVINCES_CHANCE = 78;
    public int AI_PREPARE_FOR_WAR_CHOOSE_WEAKEST_CLOSEST_CIV_CAPITAL_CHANCE = 95;
    public int AI_PREPARE_FOR_WAR_CHOOSE_WEAKEST_CIV_PROVINCES_CHANCE = 96;
    public int AI_PREPARE_FOR_WAR_CHOOSE_WEAKEST_CIV_ARMY_MAX_CHANCE = 98;
    public float AI_DECLARE_WAR_ALLIES_ARMY_MODIFIER = 0.85f;
    public float AI_DECLARE_WAR_ALLIES_ARMY_MODIFIER_DEFENDERS = 0.9f;
    public float AI_DECLARE_WAR_DEFENDER_ARMY_MODIFIER = 0.9f;
    public int AI_PREPARE_FOR_WAR_CIVS_LIMIT = 2;
    public int AI_DECLARE_WAR_ONLY_IF_GOLD_OVER = 50;
    public float AI_DECLARE_WAR_ONLY_IF_STABILITY_OVER = 0.5f;
    public float AI_DECLARE_WAR_ONLY_IF_HAPPINESS_OVER = 45.0f;
    public int BASE_WAR_CHECK_DELAY_TURNS = 16;
    public int SOFT_WAR_CHECK_DELAY_TURNS = 4;
    public int SOFT_WAR_CHECK_DELAY_RANDOM_TURNS = 6;
    public int WAR_CHECK_DELAY_RANDOM_TURNS = 10;
    public int WAR_CHECK_DELAY_RANDOM_TURNS_AFTER_PREPARATION = 25;
    public int WAR_CHECK_DELAY_RANDOM_TURNS_TRIBAL = 35;
    public float WAR_CHECK_CIV_COUNT_RANDOM_DIVISOR = 30.0f;
    public float WAR_CHECK_CIV_COUNT_RANDOM_DIVISOR_2 = 25.0f;
    public int NAVAL_EXPANSION_RANDOM_CHANCE_100 = 3;
    public int MIN_PROVINCES_FOR_NAVAL_ACTIONS = 4;
    public int DECLARE_WAR_TARGET_RELATION = -20;
    public float RELATION_MODIFIER_BASE = 1.275f;
    public int RELATION_MODIFIER_RANDOM_1000 = 975;
    public float BUDGET_MODIFIER_BASE = 0.125f;
    public int BUDGET_MODIFIER_RANDOM_1000 = 1755;
    public float CIV_SIZE_MODIFIER = 0.625f;
    public float WAR_PREPARATION_MIN_BUDGET_RATIO = 0.695f;
    public int WAR_PREPARATION_MIN_TURNS = 3;
    public int WAR_PREPARATION_RANDOM_TURNS = 4;
    public float TRADE_RQ_COALITION_MIN_BUDGET_RATIO = 0.605f;
    public int COALITION_DEFENSIVE_PACT_TURNS = 200;
    public int TRADE_RQ_COALITION_BRIBE_GOLD_MIN = 100;
    public int TRADE_RQ_COALITION_BRIBE_GOLD_RANDOM = 350;
    public float TRADE_RQ_COALITION_BRIBE_GOLD_PERC_OF_ARMY_MIN = 0.2f;
    public int TRADE_RQ_COALITION_BRIBE_GOLD_PERC_OF_ARMY_RANDOM_100 = 30;
    public float SCORE_MAX_BUDGET_RATIO = 0.95f;
    public float SCORE_CIV_AGGRESSION_DIVISOR = 4.0f;

    // Big countries avoid direct war against similarly ranked powers.
    // Rank position (1 = strongest). Divisors apply to the direct-war chance.
    public boolean RANK_AVOID_ENABLED = true;
    public int RANK_AVOID_BIG_COUNTRY_RANK_MAX = 10;
    public int RANK_AVOID_DIFF_1 = 1;
    public float RANK_AVOID_DIVISOR_1 = 3.0f;
    public int RANK_AVOID_DIFF_2 = 3;
    public float RANK_AVOID_DIVISOR_2 = 2.0f;
    public int RANK_AVOID_DIFF_3 = 8;
    public float RANK_AVOID_DIVISOR_3 = 1.4f;
    // Long hostility / very negative relations erode the avoidance.
    public float RANK_AVOID_RELATION_START = -50.0f;
    public float RANK_AVOID_RELATION_FULL = -100.0f;
    public float RANK_AVOID_MAX_RELAX = 0.75f;
    public int RANK_AVOID_RETRY_EXTRA_TURNS = 20;

    // Proxy wars: a big country sponsors a third country to declare war
    // on the target instead of declaring direct war itself.
    public boolean PROXY_WAR_ENABLED = true;
    public float PROXY_WAR_MIN_RELATION_TO_SPONSOR = -20.0f;
    public int PROXY_WAR_GOLD_BASE = 100;
    public float PROXY_WAR_GOLD_PER_ENEMY_UNIT = 1.0f;
    public float PROXY_WAR_GOLD_PER_ENEMY_PROVINCE = 3.0f;
    public float PROXY_WAR_GOLD_INCOME_MULTIPLIER = 2.0f;

    // R14.26 opportunistic wars: smaller/struggling/already-busy targets are
    // favoured; big-vs-big stays rare via RANK_AVOID above; coalitions form
    // when the attacker is too weak alone; world tension raises the odds.
    public boolean OPPORTUNISTIC_WAR_ENABLED = true;
    public int OPPORTUNISTIC_CHECK_BASE_TURNS = 10;
    public int OPPORTUNISTIC_CHECK_RANDOM_TURNS = 14;
    public float OPPORTUNISTIC_CHANCE = 0.035f;
    public float OPPORTUNISTIC_SOLO_BUDGET_RATIO = 0.70f;
    public float OPPORTUNISTIC_COALITION_BUDGET_RATIO = 0.65f;
    public float OPPORTUNISTIC_GLOBAL_WAR_BUDGET_RATIO = 0.50f;
    public float OPPORTUNISTIC_MAX_TROUBLE_RATIO = 0.28f;
    // R14.30: small/weak countries may join an ongoing war against a clearly
    // losing side even when they are not stronger or better ranked.
    public float OPPORTUNISTIC_JOIN_CHANCE = 0.12f;
    public float OPPORTUNISTIC_JOIN_LOSING_RATIO = 1.20f;
    public int OPPORTUNISTIC_MAX_JOIN_OPPONENTS = 4;
    // R14.34: defensive join pass - countries may join the defender side against a losing aggressor.
    public float OPPORTUNISTIC_DEFENSIVE_JOIN_CHANCE = 0.18f;
    public int OPPORTUNISTIC_DEFENSIVE_JOIN_CHECK_BASE_TURNS = 6;
    public int OPPORTUNISTIC_DEFENSIVE_JOIN_CHECK_RANDOM_TURNS = 8;
    public float OPPORTUNISTIC_ATTACKER_LOSING_RATIO = 1.20f;
    // R14.36: join only when a side is ACTUALLY losing this war (war score from
    // occupied provinces, not peacetime strength ratios).
    public int OPPORTUNISTIC_JOIN_MIN_WAR_SCORE = 5;
}

