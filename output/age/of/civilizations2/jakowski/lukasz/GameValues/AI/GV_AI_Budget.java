
package age.of.civilizations2.jakowski.lukasz.GameValues.AI;

public class GV_AI_Budget {
    public int BUDGET_MAX = 500;
    public int MAX_RESEARCH_IF_GOLD_OVER = 999999;
    public float WAR_BASE_HAPPINESS = 0.7f;
    public int WAR_HAPPINESS_THRESHOLD_VERY_LOW = 20;
    public int WAR_HAPPINESS_THRESHOLD_LOW = 40;
    public int WAR_HAPPINESS_THRESHOLD_MEDIUM = 55;
    public int WAR_HAPPINESS_THRESHOLD_HIGH = 80;
    public float WAR_HAPPINESS_DIVISOR_VERY_LOW = 16.0f;
    public float WAR_HAPPINESS_DIVISOR_LOW = 4.0f;
    public float WAR_HAPPINESS_DIVISOR_MEDIUM = 2.0f;
    public float WAR_MIN_PROVINCE_HAPPINESS_RUN_FESTIVAL_MODIFIER = 115.0f;
    public int WAR_HAPPINESS_HIGH_RANDOM_1000 = 0;
    public float BASE_HAPPINESS = 0.7f;
    public int HAPPINESS_THRESHOLD_VERY_LOW = 20;
    public int HAPPINESS_THRESHOLD_LOW = 40;
    public int HAPPINESS_THRESHOLD_MEDIUM = 55;
    public int HAPPINESS_THRESHOLD_HIGH = 80;
    public float HAPPINESS_DIVISOR_VERY_LOW = 16.0f;
    public float HAPPINESS_DIVISOR_LOW = 4.0f;
    public float HAPPINESS_DIVISOR_MEDIUM = 2.0f;
    public float MIN_PROVINCE_HAPPINESS_RUN_FESTIVAL_MODIFIER = 115.0f;
    public int HAPPINESS_HIGH_RANDOM_1000 = 0;
    public float WAR_GOLD_RESERVE_BASE = 0.675f;
    public float WAR_GOLD_RESERVE_LOW = 0.25f;
    public float WAR_GOLD_RESERVE_REDUCTION_BASE = 0.4f;
    public float WAR_GOLD_RESERVE_REDUCTION_SCALE = 0.375f;
    public float GOLD_RESERVE_BASE = 1.0f;
    public float GOLD_RESERVE_LOCKED = 0.275f;
    public float GOLD_RESERVE_LOCKED_BONUS = 0.225f;
    public float GOLD_RESERVE_ASSIMILATION_MIN = 0.1f;
    public float GOLD_RESERVE_ASSIMILATION_SCALE = 0.9f;
    public float GOLD_RESERVE_TREASURY_MAX = 2.25f;
    public float GOLD_RESERVE_TREASURY_DECREASE = 0.75f;
    public float WAR_TOTAL_BUDGET_BASE = 0.97f;
    public float WAR_NO_MONEY_SPENDING_MIN = 0.04f;
    public int WAR_NO_MONEY_SPENDING_RAND_100 = 46;
    public float TOTAL_BUDGET_BASE = 0.97f;
    public float NO_MONEY_SPENDING_MIN = 0.04f;
    public int NO_MONEY_SPENDING_RAND_100 = 0;
    public int EXTRA_RESEARCH_EVERY_X_TURN = 27;
    public int EXTRA_RESEARCH_MIN_GOLD = 1000;
    public float EXTRA_RESEARCH_MIN = 0.3f;
    public int EXTRA_RESEARCH_RAND_100 = 32;
    // Research is not dropped to zero at war, but it is capped at a small share
    // (the user-facing rule: max 5% of the budget while at war).
    public float WAR_RESEARCH_SHARE = 0.5f;
    public float WAR_RESEARCH_BEHIND_MULT = 1.6f;
    public float WAR_RESEARCH_MAX = 0.05f;
    // At peace, a civ behind the world average reallocates budget to research,
    // scaling with the deficit so AI tech keeps up with the player.
    public float RESEARCH_BEHIND_PER_TECH = 0.05f;
    public float RESEARCH_BEHIND_MAX = 0.5f;
    // Dynamic peace research policy: 10% baseline with national science stances
    // (large civilisations / small wealthy states / behind-tech catch-up) and
    // crisis austerity. Stored in the existing CivPersonality.MIN_RESEARCH_SPENDINGS
    // field so existing saves remain binary-compatible.
    public float PEACE_RESEARCH_DEFAULT = 0.10f;
    public float PEACE_RESEARCH_MAX = 0.50f;
    public float PEACE_RESEARCH_AUSTERITY = 0.05f;
    public float PEACE_RESEARCH_CULTURE_TARGET = 0.25f;
    public int PEACE_RESEARCH_CULTURE_CHANCE_100 = 12;
    public int PEACE_RESEARCH_CULTURE_SIZE_CHANCE_100 = 30;
    public float PEACE_RESEARCH_CULTURE_RANDOM_100 = 15;
    /** Persistent stance review cadence: deterministic per-civ 30..60 turns (no per-turn RNG). */
    public int PEACE_RESEARCH_STANCE_MIN_TURNS = 30;
    public int PEACE_RESEARCH_STANCE_MAX_TURNS = 60;
    /** Economy-conditioned chance bonus at stance review (income per province + treasury). */
    public int PEACE_RESEARCH_ECONOMY_CHANCE_100 = 18;
    public float PEACE_RESEARCH_INCOME_PER_PROV_FOR_FULL_CHANCE = 300.0f;
    public int PEACE_RESEARCH_SMALL_CIV_MAX_PROVS = 12;
    public int PEACE_RESEARCH_BIG_CIV_MIN_PROVS = 40;
    public float PEACE_RESEARCH_SIZE_BONUS = 0.05f;
    public float PEACE_RESEARCH_BEHIND_BONUS_PER_TECH = 0.05f;
    public float PEACE_RESEARCH_BEHIND_BONUS_MAX = 0.15f;
    public int PEACE_RESEARCH_REVIEW_TURNS = 36;
    public int PEACE_RESEARCH_HAPPINESS_MIN = 70;
    public float PEACE_RESEARCH_HAPPINESS_BONUS = 0.03f;
}

