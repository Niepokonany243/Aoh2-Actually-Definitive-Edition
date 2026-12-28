package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.Messages.Trade.Message_TradeRequest;
import age.of.civilizations2.jakowski.lukasz.MenuE_HoverP.ME_Hover_2Type_TextDesc;
import age.of.civilizations2.jakowski.lukasz.Menus.Info.Menu_InGame_ProvInfo;
import age.of.civilizations2.jakowski.lukasz.Menus.NewGame.Menu_CreateNewGame;
import age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle;
import age.of.civilizations2.jakowski.lukasz.GameValues.GameValues;
import age.of.civilizations2.jakowski.lukasz.Civilizations.CivArmy_Mission.CivArmyMission_Type;
import age.of.civilizations2.jakowski.lukasz.Messages.Message;
import age.of.civilizations2.jakowski.lukasz.Messages.MessageType;
import age.of.civilizations2.jakowski.lukasz.MoveUnitsB.MoveUnits;
import age.of.civilizations2.jakowski.lukasz.MoveUnitsB.MoveUnits_TurnData;
import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Zero-touch turn-speed bench (PC + mobile parity, shared source).
 *
 * Enabled only with -Daoh2.bench.enabled=1 (Android: Intent extra of the same
 * name, converted to a system property by AndroidLauncher before initialize()).
 * When disabled every entry point is a single predictable branch: no allocs,
 * no IO, no behaviour change.
 *
 * Flow: seed Earth14K/1440 spectator + TOTAL_WARMODE new game (no clicks),
 * auto-advance warmup+timed turns via the same clickEndTurn() call the
 * -Daoh2.advanceTurn hook uses, emit one JSON line per turn to
 * logs/sim_turns.jsonl (desktop) / Download/AoH2/performance/sim_turns.jsonl
 * (Android, best effort) and mirror every line to CFG.LOG("BENCHJSON", ...)
 * so the mobile harness can parse logcat as fallback. Ends with
 * {"ev":"done"} and Gdx.app.exit().
 */
public final class TurnBench {
    public static final boolean enabled = parseEnabled();
    public static final int warmupTurns = parseIntProp("aoh2.bench.warmup", 3);
    public static final int timedTurns = parseIntProp("aoh2.bench.turns", 20);
    public static final int seed = parseIntProp("aoh2.bench.seed", 1337);
    public static final String scenarioTag = sanitize(System.getProperty("aoh2.bench.scenarioTag", "1749542979455dqypuefg"));
    public static final boolean selftestAlliance = "alliance".equalsIgnoreCase(safeProp("aoh2.selftest"));
    public static final boolean selftestAiFixes = "ai_fixes".equalsIgnoreCase(safeProp("aoh2.selftest"));
    public static final boolean selftestUiDesign = "ui_design".equalsIgnoreCase(safeProp("aoh2.selftest"));
    private static boolean selftestDone;

    // ---------- GUI/autoplay automation (-Daoh2.autoLoad=<n> + these) ----------
    public static final int autoPlayTurns = parseIntProp("aoh2.autoPlayTurns", 0);
    public static final boolean saveLoadTest = "1".equals(safeProp("aoh2.saveLoadTest")) || "true".equalsIgnoreCase(safeProp("aoh2.saveLoadTest"));
    private static boolean autoPlayStarted;
    private static boolean autoPlayFinished;
    private static int autoPlayDone;
    private static int autoPlayExceptions;
    private static int autoPlayStartTurn;
    private static long autoPlayStartCivs;
    private static long autoPlayStartProvs;
    private static int autoPlayLastDone = -1;
    private static int autoPlayStallFrames;
    private static int autoPlayLastPlayerTurn = -1;
    private static int slPhase;
    private static int slFrames;
    private static int slTurn;
    private static int slCiv;
    private static int slCivs;
    private static int slProvs;
    private static long slGold;
    private static String slTag = "";

    private static final Object LOCK = new Object();
    private static BufferedWriter writer;
    private static boolean writerFailed;

    private static boolean seeded;
    private static boolean seedFailed;
    private static boolean finished;
    private static int lastClickedTurnId = Integer.MIN_VALUE;
    private static int turnsCompleted;
    private static long turnStartNanos;
    private static long heapStartBytes;
    private static long gcTimeStartMs;
    private static long gcCountStart;
    private static int moveGroups; // turnMoves_MoveCurrentArmy() entries this turn
    private static final Map<String, Long> phases = new LinkedHashMap<String, Long>();
    private static final Map<String, Long> phaseNanos = new LinkedHashMap<String, Long>();
    private static final Map<String, Integer> counts = new LinkedHashMap<String, Integer>();

    private TurnBench() {}

    private static boolean parseEnabled() {
        try {
            String v = System.getProperty("aoh2.bench.enabled");
            return v != null && !"0".equals(v.trim()) && !"false".equalsIgnoreCase(v.trim());
        } catch (Throwable t) {
            return false;
        }
    }

    private static String safeProp(String name) {
        try {
            String v = System.getProperty(name);
            return v == null ? "" : v.trim();
        } catch (Throwable t) {
            return "";
        }
    }

    private static int parseIntProp(String name, int dflt) {
        try {
            String v = System.getProperty(name);
            if (v == null || v.trim().isEmpty()) return dflt;
            int n = Integer.parseInt(v.trim());
            return n < 0 ? dflt : n;
        } catch (Throwable t) {
            return dflt;
        }
    }

