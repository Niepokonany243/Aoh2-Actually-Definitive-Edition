package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.Menus.Info.Menu_InGame_ProvInfo;
import age.of.civilizations2.jakowski.lukasz.Menus.NewGame.Menu_CreateNewGame;
import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.util.LinkedHashMap;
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
    private static int moveGroups; // turnMoves_MoveCurrentArmy() entries this turn
    private static final Map<String, Long> phases = new LinkedHashMap<String, Long>();

    private TurnBench() {}

    private static boolean parseEnabled() {
        try {
            String v = System.getProperty("aoh2.bench.enabled");
            return v != null && !"0".equals(v.trim()) && !"false".equalsIgnoreCase(v.trim());
        } catch (Throwable t) {
            return false;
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
            if (!seeded) {
                if (!seedFailed) trySeed();
                return;
            }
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
            phases.clear();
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

    /** Accumulates one phase delta of the running turn (existing PERF marks). */
    public static void mark(String phase, long ms) {
        if (!enabled) return;
        synchronized (LOCK) {
            Long prev = phases.get(phase);
            phases.put(phase, (prev == null ? 0L : prev.longValue()) + Math.max(0L, ms));
        }
    }

    /** Called from GameAction.startNewTurn_End(), once per completed turn. */
    public static void onTurnEnd() {
        if (!enabled || finished) return;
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
                sb.append('}');
            }
            sb.append(",\"battles\":").append(safeBattles());
            synchronized (LOCK) { sb.append(",\"moveGroups\":").append(moveGroups); }
            sb.append(",\"wars\":").append(safeWars());
            sb.append(",\"civsAlive\":").append(safeAliveCivs());
            sb.append(",\"armiesMoving\":").append(safeArmiesMoving());
            sb.append(",\"heapDeltaMB\":").append((usedHeapBytes() - heapStartBytes) / (1024L * 1024L));
            sb.append('}');
            CFG.LOG("BENCHJSON", sb.toString());
            emit(sb.toString(), false);

            if (turnsCompleted >= warmupTurns + timedTurns) finish();
        } catch (Throwable t) {
            try { CFG.exceptionStack(t); } catch (Throwable ignore) {}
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

    private static String platformName() {
        try {
            return String.valueOf(Gdx.app.getType());
        } catch (Throwable t) {
            return "unknown";
        }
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