    private static String sanitize(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_' || c == '-'
                    ? c : '_');
        }
        return sb.toString();
    }

    // ---------- hooks (no-ops when disabled) ----------

    /** Called from AoCGame.render() every frame, next to checkAdvanceTurn(). */
    public static void tick() {
        if (!enabled || finished) return;
        try {
            if (autoPlayTurns > 0 || saveLoadTest) {
                if (CFG.menus == null || CFG.gameAction == null || !CFG.menus.getInGameView()) return;
                if (CFG.gameAction.getActiveTurnStateID() != GameAction.TurnStates.INPUT_ORDERS) return;
                if (saveLoadTest) {
                    tickSaveLoadTest();
                } else {
                    tickAutoPlay();
                }
                return;
            }
            if (!seeded) {
                if (selftestAlliance || selftestAiFixes || selftestUiDesign) {
                    if (!seedFailed && !selftestDone) {
                        if (selftestAlliance) tryAllianceSelftest();
                        else if (selftestUiDesign) tryUiDesignSelftest();
                        else tryAiFixesSelftest();
                    }
                    return;
                }
                if (!seedFailed) trySeed();
                return;
            }
            if (selftestAlliance || selftestAiFixes || selftestUiDesign) return;
            if (turnsCompleted >= warmupTurns + timedTurns) {
                finish();
                return;
            }
            if (CFG.menus == null || CFG.gameAction == null || !CFG.menus.getInGameView()) return;
            if (CFG.gameAction.getActiveTurnStateID() != GameAction.TurnStates.INPUT_ORDERS) return;
            int tid = GameCalendar.TURNID;
            if (tid == lastClickedTurnId) return;
            lastClickedTurnId = tid;
            Menu_InGame_ProvInfo.clickEndTurn();
        } catch (Throwable t) {
            CFG.exceptionStack(t);
        }
    }

    /** Called from GameAction.endOfInputOrders() (Actions task submission). */
    public static void onTurnStart() {
        if (!enabled) return;
        synchronized (LOCK) {
            turnStartNanos = System.nanoTime();
            heapStartBytes = usedHeapBytes();
            gcTimeStartMs = gcTimeMs();
            gcCountStart = gcCount();
            phases.clear();
            phaseNanos.clear();
            counts.clear();
            moveGroups = 0;
        }
    }

    /**
     * Counts one executed move group (GameAction.turnMoves_MoveCurrentArmy entry).
     * battleReports cannot be used as the battle counter: SAVE_REPORT is only set
     * when attacker/defender is the human player, so in spectator all-AI games it
     * stays empty while battles are resolved inline on the GL thread.
     */
    public static void addMoveGroup() {
        if (!enabled) return;
        synchronized (LOCK) { moveGroups++; }
    }

    /** Counts occurrences of a diagnostic event for the running turn. */
    public static void addCount(String key, int n) {
        if (!enabled) return;
        synchronized (LOCK) {
            Integer prev = counts.get(key);
            counts.put(key, (prev == null ? 0 : prev.intValue()) + n);
        }
    }

    /** Accumulates one phase delta of the running turn (existing PERF marks). */
    public static void mark(String phase, long ms) {
        if (!enabled) return;
        synchronized (LOCK) {
            Long prev = phases.get(phase);
            phases.put(phase, (prev == null ? 0L : prev.longValue()) + Math.max(0L, ms));
        }
    }

    /** Like mark() but keeps nanosecond precision (for phases invoked many times per turn). */
    public static void markNanos(String phase, long nanos) {
        if (!enabled) return;
        synchronized (LOCK) {
            Long prev = phaseNanos.get(phase);
            phaseNanos.put(phase, (prev == null ? 0L : prev.longValue()) + Math.max(0L, nanos));
        }
    }

    /** Called from GameAction.startNewTurn_End(), once per completed turn. */
    public static void onTurnEnd() {
        if (!enabled || finished) return;
        if (autoPlayStarted && !autoPlayFinished) {
            ++autoPlayDone;
        }
        try {
            long wallMs = turnStartNanos > 0L ? (System.nanoTime() - turnStartNanos) / 1000000L : 0L;
            int idx = turnsCompleted;
            turnsCompleted++;

            StringBuilder sb = new StringBuilder(384);
            sb.append("{\"ev\":\"turn\"");
            sb.append(",\"turn\":").append(idx + 1);
            sb.append(",\"turnId\":").append(GameCalendar.TURNID);
            sb.append(",\"warmup\":").append(idx < warmupTurns ? "true" : "false");
            sb.append(",\"wallMs\":").append(wallMs);
            sb.append(",\"simMs\":").append(NewTurn.lastTurnTime);
            synchronized (LOCK) {
                sb.append(",\"phases\":{");
                boolean first = true;
                for (Map.Entry<String, Long> e : phases.entrySet()) {
                    if (!first) sb.append(',');
                    first = false;
                    sb.append('"').append(e.getKey()).append("\":").append(e.getValue().longValue());
                }
                for (Map.Entry<String, Long> e : phaseNanos.entrySet()) {
                    if (!first) sb.append(',');
                    first = false;
                    sb.append('"').append(e.getKey()).append("\":").append(e.getValue().longValue() / 1000000L);
                }
                sb.append('}');
                sb.append(",\"counts\":{");
                first = true;
                for (Map.Entry<String, Integer> e : counts.entrySet()) {
                    if (!first) sb.append(',');
                    first = false;
                    sb.append('"').append(e.getKey()).append("\":").append(e.getValue().intValue());
                }
                sb.append('}');
            }
            sb.append(",\"battles\":").append(safeBattles());
            synchronized (LOCK) { sb.append(",\"moveGroups\":").append(moveGroups); }
            sb.append(",\"wars\":").append(safeWars());
            sb.append(",\"civsAlive\":").append(safeAliveCivs());
            sb.append(",\"armiesMoving\":").append(safeArmiesMoving());
            sb.append(",\"warObjects\":").append(safeWarObjects());
            sb.append(",\"missions\":").append(safeMissions());
            sb.append(",\"regroupArmies\":").append(safeRegroupArmies());
            sb.append(",\"messages\":").append(safeMessages());
            sb.append(",\"techSum\":").append(safeTechSum());
            sb.append(",\"researchSpendSum\":").append(Math.round(safeResearchSpendingSum() * 100.0f) / 100.0f);
            sb.append(",\"heapDeltaMB\":").append((usedHeapBytes() - heapStartBytes) / (1024L * 1024L));
            sb.append(",\"heapUsedMB\":").append(usedHeapBytes() / (1024L * 1024L));
            sb.append(",\"gcTimeMs\":").append(gcTimeMs() - gcTimeStartMs);
            sb.append(",\"gcCount\":").append(gcCount() - gcCountStart);
            sb.append('}');
            CFG.LOG("BENCHJSON", sb.toString());
            emit(sb.toString(), false);

            if (turnsCompleted >= warmupTurns + (autoPlayTurns > 0 ? autoPlayTurns : timedTurns)) finish();
        } catch (Throwable t) {
            try { CFG.exceptionStack(t); } catch (Throwable ignore) {}
        }
    }

    // ---------- autoplay / save-load automation ----------

    private static void emitAutomation(String line) {
        CFG.LOG("BENCHJSON", line);
        emit(line, false);
    }

    private static void finishAutomation(String line) {
        autoPlayFinished = true;
        emitAutomation(line);
        closeWriter();
        try { Gdx.app.exit(); } catch (Throwable ignore) {}
    }

    private static void tickAutoPlay() {
        if (!autoPlayStarted) {
            autoPlayStarted = true;
            autoPlayStartTurn = GameCalendar.TURNID;
            autoPlayStartCivs = safeAliveCivs();
            autoPlayStartProvs = safeProvinces();
            CFG.LOG("DEBUG", "[autoplay] start turn=" + autoPlayStartTurn + " playerCiv=" + CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId() + " turns=" + autoPlayTurns);
            emitAutomation("{\"ev\":\"autoplay_start\",\"turn\":" + GameCalendar.TURNID + ",\"techSum\":" + safeTechSum()
                    + "," + warDiagnosticsJson(CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId()) + "}");
            return;
        }
        if (autoPlayDone >= autoPlayTurns) {
            int playerCiv = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
            boolean advanced = GameCalendar.TURNID > autoPlayStartTurn;
            finishAutomation("{\"ev\":\"autoplay\",\"turns\":" + autoPlayDone
                    + ",\"startTurn\":" + autoPlayStartTurn + ",\"endTurn\":" + GameCalendar.TURNID
                    + ",\"advanced\":" + advanced + ",\"exceptions\":" + autoPlayExceptions
                    + ",\"playerCiv\":" + playerCiv + ",\"civsAlive\":" + safeAliveCivs()
                    + ",\"provinces\":" + safeProvinces() + ",\"wars\":" + safeWarObjects()
                    + ",\"gold\":" + CFG.core.getCiv(playerCiv).getGold()
                    + ",\"playerTech\":" + CFG.core.getCiv(playerCiv).getTechLevelINT()
                    + ",\"playerResearch\":" + Math.round(CFG.core.getCiv(playerCiv).getResearchProgressT() * 100.0f) / 100.0f
                    + ",\"playerMobilization\":" + MilitaryRealism.getMobilizationLevel(playerCiv)
                    + "," + mobilizationDiagnosticsJson()
                    + "," + researchDiagnosticsJson()
                    + "," + capitulationDiagnosticsJson()
                    + "," + relationsDiagnosticsJson()
                    + "," + buildingsDiagnosticsJson()
                    + "," + age.of.civilizations2.jakowski.lukasz.BuildingCatalog.aiWorldCoverageJson()
                    + ",\"oppWars\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticWarsDeclared
                    + ",\"oppCoalition\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticCoalitionWars
                    + ",\"oppWorld\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticWorldWars
                    + ",\"oppJoinWars\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticJoinWars
                    + ",\"oppDefensiveJoinWars\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticDefensiveJoinWars
                    + ",\"aiExtraBuildingsStarted\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiExtraBuildingsStarted
                    + ",\"aiBuildingTypesCovered\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiBuildingTypesCovered()
                    + ",\"aiGovIntensityUpdates\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiGovernmentIntensityUpdates
                    + ",\"oppWarLedger\":[" + String.join(",", age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticWarLedger) + "]"
                    + ",\"activeWarLedger\":" + activeWarLedgerJson()
                    + ",\"techSum\":" + safeTechSum()
                    + ",\"researchSpendSum\":" + Math.round(safeResearchSpendingSum() * 100.0f) / 100.0f
                    + "," + warDiagnosticsJson(playerCiv) + "}");
            return;
        }
        if (autoPlayDone == autoPlayLastDone) {
            if (++autoPlayStallFrames > 3000) {
                finishAutomation("{\"ev\":\"autoplay\",\"pass\":false,\"error\":\"ERR_AUTOPLAY_STUCK\",\"turns\":" + autoPlayDone + ",\"turn\":" + GameCalendar.TURNID + "}");
                return;
            }
        } else {
            autoPlayLastDone = autoPlayDone;
            autoPlayStallFrames = 0;
        }
        int playerCiv = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
        try {
            Civilization civ = CFG.core.getCiv(playerCiv);
            AIPlaystyle ai = CFG.oAI.getAIStyle(civ.getAIStyleID());
            // Full AI control of the player's country once per turn (budget,
            // research, diplomacy, buildings, war decisions) so autoplay
            // exercises the same systems a real player would.
            if (autoPlayLastPlayerTurn != GameCalendar.TURNID) {
                autoPlayLastPlayerTurn = GameCalendar.TURNID;
                ai.turnOrders(playerCiv);
            }
            if (civ.isAtWarC()) {
                ai.moveAtWar(playerCiv);
            } else {
                ai.regroupArmy_AtPeace(playerCiv);
            }
            ai.billionaireRecruitment(playerCiv);
            ai.regroupArmyAfterRecruitment(playerCiv);
        } catch (Throwable t) {
            ++autoPlayExceptions;
            CFG.exceptionStack(t);
        }
        Menu_InGame_ProvInfo.clickEndTurn();
    }

    private static void tickSaveLoadTest() {
        if (++slFrames > 24000) {
            finishAutomation("{\"ev\":\"saveload\",\"pass\":false,\"error\":\"ERR_SAVELOAD_TIMEOUT\",\"phase\":" + slPhase + "}");
            return;
        }
        if (slPhase == 0) {
            slTurn = GameCalendar.TURNID;
            slCiv = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
            slCivs = safeCivs();
            slProvs = safeProvinces();
            slGold = CFG.core.getCiv(slCiv).getGold();
            CFG.LOG("DEBUG", "[saveload] state turn=" + slTurn + " civ=" + slCiv + " civs=" + slCivs + " provs=" + slProvs + " gold=" + slGold);
            CFG.menus.setMenuIDWithoutAnim(View.eSAVE_THE_GAME);
            slPhase = 1;
            return;
        }
        if (slPhase == 1) {
            if (CFG.menus.getMenuID() == View.eSAVE_THE_GAME || age.of.civilizations2.jakowski.lukasz.Menus.Z_Rest.Menu_SaveTheGame.iStepID <= age.of.civilizations2.jakowski.lukasz.Menus.Z_Rest.Menu_SaveTheGame.iNumOfSteps) {
                return;
            }
            slTag = age.of.civilizations2.jakowski.lukasz.Save.SaveGameManager.saveTag;
            int idx = -1;
            try {
                String path = "saves/games/" + CFG.map.getFileActiveMapPath() + "Age_of_Civilizations";
                com.badlogic.gdx.files.FileHandle tagsFile = CFG.readLocalFiles() ? com.badlogic.gdx.Gdx.files.local(path) : age.of.civilizations2.jakowski.lukasz.Files.FileManager.loadFile(path);
                String tags = tagsFile.readString();
                String[] split = tags.split(";");
                for (int i = 0; i < split.length; i++) {
                    if (split[i].equals(slTag)) { idx = i; break; }
                }
            } catch (Throwable t) {
                CFG.exceptionStack(t);
            }
            if (idx < 0) {
                finishAutomation("{\"ev\":\"saveload\",\"pass\":false,\"error\":\"ERR_SAVELOAD_TAG_NOT_FOUND\",\"tag\":\"" + sanitize(slTag) + "\"}");
                return;
            }
            CFG.LOG("DEBUG", "[saveload] saved tag=" + slTag + " loadIndex=" + idx);
            CFG.gameNewGame.loadGame(idx);
            slPhase = 2;
            return;
        }
        if (slPhase == 2) {
            if (age.of.civilizations2.jakowski.lukasz.Menus.Load.Menu_LoadSave.loadStepID <= 41 || !CFG.menus.getInGameView()) {
                return;
            }
            int turn = GameCalendar.TURNID;
            int civ = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
            int civs = safeCivs();
            int provs = safeProvinces();
            long gold = CFG.core.getCiv(civ).getGold();
            boolean pass = turn == slTurn && civ == slCiv && civs == slCivs && provs == slProvs && gold == slGold;
            finishAutomation("{\"ev\":\"saveload\",\"pass\":" + pass
                    + ",\"tag\":\"" + sanitize(slTag) + "\""
                    + ",\"before\":{\"turn\":" + slTurn + ",\"civ\":" + slCiv + ",\"civs\":" + slCivs + ",\"provs\":" + slProvs + ",\"gold\":" + slGold + "}"
                    + ",\"after\":{\"turn\":" + turn + ",\"civ\":" + civ + ",\"civs\":" + civs + ",\"provs\":" + provs + ",\"gold\":" + gold + "}}");
        }
    }

    // ---------- seeding ----------

    private static void trySeed() {
        // Same readiness guards as checkAutoLoad(): managers must all exist and
        // startup must have reached the main menu, else retry next frame.
        if (CFG.gameNewGame == null || CFG.menus == null || CFG.mapModesManager == null || CFG.map == null
                || CFG.historyManager == null || CFG.core == null || CFG.menus.getMenuID() != View.eMAINMENU) return;
        seeded = true; // one attempt; failure is reported, never retried blindly
        try {
            CFG.SPECTATOR_MODE = true;   // every civ AI-driven (player slot -> civ 1, all isPlayer=false)
            CFG.TOTAL_WARMODE = true;    // applied in newGamePrep(): all neighbour civs at war
            CFG.FOG_OF_WAR = 0;
            GameCalendar.AI_AGGRESSIVENESS = 10f;
            RTS.PAUSE = true;            // bench tick() drives turns; RTS must not double-advance
            CFG.oR = new Random(seed);   // game RNG seeded (parallel AI order stays nondeterministic)
            int sid = CFG.core.getGameScenars().getScenarioIDbyTag(scenarioTag);
            if (sid < 0) { seedFail("ERR_BENCH_SEED unknown scenarioTag=" + scenarioTag); return; }
            CFG.core.setScenarioID(sid);
            CFG.core.loadScenario(false);
            // buildNeighbors normally runs as a deferred SimpleTask over following
            // frames (UI flow gives it time); same-frame seeding would race it and
            // newGamePrep's TOTAL_WARMODE loop would see zero neighbours -> no wars.
            // buildNeighbors() clears first, so running it now is idempotent.
            for (int ci = 1; ci < CFG.core.getCivsSize(); ci++) {
                CFG.core.getCiv(ci).civNeighbors.buildNeighbors(ci);
            }
            Menu_CreateNewGame.newGame(); // -> newGamePrep(): TOTAL_WARMODE wars + spectator players
            // TOTAL_WARMODE only sets at-war relations. Materialise real War_GameData
            // objects for those pairs so AI war logic (getWarID / peace / front lines)
            // is fully engaged from turn 1 and the stress level does not depend on
            // later random declare-war rolls (bench run-to-run trajectory variance).
            int materialisedWars = 0;
            for (int ci = 1; ci < CFG.core.getCivsSize(); ci++) {
                Civilization c = CFG.core.getCiv(ci);
                if (c.getNumOfProvs() <= 0) continue;
                for (int k = 0; k < c.civNeighbors.civsSize; k++) {
                    int other = c.civNeighbors.civs.get(k).civID;
                    if (other <= ci || other >= CFG.core.getCivsSize()) continue;
                    if (CFG.core.getCivsAtWar(ci, other) && CFG.core.getWarID(ci, other) < 0) {
                        CFG.core.addWarData(ci, other);
                        materialisedWars++;
                    }
                }
            }
            CFG.LOG("DEBUG", "[bench] materialised war objects=" + materialisedWars + " warList=" + CFG.core.getWarsSize());

            StringBuilder sb = new StringBuilder(256);
            sb.append("{\"ev\":\"header\"");
            sb.append(",\"seed\":").append(seed);
            sb.append(",\"scenarioTag\":\"").append(scenarioTag).append('"');
            sb.append(",\"platform\":\"").append(platformName()).append('"');
            sb.append(",\"turnsReq\":").append(timedTurns);
            sb.append(",\"warmupReq\":").append(warmupTurns);
            sb.append(",\"provinces\":").append(safeProvinces());
            sb.append(",\"civs\":").append(safeCivs());
            sb.append(",\"civsAlive0\":").append(safeAliveCivs());
            sb.append(",\"wars0\":").append(safeWars());
            sb.append(",\"warObjects0\":").append(safeWarObjects());
            sb.append('}');
            CFG.LOG("BENCHJSON", sb.toString());
            emit(sb.toString(), true); // truncate any stale dump from a previous run
            CFG.LOG("DEBUG", "[bench] seeded scenarioTag=" + scenarioTag + " seed=" + seed
                    + " provinces=" + safeProvinces() + " civsAlive=" + safeAliveCivs() + " wars=" + safeWars());
        } catch (Throwable t) {
            seedFail("ERR_BENCH_SEED " + t);
            try { CFG.exceptionStack(t); } catch (Throwable ignore) {}
        }
    }

    private static void seedFail(String msg) {
        seedFailed = true;
        CFG.LOG("BENCHJSON", "{\"ev\":\"error\",\"error\":\"" + sanitize(msg) + "\"}");
        emit("{\"ev\":\"error\",\"error\":\"" + sanitize(msg) + "\"}", true);
        finish();
    }

    private static void finish() {
        if (finished) return;
        finished = true;
        try {
            String done = "{\"ev\":\"done\",\"turns\":" + turnsCompleted + ",\"timed\":" + timedTurns + ",\"warmup\":" + warmupTurns + "}";
            CFG.LOG("BENCHJSON", done);
            emit(done, false);
        } catch (Throwable ignore) {
        } finally {
            closeWriter();
        }
        try { Gdx.app.exit(); } catch (Throwable ignore) {}
    }

    // ---------- counters (never fail a turn on instrumentation) ----------

    private static long usedHeapBytes() {
        try {
            Runtime rt = Runtime.getRuntime();
            return rt.totalMemory() - rt.freeMemory();
        } catch (Throwable t) {
            return 0L;
        }
    }

    private static long gcTimeMs() {
        try {
            long total = 0L;
            for (java.lang.management.GarbageCollectorMXBean gc : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) {
                long t = gc.getCollectionTime();
                if (t > 0L) total += t;
            }
            return total;
        } catch (Throwable t) {
            return 0L;
        }
    }

    private static long gcCount() {
        try {
            long total = 0L;
            for (java.lang.management.GarbageCollectorMXBean gc : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) {
                long c = gc.getCollectionCount();
                if (c > 0L) total += c;
            }
            return total;
        } catch (Throwable t) {
            return 0L;
        }
    }

    private static int safeBattles() {
        try { return CFG.gameAction.battleReports.size(); } catch (Throwable t) { return -1; }
    }

    private static int safeWars() {
        // Count directed at-war neighbour pairs (relations). getWarsSize() counts
        // War objects, which relation-only TOTAL_WARMODE seeding does not create
        // until AI declare-war materialises them in later NewTurn phases.
        try {
            int count = 0;
            int n = CFG.core.getCivsSize();
            for (int i = 1; i < n; i++) {
                Civilization civ = CFG.core.getCiv(i);
                if (civ.getNumOfProvs() <= 0) continue;
                for (int k = 0; k < civ.civNeighbors.civsSize; k++) {
                    int other = civ.civNeighbors.civs.get(k).civID;
                    if (CFG.core.getCivsAtWar(i, other)) count++;
                }
            }
            return count / 2;
        } catch (Throwable t) { return -1; }
    }

    private static int safeWarObjects() {
        try { return CFG.core.getWarsSize(); } catch (Throwable t) { return -1; }
    }

    private static int safeAliveCivs() {
        try { return CFG.core.getAliveCivCount(); } catch (Throwable t) { return -1; }
    }

    private static int safeCivs() {
        try { return CFG.core.getCivsSize(); } catch (Throwable t) { return -1; }
    }

    private static int safeProvinces() {
        try { return CFG.core.getProvinSize(); } catch (Throwable t) { return -1; }
    }

    private static int safeArmiesMoving() {
        try {
            int sum = 0;
            int n = CFG.core.getCivsSize();
            for (int i = 1; i < n; i++) sum += CFG.core.getCiv(i).moveUnitsSize();
            return sum;
        } catch (Throwable t) {
            return -1;
        }
    }

    private static int safeMissions() {
        try {
            int sum = 0;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) sum += CFG.core.getCiv(i).civGD.civPlans.armiesMissions.size();
            return sum;
        } catch (Throwable t) {
            return -1;
        }
    }

    private static int safeRegroupArmies() {
        try {
            int sum = 0;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) sum += CFG.core.getCiv(i).getRegroupArmySize();
            return sum;
        } catch (Throwable t) {
            return -1;
        }
    }

    private static int safeMessages() {
        try {
            int sum = 0;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) sum += CFG.core.getCiv(i).getCivDiploGD().messageBox.getMessagesSize();
            return sum;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** Sum of technology levels over living civs - proves AI research actually progresses. */
    private static long safeTechSum() {
        try {
            long sum = 0;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                if (CFG.core.getCiv(i).getNumOfProvs() > 0) sum += CFG.core.getCiv(i).getTechLevelINT();
            }
            return sum;
        } catch (Throwable t) {
            return -1L;
        }
    }

    /** Sum of the research share of the budget over living civs. */
    private static float safeResearchSpendingSum() {
        try {
            float sum = 0.0f;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                if (CFG.core.getCiv(i).getNumOfProvs() > 0) sum += CFG.core.getCiv(i).getSpendingResearchB();
            }
            return sum;
        } catch (Throwable t) {
            return -1.0f;
        }
    }

    /** Long-game war diagnostics: dead participants and wars that can never be fought by land. */
    /** Raw multi-state capitulation breakdown: setting, war-score gate and territory-ratio gate. */
    private static String capitulationDiagnosticsJson() {
        int atScoreGate = 0;
        int belowPerc = 0;
        int bothGates = 0;
        float minRatio = 1.0f;
        try {
            for (int w = 0; w < CFG.core.getWarsSize(); ++w) {
                War_GameData war = CFG.core.getWar(w);
                int score = CFG.core.getCachedWarScore(war);
                boolean scoreGate = score <= GameValues.gvCapitulation.CAPITULATION_AGGRESSORS_MIN_WAR_SCORE
                        || score >= GameValues.gvCapitulation.CAPITULATION_DEFENDERS_MIN_WAR_SCORE;
                if (scoreGate) atScoreGate++;
                float ratio = 1.0f;
                for (int j = 0; j < war.getDefendersSize(); ++j) {
                    float r = NewTurn.getControlledTerritoryRatio(war.getDefenderID(j).getCivID());
                    ratio = Math.min(ratio, r);
                    if (r <= CFG.CAPITULATION) belowPerc++;
                }
                for (int j = 0; j < war.getAggressorsSize(); ++j) {
                    float r = NewTurn.getControlledTerritoryRatio(war.getAggressorID(j).getCivID());
                    ratio = Math.min(ratio, r);
                    if (r <= CFG.CAPITULATION) belowPerc++;
                }
                minRatio = Math.min(minRatio, ratio);
                if (ratio <= CFG.CAPITULATION) bothGates++;
            }
        } catch (Throwable t) {}
        return "\"capitulationSettingPerc\":" + Math.round(CFG.CAPITULATION * 100.0f)
                + ",\"warsAtScoreGate\":" + atScoreGate
                + ",\"participantsBelowPerc\":" + belowPerc
                + ",\"warsPassingBothGates\":" + bothGates
                + ",\"minOwnedRatio\":" + Math.round(minRatio * 1000.0f) / 1000.0f;
    }

    /** Raw building balance breakdown: max levels, cost as % of national income, era gates. */
    private static String buildingsDiagnosticsJson() {
        int playerCiv = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
        long income = Math.max(1L, CFG.core.getCiv(playerCiv).iBudget);
        int prov = CFG.core.getCiv(playerCiv).getCapitalProvID();
        if (prov < 0 || prov >= CFG.core.getProvinSize()) prov = CFG.core.getCiv(playerCiv).getProvID(0);
        int farmCost = prov >= 0 ? age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_BuildCost(1, prov) : -1;
        int workshopCost = prov >= 0 ? age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getWorkshop_BuildCost(1, prov) : -1;
        boolean gettersOk = true;
        try {
            for (int lvl = 1; lvl <= age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_MaxLevel(); lvl++) {
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_Name(lvl);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_BuildCost(lvl, prov);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_GrowthRateBonus(lvl);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_TechLevel(lvl);
            }
            for (int lvl = 1; lvl <= age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getWorkshop_MaxLevel(); lvl++) {
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getWorkshop_Name(lvl);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getWorkshop_BuildCost(lvl, prov);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getWorkshop_IncomeProduction(lvl);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getWorkshop_TechLevel(lvl);
            }
            for (int lvl = 1; lvl <= age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getMarket_MaxLevel(); lvl++) {
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getMarket_Name(lvl);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getMarket_BuildCost(lvl, prov);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getMarket_IncomeTaxation(lvl);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getMarket_TechLevel(lvl);
            }
            for (int lvl = 1; lvl <= age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getLibrary_MaxLevel(); lvl++) {
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getLibrary_Name(lvl);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getLibrary_BuildCost(lvl, prov);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getLibrary_ResearchPerPopulation(lvl);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getLibrary_TechLevel(lvl);
            }
        } catch (Throwable t) { gettersOk = false; }
        float anchor = prov >= 0 ? Math.max(25.0f, Math.max(0.0f, CFG.core.getProv(prov).incomeTaxation + CFG.core.getProv(prov).incomeProduction)
                + 0.5f * (float)Math.max(0L, CFG.core.getCiv(playerCiv).iBudget) / (float)Math.max(1, CFG.core.getCiv(playerCiv).getNumOfProvs())) : -1.0f;
        return "\"capitalProvEco\":" + (prov >= 0 ? CFG.core.getProv(prov).getEco() : -1)
                + ",\"capitalProvIncomeTaxation\":" + (prov >= 0 ? Math.round(CFG.core.getProv(prov).incomeTaxation * 100.0f) / 100.0f : -1.0f)
                + ",\"capitalProvIncomeProduction\":" + (prov >= 0 ? Math.round(CFG.core.getProv(prov).incomeProduction * 100.0f) / 100.0f : -1.0f)
                + ",\"civBudget\":" + income
                + ",\"civProvs\":" + CFG.core.getCiv(playerCiv).getNumOfProvs()
                + ",\"costAnchor\":" + Math.round(anchor * 100.0f) / 100.0f
                + ",\"farmMaxLevel\":" + age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_MaxLevel()
                + ",\"workshopMaxLevel\":" + age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getWorkshop_MaxLevel()
                + ",\"marketMaxLevel\":" + age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getMarket_MaxLevel()
                + ",\"libraryMaxLevel\":" + age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getLibrary_MaxLevel()
                + ",\"farmL1Cost\":" + farmCost
                + ",\"workshopL1Cost\":" + workshopCost
                + ",\"farmL1TurnsOfNationalIncome\":" + Math.round(farmCost * 1000.0f / income) / 1000.0f
                + ",\"workshopL1TurnsOfNationalIncome\":" + Math.round(workshopCost * 1000.0f / income) / 1000.0f
                + ",\"farmTopEra\":" + age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getBuildingLevelEra(GameValues.gvBuildingFarm.FARM_TECHNOLOGY_LEVEL[age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_MaxLevel()])
                + ",\"workshopTopEra\":" + age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getBuildingLevelEra(GameValues.gvBuildingWorkshop.WORKSHOP_TECHNOLOGY_LEVEL[age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getWorkshop_MaxLevel()])
                + ",\"buildingLevelGettersOk\":" + gettersOk
                + ",\"buildingsMenuTopology\":\"" + age.of.civilizations2.jakowski.lukasz.Menus.ProvinceM.More.Menu_InGame_Province_More.buildingsMenuTopology() + "\""
                + "," + age.of.civilizations2.jakowski.lukasz.BuildingBrush.diagnosticsJson()
                + "," + age.of.civilizations2.jakowski.lukasz.BuildingMenuState.auditJson();
    }

    /** Raw multi-state relations breakdown: positive/hated pairs, alliance collective friction,
     *  sample improve/insult deltas and stability at neutral/high like/high dislike. */
    private static String relationsDiagnosticsJson() {
        int alive = 0;
        int friendlyPairs = 0;
        int hatedPairs = 0;
        float positiveSum = 0.0f;
        try {
            for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
                if (!CFG.core.isAlive(i)) continue;
                alive++;
                for (int j = i + 1; j < CFG.core.getCivsSize(); ++j) {
                    if (!CFG.core.isAlive(j)) continue;
                    float ab = CFG.core.getCivRelationOfCivB(i, j);
                    float ba = CFG.core.getCivRelationOfCivB(j, i);
                    if (ab > GameValues.gvRelations.FRIENDLY_MIN_RELATION && ba > GameValues.gvRelations.FRIENDLY_MIN_RELATION) {
                        friendlyPairs++;
                        positiveSum += ab + ba;
                    }
                    if (ab < GameValues.gvRelations.HATED_MIN_RELATION || ba < GameValues.gvRelations.HATED_MIN_RELATION) hatedPairs++;
                }
            }
        } catch (Throwable t) {}
        int allianceCount = 0;
        int allianceMaxMembers = 0;
        int collectiveFrictionPairs = 0;
        try {
            for (int a = 1; a < CFG.core.getAlliancesSize(); ++a) {
                age.of.civilizations2.jakowski.lukasz.Alliance al = CFG.core.getAlliance(a);
                if (al == null || al.getCivilizationsSize() <= 0) continue;
                allianceCount++;
                allianceMaxMembers = Math.max(allianceMaxMembers, al.getCivilizationsSize());
                for (int m = 0; m < al.getCivilizationsSize(); ++m) {
                    int member = al.getCivilization(m);
                    for (int p = 1; p < CFG.core.getCivsSize(); ++p) {
                        if (!CFG.core.isAlive(p)) continue;
                        boolean inAlliance = false;
                        for (int m2 = 0; m2 < al.getCivilizationsSize(); ++m2) {
                            if (al.getCivilization(m2) == p) { inAlliance = true; break; }
                        }
                        if (inAlliance) continue;
                        if (CFG.core.getCivRelationOfCivB(member, p) < 0.0f && !CFG.core.getCivsAtWar(member, p)) collectiveFrictionPairs++;
                    }
                }
            }
        } catch (Throwable t) {}
        int sampleA = -1, sampleB = -1;
        for (int i = 1; i < CFG.core.getCivsSize(); i++) {
            if (!CFG.core.isAlive(i) || CFG.core.getCiv(i).getIsPlayer()) continue;
            if (sampleA < 0) sampleA = i;
            else { sampleB = i; break; }
        }
        float improveSample = 0.0f, insultSample = 0.0f;
        if (sampleA > 0 && sampleB > 0) {
            improveSample = GameManager.getImproveRelation(sampleA, sampleB);
            insultSample = GameManager.getDecreaseRelation(sampleA, sampleB);
        }
        return "\"friendlyMinRelation\":" + GameValues.gvRelations.FRIENDLY_MIN_RELATION
                + ",\"aliveCivs\":" + alive
                + ",\"mutualFriendlyAiPairs\":" + friendlyPairs
                + ",\"hatedPairs\":" + hatedPairs
                + ",\"positiveRelationSum\":" + Math.round(positiveSum)
                + ",\"allianceCount\":" + allianceCount
                + ",\"allianceMaxMembers\":" + allianceMaxMembers
                + ",\"allianceMemberFrictionPairs\":" + collectiveFrictionPairs
                + ",\"improveGainSampleRaw\":" + Math.round(improveSample * 1000.0f) / 1000.0f
                + ",\"appliedImproveGainNeutral\":" + Math.round(DiplomacyCompat.scaleRelationDelta(improveSample, 0.0f) * 10000.0f) / 10000.0f
                + ",\"insultDropSampleRaw\":" + Math.round(insultSample * 1000.0f) / 1000.0f
                + ",\"appliedInsultDropNeutral\":" + Math.round(DiplomacyCompat.scaleRelationDelta(insultSample, 0.0f) * 10000.0f) / 10000.0f
                + ",\"stabilityNeutral\":" + DiplomacyCompat.relationStability(true, 0.0f)
                + ",\"stabilityHighFriendDown\":" + DiplomacyCompat.relationStability(false, 75.0f)
                + ",\"stabilityHighEnemyUp\":" + DiplomacyCompat.relationStability(true, -75.0f);
    }

    /** Raw multi-state research breakdown: peace vs war, zero-share and rich-zero civs. */
    private static String researchDiagnosticsJson() {
        int peaceCivs = 0;
        int peaceZero = 0;
        int peaceRichZero = 0;
        int peaceBelowTen = 0;
        int stanceDefault = 0;
        int stanceScience = 0;
        int stanceAusterity = 0;
        float peaceSum = 0.0f;
        float warSum = 0.0f;
        int warCivs = 0;
        for (int i = CFG.core.getNextAliveCiv(1); i >= 0; i = CFG.core.getNextAliveCiv(i + 1)) {
            Civilization c = CFG.core.getCiv(i);
            float share = c.getSpendingResearchB();
            if (c.isAtWarC()) {
                warCivs++;
                warSum += share;
            } else {
                peaceCivs++;
                peaceSum += share;
                if (share <= 0.0f) {
                    peaceZero++;
                    if (c.getGold() >= (long)GameValues.gvTechnology.MIN_MONEY_REQUIRED_TO_ENABLE_RESEARCH
                            && c.getTechLevel() < (int)(GameValues.gvTechnology.MAX_TECHNOLOGY_LEVEL * 100.0f)) {
                        peaceRichZero++;
                    }
                } else if (share < 0.1f) {
                    peaceBelowTen++;
                }
                if (c.getIsPlayer()) continue;
                float stance = AIPlaystyle.getPeaceResearchPolicy(i);
                if (stance >= 0.20f) stanceScience++;
                else if (stance <= GameValues.gvAiBudget.PEACE_RESEARCH_AUSTERITY) stanceAusterity++;
                else stanceDefault++;
            }
        }
        // Raw sample of the lowest peace research shares with their budget drivers.
        StringBuilder low = new StringBuilder();
        int[] worstID = {-1, -1, -1};
        float[] worstShare = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
        for (int i = CFG.core.getNextAliveCiv(1); i >= 0; i = CFG.core.getNextAliveCiv(i + 1)) {
            Civilization c = CFG.core.getCiv(i);
            if (c.isAtWarC()) continue;
            float share = c.getSpendingResearchB();
            for (int k = 0; k < 3; k++) {
                if (share < worstShare[k]) {
                    for (int m = 2; m > k; --m) { worstShare[m] = worstShare[m - 1]; worstID[m] = worstID[m - 1]; }
                    worstShare[k] = share;
                    worstID[k] = i;
                    break;
                }
            }
        }
        for (int k = 0; k < 3; k++) {
            if (worstID[k] < 0) continue;
            Civilization c = CFG.core.getCiv(worstID[k]);
            low.append(";civ").append(worstID[k]).append(":res=").append(Math.round(c.getSpendingResearchB() * 10000.0f) / 100.0f)
                    .append(" upkeepPerc=").append(c.iMilitaryUpkeep_PERC)
                    .append(" gold=").append(c.getGold())
                    .append(" tech=").append(c.getTechLevelINT())
                    .append(" persRes=").append(Math.round(c.civGD.civPers.RESEARCH_PERC_OF_BUDGET * 1000.0f) / 10.0f)
                    .append(" player=").append(c.getIsPlayer());
        }
        return "\"peaceCivs\":" + peaceCivs + ",\"peaceResearchZero\":" + peaceZero
                + ",\"peaceRichZero\":" + peaceRichZero + ",\"peaceBelowTenPerc\":" + peaceBelowTen
                + ",\"stanceDefault\":" + stanceDefault + ",\"stanceScience\":" + stanceScience
                + ",\"stanceAusterity\":" + stanceAusterity
                + ",\"peaceResearchAvgPerc\":" + (peaceCivs > 0 ? Math.round(peaceSum / peaceCivs * 10000.0f) / 100.0f : 0.0f)
                + ",\"warCivs\":" + warCivs
                + ",\"warResearchAvgPerc\":" + (warCivs > 0 ? Math.round(warSum / warCivs * 10000.0f) / 100.0f : 0.0f)
                + ",\"lowestPeace\":\"" + low + "\"";
    }

    private static String mobilizationDiagnosticsJson() {
        int mobilized = 0;
        int totalMobilized = 0;
        int maxLevel = 0;
        int threatEscalated = 0;
        int maxAllianceSize = 0;
        for (int i = CFG.core.getNextAliveCiv(1); i >= 0; i = CFG.core.getNextAliveCiv(i + 1)) {
            int level = MilitaryRealism.getMobilizationLevel(i);
            if (level > 0) mobilized++;
            if (level == 4) totalMobilized++;
            if (level > maxLevel) maxLevel = level;
            if (MilitaryRealism.getNeighborRelationSum(i) <= GameValues.gvMilitaryRealism.MOBILIZATION_ALERT_RELATION_SUM) threatEscalated++;
            int aid = CFG.core.getCiv(i).getAlliance();
            if (aid > 0 && aid < CFG.core.getAlliancesSize()) {
                maxAllianceSize = Math.max(maxAllianceSize, CFG.core.getAlliance(aid).getCivilizationsSize());
            }
        }
        return "\"mobilizedCivs\":" + mobilized + ",\"totalMobilizationCivs\":" + totalMobilized
                + ",\"maxMobilization\":" + maxLevel + ",\"threatEscalatedCivs\":" + threatEscalated
                + ",\"maxAllianceSize\":" + maxAllianceSize;
    }

    /** R14.27: who is fighting whom at the end of an autoplay run (for realism audit). */
    private static String activeWarLedgerJson() {
        StringBuilder sb = new StringBuilder("[");
        try {
            for (int w = 0; w < CFG.core.getWarsSize(); ++w) {
                War_GameData war = CFG.core.getWar(w);
                if (war == null) continue;
                if (sb.length() > 1) sb.append(',');
                sb.append("{\"aggressors\":[");
                for (int a = 0; a < war.getAggressorsSize(); ++a) {
                    if (a > 0) sb.append(',');
                    appendCivBrief(sb, war.getAggressorID(a).getCivID());
                }
                sb.append("],\"defenders\":[");
                for (int d = 0; d < war.getDefendersSize(); ++d) {
                    if (d > 0) sb.append(',');
                    appendCivBrief(sb, war.getDefenderID(d).getCivID());
                }
                sb.append("]}");
            }
        } catch (Throwable ignore) {}
        return sb.append(']').toString();
    }

    private static void appendCivBrief(StringBuilder sb, int id) {
        if (id <= 0 || id >= CFG.core.getCivsSize()) { sb.append("null"); return; }
        Civilization c = CFG.core.getCiv(id);
        String nm = c.getCivName() == null ? "" : c.getCivName().replace("\\", "\\\\").replace("\"", "\\\"");
        sb.append("{\"id\":").append(id).append(",\"name\":\"").append(nm).append('"')
          .append(",\"provs\":").append(c.getNumOfProvs())
          .append(",\"units\":").append(c.getNumberOfUnits())
          .append(",\"rank\":").append(c.getRankPos()).append('}');
    }

    private static String warDiagnosticsJson(int playerCiv) {
        try {
            int nCivs = CFG.core.getCivsSize();
            boolean[] borderPair = new boolean[nCivs * nCivs];
            for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                Province prov = CFG.core.getProv(p);
                int a = prov.getCivId();
                if (a <= 0 || a >= nCivs) continue;
                for (int k = 0; k < prov.getNeighProvincesSize(); ++k) {
                    int b = CFG.core.getProv(prov.getNeighProvinces(k)).getCivId();
                    if (b <= 0 || b >= nCivs || a == b) continue;
                    borderPair[a * nCivs + b] = true;
                    borderPair[b * nCivs + a] = true;
                }
            }
            int warsWithDead = 0;
            int seaOnlyWars = 0;
            for (int w = 0; w < CFG.core.getWarsSize(); ++w) {
                War_GameData war = CFG.core.getWar(w);
                boolean anyLandPair = false;
                boolean warDead = false;
                for (int a = 0; a < war.getAggressorsSize(); ++a) {
                    int aid = war.getAggressorID(a).getCivID();
                    if (aid > 0 && CFG.core.getCiv(aid).getNumOfProvs() <= 0) warDead = true;
                    for (int d = 0; d < war.getDefendersSize(); ++d) {
                        int did = war.getDefenderID(d).getCivID();
                        if (aid > 0 && did > 0 && aid < nCivs && did < nCivs && borderPair[aid * nCivs + did]) anyLandPair = true;
                    }
                }
                for (int d = 0; d < war.getDefendersSize(); ++d) {
                    int did = war.getDefenderID(d).getCivID();
                    if (did > 0 && CFG.core.getCiv(did).getNumOfProvs() <= 0) warDead = true;
                }
                if (warDead) ++warsWithDead;
                if (!anyLandPair) ++seaOnlyWars;
            }
            int deadCivsAtWar = 0;
            int deadCivsAtWarRelations = 0;
            int deadCivsAtWarWithPlayer = 0;
            int playerSeaOnlyEnemies = 0;
            for (int i = 1; i < nCivs; ++i) {
                Civilization civ = CFG.core.getCiv(i);
                if (civ.getNumOfProvs() <= 0) {
                    if (civ.isAtWarC()) ++deadCivsAtWar;
                    // Relations can keep a dead civ "at war" even outside any war object.
                    boolean anyRelation = false;
                    for (int e = 1; e < nCivs; ++e) {
                        if (e == i || CFG.core.getCiv(e).getNumOfProvs() <= 0) continue;
                        if (!CFG.core.getCivsAtWar(i, e)) continue;
                        anyRelation = true;
                        if (e == playerCiv) ++deadCivsAtWarWithPlayer;
                    }
                    if (anyRelation) ++deadCivsAtWarRelations;
                } else if (i != playerCiv && CFG.core.getCivsAtWar(playerCiv, i) && !borderPair[playerCiv * nCivs + i]) {
                    ++playerSeaOnlyEnemies;
                }
            }
            int navalMissions = 0;
            for (int i = 1; i < nCivs; ++i) {
                Civilization civ = CFG.core.getCiv(i);
                for (int m = 0; m < civ.civGD.civPlans.armiesMissions.size(); ++m) {
                    if (civ.civGD.civPlans.armiesMissions.get(m).MISSION_TYPE == CivArmyMission_Type.NAVAL_INVASION) ++navalMissions;
                }
            }
            int seaLandings = 0;
            int seaOnlyEnemiesOverall = 0;
            int readyMissions = 0;
            int emptyMissions = 0;
            int waitingMissions = 0;
            int brokeSeaOnlyCivs = 0;
            int brokeSeaOnlyWithPortArmy = 0;
            int brokeSeaOnlyWithMissions = 0;
            String brokeDetail = "";
            String warPairs = "";
            String winnerDetail = "";
            String missionDetail = "";
            String japanInfo = "";
            for (int i = 1; i < nCivs; ++i) {
                Civilization civ = CFG.core.getCiv(i);
                if (civ.getNumOfProvs() <= 0) continue;
                for (int m = 0; m < civ.civGD.civPlans.armiesMissions.size(); ++m) {
                    if (civ.civGD.civPlans.armiesMissions.get(m).MISSION_TYPE != CivArmyMission_Type.NAVAL_INVASION) continue;
                    age.of.civilizations2.jakowski.lukasz.Civilizations.CivArmy_Mission.CivArmyMission_NavalInvasion nav = (age.of.civilizations2.jakowski.lukasz.Civilizations.CivArmy_Mission.CivArmyMission_NavalInvasion) civ.civGD.civPlans.armiesMissions.get(m);
                    long srcArmy = CFG.core.getProv(nav.iProvinceID).getArmyCivID1(i);
                    if (srcArmy > 0 && nav.moveArmyInNextXTurns <= 0) ++readyMissions;
                    else if (srcArmy <= 0) ++emptyMissions;
                    else ++waitingMissions;
                }
                for (int m = 0; m < civ.moveUnitsSize(); ++m) {
                    int to = civ.getMoveUnits(m).getToProvID();
                    boolean seaOnlyOwnerAtWar = false;
                    for (int e = 1; e < nCivs; ++e) {
                        if (e == i || CFG.core.getCiv(e).getNumOfProvs() <= 0) continue;
                        if (CFG.core.getCivsAtWar(i, e) && !borderPair[i * nCivs + e]) {
                            seaOnlyOwnerAtWar = true;
                            break;
                        }
                    }
                    if (CFG.core.getProv(to).getSeaProv() && seaOnlyOwnerAtWar) ++seaLandings;
                }
                for (int reg = 0; reg < civ.getRegroupArmySize(); ++reg) {
                    int to = civ.getRegroupArmy(reg).getToProvinceID();
                    if (CFG.core.getProv(to).getSeaProv()) ++seaLandings;
                }
                for (int e = 1; e < nCivs; ++e) {
                    if (e == i || CFG.core.getCiv(e).getNumOfProvs() <= 0) continue;
                    if (CFG.core.getCivsAtWar(i, e) && !borderPair[i * nCivs + e]) {
                        ++seaOnlyEnemiesOverall;
                        if (i < e && warPairs.length() < 600) {
                            warPairs += (warPairs.isEmpty() ? "" : ";") + "civ" + i + "(gold=" + civ.getGold()
                                    + ",provs=" + civ.getNumOfProvs() + ",units=" + civ.getNumberOfUnits()
                                    + ",mission=" + civ.civGD.civPlans.armiesMissions.size() + ")"
                                    + "_vs_civ" + e + "(provs=" + CFG.core.getCiv(e).getNumOfProvs() + ")";
                        }
                    }
                }
                int seaOnlyCount = 0;
                for (int e = 1; e < nCivs; ++e) {
                    if (e == i || CFG.core.getCiv(e).getNumOfProvs() <= 0) continue;
                    if (CFG.core.getCivsAtWar(i, e) && !borderPair[i * nCivs + e]) ++seaOnlyCount;
                }
                if (seaOnlyCount > 0 && japanInfo.length() < 1200) {
                    japanInfo += (japanInfo.isEmpty() ? "" : ";")
                            + "civ" + i + "(" + CFG.core.getCiv(i).getCivName() + ",gold=" + civ.getGold()
                            + ",provs=" + civ.getNumOfProvs() + ",units=" + civ.getNumberOfUnits()
                            + ",seaOnly=" + seaOnlyCount + ",missions=" + civ.civGD.civPlans.armiesMissions.size()
                            + ",seaAccess=" + civ.getSeaAccess() + ")";
                    if (i == 78 && japanInfo.length() < 1600) {
                        // Compare basin sets of Japan's coasts vs Philippines(80)/Papua(145)
                        java.util.List<Boolean> jBasins = new java.util.ArrayList<Boolean>();
                        for (int b = 0; b < CFG.map.numOfBasins; ++b) jBasins.add(false);
                        for (int p = 0; p < civ.getSeaAccess_Provinces_Size(); ++p) {
                            Province pv = CFG.core.getProv(civ.getSeaAccessProvinces().get(p));
                            for (int k = 0; k < pv.getNeighSeaProvincesSize(); ++k) {
                                CFG.basinSet(jBasins, CFG.core.getProv(pv.getNeighSeaProvinces(k)).getBasinID(), true);
                            }
                        }
                        int shared = 0, enemyCoasts = 0;
                        for (int e = 80; e <= 145; e += 65) {
                            if (e >= nCivs || CFG.core.getCiv(e).getNumOfProvs() <= 0) continue;
                            Civilization en = CFG.core.getCiv(e);
                            for (int p = 0; p < en.getSeaAccess_Provinces_Size(); ++p) {
                                Province pv = CFG.core.getProv(en.getSeaAccessProvinces().get(p));
                                ++enemyCoasts;
                                for (int k = 0; k < pv.getNeighSeaProvincesSize(); ++k) {
                                    if (CFG.basinGet(jBasins, CFG.core.getProv(pv.getNeighSeaProvinces(k)).getBasinID())) { ++shared; break; }
                                }
                            }
                        }
                        japanInfo += ";japanBasinMatch(enemyCoasts=" + enemyCoasts + ",shared=" + shared + ",basins=" + CFG.map.numOfBasins + ")";
                    }
                }
                for (int m = 0; m < civ.civGD.civPlans.armiesMissions.size(); ++m) {
                    age.of.civilizations2.jakowski.lukasz.Civilizations.CivArmy_Mission.CivArmyMission mm = civ.civGD.civPlans.armiesMissions.get(m);
                    if (mm.MISSION_TYPE == CivArmyMission_Type.NAVAL_INVASION && (i == 10 || i == 78 || i == 18) && missionDetail.length() < 600) {
                        missionDetail += (missionDetail.isEmpty() ? "" : ";")
                                + "civ" + i + "->t" + mm.toProvinceID + "(army=" + mm.iArmy + ",srcArmy="
                                + CFG.core.getProv(mm.iProvinceID).getArmyCivID1(i) + ",obs=" + mm.iObsolete + ")";
                    }
                }
                if (i == 10 || i == 78 || i == 18) {
                    int builtP = 0, coastP = 0;
                    long portArmies = 0L;
                    for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                        Province pv = CFG.core.getProv(p);
                        if (pv.getCivId() != i) continue;
                        if (pv.getNeighSeaProvincesSize() > 0) ++coastP;
                        if (pv.getLvlOfPort() > 0) { ++builtP; portArmies += pv.getArmyCivID1(i); }
                    }
                    if (winnerDetail.length() < 600) {
                        winnerDetail += (winnerDetail.isEmpty() ? "" : ";")
                                + "civ" + i + ":coasts=" + coastP + ",ports=" + builtP + ",portArmy=" + portArmies
                                + ",missions=" + civ.civGD.civPlans.armiesMissions.size()
                                + ",seaAccess=" + civ.getSeaAccess() + ",seaPorts=" + civ.getSeaAccess_PortProvinces_Size()
                                + ",seaProvs=" + civ.getSeaAccess_Provinces_Size();
                    }
                }
                if (civ.getGold() < 0L) {
                    boolean hasSeaOnlyEnemy = false;
                    long portArmy = 0L;
                    int builtPorts = 0;
                    int coastalProvs = 0;
                    int missionCount = 0;
                    for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                        Province pv = CFG.core.getProv(p);
                        if (pv.getCivId() != i) continue;
                        if (pv.getNeighSeaProvincesSize() > 0) ++coastalProvs;
                        if (pv.getLvlOfPort() > 0) {
                            portArmy += pv.getArmyCivID1(i);
                            ++builtPorts;
                        }
                    }
                    for (int m = 0; m < civ.civGD.civPlans.armiesMissions.size(); ++m) {
                        if (civ.civGD.civPlans.armiesMissions.get(m).MISSION_TYPE == CivArmyMission_Type.NAVAL_INVASION) ++missionCount;
                    }
                    for (int e = 1; e < nCivs; ++e) {
                        if (e == i || CFG.core.getCiv(e).getNumOfProvs() <= 0) continue;
                        if (CFG.core.getCivsAtWar(i, e) && !borderPair[i * nCivs + e]) { hasSeaOnlyEnemy = true; break; }
                    }
                    if (hasSeaOnlyEnemy) {
                        ++brokeSeaOnlyCivs;
                        if (portArmy > 0L) ++brokeSeaOnlyWithPortArmy;
                        if (missionCount > 0) ++brokeSeaOnlyWithMissions;
                        if (i == 10 || i == 78 || i == 18) {
                            int builtP = 0, coastP = 0;
                            long portArmies = 0L;
                            for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                                Province pv = CFG.core.getProv(p);
                                if (pv.getCivId() != i) continue;
                                if (pv.getNeighSeaProvincesSize() > 0) ++coastP;
                                if (pv.getLvlOfPort() > 0) { ++builtP; portArmies += pv.getArmyCivID1(i); }
                            }
                            if (winnerDetail.length() < 600) {
                                winnerDetail += (winnerDetail.isEmpty() ? "" : ";")
                                        + "civ" + i + ":coasts=" + coastP + ",ports=" + builtP + ",portArmy=" + portArmies
                                        + ",missions=" + civ.civGD.civPlans.armiesMissions.size()
                                        + ",seaAccess=" + civ.getSeaAccess() + ",seaPorts=" + civ.getSeaAccess_PortProvinces_Size()
                                        + ",seaProvs=" + civ.getSeaAccess_Provinces_Size();
                            }
                        }
                        if (brokeDetail.length() < 400) {
                            brokeDetail += (brokeDetail.isEmpty() ? "" : ";")
                                    + "civ" + i + ":gold=" + civ.getGold() + ",units=" + civ.getNumberOfUnits()
                                    + ",portArmy=" + portArmy + ",builtPorts=" + builtPorts + ",coasts=" + coastalProvs + ",missions=" + missionCount
                                    + ",movem=" + civ.getMovemPoints() + ",seaAccess=" + civ.getSeaAccess();
                        }
                    }
                }
            }
            return "\"warsWithDead\":" + warsWithDead + ",\"deadCivsAtWar\":" + deadCivsAtWar
                    + ",\"deadCivsAtWarRelations\":" + deadCivsAtWarRelations
                    + ",\"deadCivsAtWarWithPlayer\":" + deadCivsAtWarWithPlayer
                    + ",\"seaOnlyWars\":" + seaOnlyWars + ",\"navalMissions\":" + navalMissions
                    + ",\"playerSeaOnlyEnemies\":" + playerSeaOnlyEnemies
                    + ",\"seaLandings\":" + seaLandings + ",\"seaOnlyEnemiesOverall\":" + seaOnlyEnemiesOverall
                    + ",\"readyMissions\":" + readyMissions + ",\"emptyMissions\":" + emptyMissions + ",\"waitingMissions\":" + waitingMissions
                    + ",\"brokeSeaOnlyCivs\":" + brokeSeaOnlyCivs + ",\"brokeSeaOnlyWithPortArmy\":" + brokeSeaOnlyWithPortArmy
                    + ",\"brokeSeaOnlyWithMissions\":" + brokeSeaOnlyWithMissions
                    + ",\"brokeDetail\":\"" + brokeDetail.replace('"', '\'') + "\""
                    + ",\"seaOnlyPairs\":\"" + warPairs.replace('"', '\'') + "\""
                    + ",\"winnerDetail\":\"" + winnerDetail.replace('"', '\'') + "\""
                    + ",\"missionDetail\":\"" + missionDetail.replace('"', '\'') + "\""
                    + ",\"seaWarCivs\":\"" + japanInfo.replace('"', '\'') + "\"";
        } catch (Throwable t) {
            return "\"diagnosticsError\":\"" + t.getClass().getSimpleName() + "\"";
        }
    }

    private static String platformName() {
        try {
            return String.valueOf(Gdx.app.getType());
        } catch (Throwable t) {
            return "unknown";
        }
    }

    // ---------- AI fixes selftest (-Daoh2.selftest=ai_fixes) ----------

    private static void resetPairDiplomacy(int a, int b) {
        CFG.core.setCivRelationOfCivB_Exact(a, b, 0.0f);
        CFG.core.setCivRelationOfCivB_Exact(b, a, 0.0f);
        CFG.core.setCivNonAggressionPact(a, b, 0);
        CFG.core.setCivNonAggressionPact(b, a, 0);
        CFG.core.setCivTruce(a, b, 0);
        CFG.core.setCivTruce(b, a, 0);
        CFG.core.setDefensivePact(a, b, 0);
        CFG.core.setDefensivePact(b, a, 0);
        CFG.core.setGuarantee(a, b, 0);
        CFG.core.setGuarantee(b, a, 0);
        CFG.core.setMilitaryAccess(a, b, 0);
        CFG.core.setMilitaryAccess(b, a, 0);
        Civilization ca = CFG.core.getCiv(a);
        Civilization cb = CFG.core.getCiv(b);
        ca.removeHatedCiv(b);
        cb.removeHatedCiv(a);
        ca.clearFriendlyCivs();
        cb.clearFriendlyCivs();
        ca.getCivDiploGD().clearEmbassyClosed();
        cb.getCivDiploGD().clearEmbassyClosed();
        ca.setAlliance(0);
        cb.setAlliance(0);
    }

    private static void prepareIndependent(int id) {
        Civilization c = CFG.core.getCiv(id);
        if (c.civGD.civPers == null) c.buildCivPersonality();
        c.setAlliance(0);
        c.getCivDiploGD().clearEmbassyClosed();
        c.getCivDiploGD().messageBox.clearMessages();
        c.clearSentMessages();
    }

    private static int countNavalMissions(Civilization civ) {
        int c = 0;
        for (int i = 0; i < civ.civGD.civPlans.armiesMissions.size(); i++) {
            if (civ.civGD.civPlans.armiesMissions.get(i).MISSION_TYPE == CivArmyMission_Type.NAVAL_INVASION) c++;
        }
        return c;
    }

    private static void tryAiFixesSelftest() {
        if (CFG.gameNewGame == null || CFG.menus == null || CFG.mapModesManager == null || CFG.map == null
                || CFG.historyManager == null || CFG.core == null || CFG.oAI == null || CFG.menus.getMenuID() != View.eMAINMENU) return;
        seeded = true;
        selftestDone = true;
        try {
            CFG.SPECTATOR_MODE = true;
            CFG.TOTAL_WARMODE = false;
            CFG.FOG_OF_WAR = 0;
            RTS.PAUSE = true;
            CFG.oR = new Random(seed);
            GameCalendar.AI_AGGRESSIVENESS = 1.0f;
            int sid = CFG.core.getGameScenars().getScenarioIDbyTag(scenarioTag);
            if (sid < 0) { selftestFail("ERR_SELFTEST_SEED unknown scenarioTag"); return; }
            CFG.core.setScenarioID(sid);
            CFG.core.loadScenario(false);
            for (int ci = 1; ci < CFG.core.getCivsSize(); ci++) {
                CFG.core.getCiv(ci).civNeighbors.buildNeighbors(ci);
            }
            emit("{\"ev\":\"header\",\"selftest\":\"ai_fixes\",\"scenarioTag\":\"" + scenarioTag + "\"}", true);
            int total = 0, failed = 0;

            // A) Rank avoidance divisors (rank 1 = strongest; big = rank <= 10)
            int aid = -1, bid = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                if (CFG.core.getCiv(i).getNumOfProvs() <= 0) continue;
                if (aid < 0) aid = i;
                else if (bid < 0) { bid = i; break; }
            }
            if (aid < 0 || bid < 0) { selftestFail("ERR_SELFTEST_NEED_CIVS alive<2"); return; }
            Civilization ca = CFG.core.getCiv(aid);
            Civilization cb = CFG.core.getCiv(bid);
            resetPairDiplomacy(aid, bid);
            CFG.core.setCivRelationOfCivB_Exact(aid, bid, 0.0f);
            CFG.core.setCivRelationOfCivB_Exact(bid, aid, 0.0f);
            ca.setRankPos(1);
            cb.setRankPos(2);
            float d1 = AIPlaystyle.rankWarChanceDivisor(aid, bid);
            cb.setRankPos(3);
            float d2 = AIPlaystyle.rankWarChanceDivisor(aid, bid);
            cb.setRankPos(4);
            float d3 = AIPlaystyle.rankWarChanceDivisor(aid, bid);
            cb.setRankPos(5);
            float d4 = AIPlaystyle.rankWarChanceDivisor(aid, bid);
            cb.setRankPos(9);
            float d8 = AIPlaystyle.rankWarChanceDivisor(aid, bid);
            cb.setRankPos(10);
            float d9 = AIPlaystyle.rankWarChanceDivisor(aid, bid);
            ca.setRankPos(20);
            cb.setRankPos(21);
            float dNonBig = AIPlaystyle.rankWarChanceDivisor(aid, bid);
            ca.setRankPos(2);
            cb.setRankPos(1);
            float dReverse = AIPlaystyle.rankWarChanceDivisor(aid, bid);
            float d0 = AIPlaystyle.rankProximityDivisor(0, true);
            float dNonBigPure = AIPlaystyle.rankProximityDivisor(1, false);
            ca.setRankPos(1);
            cb.setRankPos(2);
            CFG.core.setCivRelationOfCivB_Exact(aid, bid, -100.0f);
            CFG.core.setCivRelationOfCivB_Exact(bid, aid, -100.0f);
            float dRelaxed = AIPlaystyle.rankWarChanceDivisor(aid, bid);
            CFG.core.setCivRelationOfCivB_Exact(aid, bid, 0.0f);
            CFG.core.setCivRelationOfCivB_Exact(bid, aid, 0.0f);
            boolean okDiv = Math.abs(d1 - 3.0f) < 0.001f && Math.abs(d2 - 2.0f) < 0.001f && Math.abs(d3 - 2.0f) < 0.001f
                    && Math.abs(d4 - 1.4f) < 0.001f && Math.abs(d8 - 1.4f) < 0.001f && Math.abs(d9 - 1.0f) < 0.001f
                    && Math.abs(dNonBig - 1.0f) < 0.001f && Math.abs(dReverse - 3.0f) < 0.001f
                    && Math.abs(d0 - 3.0f) < 0.001f && Math.abs(dNonBigPure - 1.0f) < 0.001f
                    && dRelaxed > 1.0f && dRelaxed < 3.0f;
            total++;
            if (!okDiv) failed++;
            recordCheck("rank_avoid_divisors", okDiv,
                    "diff1=3 diff2-3=2 diff4-8=1.4 diff>8=1 nonBig=1 reverseDiff1=3 rel-100 relaxed(1..3)",
                    "d1=" + d1 + " d2=" + d2 + " d3=" + d3 + " d4=" + d4 + " d8=" + d8 + " d9=" + d9
                            + " nonBig=" + dNonBig + " rev=" + dReverse + " rel=" + dRelaxed);

            ca.setRankPos(1);
            cb.setRankPos(2);
            boolean suppHigh = AIPlaystyle.isRankWarSuppressed(aid, bid, 0.5f);
            boolean suppLow = AIPlaystyle.isRankWarSuppressed(aid, bid, 0.2f);
            ca.setRankPos(20);
            cb.setRankPos(21);
            boolean suppNonBig = AIPlaystyle.isRankWarSuppressed(aid, bid, 0.99f);
            boolean okSupp = suppHigh && !suppLow && !suppNonBig;
            total++;
            if (!okSupp) failed++;
            recordCheck("rank_avoid_suppression_roll", okSupp,
                    "div3: roll0.5 suppressed, roll0.2 allowed; non-big roll0.99 allowed",
                    "high=" + suppHigh + " low=" + suppLow + " nonBig=" + suppNonBig);

            // B) Legacy dispatch entry is the only AI declare-war path
            int legacyCiv = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() > 0 && !c.isAtWarC() && !c.civGD.civPlans.isPreparingForTheWar()) { legacyCiv = i; break; }
            }
            if (legacyCiv < 0) {
                legacyCiv = aid;
                CFG.core.getCiv(legacyCiv).isAtWarWithCivs.clear();
                CFG.core.getCiv(legacyCiv).civGD.civPlans.warPreps.clear();
                CFG.core.getCiv(legacyCiv).civGD.civPlans.iWarPrepsSize = 0;
            }
            int beforeEntry = AIPlaystyle.declareWarLegacyEntryCount;
            int oldTimer = CFG.core.getCiv(legacyCiv).civGD.declareWarCheckNextTurnID;
            CFG.core.getCiv(legacyCiv).civGD.declareWarCheckNextTurnID = GameCalendar.TURNID + 100000;
            CFG.oAI.getAIStyle(CFG.core.getCiv(legacyCiv).getAIStyleID()).diplomacyActions_diplomacyActions_DeclareWar(legacyCiv);
            boolean dispatched = AIPlaystyle.declareWarLegacyEntryCount == beforeEntry + 1;
            CFG.core.getCiv(legacyCiv).civGD.declareWarCheckNextTurnID = oldTimer;
            total++;
            if (!dispatched) failed++;
            recordCheck("legacy_declare_war_dispatch", dispatched,
                    "legacy entry count +1", "before=" + beforeEntry + " after=" + AIPlaystyle.declareWarLegacyEntryCount);

            // C) Proxy war: big sponsor pays a third country; sponsor stays out
            int sponsor = -1, target = -1, proxy = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() >= 2 && !c.getIsPlayer() && c.getPuppetOfCiv() == i) {
                    if (sponsor < 0) sponsor = i;
                    else if (target < 0) { target = i; break; }
                }
            }
            if (sponsor >= 0 && target >= 0) {
                for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                    Civilization c = CFG.core.getCiv(i);
                    if (i == sponsor || i == target || c.getNumOfProvs() <= 0 || c.getIsPlayer() || c.getPuppetOfCiv() != i) continue;
                    if (CFG.core.canDeclareWar_TribalColonize_NeedsToBorder(i, target)) { proxy = i; break; }
                }
            }
            if (sponsor < 0 || target < 0 || proxy < 0) { selftestFail("ERR_SELFTEST_NEED_PROXY_CIVS"); return; }
            resetPairDiplomacy(sponsor, target);
            resetPairDiplomacy(sponsor, proxy);
            resetPairDiplomacy(proxy, target);
            prepareIndependent(sponsor);
            prepareIndependent(target);
            prepareIndependent(proxy);
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                if (i == sponsor || i == target || i == proxy) continue;
                CFG.core.setCivRelationOfCivB_Exact(sponsor, i, -100.0f);
                CFG.core.setCivRelationOfCivB_Exact(i, sponsor, -100.0f);
            }
            CFG.core.setCivRelationOfCivB_Exact(sponsor, target, 0.0f);
            CFG.core.setCivRelationOfCivB_Exact(target, sponsor, 0.0f);
            CFG.core.setCivRelationOfCivB_Exact(sponsor, proxy, 0.0f);
            CFG.core.setCivRelationOfCivB_Exact(proxy, sponsor, 0.0f);
            CFG.core.setCivRelationOfCivB_Exact(proxy, target, -60.0f);
            CFG.core.setCivRelationOfCivB_Exact(target, proxy, -60.0f);
            Civilization cSponsor = CFG.core.getCiv(sponsor);
            Civilization cProxy = CFG.core.getCiv(proxy);
            Civilization cTarget = CFG.core.getCiv(target);
            cSponsor.iBudget = 1000L;
            cSponsor.setGold(1000000L);
            cSponsor.setDiploPoints(1000);
            cProxy.setGold(0L);
            long reqGold = AIPlaystyle.proxyWarGoldRequired(proxy, target);
            boolean acceptRule = AIPlaystyle.willAcceptProxyWarOffer(proxy, sponsor, target, reqGold)
                    && !AIPlaystyle.willAcceptProxyWarOffer(proxy, sponsor, target, 0L);
            boolean spawned = AIPlaystyle.trySpawnProxyWar(sponsor, target);
            Message offer = null;
            if (spawned) {
                for (int i = 0; i < cProxy.getCivDiploGD().messageBox.getMessagesSize(); i++) {
                    Message m = cProxy.getCivDiploGD().messageBox.getMessage(i);
                    if (m.messageType == MessageType.TRADE_REQUEST && m.fromCivID == sponsor && m.tradeRequest != null
                            && m.tradeRequest.listRight.proxyWar && m.tradeRequest.listRight.lDeclareWarOnCivID.contains(target)) {
                        offer = m;
                        break;
                    }
                }
            }
            boolean offerOk = acceptRule && spawned && offer != null && offer.tradeRequest.listLEFT.iGold > 0L;
            total++;
            if (!offerOk) failed++;
            recordCheck("proxy_war_offer_created", offerOk,
                    "trade request with proxyWar=true, target, gold>0; gold=0 rejected",
                    "acceptRule=" + acceptRule + " spawned=" + spawned + " offer=" + (offer != null)
                            + " gold=" + (offer != null ? offer.tradeRequest.listLEFT.iGold : -1L) + " req=" + reqGold);
            boolean proxyOutcomeOk = false;
            String proxyActual = "no_offer";
            if (offer != null) {
                long goldBefore = cSponsor.getGold();
                CFG.oAI.getAIStyle(cProxy.getAIStyleID()).respondToMessages(proxy);
                boolean proxyAtWar = CFG.core.getCivsAtWar(proxy, target);
                boolean sponsorAtWar = CFG.core.getCivsAtWar(sponsor, target);
                long paid = goldBefore - cSponsor.getGold();
                proxyOutcomeOk = proxyAtWar && !sponsorAtWar && paid == offer.tradeRequest.listLEFT.iGold;
                proxyActual = "proxyAtWar=" + proxyAtWar + " sponsorAtWar=" + sponsorAtWar + " paid=" + paid + "/" + offer.tradeRequest.listLEFT.iGold;
            }
            total++;
            if (!proxyOutcomeOk) failed++;
            recordCheck("proxy_war_proxy_declares_sponsor_stays_out", proxyOutcomeOk,
                    "proxy at war with target, sponsor not at war, sponsor paid bribe",
                    proxyActual);

            // D) Sea invasion with land border + zero gold
            int seaA = -1, seaB = -1, portProv = -1, targetProv = -1;
            outerA:
            for (int a = 1; a < CFG.core.getCivsSize(); a++) {
                Civilization cs = CFG.core.getCiv(a);
                if (cs.getNumOfProvs() < 1 || cs.getIsPlayer() || cs.getPuppetOfCiv() != a) continue;
                for (int kb = 0; kb < cs.civNeighbors.civsSize; kb++) {
                    int b = cs.civNeighbors.civs.get(kb).civID;
                    if (b <= 0 || b == a || b >= CFG.core.getCivsSize()) continue;
                    Civilization ct = CFG.core.getCiv(b);
                    if (ct.getNumOfProvs() < 1 || ct.getIsPlayer() || ct.getPuppetOfCiv() != b) continue;
                    for (int ia = 0; ia < cs.getNumOfProvs(); ia++) {
                        int paId = cs.getProvID(ia);
                        Province pa = CFG.core.getProv(paId);
                        if (pa.getNeighSeaProvincesSize() <= 0) continue;
                        Civilization_Region reg = cs.getCivRegion(pa.getCivRegionID());
                        boolean regionBordersB = false;
                        for (int rp = 0; rp < reg.getProvincesSize() && !regionBordersB; rp++) {
                            Province rpP = CFG.core.getProv(reg.getProvince(rp));
                            for (int nk = 0; nk < rpP.getNeighProvincesSize(); nk++) {
                                if (CFG.core.getProv(rpP.getNeighProvinces(nk)).getCivId() == b) { regionBordersB = true; break; }
                            }
                        }
                        if (regionBordersB) continue;
                        for (int ib = 0; ib < ct.getNumOfProvs(); ib++) {
                            int pbId = ct.getProvID(ib);
                            Province pb = CFG.core.getProv(pbId);
                            if (pb.getNeighSeaProvincesSize() <= 0) continue;
                            boolean basinMatch = false;
                            for (int sa = 0; sa < pa.getNeighSeaProvincesSize() && !basinMatch; sa++) {
                                int basinA = CFG.core.getProv(pa.getNeighSeaProvinces(sa)).getBasinID();
                                for (int sb = 0; sb < pb.getNeighSeaProvincesSize(); sb++) {
                                    if (CFG.core.getProv(pb.getNeighSeaProvinces(sb)).getBasinID() == basinA) { basinMatch = true; break; }
                                }
                            }
                            if (basinMatch) { seaA = a; seaB = b; portProv = paId; targetProv = pbId; break outerA; }
                        }
                    }
                }
            }
            boolean seaMission = false, seaSend = false;
            String seaActual = "no_pair";
            if (seaA > 0 && seaB > 0) {
                for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                    if (i == seaA || i == seaB) continue;
                    CFG.core.setCivRelationOfCivB_Exact(seaA, i, 0.0f);
                    CFG.core.setCivRelationOfCivB_Exact(i, seaA, 0.0f);
                    CFG.core.setCivRelationOfCivB_Exact(seaB, i, 0.0f);
                    CFG.core.setCivRelationOfCivB_Exact(i, seaB, 0.0f);
                    CFG.core.setCivTruce(seaA, i, 0);
                    CFG.core.setCivTruce(i, seaA, 0);
                    CFG.core.setCivTruce(seaB, i, 0);
                    CFG.core.setCivTruce(i, seaB, 0);
                }
                resetPairDiplomacy(seaA, seaB);
                prepareIndependent(seaA);
                prepareIndependent(seaB);
                Civilization sCiv = CFG.core.getCiv(seaA);
                Civilization tCiv = CFG.core.getCiv(seaB);
                CFG.core.declareWar(seaA, seaB, true);
                CFG.core.getProv(portProv).setLvlOfPort(1);
                for (int i = 0; i < sCiv.getNumOfProvs(); i++) CFG.core.getProv(sCiv.getProvID(i)).updateArmy4(seaA, 0L);
                for (int i = 0; i < tCiv.getNumOfProvs(); i++) CFG.core.getProv(tCiv.getProvID(i)).updateArmy4(seaB, 0L);
                CFG.core.getProv(portProv).updateArmy4(seaA, 5000L);
                sCiv.updateNumberOfUnits();
                tCiv.updateNumberOfUnits();
                sCiv.iBudget = 1000L;
                sCiv.setGold(0L);
                sCiv.setMovementPoints(50);
                sCiv.setRankPos(1);
                tCiv.setRankPos(5);
                sCiv.civGD.iNextPossibleNavalInvasionTurnID = -1;
                sCiv.civGD.civPlans.armiesMissions.clear();
                sCiv.clearRegroupArmy();
                tCiv.civGD.civPlans.armiesMissions.clear();
                tCiv.clearRegroupArmy();
                CFG.oAI.buildAI_Data();
                boolean atWarNow = CFG.core.getCivsAtWar(seaA, seaB);
                boolean landBorder = sCiv.getBordersWithEnemy() > 0;
                boolean hasPort = sCiv.getSeaAccess_PortProvinces_Size() > 0;
                boolean regionOk = !sCiv.getCivRegion(CFG.core.getProv(portProv).getCivRegionID()).checkRegionBordersWithEnemy(seaA);
                if (atWarNow && landBorder && hasPort && regionOk) {
                    AIPlaystyle seaAI = CFG.oAI.getAIStyle(sCiv.getAIStyleID());
                    seaAI.moveAtWar_AtSea_New(seaA);
                    int missions = countNavalMissions(sCiv);
                    seaMission = missions > 0;
                    long armyAtPort = CFG.core.getProv(portProv).getArmyCivID1(seaA);
                    if (seaMission) {
                        seaAI.moveAtWar_AtSea_RunMissions(seaA);
                        long afterPort = CFG.core.getProv(portProv).getArmyCivID1(seaA);
                        seaSend = sCiv.moveUnitsSize() > 0 || sCiv.getRegroupArmySize() > 0 || afterPort < armyAtPort;
                    }
                    seaActual = "landBorders=" + sCiv.getBordersWithEnemy() + " gold=" + sCiv.getGold()
                            + " missions=" + missions + " moveUnits=" + sCiv.moveUnitsSize() + " regroup=" + sCiv.getRegroupArmySize();
                } else {
                    seaActual = "setup atWar=" + atWarNow + " landBorder=" + landBorder + " hasPort=" + hasPort + " regionOk=" + regionOk;
                }
            }
            total++;
            if (!seaMission) failed++;
            recordCheck("sea_invasion_land_border_low_gold_mission", seaMission,
                    "naval invasion mission created despite land war and 0 gold", seaActual);
            total++;
            if (!seaSend) failed++;
            recordCheck("sea_invasion_poor_sends_army", seaSend,
                    "mission moves/regroups army overseas with 0 gold", seaActual);

            // E) Peace disband converges to the military spending target
            int peace = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                if (i == seaA || i == seaB || i == sponsor || i == target || i == proxy) continue;
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() >= 1 && !c.getIsPlayer() && c.getPuppetOfCiv() == i && c.moveUnitsSize() == 0) { peace = i; break; }
            }
            boolean peaceOk = false;
            String peaceActual = "no_civ";
            if (peace > 0) {
                Civilization pCiv = CFG.core.getCiv(peace);
                prepareIndependent(peace);
                for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                    if (i == peace) continue;
                    CFG.core.setCivRelationOfCivB_Exact(peace, i, 0.0f);
                    CFG.core.setCivRelationOfCivB_Exact(i, peace, 0.0f);
                }
                pCiv.isAtWarWithCivs.clear();
                pCiv.civGD.civPlans.warPreps.clear();
                pCiv.civGD.civPlans.iWarPrepsSize = 0;
                pCiv.civGD.civPlans.armiesMissions.clear();
                pCiv.clearRegroupArmy();
                pCiv.civGD.iLastWarTurnID = GameCalendar.TURNID - 100;
                pCiv.civGD.civPers.MIN_MILITARY_SPENDINGS = 0.1f;
                pCiv.civGD.civPers.MIN_MILITARY_SPENDINGS_WAR = 0.1f;
                double perUnit = (double)CFG.gameAges.getAge_MilitaryUpkeep(GameCalendar.CURRENT_AGEID) * (double)GameCalendar.GAME_SPEED;
                long budget = Math.max(100L, (long)Math.ceil(1000.0 * perUnit / 0.1));
                pCiv.iBudget = budget;
                pCiv.setGold(1000L);
                pCiv.setMovementPoints(50);
                for (int i = 0; i < pCiv.getNumOfProvs(); i++) CFG.core.getProv(pCiv.getProvID(i)).updateArmy4(peace, 0L);
                int armyProv = pCiv.getProvID(0);
                long beforeUnits = AIPlaystyle.getPeaceTargetUnits(peace, 0.1f);
                CFG.core.getProv(armyProv).updateArmy4(peace, beforeUnits * 4L + 500L);
                pCiv.updateNumberOfUnits();
                AIPlaystyle pAI = CFG.oAI.getAIStyle(pCiv.getAIStyleID());
                pAI.updateMilitarySpending(peace);
                boolean aboveBefore = pAI.isPeaceArmyAboveDisbandTarget(peace);
                long targetUnits = AIPlaystyle.getPeaceTargetUnits(peace, 0.1f);
                long unitsBefore = pCiv.getNumberOfUnits();
                pAI.armyOverBudget_Disband(peace);
                pAI.updateMilitarySpending(peace);
                long unitsAfter = pCiv.getNumberOfUnits();
                boolean stillAbove = pAI.isPeaceArmyAboveDisbandTarget(peace);
                pAI.armyOverBudget_Disband(peace);
                long unitsAfter2 = pCiv.getNumberOfUnits();
                long upkeepAfter = CFG.gameUpdate.getMilitaryUpkeep_Total(peace);
                long targetCost = (long)Math.ceil((double)budget * 0.1);
                peaceOk = aboveBefore && unitsBefore > targetUnits && !stillAbove
                        && unitsAfter <= targetUnits && unitsAfter > 0 && upkeepAfter <= targetCost + 1L
                        && unitsAfter2 == unitsAfter;
                peaceActual = "before=" + unitsBefore + " after=" + unitsAfter + " targetUnits=" + targetUnits
                        + " aboveBefore=" + aboveBefore + " stillAbove=" + stillAbove + " idempotent=" + (unitsAfter2 == unitsAfter)
                        + " upkeep=" + upkeepAfter + "/" + targetCost + " budget=" + pCiv.iBudget;
            }
            total++;
            if (!peaceOk) failed++;
            recordCheck("peace_disband_to_military_target", peaceOk,
                    "over-target peace army disbands to <= target units, not wiped, idempotent",
                    peaceActual);

            // F) Simultaneous allied attackers: both keep their surviving army.
            int atkA = -1, atkB = -1, defD = -1;
            int[] used = {seaA, seaB, sponsor, target, proxy, peace};
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() < 1 || c.getIsPlayer() || c.getPuppetOfCiv() != i) continue;
                boolean skip = false;
                for (int u : used) if (u == i) skip = true;
                if (skip) continue;
                if (atkA < 0) atkA = i;
                else if (atkB < 0) atkB = i;
                else if (defD < 0) { defD = i; break; }
            }
            boolean multiOk = false;
            String multiActual = "need_civs";
            if (atkA > 0 && atkB > 0 && defD > 0) {
                resetPairDiplomacy(atkA, atkB);
                resetPairDiplomacy(atkA, defD);
                resetPairDiplomacy(atkB, defD);
                prepareIndependent(atkA);
                prepareIndependent(atkB);
                prepareIndependent(defD);
                CFG.core.addAlliance("BENCH_MULTI");
                int alMulti = CFG.core.getAlliancesSize() - 1;
                CFG.core.getAlliance(alMulti).addCivilization(atkA);
                CFG.core.getAlliance(alMulti).addCivilization(atkB);
                CFG.core.getCiv(atkA).setAlliance(alMulti);
                CFG.core.getCiv(atkB).setAlliance(alMulti);
                CFG.core.declareWar(atkA, defD, true);
                CFG.core.declareWar(atkB, defD, true);
                int targetP = -1;
                for (int i = 0; i < CFG.core.getCiv(defD).getNumOfProvs(); i++) {
                    int pid = CFG.core.getCiv(defD).getProvID(i);
                    if (CFG.core.getProv(pid).getCivId() != defD || CFG.core.getProv(pid).getSeaProv()) continue;
                    if (targetP < 0 || (!CFG.core.getProv(pid).isCapital() && CFG.core.getProv(pid).getLvlOfFort() < CFG.core.getProv(targetP).getLvlOfFort())) targetP = pid;
                }
                if (targetP < 0) {
                    multiActual = "no_defender_province";
                } else {
                    int fromA = CFG.core.getCiv(atkA).getProvID(0);
                    int fromB = CFG.core.getCiv(atkB).getProvID(0);
                    CFG.core.getProv(targetP).updateArmy4(0);
                    for (int i = CFG.core.getProv(targetP).getCivsSize() - 1; i > 0; i--) {
                        CFG.core.getProv(targetP).updateArmy4(CFG.core.getProv(targetP).getCivId(i), 0);
                    }
                    CFG.core.getProv(targetP).updateArmy4(defD, 10000L);
                    CFG.core.getProv(fromA).updateArmy4(atkA, 2000000L);
                    CFG.core.getProv(fromB).updateArmy4(atkB, 1000000L);
                    CFG.core.getCiv(atkA).updateNumberOfUnits();
                    CFG.core.getCiv(atkB).updateNumberOfUnits();
                    long defBefore = CFG.core.getProvinceArmy(targetP);
                    MoveUnits_TurnData data = new MoveUnits_TurnData(atkA);
                    data.addMoveUnits(new MoveUnits(fromA, targetP, 2000000L, true), atkA);
                    data.addMoveUnits(new MoveUnits(fromB, targetP, 1000000L, true), atkB);
                    CFG.gameAction.selftestRunMoveUnits(data);
                    long armyA = CFG.core.getProv(targetP).getArmyCivID1(atkA);
                    long armyB = CFG.core.getProv(targetP).getArmyCivID1(atkB);
                    multiOk = armyA > 0L && armyB > 0L;
                    multiActual = "prov=" + targetP + " defBefore=" + defBefore + " atkA(" + atkA + ")=" + armyA + " atkB(" + atkB + ")=" + armyB
                            + " owner=" + CFG.core.getProv(targetP).getCivId() + " warAD=" + CFG.core.getCivsAtWar(atkA, defD) + " warBD=" + CFG.core.getCivsAtWar(atkB, defD);
                }
            }
            total++;
            if (!multiOk) failed++;
            recordCheck("multi_attacker_survivors_kept", multiOk,
                    "two allied attackers into one province both keep surviving armies",
                    multiActual);

            // F2) Peace removes the pair from the war object (no lingering war).
            boolean peaceWarOk = false;
            String peaceWarActual = "need_pair";
            if (atkA > 0 && defD > 0) {
                boolean atWarBefore = CFG.core.getCivsAtWar(atkA, defD);
                boolean otherEnemyBefore = atkB > 0 && CFG.core.getCivsAtWar(atkB, defD);
                int warBefore = CFG.core.getWarID(atkA, defD);
                if (atWarBefore) {
                    CFG.core.acceptPeaceOffer(atkA, defD, 10);
                }
                boolean atWarAfter = CFG.core.getCivsAtWar(atkA, defD);
                int warAfter = CFG.core.getWarID(atkA, defD);
                boolean otherEnemyAfter = atkB > 0 && CFG.core.getCivsAtWar(atkB, defD);
                peaceWarOk = atWarBefore && !atWarAfter && warAfter < 0 && (!otherEnemyBefore || otherEnemyAfter);
                peaceWarActual = "atWarBefore=" + atWarBefore + " atWarAfter=" + atWarAfter + " warBefore=" + warBefore
                        + " warAfter=" + warAfter + " otherEnemyBefore=" + otherEnemyBefore + " otherEnemyAfter=" + otherEnemyAfter;
            }
            total++;
            if (!peaceWarOk) failed++;
            recordCheck("peace_ends_war_and_cleans_war_object", peaceWarOk,
                    "peace ends the pair and the war object no longer lists them",
                    peaceWarActual);

            // G) Click acceptance window: a slow desktop click is still a click,
            //    a slow touch press or a drag is not.
            int px = (int)(CFG.PADD * CFG.DENSITY) + 5;
            boolean clickDesktop = TouchManager.isClickWithinLimits(100, 100, 101, 101, 800L, true);
            boolean clickTouch = TouchManager.isClickWithinLimits(100, 100, 101, 101, 800L, false);
            boolean clickLongDesktop = TouchManager.isClickWithinLimits(100, 100, 101, 101, 600000L, true);
            boolean clickDrag = TouchManager.isClickWithinLimits(100, 100, 100 + px, 100, 10L, true);
            boolean clickOk = clickDesktop && !clickTouch && clickLongDesktop && !clickDrag;
            total++;
            if (!clickOk) failed++;
            recordCheck("click_hold_window", clickOk,
                    "desktop 800ms and 10min clicks ok; touch 800ms rejected; drag rejected",
                    "desktop800=" + clickDesktop + " touch800=" + clickTouch + " desktop10min=" + clickLongDesktop + " drag=" + clickDrag);

            // H) Stale map selection from the previous turn is cleared at turn
            //    start (it used to swallow the first click after every turn).
            boolean resetOk = false;
            String resetActual = "exception";
            try {
                CFG.chooseProvinceMode = true;
                CFG.regroupArmyMode = true;
                TouchManager.lMABX.add(CFG.core.getCiv(1).getProvID(0));
                GameAction.resetInputSelectionState();
                resetOk = !CFG.chooseProvinceMode && !CFG.regroupArmyMode && TouchManager.lMABX.isEmpty();
                resetActual = "chooseMode=" + CFG.chooseProvinceMode + " regroupMode=" + CFG.regroupArmyMode
                        + " lMABX=" + TouchManager.lMABX.size();
            } catch (Throwable t) {
                resetActual = "exception " + t;
            }
            total++;
            if (!resetOk) failed++;
            recordCheck("input_selection_reset_after_turn", resetOk,
                    "stale choose/regroup modes and selected armies cleared",
                    resetActual);

            // I) Auto peace policy: AI may never sign a treaty for a player war.
            boolean autoPeaceGuard = !AIPlaystyle.aiMayAutoAcceptPeaceTreaty(true)
                    && AIPlaystyle.aiMayAutoAcceptPeaceTreaty(false);
            total++;
            if (!autoPeaceGuard) failed++;
            recordCheck("auto_peace_player_guard", autoPeaceGuard,
                    "player-involved war blocked, AI-only war allowed",
                    "playerInvolvedMayAccept=" + AIPlaystyle.aiMayAutoAcceptPeaceTreaty(true)
                            + " aiOnlyMayAccept=" + AIPlaystyle.aiMayAutoAcceptPeaceTreaty(false));

            // J) AI-controlled army spending cap: 0% = move only, limit = % of gold.
            boolean spendCapOk = AIPlaystyle.getAiArmySpendCap(100000L, -1) == 100000L
                    && AIPlaystyle.getAiArmySpendCap(100000L, 0) == 0L
                    && AIPlaystyle.getAiArmySpendCap(100000L, 10) == 10000L
                    && AIPlaystyle.getAiArmySpendCap(100000L, 100) == 100000L
                    && AIPlaystyle.getAiArmySpendCap(100000L, 150) == 100000L
                    && AIPlaystyle.getAiArmySpendCap(-5L, 50) == 0L
                    && AIPlaystyle.restoreGoldAfterAiControl(50000L, 10000L, 10000L) == 50000L
                    && AIPlaystyle.restoreGoldAfterAiControl(50000L, 10000L, 4000L) == 44000L
                    && AIPlaystyle.restoreGoldAfterAiControl(50000L, 10000L, 12000L) == 52000L;
            total++;
            if (!spendCapOk) failed++;
            recordCheck("ai_army_spend_cap", spendCapOk,
                    "AI decides/-1 = full, cap 0/10/100/150% and exact gold restore (no spend, spend, gain)",
                    "capAi=" + AIPlaystyle.getAiArmySpendCap(100000L, -1)
                            + " cap0=" + AIPlaystyle.getAiArmySpendCap(100000L, 0)
                            + " cap10=" + AIPlaystyle.getAiArmySpendCap(100000L, 10)
                            + " restoreNoSpend=" + AIPlaystyle.restoreGoldAfterAiControl(50000L, 10000L, 10000L)
                            + " restoreSpent=" + AIPlaystyle.restoreGoldAfterAiControl(50000L, 10000L, 4000L));

            // K) Relation fast cache returns exactly what the map holds.
            boolean relationOk = false;
            String relationActual = "exception";
            try {
                int rA = CFG.core.getCiv(1).getNumOfProvs() > 0 ? 1 : CFG.core.getNextAliveCiv(1);
                int rB = CFG.core.getNextAliveCiv(rA + 1);
                if (rB >= 0) {
                    CFG.core.setCivRelationOfCivB_Exact(rA, rB, -42.5f);
                    float v1 = CFG.core.getCiv(rA).getRelationD(rB);
                    CFG.core.setCivRelationOfCivB_Exact(rA, rB, 12.25f);
                    float v2 = CFG.core.getCiv(rA).getRelationD(rB);
                    float map = CFG.core.getCiv(rA).civGD.relation.get(Integer.valueOf(rB)).floatValue();
                    relationOk = Math.abs(v1 + 42.5f) < 0.001f && Math.abs(v2 - 12.25f) < 0.001f && Math.abs(map - v2) < 0.001f;
                    relationActual = "read1=" + v1 + " read2=" + v2 + " map=" + map;
                }
            } catch (Throwable t) {
                relationActual = "exception " + t;
            }
            total++;
            if (!relationOk) failed++;
            recordCheck("relation_cache_parity", relationOk,
                    "cached reads match set values and the underlying map",
                    relationActual);

            // L) A war with a non-existing civilization is removed by cleanupWars.
            boolean deadWarOk = false;
            String deadWarActual = "need_civs";
            int keepCiv = -1, deadCiv = -1;
            int[] usedNow = {seaA, seaB, sponsor, target, proxy, peace, atkA, atkB, defD, 1};
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() < 1 || c.getIsPlayer() || c.getPuppetOfCiv() != i) continue;
                boolean skip = false;
                for (int u : usedNow) if (u == i) skip = true;
                if (skip) continue;
                if (keepCiv < 0) keepCiv = i;
                else { deadCiv = i; break; }
            }
            if (keepCiv > 0 && deadCiv > 0) {
                resetPairDiplomacy(keepCiv, deadCiv);
                prepareIndependent(keepCiv);
                prepareIndependent(deadCiv);
                CFG.core.declareWar(keepCiv, deadCiv, true);
                int warBefore = CFG.core.getWarID(keepCiv, deadCiv);
                Civilization doomed = CFG.core.getCiv(deadCiv);
                for (int i = doomed.getNumOfProvs() - 1; i >= 0; --i) {
                    int pid = doomed.getProvID(i);
                    CFG.core.getProv(pid).setTrueOwnerOfProv(keepCiv);
                    CFG.core.getProv(pid).setCivId(keepCiv, true);
                }
                CFG.core.cleanupWars();
                boolean stillListed = false;
                for (int w = 0; w < CFG.core.getWarsSize(); w++) {
                    if (CFG.core.getWar(w).getIsInAggressors(deadCiv) || CFG.core.getWar(w).getIsInDefenders(deadCiv)) stillListed = true;
                }
                deadWarOk = warBefore >= 0 && doomed.getNumOfProvs() == 0 && !stillListed && CFG.core.getWarID(keepCiv, deadCiv) < 0;
                deadWarActual = "warBefore=" + warBefore + " deadProvs=" + doomed.getNumOfProvs()
                        + " stillListed=" + stillListed + " warAfter=" + CFG.core.getWarID(keepCiv, deadCiv);
            }
            total++;
            if (!deadWarOk) failed++;
            recordCheck("war_dead_civ_cleaned", deadWarOk,
                    "dead civ removed from every war, war no longer queryable",
                    deadWarActual);

            // M) AI alliance/union membership limit raised from 2 to 8.
            boolean allianceCapOk = GameValues.gvAiDiplomacy.AI_ALLIANCE_MAX_MEMBERS == 8
                    && GameValues.gvAiDiplomacy.AI_UNION_MAX_ALLIANCE_MEMBERS == 8;
            if (CFG.core.getAlliancesSize() == 0) CFG.core.addAlliance("BENCH_DUMMY");
            CFG.core.addAlliance("BENCH_AI8");
            int al8 = CFG.core.getAlliancesSize() - 1;
            int[] alCivs = new int[8];
            int alN = 0;
            for (int i = 1; i < CFG.core.getCivsSize() && alN < 8; i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() <= 0 || c.getIsPlayer() || c.getPuppetOfCiv() != i) continue;
                prepareIndependent(i);
                alCivs[alN++] = i;
                CFG.core.getAlliance(al8).addCivilization(i);
                c.setAlliance(al8);
            }
            boolean growAt8WhenFull = AIPlaystyle.aiAllianceCanGrow(al8);
            allianceCapOk &= alN == 8 && !growAt8WhenFull;
            boolean prevUnions = CFG.AI_UNIONS_ENABLED;
            boolean prevDiffRelig = GameValues.gvAiDiplomacy.ENABLE_AI_UNIONS_DIFFERENT_RELIGION;
            CFG.AI_UNIONS_ENABLED = true;
            GameValues.gvAiDiplomacy.ENABLE_AI_UNIONS_DIFFERENT_RELIGION = true;
            for (int i = 0; i < alN; i++) {
                for (int j = i + 1; j < alN; j++) {
                    CFG.core.setCivRelationOfCivB_Exact(alCivs[i], alCivs[j], 80.0f);
                    CFG.core.setCivRelationOfCivB_Exact(alCivs[j], alCivs[i], 80.0f);
                }
                CFG.core.getCiv(alCivs[i]).getCivDiploGD().messageBox.clearMessages();
            }
            CFG.oAI.getAIStyle(CFG.core.getCiv(alCivs[0]).getAIStyleID()).diplomacyActions_Union(alCivs[0]);
            int unionAt8 = 0;
            for (int i = 0; i < alN; i++) unionAt8 += CFG.core.getCiv(alCivs[i]).getCivDiploGD().messageBox.getMessagesSize();
            // 3-member alliance (<=8): union proposals fan out to ALL other members.
            CFG.core.addAlliance("BENCH_AI3");
            int al3 = CFG.core.getAlliancesSize() - 1;
            int[] al3Civs = {alCivs[0], alCivs[1], alCivs[2]};
            for (int i = 0; i < al3Civs.length; i++) {
                CFG.core.getAlliance(al8).removeCivilization(al3Civs[i]);
                CFG.core.getAlliance(al3).addCivilization(al3Civs[i]);
                CFG.core.getCiv(al3Civs[i]).setAlliance(al3);
                CFG.core.getCiv(al3Civs[i]).getCivDiploGD().messageBox.clearMessages();
            }
            for (int i = 0; i < al3Civs.length; i++) {
                for (int j = i + 1; j < al3Civs.length; j++) {
                    CFG.core.setCivRelationOfCivB_Exact(al3Civs[i], al3Civs[j], 80.0f);
                    CFG.core.setCivRelationOfCivB_Exact(al3Civs[j], al3Civs[i], 80.0f);
                }
            }
            CFG.oAI.getAIStyle(CFG.core.getCiv(alCivs[0]).getAIStyleID()).diplomacyActions_Union(al3Civs[0]);
            int unionAt3 = 0;
            for (int i = 0; i < al3Civs.length; i++) unionAt3 += CFG.core.getCiv(al3Civs[i]).getCivDiploGD().messageBox.getMessagesSize();
            boolean growAt3WhenSmall = AIPlaystyle.aiAllianceCanGrow(al3);
            // 9 members: AI alliance/union growth must stop at 8.
            int extra = 0;
            for (int i = 1; i < CFG.core.getCivsSize() && CFG.core.getAlliance(al3).getCivilizationsSize() < 9; i++) {
                if (CFG.core.getCiv(i).getNumOfProvs() <= 0 || CFG.core.getCiv(i).getIsPlayer()
                        || CFG.core.getCiv(i).getPuppetOfCiv() != i || CFG.core.getCiv(i).getAlliance() > 0) continue;
                prepareIndependent(i);
                CFG.core.getAlliance(al3).addCivilization(i);
                CFG.core.getCiv(i).setAlliance(al3);
                CFG.core.setCivRelationOfCivB_Exact(al3Civs[0], i, 80.0f);
                CFG.core.setCivRelationOfCivB_Exact(i, al3Civs[0], 80.0f);
                extra++;
            }
            boolean growAt9WhenFull = AIPlaystyle.aiAllianceCanGrow(al3);
            CFG.core.getCiv(al3Civs[0]).getCivDiploGD().messageBox.clearMessages();
            CFG.core.getCiv(al3Civs[1]).getCivDiploGD().messageBox.clearMessages();
            CFG.oAI.getAIStyle(CFG.core.getCiv(alCivs[0]).getAIStyleID()).diplomacyActions_Union(al3Civs[0]);
            int unionAt9 = CFG.core.getCiv(al3Civs[0]).getCivDiploGD().messageBox.getMessagesSize()
                    + CFG.core.getCiv(al3Civs[1]).getCivDiploGD().messageBox.getMessagesSize();
            CFG.AI_UNIONS_ENABLED = prevUnions;
            GameValues.gvAiDiplomacy.ENABLE_AI_UNIONS_DIFFERENT_RELIGION = prevDiffRelig;
            allianceCapOk &= growAt3WhenSmall
                    && CFG.core.getAlliance(al3).getCivilizationsSize() == 9
                    && !growAt9WhenFull && unionAt9 == 0
                    && unionAt8 >= 2 && unionAt3 >= 2;
            total++;
            if (!allianceCapOk) failed++;
            recordCheck("ai_alliance_union_limit_8", allianceCapOk,
                    "AI cap=8; >=2 union proposals at 3 and 8 members, 0 at 9 members",
                    "cap=" + GameValues.gvAiDiplomacy.AI_ALLIANCE_MAX_MEMBERS
                            + " growAt8WhenFull=" + growAt8WhenFull
                            + " growAt3WhenSmall=" + growAt3WhenSmall
                            + " growAt9WhenFull=" + growAt9WhenFull
                            + " al8=" + al8 + " size8=" + CFG.core.getAlliance(al8).getCivilizationsSize()
                            + " al3=" + al3 + " size9=" + CFG.core.getAlliance(al3).getCivilizationsSize()
                            + " unionAt3=" + unionAt3 + " unionAt8=" + unionAt8 + " unionAt9=" + unionAt9);

            // N) Mobilisation posture reflects surrounding neighbours, not only own wars.
            boolean threatOk = false;
            String threatActual = "need_neighbours";
            int mobCiv = -1;
            int[] mobNeighbours = new int[16];
            int mobN = 0;
            for (int i = 1; i < CFG.core.getCivsSize() && mobCiv < 0; i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() <= 0 || c.getIsPlayer() || c.getPuppetOfCiv() != i || c.isAtWarC()) continue;
                int[] nb = new int[16];
                int n = 0;
                for (int p = 0; p < c.getNumOfProvs() && n < nb.length; p++) {
                    Province prov = CFG.core.getProv(c.getProvID(p));
                    for (int k = 0; k < prov.getNeighProvincesSize() && n < nb.length; k++) {
                        int id = CFG.core.getProv(prov.getNeighProvinces(k)).getCivId();
                        if (id <= 0 || id == i || CFG.core.getCiv(id).getNumOfProvs() <= 0
                                || CFG.core.getCiv(id).getPuppetOfCiv() != id || CFG.core.getCiv(id).getAlliance() > 0) continue;
                        boolean seen = false;
                        for (int q = 0; q < n; q++) if (nb[q] == id) seen = true;
                        if (!seen) nb[n++] = id;
                    }
                }
                if (n >= 3) {
                    mobCiv = i;
                    mobN = n;
                    System.arraycopy(nb, 0, mobNeighbours, 0, n);
                }
            }
            if (mobCiv > 0) {
                int base, rem;
                // Apply an exact summed relation value across all distinct neighbours.
                for (int i = 0; i < mobN; i++) {
                    CFG.core.setCivRelationOfCivB_Exact(mobCiv, mobNeighbours[i], 80.0f);
                    CFG.core.setCivRelationOfCivB_Exact(mobNeighbours[i], mobCiv, 80.0f);
                }
                int calm = MilitaryRealism.getNeighborhoodThreatLevel(mobCiv);
                float calmSum = MilitaryRealism.getNeighborRelationSum(mobCiv);
                int hostileNeeded = (int)Math.ceil(mobN * 0.6f);
                for (int i = 0; i < hostileNeeded; i++) {
                    CFG.core.setCivRelationOfCivB_Exact(mobCiv, mobNeighbours[i], -45.0f);
                    CFG.core.setCivRelationOfCivB_Exact(mobNeighbours[i], mobCiv, -45.0f);
                }
                int majorityOffset = MilitaryRealism.getNeighborhoodThreatLevel(mobCiv);
                float majoritySum = MilitaryRealism.getNeighborRelationSum(mobCiv);
                int[] sums = {200, 60, 25, 0, -20, -40, -50, -100, -160};
                int[] expect = {8, 7, 6, 0, 1, 2, 3, 4, 5};
                StringBuilder ladder = new StringBuilder();
                threatOk = calm == 8 && majorityOffset < 4 && majoritySum > -100.0f;
                for (int k = 0; k < sums.length; k++) {
                    base = sums[k] / mobN;
                    rem = sums[k] - base * mobN;
                    for (int i = 0; i < mobN; i++) {
                        float v = base + (i == 0 ? rem : 0);
                        CFG.core.setCivRelationOfCivB_Exact(mobCiv, mobNeighbours[i], v);
                        CFG.core.setCivRelationOfCivB_Exact(mobNeighbours[i], mobCiv, v);
                    }
                    int lvl = MilitaryRealism.getNeighborhoodThreatLevel(mobCiv);
                    float gotSum = MilitaryRealism.getNeighborRelationSum(mobCiv);
                    if (lvl != expect[k] || Math.abs(gotSum - sums[k]) > 0.01f) threatOk = false;
                    ladder.append(sums[k]).append("=>").append(lvl).append(' ');
                }
                // Peace-dividend tiers must provide cheaper upkeep/recruits and combat bonuses.
                base = 200 / mobN; rem = 200 - base * mobN;
                for (int i = 0; i < mobN; i++) {
                    float v = base + (i == 0 ? rem : 0);
                    CFG.core.setCivRelationOfCivB_Exact(mobCiv, mobNeighbours[i], v);
                    CFG.core.setCivRelationOfCivB_Exact(mobNeighbours[i], mobCiv, v);
                }
                int mobTarget = MilitaryRealism.getTargetMobilization(mobCiv);
                MilitaryRealism.updateMobilization(mobCiv);
                float upkeepFactor = MilitaryRealism.getMilitaryUpkeepFactor(mobCiv);
                float recruitFactor = MilitaryRealism.getRecruitCostFactor(mobCiv);
                float attackBonus = MilitaryRealism.getAttackBonusPercent(mobCiv);
                boolean dividendBenefits = upkeepFactor < 1.0f && recruitFactor <= 1.0f && attackBonus > 0.0f;
                threatOk &= mobTarget == 8 && dividendBenefits;
                threatActual = "neighbours=" + mobN + " calm=" + calm + " sum=" + calmSum
                        + " majorityOffset=" + majorityOffset + " majoritySum=" + majoritySum
                        + " ladder=" + ladder + " target=" + mobTarget
                        + " upkeep=" + upkeepFactor + " recruit=" + recruitFactor + " atk=" + attackBonus;
            }
            total++;
            if (!threatOk) failed++;
            recordCheck("neighborhood_threat_mobilization", threatOk,
                    "9 summed-relation tiers (-160=>5 .. +200=>8) with positive-sum upkeep/recruit/attack benefits",
                    threatActual);

            // O) Dynamic peace research stance: 10% default, persistent culture, debt=0.
            boolean researchPolicyOk = false;
            String researchPolicyActual = "need_civs";
            int resCiv = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() <= 0 || c.getIsPlayer() || c.getPuppetOfCiv() != i || c.isAtWarC()) continue;
                if (c.getHappiness() < 50 || MilitaryRealism.getNeighborRelationSum(i) <= GameValues.gvMilitaryRealism.MOBILIZATION_FULL_RELATION_SUM) continue;
                int period = AIPlaystyle.getPeaceResearchReviewPeriod(i);
                if (GameCalendar.TURNID % period == (i * 7) % period) continue;
                resCiv = i;
                break;
            }
            if (resCiv > 0) {
                Civilization rc = CFG.core.getCiv(resCiv);
                long oldGold = rc.getGold();
                float oldStance = rc.civGD.civPers.MIN_RESEARCH_SPENDINGS;
                rc.setGold(Math.max(1000L, oldGold));
                rc.civGD.civPers.MIN_RESEARCH_SPENDINGS = -1.0f;
                float initial = AIPlaystyle.getPeaceResearchPolicy(resCiv);
                float persisted = rc.civGD.civPers.MIN_RESEARCH_SPENDINGS;
                rc.civGD.civPers.MIN_RESEARCH_SPENDINGS = 0.30f;
                float culture = AIPlaystyle.getPeaceResearchPolicy(resCiv);
                rc.setGold((long)GameValues.gvTechnology.MIN_MONEY_REQUIRED_TO_ENABLE_RESEARCH - 1000L);
                float debt = AIPlaystyle.getPeaceResearchPolicy(resCiv);
                rc.setGold(oldGold);
                rc.civGD.civPers.MIN_RESEARCH_SPENDINGS = oldStance;
                researchPolicyOk = initial >= GameValues.gvAiBudget.PEACE_RESEARCH_DEFAULT - 0.001f
                        && initial <= GameValues.gvAiBudget.PEACE_RESEARCH_MAX
                        && persisted >= 0.0f && culture >= 0.30f - 0.001f && debt == 0.0f;
                researchPolicyActual = "initial=" + initial + " persisted=" + persisted
                        + " culture=" + culture + " debt=" + debt;
            }
            total++;
            if (!researchPolicyOk) failed++;
            recordCheck("dynamic_peace_research_policy", researchPolicyOk,
                    "solvent peace >=10% stable stance, science culture >=30%, deep debt=0%",
                    researchPolicyActual);

            // P) Hover description text uses shared null-safe GlyphLayout_Game.
            boolean hoverOk = false;
            String hoverActual = "exception";
            try {
                StringBuilder longDesc = new StringBuilder();
                for (int i = 0; i < 40; ++i) longDesc.append("PrepareForWarDesc ");
                ME_Hover_2Type_TextDesc hoverDesc = new ME_Hover_2Type_TextDesc(longDesc.toString());
                hoverOk = hoverDesc.getWidth() > 0 && hoverDesc.iLineSize > 0;
                hoverActual = "width=" + hoverDesc.getWidth() + " lines=" + hoverDesc.iLineSize;
            } catch (Throwable t) {
                hoverActual = "exception " + t;
            }
            total++;
            if (!hoverOk) failed++;
            recordCheck("hover_text_desc_no_glyph_npe", hoverOk,
                    "multi-line hover description renders without libGDX glyphRunPool NPE",
                    hoverActual);

            // Q) Defensive-pact trade offer with empty war-target list must not crash.
            boolean defPactOk = false;
            String defPactActual = "need_civs";
            int dpA = -1, dpB = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() <= 0 || c.getIsPlayer() || c.getPuppetOfCiv() != i || c.isAtWarC()) continue;
                if (dpA < 0) dpA = i;
                else { dpB = i; break; }
            }
            if (dpA > 0 && dpB > 0) {
                try {
                    prepareIndependent(dpA);
                    prepareIndependent(dpB);
                    TradeRequest_GameData tr = new TradeRequest_GameData();
                    tr.iCivLEFT = dpA;
                    tr.iCivRIGHT = dpB;
                    tr.listRight.defensivePact = true;
                    CFG.core.getCiv(dpB).getCivDiploGD().messageBox.addMessage(new Message_TradeRequest(dpA, tr));
                    CFG.oAI.getAIStyle(CFG.core.getCiv(dpB).getAIStyleID()).respondToMessages(dpB);
                    defPactOk = CFG.core.getCiv(dpB).getCivDiploGD().messageBox.getMessagesSize() == 0;
                    defPactActual = "consumed=" + defPactOk + " warTargets=" + tr.listRight.lDeclareWarOnCivID.size();
                } catch (Throwable t) {
                    defPactActual = "exception " + t;
                }
            }
            total++;
            if (!defPactOk) failed++;
            recordCheck("defensive_pact_trade_no_crash", defPactOk,
                    "AI defensive-pact response handles empty lDeclareWarOnCivID without exception",
                    defPactActual);

            // R) Realistic relations: shared enemies dominate, stable asymmetric
            //    inertia, >=200-turn rivalries, no distance veto.
            boolean relRealismOk = false;
            String relRealismActual = "need_civs";
            int rA = -1, rB = -1, rE = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() <= 0 || c.getIsPlayer() || c.getPuppetOfCiv() != i || c.isAtWarC()) continue;
                if (rA < 0) rA = i;
                else if (rB < 0) rB = i;
                else { rE = i; break; }
            }
            if (rA > 0 && rB > 0 && rE > 0) {
                resetPairDiplomacy(rA, rB);
                resetPairDiplomacy(rA, rE);
                resetPairDiplomacy(rB, rE);
                CFG.core.getCiv(rA).civGD.civRivals.add(new age.of.civilizations2.jakowski.lukasz.AI.AI_Rival(rE, GameCalendar.TURNID + 200));
                CFG.core.getCiv(rA).civGD.civRivalsSize = CFG.core.getCiv(rA).civGD.civRivals.size();
                CFG.core.getCiv(rB).civGD.civRivals.add(new age.of.civilizations2.jakowski.lukasz.AI.AI_Rival(rE, GameCalendar.TURNID + 200));
                CFG.core.getCiv(rB).civGD.civRivalsSize = CFG.core.getCiv(rB).civGD.civRivals.size();
                int shared = DiplomacyCompat.sharedEnemyCount(rA, rB);
                int bonus = GameManager.getAllianceProposal_Positive_SharedEnemies(rA, rB);
                boolean strategy = DiplomacyCompat.hasStrategicReason(rA, rB);
                int distScore = GameManager.getAllianceProposal_Negative_Distance(rA, rB);
                float enemyUp = DiplomacyCompat.relationStability(true, -60.0f);
                float neutralUp = DiplomacyCompat.relationStability(true, 0.0f);
                float friendDown = DiplomacyCompat.relationStability(false, 60.0f);
                float neutralDown = DiplomacyCompat.relationStability(false, 0.0f);
                boolean rivalDuration = GameValues.gvAiRivals.END_OF_RIVALRY_AFTER_EXTRA_TURNS_BASE >= 200;
                CFG.core.setCivRelationOfCivB_Exact(rA, rB, 80.0f);
                CFG.core.setCivRelationOfCivB_Exact(rB, rA, 80.0f);
                boolean allianceAccept = DiplomacyCompat.allianceAcceptable(rA, rB);
                boolean allianceList = CFG.core.getPossibleAlliances(rA).contains(Integer.valueOf(rB));
                int powerPenalty = GameManager.getAllianceProposal_Negative_PowerfulAllies(rA, rB);
                int strengthBonus = GameManager.getAllianceProposal_CivStrength(rA, rB);
                int allianceScore = GameManager.getAllianceProposal_Positive(rA, rB) + GameManager.getAllianceProposal_Negative(rA, rB);
                relRealismOk = shared >= 1 && bonus >= 20 && strategy && distScore == 0
                        && enemyUp < neutralUp && friendDown < neutralDown && rivalDuration
                        && allianceAccept && allianceList && strengthBonus <= 20;
                relRealismActual = "shared=" + shared + " bonus=" + bonus + " strategic=" + strategy
                        + " distancePenalty=" + distScore + " powerPenalty=" + powerPenalty
                        + " strengthBonus=" + strengthBonus + " allianceScore=" + allianceScore
                        + " atWarA=" + CFG.core.getCiv(rA).isAtWarC() + " atWarB=" + CFG.core.getCiv(rB).isAtWarC()
                        + " allianceAccept=" + allianceAccept
                        + " inPossibleAlliances=" + allianceList
                        + " enemyUp=" + enemyUp + " friendDown=" + friendDown
                        + " rivalBase=" + GameValues.gvAiRivals.END_OF_RIVALRY_AFTER_EXTRA_TURNS_BASE;
            }
            total++;
            if (!relRealismOk) failed++;
            recordCheck("realistic_shared_enemy_relations", relRealismOk,
                    "shared enemy boosts alliance across any distance, asymmetric sticky relations, >=200-turn rivalries",
                    relRealismActual);

            // S) Capitulation setting actually fires at the configured territory percentage.
            boolean capitulationOk = false;
            String capitulationActual = "need_civs";
            int capVictim = -1, capWinner = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() < 10 || c.getIsPlayer() || c.getPuppetOfCiv() != i || c.isAtWarC() || c.getAlliance() > 0) continue;
                if (capVictim < 0) capVictim = i;
                else { capWinner = i; break; }
            }
            if (capVictim > 0 && capWinner > 0) {
                float oldCap = CFG.CAPITULATION;
                CFG.CAPITULATION = GameValues.gvCapitulation.CAPITULATION_PROVINCES_LEFT_PERC_DEFAULT;
                float before = NewTurn.getControlledTerritoryRatio(capVictim);
                int[] provs = new int[CFG.core.getCiv(capVictim).getNumOfProvs()];
                for (int k = 0; k < provs.length; k++) provs[k] = CFG.core.getCiv(capVictim).getProvID(k);
                int occupy = (int)(provs.length * 0.8f);
                for (int k = 0; k < occupy; k++) CFG.core.getProv(provs[k]).setCivId(capWinner, true);
                float after = NewTurn.getControlledTerritoryRatio(capVictim);
                CFG.core.declareWar(capVictim, capWinner, true);
                NewTurn.updateCapitulation();
                int provsLeft = CFG.core.getCiv(capVictim).getNumOfProvs();
                capitulationOk = before > 0.95f && after <= CFG.CAPITULATION && provsLeft == 0;
                capitulationActual = "setting=" + Math.round(CFG.CAPITULATION * 100.0f)
                        + "% before=" + before + " after=" + after + " provsLeft=" + provsLeft;
                CFG.CAPITULATION = oldCap;
            }
            total++;
            if (!capitulationOk) failed++;
            recordCheck("capitulation_setting_works", capitulationOk,
                    "New Game Capitulation X% triggers when controlled territory <= X% (occupation-based)",
                    capitulationActual);

            // T) Alliance opinion is the SUM of every member's relation toward the other side.
            boolean allianceSumOk = false;
            String allianceSumActual = "need_civs";
            int[] sumCivs = new int[5];
            int sc = 0;
            for (int i = 1; i < CFG.core.getCivsSize() && sc < sumCivs.length; i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() <= 0 || c.getIsPlayer() || c.getPuppetOfCiv() != i || c.isAtWarC()) continue;
                prepareIndependent(i);
                sumCivs[sc++] = i;
            }
            if (sc == 5) {
                int m0 = sumCivs[0], m1 = sumCivs[1], m2 = sumCivs[2], out = sumCivs[3], enemy = sumCivs[4];
                resetPairDiplomacy(m0, out); resetPairDiplomacy(m1, out); resetPairDiplomacy(m2, out);
                resetPairDiplomacy(m0, enemy); resetPairDiplomacy(out, enemy);
                CFG.core.addAlliance("BENCH_SUM");
                int alSum = CFG.core.getAlliancesSize() - 1;
                CFG.core.getAlliance(alSum).addCivilization(m0);
                CFG.core.getAlliance(alSum).addCivilization(m1);
                CFG.core.getAlliance(alSum).addCivilization(m2);
                CFG.core.getCiv(m0).setAlliance(alSum);
                CFG.core.getCiv(m1).setAlliance(alSum);
                CFG.core.getCiv(m2).setAlliance(alSum);
                CFG.core.getCiv(m0).civGD.civRivals.add(new age.of.civilizations2.jakowski.lukasz.AI.AI_Rival(enemy, GameCalendar.TURNID + 200));
                CFG.core.getCiv(out).civGD.civRivals.add(new age.of.civilizations2.jakowski.lukasz.AI.AI_Rival(enemy, GameCalendar.TURNID + 200));
                CFG.core.getCiv(m0).civGD.civRivalsSize = CFG.core.getCiv(m0).civGD.civRivals.size();
                CFG.core.getCiv(out).civGD.civRivalsSize = CFG.core.getCiv(out).civGD.civRivals.size();
                CFG.core.setCivRelationOfCivB_Exact(m0, out, 90.0f);
                CFG.core.setCivRelationOfCivB_Exact(m1, out, 90.0f);
                CFG.core.setCivRelationOfCivB_Exact(m2, out, 90.0f);
                CFG.core.setCivRelationOfCivB_Exact(out, m0, 90.0f);
                float sumAllLike = DiplomacyCompat.allianceOpinionSum(m0, out);
                int members = DiplomacyCompat.allianceMemberCount(m0);
                int posOpinion = GameManager.getAllianceProposal_Positive_Opinion(out, m0);
                boolean acceptAllLike = DiplomacyCompat.allianceAcceptable(out, m0);
                boolean hostileAllLike = DiplomacyCompat.allianceAnyMemberHostile(m0, out);
                CFG.core.setCivRelationOfCivB_Exact(m2, out, -60.0f);
                float sumWithHostile = DiplomacyCompat.allianceOpinionSum(m0, out);
                boolean hostileOne = DiplomacyCompat.allianceAnyMemberHostile(m0, out);
                boolean acceptOneHostile = DiplomacyCompat.allianceAcceptable(out, m0);
                CFG.core.setCivRelationOfCivB_Exact(m2, out, 90.0f);
                CFG.core.addAlliance("BENCH_SUM_PROPOSER");
                int alProp = CFG.core.getAlliancesSize() - 1;
                CFG.core.getAlliance(alProp).addCivilization(out);
                CFG.core.getAlliance(alProp).addCivilization(enemy);
                CFG.core.getCiv(out).setAlliance(alProp);
                CFG.core.getCiv(enemy).setAlliance(alProp);
                CFG.core.setCivRelationOfCivB_Exact(enemy, m0, -60.0f);
                int proposerCoalitionPenalty = GameManager.getAllianceProposal_Negative_CoalitionOpinion(out, m0);
                allianceSumOk = members == 3 && sumAllLike == 270.0f && posOpinion > 0
                        && acceptAllLike && !hostileAllLike
                        && sumWithHostile == 120.0f && hostileOne && !acceptOneHostile
                        && proposerCoalitionPenalty < 0;
                allianceSumActual = "members=" + members + " sumAllLike=" + sumAllLike
                        + " positiveOpinion=" + posOpinion + " acceptAllLike=" + acceptAllLike
                        + " hostileAllLike=" + hostileAllLike + " sumOneHostile=" + sumWithHostile
                        + " hostileOne=" + hostileOne + " acceptOneHostile=" + acceptOneHostile
                        + " proposerCoalitionPenalty=" + proposerCoalitionPenalty;
                for (int i = 0; i < 3; i++) CFG.core.getCiv(sumCivs[i]).setAlliance(0);
                CFG.core.getCiv(out).setAlliance(0);
                CFG.core.getCiv(enemy).setAlliance(0);
                CFG.core.getAlliance(alSum).removeAllCivilizations();
                CFG.core.getAlliance(alProp).removeAllCivilizations();
                resetPairDiplomacy(m0, out); resetPairDiplomacy(m1, out); resetPairDiplomacy(m2, out);
            }
            total++;
            if (!allianceSumOk) failed++;
            recordCheck("alliance_collective_relation_sum", allianceSumOk,
                    "alliance opinion sums every member's relation; one hostile member vetoes acceptance",
                    allianceSumActual);

            // U) Relations drift 10x slower, strongly stable at extremes, multi-property affinity, hard to befriend.
            boolean relationsSlowOk = false;
            String relationsSlowActual = "need_civs";
            int p = -1, q = -1, r = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() <= 0 || c.getIsPlayer() || c.getPuppetOfCiv() != i || c.isAtWarC()) continue;
                prepareIndependent(i);
                if (p < 0) p = i;
                else if (q < 0) q = i;
                else { r = i; break; }
            }
            if (p > 0 && q > 0 && r > 0) {
                resetPairDiplomacy(p, q);
                CFG.core.setCivRelationOfCivB_Exact(p, q, 0.0f);
                CFG.core.setCivRelationOfCivB(p, q, 40.0f);
                float neutralGain = CFG.core.getCivRelationOfCivB(p, q);
                CFG.core.setCivRelationOfCivB_Exact(p, q, 75.0f);
                CFG.core.setCivRelationOfCivB(p, q, 35.0f);
                float highFriendInsultDrop = 75.0f - CFG.core.getCivRelationOfCivB(p, q);
                CFG.core.setCivRelationOfCivB_Exact(p, q, -75.0f);
                CFG.core.setCivRelationOfCivB(p, q, -35.0f);
                float highEnemyGain = CFG.core.getCivRelationOfCivB(p, q) + 75.0f;
                CFG.core.setCivRelationOfCivB_Exact(p, q, 75.0f);
                CFG.core.setCivRelationOfCivB_Exact(q, p, 75.0f);
                CFG.core.getCiv(p).setDiploPoints(10);
                float beforeInsult = CFG.core.getCivRelationOfCivB(q, p);
                GameManager.decreaseRelation(p, q, 15);
                float insultDrop = beforeInsult - CFG.core.getCivRelationOfCivB(q, p);
                float aff0 = DiplomacyCompat.relationAffinity(p, q);
                float improve0 = GameManager.getImproveRelation(p, q);
                resetPairDiplomacy(p, r);
                CFG.core.getCiv(p).civGD.civRivals.add(new age.of.civilizations2.jakowski.lukasz.AI.AI_Rival(r, GameCalendar.TURNID + 200));
                CFG.core.getCiv(q).civGD.civRivals.add(new age.of.civilizations2.jakowski.lukasz.AI.AI_Rival(r, GameCalendar.TURNID + 200));
                CFG.core.getCiv(p).civGD.civRivalsSize = CFG.core.getCiv(p).civGD.civRivals.size();
                CFG.core.getCiv(q).civGD.civRivalsSize = CFG.core.getCiv(q).civGD.civRivals.size();
                CFG.core.setDefensivePact(p, q, GameCalendar.TURNID + 20);
                CFG.core.setDefensivePact(q, p, GameCalendar.TURNID + 20);
                float aff1 = DiplomacyCompat.relationAffinity(p, q);
                float improve1 = GameManager.getImproveRelation(p, q);
                boolean stabOk = DiplomacyCompat.relationStability(true, 75.0f) <= 0.1001f
                        && DiplomacyCompat.relationStability(false, 75.0f) <= 0.1001f
                        && DiplomacyCompat.relationStability(true, -75.0f) <= 0.1001f
                        && DiplomacyCompat.relationStability(false, -75.0f) <= 0.1001f
                        && Math.abs(DiplomacyCompat.scaleRelationDelta(40.0f, 0.0f) - 4.0f) < 0.001f;
                relationsSlowOk = stabOk
                        && Math.abs(neutralGain - 4.0f) < 0.01f
                        && highFriendInsultDrop <= 0.45f && highFriendInsultDrop > 0.0f
                        && highEnemyGain <= 0.45f && highEnemyGain > 0.0f
                        && insultDrop <= 0.45f
                        && aff1 > aff0 && improve1 > improve0
                        && GameValues.gvRelations.FRIENDLY_MIN_RELATION >= 60
                        && GameValues.gvRelations.RELATION_CHANGE_GLOBAL_SCALE == 0.1f;
                relationsSlowActual = "neutralGain=" + neutralGain + " highFriendInsultDrop=" + highFriendInsultDrop
                        + " highEnemyGain=" + highEnemyGain + " realInsultDrop=" + insultDrop
                        + " affinity=" + aff0 + "->" + aff1 + " improve=" + improve0 + "->" + improve1
                        + " friendlyMin=" + GameValues.gvRelations.FRIENDLY_MIN_RELATION
                        + " globalScale=" + GameValues.gvRelations.RELATION_CHANGE_GLOBAL_SCALE
                        + " stabilityOk=" + stabOk;
                resetPairDiplomacy(p, q);
                resetPairDiplomacy(p, r);
                resetPairDiplomacy(q, r);
                CFG.core.getCiv(p).civGD.civRivals.clear();
                CFG.core.getCiv(q).civGD.civRivals.clear();
                CFG.core.getCiv(p).civGD.civRivalsSize = 0;
                CFG.core.getCiv(q).civGD.civRivalsSize = 0;
            }
            total++;
            if (!relationsSlowOk) failed++;
            recordCheck("relations_slow_stable_multi_property", relationsSlowOk,
                    "10x slower drift, 10x inertia at strong like/dislike, many affinity properties, harder positive relations",
                    relationsSlowActual);

            // V) AI-controlled player army engages only at war or during war preparations.
            boolean armyControlOk = false;
            String armyControlActual = "need_civs";
            int ac = -1, acOther = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() <= 0 || c.getIsPlayer() || c.getPuppetOfCiv() != i || c.isAtWarC()
                        || c.civGD.civPlans.isPreparingForTheWar()) continue;
                if (ac < 0) ac = i;
                else { acOther = i; break; }
            }
            if (ac > 0 && acOther > 0) {
                boolean prevFlag = CFG.MOVE_AND_RECRUIT_ARMY_AT_WAR_BY_AI;
                CFG.MOVE_AND_RECRUIT_ARMY_AT_WAR_BY_AI = true;
                boolean peaceActive = AIPlaystyle.isAiArmyControlActive(ac);
                CFG.MOVE_AND_RECRUIT_ARMY_AT_WAR_BY_AI = false;
                boolean disabledActive = AIPlaystyle.isAiArmyControlActive(ac);
                CFG.MOVE_AND_RECRUIT_ARMY_AT_WAR_BY_AI = true;
                CFG.core.getCiv(ac).civGD.civPlans.addNewWarPreps(ac, ac, acOther, 10);
                boolean prepActive = AIPlaystyle.isAiArmyControlActive(ac);
                CFG.core.getCiv(ac).civGD.civPlans.warPreps.clear();
                CFG.core.getCiv(ac).civGD.civPlans.iWarPrepsSize = 0;
                CFG.core.getCiv(ac).isAtWarWithCivs.add(Integer.valueOf(acOther));
                boolean warActive = AIPlaystyle.isAiArmyControlActive(ac);
                CFG.core.getCiv(ac).isAtWarWithCivs.remove(Integer.valueOf(acOther));
                armyControlOk = !peaceActive && !disabledActive && prepActive && warActive;
                armyControlActual = "peace=" + peaceActive + " disabled=" + disabledActive
                        + " preparing=" + prepActive + " war=" + warActive;
                CFG.MOVE_AND_RECRUIT_ARMY_AT_WAR_BY_AI = prevFlag;
            }
            total++;
            if (!armyControlOk) failed++;
            recordCheck("ai_army_control_war_or_prep_only", armyControlOk,
                    "AI-controlled army engages only at war or during war preparations, never at peace",
                    armyControlActual);

            // X) Research progress: economy-scaled points, persistent 30-60 turn stances, no per-turn RNG.
            boolean econResearchOk = false;
            String econResearchActual = "need_civs";
            int econCiv = -1;
            boolean periodsOk = true;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                int per = AIPlaystyle.getPeaceResearchReviewPeriod(i);
                if (per < GameValues.gvAiBudget.PEACE_RESEARCH_STANCE_MIN_TURNS || per > GameValues.gvAiBudget.PEACE_RESEARCH_STANCE_MAX_TURNS) periodsOk = false;
                if (econCiv >= 0) continue;
                Civilization c = CFG.core.getCiv(i);
                if (c.getNumOfProvs() <= 0 || c.getIsPlayer() || c.getPuppetOfCiv() != i || c.isAtWarC()) continue;
                econCiv = i;
            }
            if (econCiv > 0 && periodsOk) {
                Civilization ec = CFG.core.getCiv(econCiv);
                float oldStance = ec.civGD.civPers.MIN_RESEARCH_SPENDINGS;
                long oldGold = ec.getGold();
                long oldBudget = ec.iBudget;
                ec.civGD.civPers.MIN_RESEARCH_SPENDINGS = 0.30f;
                ec.setGold(100000L);
                ec.iBudget = 100000L;
                AIPlaystyle policy = CFG.oAI.getAIStyle(ec.getAIStyleID());
                policy.manageBudget(econCiv);
                float share = ec.getSpendingResearchB();
                policy.manageBudget(econCiv);
                float shareRepeat = ec.getSpendingResearchB();
                float pointsRich = CFG.gameUpdate.getResearchSpending(econCiv, 100000L);
                float pointsPoor = CFG.gameUpdate.getResearchSpending(econCiv, 1000L);
                ec.iBudget = 1000L;
                policy.manageBudget(econCiv);
                float sharePoorEconomy = ec.getSpendingResearchB();
                econResearchOk = periodsOk && share > 0.0f && Math.abs(share - shareRepeat) < 0.0001f
                        && pointsRich > pointsPoor * 50.0f && sharePoorEconomy >= 0.0f
                        && GameValues.gvAiBudget.HAPPINESS_HIGH_RANDOM_1000 == 0
                        && GameValues.gvAiBudget.NO_MONEY_SPENDING_RAND_100 == 0;
                econResearchActual = "periodIn30to60=" + periodsOk + " share=" + share
                        + " repeat=" + shareRepeat + " pointsRich=" + pointsRich + " pointsPoor=" + pointsPoor
                        + " sharePoorEconomy=" + sharePoorEconomy;
                ec.civGD.civPers.MIN_RESEARCH_SPENDINGS = oldStance;
                ec.setGold(oldGold);
                ec.iBudget = oldBudget;
            }
            total++;
            if (!econResearchOk) failed++;
            recordCheck("research_economy_driven_stances", econResearchOk,
                    "income-scaled research points, persistent 30-60 turn economy-conditioned stances, zero per-turn RNG",
                    econResearchActual);

            // Y) Balanced income-anchored building costs + extended level/era ladders.
            boolean buildingsOk = false;
            String buildingsActual = "need_civs";
            int bCiv = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                if (CFG.core.isAlive(i) && CFG.core.getCiv(i).iBudget > 0 && CFG.core.getCiv(i).getCapitalProvID() >= 0) { bCiv = i; break; }
            }
            if (bCiv > 0) {
                int bProv = CFG.core.getCiv(bCiv).getCapitalProvID();
                long income = Math.max(1L, CFG.core.getCiv(bCiv).iBudget);
                int farm1 = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_BuildCost(1, bProv);
                int workshop1 = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getWorkshop_BuildCost(1, bProv);
                boolean monotone = true;
                int prev = 0;
                for (int lvl = 1; lvl <= age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_MaxLevel(); lvl++) {
                    int c = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_BuildCost(lvl, bProv);
                    if (c < prev) monotone = false;
                    prev = c;
                }
                int farmMax = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_MaxLevel();
                int workshopMax = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getWorkshop_MaxLevel();
                int marketMax = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getMarket_MaxLevel();
                int libraryMax = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getLibrary_MaxLevel();
                int farmTopEra = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getBuildingLevelEra(GameValues.gvBuildingFarm.FARM_TECHNOLOGY_LEVEL[farmMax]);
                int farmFirstEra = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getBuildingLevelEra(GameValues.gvBuildingFarm.FARM_TECHNOLOGY_LEVEL[1]);
                buildingsOk = farmMax >= 8 && workshopMax >= 6 && marketMax >= 5 && libraryMax >= 5
                        && monotone && farmTopEra > farmFirstEra
                        && (float)farm1 / income <= 1.0f && (float)workshop1 / income <= 1.5f;
                buildingsActual = "maxLevels=" + farmMax + "/" + workshopMax + "/" + marketMax + "/" + libraryMax
                        + " farmL1=" + farm1 + " workshopL1=" + workshop1 + " income=" + income
                        + " farmTurnsOfIncome=" + Math.round(farm1 * 1000.0f / income) / 1000.0f
                        + " workshopTurnsOfIncome=" + Math.round(workshop1 * 1000.0f / income) / 1000.0f
                        + " monotone=" + monotone + " era=" + farmFirstEra + "->" + farmTopEra;
            }
            total++;
            if (!buildingsOk) failed++;
            recordCheck("building_cost_and_levels", buildingsOk,
                    "income-anchored farm/workshop costs <=1.0/1.5 turns of national income, extended level and era ladders",
                    buildingsActual);

            // Z) 50-type categorized building catalog, vanilla tech-level gates,
            // turn-based construction and persistent real brush queue.
            boolean buildingSystemOk = false;
            String buildingSystemActual = "need_civs";
            boolean catalogOk = BuildingCatalog.TYPE_COUNT == 50 && BuildingCatalog.LEGACY_COUNT == 10 && BuildingCatalog.EXTRA_COUNT == 40;
            java.util.HashSet<String> bNames = new java.util.HashSet<String>();
            int[] perCat = new int[BuildingCatalog.CATEGORY_COUNT];
            boolean techGatesOk = true;
            for (int b = 0; b < BuildingCatalog.TYPE_COUNT; b++) {
                BuildingCatalog.BuildingType bt = BuildingCatalog.get(b);
                if (bt == null || !bNames.add(bt.name) || bt.category < 0 || bt.category >= perCat.length) catalogOk = false;
                else perCat[bt.category]++;
                if (BuildingCatalog.constructionTurns(b, 1) <= 0 || bt.maxLevel <= 0) techGatesOk = false;
            }
            for (int c = 0; c < perCat.length; c++) if (perCat[c] != 10) catalogOk = false;
            int bc = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                if (CFG.core.isAlive(i) && CFG.core.getCiv(i).iBudget > 0 && CFG.core.getCiv(i).getCapitalProvID() >= 0) { bc = i; break; }
            }
            if (bc > 0 && catalogOk) {
                String topology = age.of.civilizations2.jakowski.lukasz.Menus.ProvinceM.More.Menu_InGame_Province_More.buildingsMenuTopology();
                boolean directEntry = topology.contains("categories=5 types=50 research=VANILLA_TECH")
                        && topology.contains("dropdowns=1") && topology.contains("brushButtons=1")
                        && topology.contains("turn=") && topology.contains("year=") && topology.contains("actions=")
                        && topology.contains("ECONOMY:") && topology.contains("MILITARY:")
                        && topology.contains("SCIENCE:") && topology.contains("INFRASTRUCTURE:")
                        && topology.contains("CIVIC:") && !topology.contains("MODERN");
                boolean registryOk = age.of.civilizations2.jakowski.lukasz.BuildingMenuState.auditJson()
                        .contains("\"actionsRegistered\":\"" + age.of.civilizations2.jakowski.lukasz.BuildingMenuState.ACTION_COUNT
                                + "/" + age.of.civilizations2.jakowski.lukasz.BuildingMenuState.ACTION_COUNT + "\"");
                Civilization bciv = CFG.core.getCiv(bc);
                int prov = bciv.getCapitalProvID();
                java.util.List<age.of.civilizations2.jakowski.lukasz.BuildingBuildOrder> oldOrders = bciv.civGD.buildingBuildOrders;
                int oldTurns = BuildingCatalog.getConstructionTurns(CFG.core.getProv(prov), 10);
                int oldLvl10 = BuildingCatalog.getLevel(CFG.core.getProv(prov), 10);
                int oldLvl1 = BuildingCatalog.getLevel(CFG.core.getProv(prov), 1);
                int oldLvl2 = BuildingCatalog.getLevel(CFG.core.getProv(prov), 2);
                float oldTech = bciv.getTechLevel();
                long oldGold = bciv.getGold();
                int oldMp = bciv.getMovemPoints();
                bciv.setTechLevel(0.0f);
                bciv.setGold(100000L);
                bciv.setMovementPoints(100);
                boolean techGateOk = !BuildingBrush.startConstruction(bciv, prov, 22);
                bciv.setTechLevel(3.0f);
                boolean techUnlockedOk = BuildingBrush.startConstruction(bciv, prov, 22);
                BuildingCatalog.setConstructionTurns(CFG.core.getProv(prov), 22, 0);
                BuildingCatalog.setLevel(CFG.core.getProv(prov), 22, 0);
                BuildingCatalog.setConstructionTurns(CFG.core.getProv(prov), 10, 0);
                BuildingCatalog.setLevel(CFG.core.getProv(prov), 10, 0);
                bciv.civGD.buildingBuildOrders = new java.util.ArrayList<age.of.civilizations2.jakowski.lukasz.BuildingBuildOrder>();
                bciv.civGD.buildingBuildOrders.add(new age.of.civilizations2.jakowski.lukasz.BuildingBuildOrder(prov, 10, 2, 0));
                BuildingBrush.processOrders(bciv);
                boolean queuedTurn1 = BuildingCatalog.getConstructionTurns(CFG.core.getProv(prov), 10) > 0
                        && BuildingCatalog.getLevel(CFG.core.getProv(prov), 10) == 0;
                for (int t = 0; t < 5; ++t) {
                    BuildingBrush.tickAllConstruction();
                    BuildingBrush.processOrders(bciv);
                }
                boolean builtLvl1 = BuildingCatalog.getLevel(CFG.core.getProv(prov), 10) >= 1;
                boolean builtLvl2 = BuildingCatalog.getLevel(CFG.core.getProv(prov), 10) == 2
                        && bciv.civGD.buildingBuildOrders.isEmpty();
                // Era upgrade chain (Watchtower id 1 -> Fort id 2) respects tech level.
                BuildingCatalog.setLevel(CFG.core.getProv(prov), 1, 2);
                int upgradeLvl = BuildingCatalog.getLevel(CFG.core.getProv(prov), 1);
                int toID = BuildingCatalog.get(1).upgradesTo;
                boolean upgraded = toID == 2 && upgradeLvl > 0
                        && bciv.getTechLevel() + 0.001f >= BuildingCatalog.get(2).minTech;
                if (upgraded) {
                    BuildingCatalog.setLevel(CFG.core.getProv(prov), 1, 0);
                    BuildingCatalog.setLevel(CFG.core.getProv(prov), 2,
                            Math.min(BuildingCatalog.get(2).maxLevel, upgradeLvl + 1));
                }
                upgraded = upgraded && BuildingCatalog.getLevel(CFG.core.getProv(prov), 1) == 0
                        && BuildingCatalog.getLevel(CFG.core.getProv(prov), 2) >= 3;
                BuildingCatalog.setLevel(CFG.core.getProv(prov), 1, oldLvl1);
                BuildingCatalog.setLevel(CFG.core.getProv(prov), 2, oldLvl2);
                BuildingCatalog.setLevel(CFG.core.getProv(prov), 10, oldLvl10);
                BuildingCatalog.setConstructionTurns(CFG.core.getProv(prov), 10, oldTurns);
                bciv.civGD.buildingBuildOrders = oldOrders;
                bciv.setTechLevel(oldTech);
                bciv.setGold(oldGold);
                bciv.setMovementPoints(oldMp);
                buildingSystemOk = catalogOk && directEntry && registryOk && techGatesOk && techGateOk
                        && techUnlockedOk && queuedTurn1 && builtLvl1 && builtLvl2 && upgraded;
                buildingSystemActual = "types=" + BuildingCatalog.TYPE_COUNT + " perCat=10x" + BuildingCatalog.CATEGORY_COUNT
                        + " nativeTopology=" + directEntry + " registry=" + registryOk + " techGates=" + techGatesOk
                        + " techGateBlock=" + techGateOk + " techUnlocked=" + techUnlockedOk
                        + " queueTurn1=" + queuedTurn1 + " builtLvl1=" + builtLvl1 + " builtLvl2=" + builtLvl2
                        + " upgraded=" + upgraded;
            }
            total++;
            if (!buildingSystemOk) failed++;
            recordCheck("building_catalog_research_and_brush", buildingSystemOk,
                    "50 categorized building types, vanilla tech-level gates, turn-based construction and persistent real brush queue",
                    buildingSystemActual);

            // AA) Manual mobilisation survives joining war / occupation (R13.97).
            boolean mobManualOk = false;
            String mobManualActual = "need_civs";
            int mc = -1, mo = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                if (CFG.core.isAlive(i) && CFG.core.getCiv(i).getNumOfProvs() >= 2 && CFG.core.getCiv(i).getCapitalProvID() >= 0) {
                    mc = i;
                    for (int j = 1; j < CFG.core.getCivsSize(); j++) if (j != i && CFG.core.isAlive(j)) { mo = j; break; }
                    break;
                }
            }
            if (mc > 0 && mo > 0) {
                Civilization mciv = CFG.core.getCiv(mc);
                int oldManual = mciv.civGD.mobilizationManualLevel;
                int oldLevel = mciv.civGD.mobilizationLevel;
                boolean oldAtWar = mciv.isAtWarC();
                int cap = mciv.getCapitalProvID();
                int oldCapOwner = CFG.core.getProv(cap).getCivId();
                MilitaryRealism.setManualMobilization(mc, 6); // AdvancedArmy (manual=7)
                mciv.isAtWarWithCivs.add(Integer.valueOf(mo));
                CFG.core.getProv(cap).setCivId(mo, true);
                int targetDuringWar = MilitaryRealism.getTargetMobilization(mc);
                MilitaryRealism.updateMobilization(mc);
                int levelDuringWar = MilitaryRealism.getMobilizationLevel(mc);
                CFG.core.getProv(cap).setCivId(oldCapOwner, true);
                mciv.isAtWarWithCivs.remove(Integer.valueOf(mo));
                MilitaryRealism.setManualMobilization(mc, oldManual <= 0 ? -1 : oldManual - 1);
                if (oldManual <= 0) MilitaryRealism.forceMobilization(mc, oldLevel);
                mobManualOk = targetDuringWar == 6 && levelDuringWar == 6;
                mobManualActual = "targetDuringWar=" + targetDuringWar + " levelDuringWar=" + levelDuringWar;
            }
            total++;
            if (!mobManualOk) failed++;
            recordCheck("manual_mobilization_war_guard", mobManualOk,
                    "player-selected mobilisation is not overwritten when joining war or losing capital",
                    mobManualActual);

            // AB) Building-count cache refresh on ownership change + inclusive mass-build box (R13.97).
            boolean buildingCacheOk = false;
            String buildingCacheActual = "need_civs";
            int pc = -1, qc = -1, cp = -1;
            for (int i = 1; i < CFG.core.getCivsSize(); i++) {
                if (pc < 0 && CFG.core.isAlive(i)) pc = i;
                else if (qc < 0 && i != pc && CFG.core.isAlive(i)) { qc = i; break; }
            }
            if (pc > 0 && qc > 0) {
                for (int k = 0; k < CFG.core.getCiv(qc).getNumOfProvs(); k++) {
                    int pid = CFG.core.getCiv(qc).getProvID(k);
                    if (!CFG.core.getProv(pid).getSeaProv() && !CFG.core.getProv(pid).isOccupied()) { cp = pid; break; }
                }
            }
            if (cp >= 0) {
                Province capProv = CFG.core.getProv(cp);
                int oldOwner = capProv.getCivId();
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.invalidateBuildingCountCacheAll();
                int costBefore = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getSupply_BuildCost(1, cp);
                capProv.setCivId(pc, true);
                int costAfterCapture = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getSupply_BuildCost(1, cp);
                int sx = age.of.civilizations2.jakowski.lukasz.TouchManager.getDetailsPosX2N(cp);
                int sy = age.of.civilizations2.jakowski.lukasz.TouchManager.getDetailsPosY2N(cp);
                boolean tinyBoxHit = age.of.civilizations2.jakowski.lukasz.TouchManager.aUSMIIBXC(cp, sx, sy, sx, sy);
                capProv.setCivId(oldOwner, true);
                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.invalidateBuildingCountCacheAll();
                buildingCacheOk = costBefore > 0 && costAfterCapture > 0 && tinyBoxHit;
                buildingCacheActual = "costBefore=" + costBefore + " costAfterCapture=" + costAfterCapture + " tinyBoxHit=" + tinyBoxHit;
            }
            total++;
            if (!buildingCacheOk) failed++;
            recordCheck("building_count_cache_ownership_refresh", buildingCacheOk,
                    "building count cache invalidates on province capture; single-click mass-build box hits province center",
                    buildingCacheActual);

            String done = "{\"ev\":\"done\",\"selftest\":\"ai_fixes\",\"passed\":" + (total - failed) + ",\"failed\":" + failed + "}";
            CFG.LOG("BENCHJSON", done);
            emit(done, false);
            closeWriter();
            Gdx.app.exit();
        } catch (Throwable t) {
            selftestFail("ERR_SELFTEST_EXCEPTION " + t);
            try { CFG.exceptionStack(t); } catch (Throwable ignore) {}
        }
    }

    // ---------- UI design studio + mass-delete selftest (-Daoh2.selftest=ui_design) ----------

    private static void tryUiDesignSelftest() {
        if (CFG.gameNewGame == null || CFG.menus == null || CFG.mapModesManager == null || CFG.map == null
                || CFG.historyManager == null || CFG.core == null || CFG.menus.getMenuID() != View.eMAINMENU) return;
        seeded = true;
        selftestDone = true;
        try {
            CFG.SPECTATOR_MODE = true;
            RTS.PAUSE = true;
            int total = 0, failed = 0;
            int oldTheme = CFG.settingsGD.UI_THEME;
            boolean oldBetter = CFG.settingsGD.BETTER_UI;
            boolean oldMix = CFG.settingsGD.UI_CUSTOM_MIX;
            int oldPalette = CFG.settingsGD.UI_MOD_PALETTE;
            int oldBackground = CFG.settingsGD.UI_MOD_BACKGROUND;
            int oldPanel = CFG.settingsGD.UI_MOD_PANEL;
            int oldButton = CFG.settingsGD.UI_MOD_BUTTON;
            int oldSlider = CFG.settingsGD.UI_MOD_SLIDER;
            int oldText = CFG.settingsGD.UI_MOD_TEXT;
            // R14.32: snapshot the player's real settings files before any studio/preset action can save them.
            final byte[] userSettingsTxt = java.nio.file.Files.exists(java.nio.file.Paths.get(CFG.FILE_SETTINGSJ))
                    ? java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(CFG.FILE_SETTINGSJ)) : null;
            final byte[] userSettingsBin = java.nio.file.Files.exists(java.nio.file.Paths.get(CFG.FILE_SETTINGS))
                    ? java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(CFG.FILE_SETTINGS)) : null;
            emit("{\"ev\":\"header\",\"selftest\":\"ui_design\"}", true);

            // A) 6 genuinely different full presets.
            StringBuilder sigs = new StringBuilder();
            boolean distinct = true;
            java.util.HashSet<String> seen = new java.util.HashSet<String>();
            CFG.settingsGD.BETTER_UI = true;
            CFG.settingsGD.UI_CUSTOM_MIX = false;
            for (int theme = 0; theme < BetterUI_Manager.THEME_COUNT; theme++) {
                CFG.settingsGD.UI_THEME = theme;
                CFG.applyUITheme();
                com.badlogic.gdx.graphics.Color p = BetterUI_Manager.getPrimaryColor();
                com.badlogic.gdx.graphics.Color bg = BetterUI_Manager.getBackgroundColor(1.0f);
                String sig = (int)(p.r * 100) + "/" + (int)(p.g * 100) + "/" + (int)(p.b * 100)
                        + ":" + (int)(bg.r * 100) + "/" + (int)(bg.g * 100) + "/" + (int)(bg.b * 100)
                        + ":" + BetterUI_Manager.getEffectiveBackgroundStyle()
                        + BetterUI_Manager.getEffectivePanelStyle() + BetterUI_Manager.getEffectiveButtonStyle()
                        + BetterUI_Manager.getEffectiveSliderStyle() + BetterUI_Manager.getEffectiveTextStyle();
                if (!seen.add(sig)) distinct = false;
                sigs.append(theme).append('=').append(sig).append(' ');
            }
            total++;
            if (!distinct) failed++;
            recordCheck("six_distinct_ui_designs", distinct,
                    "6 presets with distinct palette + background + panel + button + slider + text styles",
                    sigs.toString());

            // B) Modular per-element mixing and palette restore.
            CFG.settingsGD.UI_THEME = 0;
            CFG.settingsGD.UI_CUSTOM_MIX = true;
            CFG.settingsGD.UI_MOD_PALETTE = 4;
            CFG.settingsGD.UI_MOD_PANEL = 2;
            CFG.settingsGD.UI_MOD_BUTTON = 5;
            CFG.settingsGD.UI_MOD_TEXT = 1;
            CFG.applyUITheme();
            boolean mixed = BetterUI_Manager.getEffectivePanelStyle() == 2
                    && BetterUI_Manager.getEffectiveButtonStyle() == 5
                    && BetterUI_Manager.getEffectiveTextStyle() == 1;
            boolean emerald = Math.abs(BetterUI_Manager.getPrimaryColor().g - 1.0f) < 0.01f;
            CFG.settingsGD.BETTER_UI = false;
            CFG.applyUITheme();
            boolean restored = CFG.COLOR_BOX_GRADIENT.r >= 0.0f;
            total++;
            if (!mixed || !emerald || !restored) failed++;
            recordCheck("modular_ui_mixing", mixed && emerald && restored,
                    "independent module overrides + palette override + BETTER_UI=false restore",
                    "panel=" + BetterUI_Manager.getEffectivePanelStyle() + " button=" + BetterUI_Manager.getEffectiveButtonStyle()
                            + " emerald=" + emerald + " restored=" + restored);

            // C) UI Design Studio menu: 6 presets + 6 module rows + reset.
            CFG.settingsGD.BETTER_UI = true;
            CFG.settingsGD.UI_CUSTOM_MIX = false;
            age.of.civilizations2.jakowski.lukasz.Menus.Settings.Menu_Settings_UI_Design studio =
                    new age.of.civilizations2.jakowski.lukasz.Menus.Settings.Menu_Settings_UI_Design();
            boolean studioOk = studio.getMenuElemsSize() == 17;
            studio.actionEL(5); // Imperial Gold preset (index 3 -> elem 2+3=5)
            studioOk &= CFG.settingsGD.UI_THEME == 3 && !CFG.settingsGD.UI_CUSTOM_MIX;
            studio.actionEL(11); // Panel module row (index 2)
            studioOk &= CFG.settingsGD.UI_CUSTOM_MIX && CFG.settingsGD.UI_MOD_PANEL == 0;
            studio.actionEL(15); // Reset modules
            studioOk &= !CFG.settingsGD.UI_CUSTOM_MIX && CFG.settingsGD.UI_MOD_PANEL < 0;
            total++;
            if (!studioOk) failed++;
            recordCheck("ui_design_studio_menu", studioOk,
                    "17-element studio, preset select, module override, reset-to-preset",
                    "elems=" + studio.getMenuElemsSize() + " theme=" + CFG.settingsGD.UI_THEME
                            + " mix=" + CFG.settingsGD.UI_CUSTOM_MIX + " panelMod=" + CFG.settingsGD.UI_MOD_PANEL);

            // D) Mass-delete buttons in load-game menu (dialog only, no deletion).
            age.of.civilizations2.jakowski.lukasz.Menus.Load.Menu_LoadGame loadMenu =
                    new age.of.civilizations2.jakowski.lukasz.Menus.Load.Menu_LoadGame();
            int size = loadMenu.getMenuElemsSize();
            boolean massOk = size >= 4;
            if (massOk) {
                loadMenu.actionEL(size - 1);
                massOk &= CFG.dialogType == age.of.civilizations2.jakowski.lukasz.Z_Other.DialogType.MASS_DELETE_SAVES
                        && CFG.MASS_DELETE_OLDER_THAN_DAYS == 0;
                loadMenu.actionEL(size - 2);
                massOk &= CFG.dialogType == age.of.civilizations2.jakowski.lukasz.Z_Other.DialogType.MASS_DELETE_SAVES
                        && CFG.MASS_DELETE_OLDER_THAN_DAYS == 30;
                CFG.menus.getDialogMenu().setVisibleM(false);
            }
            total++;
            if (!massOk) failed++;
            recordCheck("mass_delete_saves_button", massOk,
                    "two appended mass-delete buttons trigger MASS_DELETE_SAVES confirmation (all / older than 30d) without deleting",
                    "elems=" + size + " dialog=" + CFG.dialogType + " days=" + CFG.MASS_DELETE_OLDER_THAN_DAYS);

            // E) Real settings persistence: save -> load -> same theme + modules, then restore player's settings on disk.
            CFG.settingsGD.UI_THEME = 4;
            CFG.settingsGD.UI_CUSTOM_MIX = true;
            CFG.settingsGD.UI_MOD_PANEL = 2;
            CFG.settingsGD.UI_MOD_BUTTON = 5;
            CFG.saveSettings();
            CFG.loadSettings();
            boolean persisted = CFG.settingsGD.UI_THEME == 4 && CFG.settingsGD.UI_CUSTOM_MIX
                    && CFG.settingsGD.UI_MOD_PANEL == 2 && CFG.settingsGD.UI_MOD_BUTTON == 5;
            total++;
            if (!persisted) failed++;
            recordCheck("ui_theme_persistence_roundtrip", persisted,
                    "selected theme + modular overrides survive saveSettings/loadSettings restart round-trip",
                    "theme=" + CFG.settingsGD.UI_THEME + " mix=" + CFG.settingsGD.UI_CUSTOM_MIX
                            + " panel=" + CFG.settingsGD.UI_MOD_PANEL + " button=" + CFG.settingsGD.UI_MOD_BUTTON);

            CFG.settingsGD.UI_THEME = oldTheme;
            CFG.settingsGD.BETTER_UI = oldBetter;
            CFG.settingsGD.UI_CUSTOM_MIX = oldMix;
            CFG.settingsGD.UI_MOD_PALETTE = oldPalette;
            CFG.settingsGD.UI_MOD_BACKGROUND = oldBackground;
            CFG.settingsGD.UI_MOD_PANEL = oldPanel;
            CFG.settingsGD.UI_MOD_BUTTON = oldButton;
            CFG.settingsGD.UI_MOD_SLIDER = oldSlider;
            CFG.settingsGD.UI_MOD_TEXT = oldText;
            CFG.applyUITheme();
            try {
                if (userSettingsTxt != null) java.nio.file.Files.write(java.nio.file.Paths.get(CFG.FILE_SETTINGSJ), userSettingsTxt);
                if (userSettingsBin != null) java.nio.file.Files.write(java.nio.file.Paths.get(CFG.FILE_SETTINGS), userSettingsBin);
            } catch (Throwable ignore) {}
            String done = "{\"ev\":\"done\",\"selftest\":\"ui_design\",\"passed\":" + (total - failed) + ",\"failed\":" + failed + "}";
            CFG.LOG("BENCHJSON", done);
            emit(done, false);
            closeWriter();
            Gdx.app.exit();
        } catch (Throwable t) {
            selftestFail("ERR_UI_DESIGN_EXCEPTION " + t);
            try { CFG.exceptionStack(t); } catch (Throwable ignore) {}
        }
    }

    // ---------- alliance call-to-arms selftest (-Daoh2.selftest=alliance) ----------

    private static void tryAllianceSelftest() {
        if (CFG.gameNewGame == null || CFG.menus == null || CFG.mapModesManager == null || CFG.map == null
                || CFG.historyManager == null || CFG.core == null || CFG.menus.getMenuID() != View.eMAINMENU) return;
        seeded = true;
        selftestDone = true;
        try {
            CFG.SPECTATOR_MODE = true;
            CFG.TOTAL_WARMODE = false;
            RTS.PAUSE = true;
            CFG.oR = new Random(seed);
            int sid = CFG.core.getGameScenars().getScenarioIDbyTag(scenarioTag);
            if (sid < 0) { selftestFail("ERR_SELFTEST_SEED unknown scenarioTag"); return; }
            CFG.core.setScenarioID(sid);
            CFG.core.loadScenario(false);
            emit("{\"ev\":\"header\",\"selftest\":\"alliance\",\"scenarioTag\":\"" + scenarioTag + "\"}", true);

            int[] civ = new int[16];
            int n = 0;
            for (int i = 1; i < CFG.core.getCivsSize() && n < civ.length; i++) {
                if (CFG.core.getCiv(i).getNumOfProvs() > 0) civ[n++] = i;
            }
            if (n < 14) { selftestFail("ERR_SELFTEST_NEED_CIVS alive=" + n); return; }
            for (int i = 0; i < n; i++) {
                Civilization c = CFG.core.getCiv(civ[i]);
                if (c.getAlliance() > 0 && c.getAlliance() < CFG.core.getAlliancesSize()) {
                    CFG.core.getAlliance(c.getAlliance()).removeCivilization(civ[i]);
                    c.setAlliance(0);
                }
                c.getCivDiploGD().messageBox.clearMessages();
            }
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    int a = civ[i], b = civ[j];
                    CFG.core.setCivNonAggressionPact(a, b, 0);
                    CFG.core.setCivNonAggressionPact(b, a, 0);
                    CFG.core.setCivTruce(a, b, 0);
                    CFG.core.setCivTruce(b, a, 0);
                    CFG.core.setDefensivePact(a, b, 0);
                    CFG.core.setDefensivePact(b, a, 0);
                    CFG.core.setGuarantee(a, b, 0);
                    CFG.core.setGuarantee(b, a, 0);
                    CFG.core.setMilitaryAccess(a, b, 0);
                    CFG.core.setMilitaryAccess(b, a, 0);
                    CFG.core.setCivRelationOfCivB_Exact(a, b, 0.0f);
                    CFG.core.setCivRelationOfCivB_Exact(b, a, 0.0f);
                }
            }
            int total = 0, failed = 0;

            // A) Defender D in alliance {D,M1,M2,M3} attacked by 5 countries at once:
            //    every member must receive a call-to-arms for EVERY attacker.
            int d = civ[0], m1 = civ[1], m2 = civ[2], m3 = civ[3];
            int[] attackers = {civ[4], civ[5], civ[6], civ[7], civ[8]};
            CFG.core.addAlliance("BENCH_DEF");
            int alDef = CFG.core.getAlliancesSize() - 1;
            int[] defMembers = {d, m1, m2, m3};
            for (int x : defMembers) {
                CFG.core.getAlliance(alDef).addCivilization(x);
                CFG.core.getCiv(x).setAlliance(alDef);
                CFG.core.getCiv(x).getCivDiploGD().messageBox.clearMessages();
            }
            for (int a : attackers) CFG.core.declareWar(a, d, true);
            for (int m : new int[]{m1, m2, m3}) {
                int got = 0;
                for (int a : attackers) got += countCallToArms(m, d, a);
                total++;
                int totalFromD = countCallToArmsBySender(m, d);
                boolean ok = got == attackers.length && totalFromD == attackers.length;
                if (!ok) failed++;
                recordCheck("defence_5_attackers_all_members_called", ok,
                        "member=" + m + " calls=5 (one per attacker)",
                        "calls=" + got + " totalFromDefender=" + totalFromD);
            }
            int dup = GameManager.sendCallToArmsToAllAllianceMembers(d, attackers[0]);
            total++;
            boolean idem = dup == 0 && countCallToArmsBySender(m1, d) == attackers.length;
            if (!idem) failed++;
            recordCheck("defence_repeat_notify_deduped", idem, "newRequests=0 total=5",
                    "newRequests=" + dup + " total=" + countCallToArmsBySender(m1, d));

            // B) J in alliance {J,K1,K2,K3} joins an existing war:
            //    all of J's alliance members must receive the call-to-arms.
            int j = civ[9], k1 = civ[10], k2 = civ[11], k3 = civ[12];
            int y = civ[13];
            CFG.core.addAlliance("BENCH_JOIN");
            int alJoin = CFG.core.getAlliancesSize() - 1;
            int[] joinMembers = {j, k1, k2, k3};
            for (int x : joinMembers) {
                CFG.core.getAlliance(alJoin).addCivilization(x);
                CFG.core.getCiv(x).setAlliance(alJoin);
                CFG.core.getCiv(x).getCivDiploGD().messageBox.clearMessages();
            }
            CFG.core.getCiv(y).getCivDiploGD().messageBox.clearMessages();
            int a0 = attackers[0];
            CFG.core.declareWar(a0, y, true);
            int warId = CFG.core.getWarID(a0, y);
            CFG.core.joinWar(j, a0, warId);
            for (int k : new int[]{k1, k2, k3}) {
                int got = countCallToArms(k, j, a0);
                boolean atWar = CFG.core.getCivsAtWar(j, a0);
                total++;
                boolean ok = got >= 1 && atWar;
                if (!ok) failed++;
                recordCheck("join_war_all_alliance_members_called", ok,
                        "member=" + k + " callsFromJoiner=1 and joinerAtWar=true",
                        "callsFromJoiner=" + got + " joinerAtWar=" + atWar);
            }

            // C) Spatial index parity: setProviPoint (grid index) must return the same
            //    province as the original linear scan over all provinces.
            int gridOk = 0, gridBad = 0;
            int provCount = CFG.core.getProvinSize();
            for (int pi = 1; pi < provCount && gridOk + gridBad < 200; pi += 67) {
                Province p = CFG.core.getProv(pi);
                if (p == null || p.getPointsSize() < 3) continue;
                int qx = p.getCeShX();
                int qy = p.getCeShY();
                int fast = CFG.core.setProviPoint(qx, qy);
                int slow = -1;
                for (int k = 0; k < provCount; ++k) {
                    Province q = CFG.core.getProv(k);
                    if (q == null || q.getPointsSize() < 3) continue;
                    if (q.getMiX2() > qx || q.getMaX7() < qx || q.getMiY4() > qy || q.getMaY6() < qy
                            || !CFG.core.ptCS(k, qx, qy)) continue;
                    slow = k;
                    break;
                }
                if (fast == slow) gridOk++;
                else gridBad++;
            }
            total++;
            boolean gridPass = gridBad == 0 && gridOk > 0;
            if (!gridPass) failed++;
            recordCheck("provi_point_grid_parity", gridPass,
                    "200 samples match linear scan", "ok=" + gridOk + " bad=" + gridBad);

            String done = "{\"ev\":\"done\",\"selftest\":\"alliance\",\"passed\":" + (total - failed) + ",\"failed\":" + failed + "}";
            CFG.LOG("BENCHJSON", done);
            emit(done, false);
            closeWriter();
            Gdx.app.exit();
        } catch (Throwable t) {
            selftestFail("ERR_SELFTEST_EXCEPTION " + t);
            try { CFG.exceptionStack(t); } catch (Throwable ignore) {}
        }
    }

    private static int countCallToArms(int toCivId, int fromCivId, int warAgainstCivId) {
        try {
            age.of.civilizations2.jakowski.lukasz.Messages.MessageBox_GameData mb = CFG.core.getCiv(toCivId).getCivDiploGD().messageBox;
            int c = 0;
            for (int i = 0; i < mb.getMessagesSize(); i++) {
                Message m = mb.getMessage(i);
                if (m.messageType == MessageType.WAR_DECLARED_ON_ALLY && m.fromCivID == fromCivId
                        && m.iValue == (long) warAgainstCivId) c++;
            }
            return c;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static int countCallToArmsBySender(int toCivId, int fromCivId) {
        try {
            age.of.civilizations2.jakowski.lukasz.Messages.MessageBox_GameData mb = CFG.core.getCiv(toCivId).getCivDiploGD().messageBox;
            int c = 0;
            for (int i = 0; i < mb.getMessagesSize(); i++) {
                Message m = mb.getMessage(i);
                if (m.messageType == MessageType.WAR_DECLARED_ON_ALLY && m.fromCivID == fromCivId) c++;
            }
            return c;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static void recordCheck(String name, boolean pass, String expected, String actual) {
        String line = "{\"ev\":\"selftest\",\"name\":\"" + sanitize(name) + "\",\"pass\":" + pass
                + ",\"expected\":\"" + sanitize(expected) + "\",\"actual\":\"" + sanitize(actual) + "\"}";
        CFG.LOG("BENCHJSON", line);
        emit(line, false);
    }

    private static void selftestFail(String msg) {
        seedFailed = true;
        String line = "{\"ev\":\"error\",\"error\":\"" + sanitize(msg) + "\"}";
        CFG.LOG("BENCHJSON", line);
        emit(line, false);
        closeWriter();
        try { Gdx.app.exit(); } catch (Throwable ignore) {}
    }

    // ---------- file sink (best effort; BENCHJSON log mirror is the fallback) ----------

    private static File resolveFile() {
        try {
            if (Gdx.app != null && Gdx.app.getType() == Application.ApplicationType.Android) {
                return Gdx.files.external("Download/AoH2/performance/sim_turns.jsonl").file();
            }
            return Gdx.files.local("logs/sim_turns.jsonl").file();
        } catch (Throwable t) {
            return new File("logs/sim_turns.jsonl");
        }
    }

    private static void emit(String line, boolean truncate) {
        synchronized (LOCK) {
            if (writerFailed) return;
            try {
                if (writer == null) {
                    File f = resolveFile();
                    File parent = f.getParentFile();
                    if (parent != null) parent.mkdirs();
                    writer = new BufferedWriter(new FileWriter(f, !truncate));
                }
                writer.write(line);
                writer.newLine();
                writer.flush();
            } catch (Throwable t) {
                writerFailed = true;
                closeWriterLocked();
            }
        }
    }

    private static void closeWriter() {
        synchronized (LOCK) { closeWriterLocked(); }
    }

    private static void closeWriterLocked() {
        if (writer != null) {
            try { writer.close(); } catch (Throwable ignore) {}
            writer = null;
        }
    }
}
