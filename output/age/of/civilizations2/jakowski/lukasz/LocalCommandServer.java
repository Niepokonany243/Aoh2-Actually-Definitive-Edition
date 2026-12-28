package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Optional opt-in local command server for zero-touch automation (R13.92).
 *
 * Enabled only with -Daoh2.server.enabled=1. Binds 127.0.0.1 by default;
 * -Daoh2.server.lan=1 binds 0.0.0.0 for local Wi-Fi control and requires
 * -Daoh2.server.token=<secret>. Port: -Daoh2.server.port=8765.
 *
 * Line-delimited JSON in/out. All game-state mutations are posted onto the
 * libGDX render thread via Gdx.app.postRunnable; only a small whitelist of
 * commands is accepted. No screenshots or OS input injection required.
 */
public final class LocalCommandServer {
    private static final int MAX_LINE = 4096;
    private static AtomicBoolean started = new AtomicBoolean(false);
    private static volatile String token = "";

    private LocalCommandServer() {}

    /** Called from AoCGame.render() so managers exist before accepting commands. */
    public static void tick() {
        if (started.get()) return;
        if (!"1".equals(System.getProperty("aoh2.server.enabled", "0"))) {
            started.set(true);
            return;
        }
        if (CFG.core == null || CFG.menus == null || CFG.gameNewGame == null) return;
        if (!started.compareAndSet(false, true)) return;
        boolean lan = "1".equals(System.getProperty("aoh2.server.lan", "0"));
        token = System.getProperty("aoh2.server.token", "");
        if (lan && token.isEmpty()) {
            CFG.LOG("SERVER", "[LOCAL_SERVER] ERR_SERVER_TOKEN_REQUIRED LAN bind requires -Daoh2.server.token");
            return;
        }
        int parsedPort = 8765;
        try {
            parsedPort = Integer.parseInt(System.getProperty("aoh2.server.port", "8765"));
        } catch (NumberFormatException e) {
            parsedPort = 8765;
        }
        final int port = parsedPort;
        final String bind = lan ? "0.0.0.0" : "127.0.0.1";
        Thread t = new Thread(() -> serve(bind, port), "aoh2-local-command-server");
        t.setDaemon(true);
        t.start();
    }

    private static void serve(String bind, int port) {
        try (ServerSocket server = new ServerSocket()) {
            server.setReuseAddress(true);
            server.bind(new java.net.InetSocketAddress(InetAddress.getByName(bind), port));
            CFG.LOG("SERVER", "[LOCAL_SERVER] listening on " + bind + ":" + port + " tokenRequired=" + (!token.isEmpty()));
            while (!Thread.currentThread().isInterrupted()) {
                try (Socket sock = server.accept()) {
                    sock.setSoTimeout(15000);
                    serveClient(sock);
                } catch (IOException ignore) {}
            }
        } catch (IOException ex) {
            CFG.LOG("SERVER", "[LOCAL_SERVER] ERR_SERVER_BIND " + ex);
        }
    }

    private static void serveClient(Socket sock) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8));
        BufferedWriter out = new BufferedWriter(new OutputStreamWriter(sock.getOutputStream(), StandardCharsets.UTF_8));
        String line;
        while ((line = in.readLine()) != null) {
            if (line.length() > MAX_LINE) {
                out.write("{\"ok\":false,\"error\":\"ERR_SERVER_LINE_TOO_LONG\"}\n");
                out.flush();
                continue;
            }
            String response = dispatch(line.trim());
            out.write(response);
            out.write('\n');
            out.flush();
        }
    }

    private static String jsonStr(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); ++i) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') sb.append('\\').append(c);
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c < 0x20) sb.append(String.format("\\u%04x", (int)c));
            else sb.append(c);
        }
        return sb.append('"').toString();
    }

    private static String field(String json, String key) {
        String needle = "\"" + key + "\"";
        int idx = json.indexOf(needle);
        if (idx < 0) return "";
        int c = json.indexOf(':', idx + needle.length());
        if (c < 0) return "";
        int i = c + 1;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        if (i >= json.length()) return "";
        if (json.charAt(i) == '[' || json.charAt(i) == '{') {
            int end = i;
            int depth = 0;
            boolean inQuote = false;
            for (; end < json.length(); ++end) {
                char ch = json.charAt(end);
                if (ch == '\\' && inQuote) { end++; continue; }
                if (ch == '"') { inQuote = !inQuote; continue; }
                if (inQuote) continue;
                if (ch == '[' || ch == '{') depth++;
                else if (ch == ']' || ch == '}') {
                    depth--;
                    if (depth == 0) { end++; break; }
                }
            }
            return json.substring(i, end);
        }
        if (json.charAt(i) != '"') {
            int end = i;
            while (end < json.length() && json.charAt(end) != ',' && json.charAt(end) != '}' && !Character.isWhitespace(json.charAt(end))) end++;
            return json.substring(i, end);
        }
        i++;
        StringBuilder sb = new StringBuilder();
        while (i < json.length()) {
            char ch = json.charAt(i++);
            if (ch == '"') break;
            if (ch == '\\' && i < json.length()) {
                char e = json.charAt(i++);
                if (e == 'n') sb.append('\n');
                else if (e == 'r') sb.append('\r');
                else if (e == 't') sb.append('\t');
                else sb.append(e);
            } else sb.append(ch);
        }
        return sb.toString();
    }

    public static String dispatch(String request) {
        try {
            if (!request.startsWith("{") || !request.endsWith("}")) {
                return "{\"ok\":false,\"error\":\"ERR_SERVER_BAD_JSON\"}";
            }
            String reqToken = field(request, "token");
            if (!token.isEmpty() && !token.equals(reqToken)) {
                return "{\"ok\":false,\"error\":\"ERR_SERVER_UNAUTHORIZED\"}";
            }
            String cmd = field(request, "cmd");
            String arg = field(request, "arg");
            if ("ping".equals(cmd)) return "{\"ok\":true,\"pong\":true}";
            if ("status".equals(cmd)) return statusJson();
            if ("ui_theme".equals(cmd)) {
                try {
                    int v = Integer.parseInt(arg.trim());
                    if (v < 0 || v >= BetterUI_Manager.THEME_COUNT) return "{\"ok\":false,\"error\":\"ERR_SERVER_BAD_THEME\"}";
                } catch (NumberFormatException e) { return "{\"ok\":false,\"error\":\"ERR_SERVER_BAD_THEME\"}"; }
            }
            if (!("console".equals(cmd) || "batch".equals(cmd) || "menu".equals(cmd)
                    || "next_turn".equals(cmd) || "select_civ".equals(cmd)
                    || "center_prov".equals(cmd) || "ui_theme".equals(cmd)
                    || "better_ui".equals(cmd) || "ui_mix".equals(cmd)
                    || "buildings_status".equals(cmd) || "ui_click".equals(cmd)
                    || "buildings_action".equals(cmd) || "buildings_select_prov".equals(cmd)
                    || "buildings_open".equals(cmd) || "buildings_elements".equals(cmd)
                    || "buildings_setup".equals(cmd) || "buildings_pause".equals(cmd)
                    || "buildings_fast_turn".equals(cmd)
                    || "real_click".equals(cmd) || "real_click_elem".equals(cmd)
                    || "real_drag".equals(cmd)
                    || "buildings_reset".equals(cmd) || "buildings_open_budget".equals(cmd)
                    || "buildings_open_settings".equals(cmd) || "ui_debug".equals(cmd)
                    || "buildings_war_rounds".equals(cmd) || "buildings_rank_toggle".equals(cmd)
                    || "buildings_ai_build_round".equals(cmd)
                    || "buildings_ai_turn_round".equals(cmd)
                    || "buildings_war_ledger".equals(cmd)
                    || "buildings_view_top_probe".equals(cmd)
                    || "buildings_join_fixture".equals(cmd)
                    || "buildings_research_tick".equals(cmd) || "government_open".equals(cmd)
                    || "government_picker_probe".equals(cmd)
                    || "ai_government_intensity_round".equals(cmd))) {
                return "{\"ok\":false,\"error\":\"ERR_SERVER_UNKNOWN_CMD\",\"cmd\":" + jsonStr(cmd) + "}";
            }
            String[] commands;
            if ("batch".equals(cmd)) {
                int n = 0;
                String arr = field(request, "commands");
                if (arr.isEmpty()) return "{\"ok\":false,\"error\":\"ERR_SERVER_EMPTY_BATCH\"}";
                List<String> list = new ArrayList<String>();
                int i = 0;
                while (i < arr.length()) {
                    int start = arr.indexOf('"', i);
                    if (start < 0) break;
                    int end = start + 1;
                    StringBuilder sb = new StringBuilder();
                    while (end < arr.length() && arr.charAt(end) != '"') {
                        char c = arr.charAt(end++);
                        if (c == '\\' && end < arr.length()) c = arr.charAt(end++);
                        sb.append(c);
                    }
                    list.add(sb.toString());
                    i = end + 1;
                    n++;
                    if (n >= 64) break;
                }
                commands = list.toArray(new String[0]);
            } else {
                commands = new String[]{cmd + " " + arg};
            }
            final String[] cmds = commands;
            final CountDownLatch latch = new CountDownLatch(1);
            final java.util.List<String> results = new java.util.ArrayList<String>();
            Runnable r = () -> {
                try {
                    for (String c : cmds) {
                        int sp = c.indexOf(' ');
                        String verb = sp < 0 ? c : c.substring(0, sp);
                        String a = sp < 0 ? "" : c.substring(sp + 1);
                        String out = "";
                        if ("console".equals(verb)) age.of.civilizations2.jakowski.lukasz.Console.Commands.execute(a);
                        else if ("menu".equals(verb)) {
                            int idx = Integer.parseInt(a.trim());
                            if (idx < 0 || idx >= View.values().length) throw new IllegalArgumentException("bad menu");
                            CFG.menus.setMenuID(View.values()[idx]);
                        }
                        else if ("next_turn".equals(verb)) age.of.civilizations2.jakowski.lukasz.Menus.Info.Menu_InGame_ProvInfo.clickEndTurn();
                        else if ("select_civ".equals(verb)) CFG.setActiveCivInfoId(Integer.parseInt(a.trim()));
                        else if ("center_prov".equals(verb)) {
                            int pid = Integer.parseInt(a.trim());
                            if (pid >= 0 && pid < CFG.core.getProvinSize()) {
                                CFG.core.setActiveProvID(pid);
                                CFG.map.getMpC().centerToProvID(pid);
                            }
                        } else if ("ui_theme".equals(verb)) {
                            int v = Integer.parseInt(a.trim());
                            if (v < 0 || v >= BetterUI_Manager.THEME_COUNT) throw new IllegalArgumentException("bad theme");
                            CFG.settingsGD.UI_THEME = v;
                            CFG.settingsGD.UI_CUSTOM_MIX = false;
                            CFG.applyUITheme();
                        } else if ("better_ui".equals(verb)) {
                            CFG.settingsGD.BETTER_UI = "1".equals(a.trim()) || "true".equalsIgnoreCase(a.trim());
                            CFG.applyUITheme();
                        } else if ("ui_mix".equals(verb)) {
                            CFG.settingsGD.UI_CUSTOM_MIX = "1".equals(a.trim()) || "true".equalsIgnoreCase(a.trim());
                            CFG.applyUITheme();
                        } else if ("buildings_status".equals(verb)) {
                            out = buildingsStatusJson();
                        } else if ("ui_click".equals(verb)) {
                            String[] parts = a.trim().split(":");
                            if (parts.length != 2) throw new IllegalArgumentException("ERR_UI_CLICK_ARGS");
                            out = uiClick(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
                        } else if ("buildings_action".equals(verb)) {
                            String[] parts = a.trim().split(":");
                            if (parts.length != 2) throw new IllegalArgumentException("ERR_BUILDINGS_ACTION_ARGS");
                            int actionId = Integer.parseInt(parts[0]);
                            if (!age.of.civilizations2.jakowski.lukasz.BuildingMenuState.isRegistered(actionId)) {
                                throw new IllegalArgumentException("ERR_UNREGISTERED_ACTION:" + actionId);
                            }
                            int changed = age.of.civilizations2.jakowski.lukasz.BuildingMenuState.dispatch(
                                    actionId, Integer.parseInt(parts[1]));
                            out = "{\"ok\":true,\"changed\":" + changed
                                    + ",\"lastAction\":" + jsonStr(
                                            age.of.civilizations2.jakowski.lukasz.BuildingMenuState.lastAction) + "}";
                        } else if ("buildings_war_rounds".equals(verb)) {
                            out = buildingsWarRounds(Math.max(1, Integer.parseInt(a.trim())));
                        } else if ("buildings_rank_toggle".equals(verb)) {
                            out = buildingsRankToggle(Integer.parseInt(a.trim()));
                        } else if ("buildings_ai_build_round".equals(verb)) {
                            out = buildingsAiBuildRound();
                        } else if ("buildings_ai_turn_round".equals(verb)) {
                            out = buildingsAiTurnRound(Math.max(1, Integer.parseInt(a.trim())));
                        } else if ("buildings_war_ledger".equals(verb)) {
                            out = buildingsWarLedger(Math.max(1, Integer.parseInt(a.trim())));
                        } else if ("buildings_view_top_probe".equals(verb)) {
                            out = buildingsViewTopProbe();
                        } else if ("buildings_join_fixture".equals(verb)) {
                            out = buildingsJoinFixture(a.trim());
                        } else if ("buildings_select_prov".equals(verb)) {
                            boolean added = age.of.civilizations2.jakowski.lukasz.BuildingBrush.onProvinceTouched(Integer.parseInt(a.trim()));
                            out = "{\"ok\":true,\"added\":" + added
                                    + ",\"selected\":" + age.of.civilizations2.jakowski.lukasz.BuildingBrush.selectedProvinceCount() + "}";
                        } else if ("buildings_open".equals(verb)) {
                            out = buildingsOpen(a.trim());
                        } else if ("buildings_elements".equals(verb)) {
                            out = buildingsElements(a.trim());
                        } else if ("buildings_setup".equals(verb)) {
                            out = buildingsSetup(a.trim());
                        } else if ("ui_debug".equals(verb)) {
                            String[] parts = a.trim().split(":");
                            int cx = Integer.parseInt(parts[0]), cy = Integer.parseInt(parts[1]);
                            out = uiDebug(cx, cy);
                        } else if ("real_click_elem".equals(verb)) {
                            // Single-frame resolve + real projected-coordinate click.
                            String argS = a.trim();
                            int first = argS.indexOf(':');
                            int last = argS.lastIndexOf(':');
                            if (first < 0 || last <= first) throw new IllegalArgumentException("ERR_REAL_CLICK_ELEM_ARGS");
                            String menuKind = argS.substring(0, first);
                            boolean govMenu = "gov".equals(menuKind);
                            int slot = govMenu ? CFG.menus.INGAME_SEND_MESSAGE
                                    : ("brush".equals(menuKind) ? CFG.menus.INGAME_BUILDING_BRUSH : CFG.menus.INGAME_PROVINCE_MORE);
                            if (govMenu) CFG.menus.setOrderOfMenuID(slot);
                            String needle = argS.substring(first + 1, last);
                            int occurrence = Integer.parseInt(argS.substring(last + 1));
                            age.of.civilizations2.jakowski.lukasz.Menu m = CFG.menus.getActiveMenu().get(slot);
                            int before = govMenu ? GovernmentPickerUI.interactions
                                    : age.of.civilizations2.jakowski.lukasz.BuildingMenuState.commandsExecuted;
                            int found = -1;
                            for (int i = 0; i < m.getMenuElemsSize(); ++i) {
                                age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI el = m.getMenuElem(i);
                                if (!el.getVisibleE() || !el.getIsClickable() || el.getWidthE() <= 0 || el.getHeightE() <= 0) continue;
                                String txt = el.getTextE() == null ? "" : el.getTextE();
                                if ("@IDX".equals(needle)) {
                                    if (i != occurrence) continue;
                                } else if (!txt.startsWith(needle)) continue;
                                if (--occurrence < 0) { found = i; break; }
                            }
                            if (found < 0) {
                                out = "{\"ok\":false,\"error\":\"ERR_REAL_CLICK_ELEM_NOT_FOUND\",\"needle\":" + jsonStr(needle) + "}";
                            } else {
                                age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI el = m.getMenuElem(found);
                                int cx = el.getPosXE() + m.getMenuPosX() + el.getWidthE() / 2;
                                int cy = el.getPosY() + m.getMenuPosY() + el.getHeightE() / 2;
                                String diag = age.of.civilizations2.jakowski.lukasz.AoCGame.injectUIClick(cx, cy);
                                int after = govMenu ? GovernmentPickerUI.interactions
                                        : age.of.civilizations2.jakowski.lukasz.BuildingMenuState.commandsExecuted;
                                out = "{\"ok\":true,\"realClick\":true,\"elem\":" + found
                                        + ",\"x\":" + cx + ",\"y\":" + cy + ",\"dispatched\":" + (after - before)
                                        + ",\"order0\":" + CFG.menus.getActiveOrder(0) + ",\"viewID\":" + CFG.menus.getViewID()
                                        + ",\"diag\":" + jsonStr(diag)
                                        + ",\"lastAction\":" + jsonStr(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.lastAction) + "}";
                            }
                        } else if ("real_drag".equals(verb)) {
                            String[] p = a.trim().split(":");
                            if (p.length != 4) throw new IllegalArgumentException("ERR_REAL_DRAG_ARGS");
                            String diag = age.of.civilizations2.jakowski.lukasz.AoCGame.injectUIDrag(
                                    Integer.parseInt(p[0]), Integer.parseInt(p[1]),
                                    Integer.parseInt(p[2]), Integer.parseInt(p[3]));
                            out = "{\"ok\":" + !"NO_GAME".equals(diag) + ",\"realDrag\":true,\"diag\":" + jsonStr(diag) + "}";
                        } else if ("real_click".equals(verb)) {
                            String[] parts = a.trim().split(":");
                            if (parts.length != 2) throw new IllegalArgumentException("ERR_REAL_CLICK_ARGS");
                            int cx = Integer.parseInt(parts[0]);
                            int cy = Integer.parseInt(parts[1]);
                            int before = age.of.civilizations2.jakowski.lukasz.BuildingMenuState.commandsExecuted;
                            String diag = age.of.civilizations2.jakowski.lukasz.AoCGame.injectUIClick(cx, cy);
                            int after = age.of.civilizations2.jakowski.lukasz.BuildingMenuState.commandsExecuted;
                            out = "{\"ok\":" + !"NO_GAME".equals(diag) + ",\"realClick\":true,\"x\":" + cx + ",\"y\":" + cy
                                    + ",\"dispatched\":" + (after - before)
                                    + ",\"diag\":" + jsonStr(diag)
                                    + ",\"lastAction\":" + jsonStr(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.lastAction) + "}";
                        } else if ("government_open".equals(verb)) {
                            CFG.menus.rebuildInGame_ChangeGovernment();
                            age.of.civilizations2.jakowski.lukasz.Menu gm = CFG.menus.getActiveMenu().get(CFG.menus.INGAME_SEND_MESSAGE);
                            out = "{\"ok\":true,\"slot\":" + CFG.menus.INGAME_SEND_MESSAGE
                                    + ",\"visible\":" + (gm != null && gm.getVisibleM())
                                    + ",\"elements\":" + (gm == null ? 0 : gm.getMenuElemsSize())
                                    + ",\"viewID\":" + CFG.menus.getViewID()
                                    + ",\"inGameMenu\":" + CFG.menus.IN_GAME_MENU
                                    + ",\"order0\":" + CFG.menus.getActiveOrder(0)
                                    + ",\"order1\":" + CFG.menus.getActiveOrder(1)
                                    + ",\"activeMenu\":" + CFG.menus.getActiveMenuID()
                                    + ",\"gmVisible\":" + (gm != null && gm.getVisibleM()) + "}";
                        } else if ("government_picker_probe".equals(verb)) {
                            try {
                                age.of.civilizations2.jakowski.lukasz.Menu m1 = new age.of.civilizations2.jakowski.lukasz.Menus.CivN.Menu_CreateNewGame_AddCiv_ChangeGovernment(0);
                                age.of.civilizations2.jakowski.lukasz.Menu m2 = new age.of.civilizations2.jakowski.lukasz.Menus.Formable.AddCiv.Menu_InGame_AddCiv_ChangeGovernment(0);
                                out = "{\"ok\":true,\"newGameElements\":" + m1.getMenuElemsSize()
                                        + ",\"newGameWidth\":" + m1.getWidthM()
                                        + ",\"inGameAddElements\":" + m2.getMenuElemsSize()
                                        + ",\"inGameAddWidth\":" + m2.getWidthM() + "}";
                            } catch (Throwable t) {
                                out = "{\"ok\":false,\"error\":" + jsonStr("ERR_GOV_PICKER_PROBE " + t) + "}";
                            }
                        } else if ("ai_government_intensity_round".equals(verb)) {
                            out = aiGovernmentIntensityRound();
                        } else if ("buildings_research_tick".equals(verb)) {
                            int pcId = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
                            Civilization pcr = CFG.core.getCiv(pcId);
                            float before = pcr.getResearchProgressT();
                            float nextReq = (float) TechManager.getResearchNextLevel(pcId);
                            float speed = TechManager.researchSpeed(pcId);
                            float budgetRaw = CFG.gameUpdate.getResearchSpending(pcId, pcr.iBudget)
                                    * (1.0f + pcr.getModifier_Research()) * speed;
                            float gain = TechManager.applyResearchForCiv(pcId, 1);
                            float after = pcr.getResearchProgressT();
                            out = "{\"ok\":true,\"gain\":" + gain + ",\"delta\":" + (after - before)
                                    + ",\"nextReq\":" + nextReq + ",\"share\":" + pcr.getSpendingResearchB()
                                    + ",\"speed\":" + speed + ",\"budgetRaw\":" + budgetRaw
                                    + ",\"finite\":" + Float.isFinite(gain) + "}";
                        } else if ("buildings_open_settings".equals(verb)) {
                            CFG.menus.setMenuID(View.eSETTINGS);
                            out = "{\"ok\":true,\"slot\":" + (CFG.menus.SETTINGS >= 0 ? 1 : -1)
                                    + ",\"view\":" + CFG.menus.getMenuID().ordinal() + "}";
                        } else if ("buildings_open_budget".equals(verb)) {
                            CFG.menus.setVisible_InGame_Budget(true);
                            out = "{\"ok\":true,\"slot\":" + CFG.menus.INGAME_BUDGET + ",\"visible\":"
                                    + CFG.menus.getVisible_InGame_Budget() + "}";
                        } else if ("buildings_reset".equals(verb)) {
                            int pcId = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
                            Civilization pc = CFG.core.getCiv(pcId);
                            if (pc.civGD != null) {
                                pc.civGD.buildingBuildOrders.clear();
                            }
                            for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                                Province prov = CFG.core.getProv(p);
                                BuildingCatalog.setConstructionTurns(prov, p % BuildingCatalog.TYPE_COUNT, 0);
                                BuildingCatalog.setConstructionTurns(prov, 3, 0);
                                if (prov.getCivId() == pcId) BuildingCatalog.setLevel(prov, 3, 0);
                            }
                            BuildingCatalog.invalidateCache();
                            GameCalendar.currYear = 1440;
                            // R14.32: test fixtures never rewrite user settings (infinite MP stays as chosen).
                            BuildingMenuState.openDropdown = 0;
                            BuildingMenuState.showQueue = true;
                            BuildingMenuState.category = 0;
                            BuildingMenuState.building = 3;
                            BuildingBrush.endSelection();
                            BuildingBrush.clearSelection();
                            age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.resetOpportunisticStats();
                            age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.resetAiBuildingStats();
                            age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.resetAiGovernmentStats();
                            out = "{\"ok\":true,\"reset\":true,\"year\":1440}";
                        } else if ("buildings_fast_turn".equals(verb)) {
                            GameCalendar.TURNID++;
                            GameCalendar.updateDateNextTurn();
                            CFG.gameAction.buildRank_Score();
                            BuildingBrush.tickAllConstruction();
                            for (int bi = 1; bi < CFG.core.getCivsSize(); ++bi) {
                                if (CFG.core.isAlive(bi)) BuildingBrush.processOrders(CFG.core.getCiv(bi));
                            }
                            if (CFG.menus.getInGame_ProvincemMore_Visible()) {
                                CFG.menus.setVisible_InGame_ProvinceMore(true, true);
                            }
                            out = "{\"ok\":true,\"turn\":" + GameCalendar.TURNID + "}";
                        } else if ("buildings_pause".equals(verb)) {
                            RTS.PAUSE = true;
                            RTS.PAUSE_BEFORE_NEXT_TURN = true;
                            out = "{\"ok\":true,\"rtsPaused\":true}";
                        }
                        if (!out.isEmpty()) results.add(out);
                    }
                } catch (Throwable t) {
                    results.add("{\"ok\":false,\"error\":" + jsonStr("ERR_SERVER_EXEC " + t) + "}");
                } finally {
                    latch.countDown();
                }
            };
            if (Gdx.app != null) Gdx.app.postRunnable(r);
            else r.run();
            if (!latch.await(10, TimeUnit.SECONDS)) {
                return "{\"ok\":false,\"error\":\"ERR_SERVER_TIMEOUT\"}";
            }
            StringBuilder result = new StringBuilder();
            if (results.size() == 1 && cmds.length == 1) {
                result.append(results.get(0));
            } else {
                result.append("{\"ok\":true,\"executed\":").append(cmds.length).append(",\"results\":[");
                for (int i = 0; i < results.size(); ++i) {
                    if (i > 0) result.append(',');
                    result.append(results.get(i));
                }
                result.append("]}");
            }
            return result.toString();
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_SERVER_EXCEPTION " + t) + "}";
        }
    }

    /** Opens the real native Buildings menu anchored on a real player-owned province. */
    private static String buildingsOpen(String arg) {
        try {
            if (CFG.core == null || CFG.menus == null) return "{\"ok\":false,\"error\":\"ERR_UI_NO_GAME\"}";
            int playerCiv = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
            int pid = arg.isEmpty() ? -1 : Integer.parseInt(arg);
            if (pid < 0 || pid >= CFG.core.getProvinSize() || CFG.core.getProv(pid).getCivId() != playerCiv) {
                Civilization pc = CFG.core.getCiv(playerCiv);
                pid = -1;
                for (int i = 0; i < pc.getNumOfProvs(); ++i) {
                    int cand = pc.getProvID(i);
                    if (!CFG.core.getProv(cand).getSeaProv()) { pid = cand; break; }
                }
            }
            if (pid < 0) return "{\"ok\":false,\"error\":\"ERR_BUILDINGS_NO_OWNED_PROVINCE\"}";
            age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.iBuildInProvinceID = pid;
            CFG.core.setActiveProvID(pid);
            CFG.menus.setVisible_InGame_ProvinceMore(true, true);
            return "{\"ok\":true,\"province\":" + pid
                    + ",\"slot\":" + CFG.menus.INGAME_PROVINCE_MORE
                    + ",\"brushSlot\":" + CFG.menus.INGAME_BUILDING_BRUSH
                    + ",\"visible\":" + CFG.menus.getInGame_ProvincemMore_Visible() + "}";
        } catch (Throwable t) {
            StringBuilder st = new StringBuilder();
            for (StackTraceElement e : t.getStackTrace()) st.append(" | ").append(e.getClassName()).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber());
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_BUILDINGS_OPEN " + t + st.substring(0, Math.min(400, st.length()))) + "}";
        }
    }

    /** Component/scene-tree dump (id, text, bounds, clickable) for exact click targeting. */
    private static String buildingsElements(String arg) {
        try {
            if (CFG.menus == null) return "{\"ok\":false,\"error\":\"ERR_UI_NO_GAME\"}";
            int slot = "settings".equals(arg) ? (CFG.menus.SETTINGS >= 0 ? 1 : 0)
                    : ("moreall".equals(arg) ? CFG.menus.INGAME_PROVINCE_MORE
                    : ("active".equals(arg) ? CFG.menus.getActiveMenuID()
                    : ("brush".equals(arg) ? CFG.menus.INGAME_BUILDING_BRUSH
                    : ("budget".equals(arg) ? CFG.menus.INGAME_BUDGET
                    : ("gov".equals(arg) ? CFG.menus.INGAME_SEND_MESSAGE : CFG.menus.INGAME_PROVINCE_MORE)))));
            age.of.civilizations2.jakowski.lukasz.Menu m = CFG.menus.getActiveMenu().get(slot);
            StringBuilder sb = new StringBuilder("{\"ok\":true,\"slot\":").append(slot)
                    .append(",\"sectionEnd\":").append(age.of.civilizations2.jakowski.lukasz.Menus.ProvinceM.More.Menu_InGame_Province_More.BUILDINGS_SECTION_END)
                    .append(",\"menuPosX\":").append(m.getMenuPosX())
                    .append(",\"menuPosY\":").append(m.getMenuPosY())
                    .append(",\"posX\":").append(m.getPosX()).append(",\"posY\":").append(m.getPosY())
                    .append(",\"widthM\":").append(m.getWidthM()).append(",\"heightM\":").append(m.getHeightM())
                    .append(",\"count\":").append(m.getMenuElemsSize()).append(",\"elements\":[");
            for (int i = 0; i < m.getMenuElemsSize(); ++i) {
                age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI el = m.getMenuElem(i);
                if (i > 0) sb.append(',');
                sb.append("{\"i\":").append(i)
                  .append(",\"text\":").append(jsonStr(el.getTextE() == null ? "" : el.getTextE()))
                  .append(",\"x\":").append(el.getPosXE()).append(",\"y\":").append(el.getPosY())
                  .append(",\"w\":").append(el.getWidthE()).append(",\"h\":").append(el.getHeightE())
                  .append(",\"clickable\":").append(el.getIsClickable())
                  .append(",\"visible\":").append(el.getVisibleE())
                  .append(",\"inView\":").append(el.getIsInView()).append('}');
            }
            return sb.append("]}").toString();
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_BUILDINGS_ELEMENTS " + t) + "}";
        }
    }

    /** Deterministic scenario fixture setup (gold/MP/points/tech/seed), separate from UI clicks. */
    private static String buildingsSetup(String arg) {
        try {
            if (CFG.core == null) return "{\"ok\":false,\"error\":\"ERR_UI_NO_GAME\"}";
            int playerCiv = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
            Civilization pc = CFG.core.getCiv(playerCiv);
            int granted = 0;
            for (String pair : arg.split(";")) {
                if (pair.isEmpty()) continue;
                int eq = pair.indexOf('=');
                if (eq < 0) continue;
                String k = pair.substring(0, eq).trim();
                String v = pair.substring(eq + 1).trim();
                if ("gold".equals(k)) pc.setGold(Long.parseLong(v));
                else if ("mp".equals(k)) pc.setMovementPoints(Integer.parseInt(v));
                else if ("tech".equals(k)) pc.setTechLevel(Float.parseFloat(v));
                else if ("infiniteMP".equals(k)) {
                    // R14.32: in-memory only; never persist test fixture settings to disk.
                    if (CFG.settingsGD != null) {
                        CFG.settingsGD.INFINITE_MOVEMENT_POINTS_ALL_CIVS = "1".equals(v) || "true".equalsIgnoreCase(v);
                    }
                }
                else if ("clearOrders".equals(k)) pc.civGD.buildingBuildOrders.clear();
                else if ("spendingResearch".equals(k)) pc.setSpendingResearchB(Float.parseFloat(v));
                else if ("clearAllConstruction".equals(k)) {
                    for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                        Province prov = CFG.core.getProv(p);
                        if (prov != null && prov.provGD != null && prov.provGD.buildingConstructionTurns != null) {
                            java.util.Arrays.fill(prov.provGD.buildingConstructionTurns, 0);
                        }
                    }
                }
                else if ("aiBoostCoastal".equals(k)) {
                    // R14.33 test fixture: boost N AI civs that own a coastal land province (Port buildable).
                    int need = Integer.parseInt(v);
                    for (int c = 1; c < CFG.core.getCivsSize() && need > 0; ++c) {
                        Civilization ac = CFG.core.getCiv(c);
                        if (ac == null || ac.getIsPlayer() || ac.getNumOfProvs() <= 0) continue;
                        boolean coastal = false;
                        for (int p = 0; p < ac.getNumOfProvs(); ++p) {
                            Province pv = CFG.core.getProv(ac.getProvID(p));
                            if (pv != null && !pv.getSeaProv() && !pv.isOccupied() && pv.getWastelandLvl() < 0
                                    && pv.getLvlOfPort() >= 0 && pv.getNeighSeaProvincesSize() > 0) { coastal = true; break; }
                        }
                        if (!coastal) continue;
                        ac.setGold(ac.getGold() + 2000000000L);
                        ac.setMovementPoints(1000000);
                        ac.setTechLevel(3.0f);
                        need--;
                    }
                }
                else if ("aiBoostSmallCoastal".equals(k)) {
                    // R14.34 test fixture: boost N tiny coastal AI civs (<=2 provinces) so
                    // vanilla option-list coverage can be exercised quickly and deterministically.
                    int need = Integer.parseInt(v);
                    for (int c = 1; c < CFG.core.getCivsSize() && need > 0; ++c) {
                        Civilization ac = CFG.core.getCiv(c);
                        if (ac == null || ac.getIsPlayer() || ac.getNumOfProvs() <= 0 || ac.getNumOfProvs() > 2) continue;
                        boolean coastal = false;
                        for (int p = 0; p < ac.getNumOfProvs(); ++p) {
                            Province pv = CFG.core.getProv(ac.getProvID(p));
                            if (pv != null && !pv.getSeaProv() && !pv.isOccupied() && pv.getWastelandLvl() < 0
                                    && pv.getLvlOfPort() >= 0 && pv.getNeighSeaProvincesSize() > 0) { coastal = true; break; }
                        }
                        if (!coastal) continue;
                        ac.setGold(ac.getGold() + 2000000000L);
                        ac.setMovementPoints(1000000);
                        ac.setTechLevel(3.0f);
                        need--;
                    }
                }
                else if ("setGovernmentCategories".equals(k)) {
                    // id:overall:economy,research,military,civic,infrastructure
                    String[] parts = v.split(":");
                    String[] cats = parts.length > 2 ? parts[2].split(",") : new String[0];
                    int[] vals = new int[IdeologiesManager.CATEGORY_COUNT];
                    int overall = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 50;
                    for (int ci = 0; ci < vals.length; ++ci) {
                        vals[ci] = ci < cats.length ? Integer.parseInt(cats[ci].trim()) : overall;
                    }
                    if (parts.length > 0) {
                        int gid = Integer.parseInt(parts[0].trim());
                        if (gid >= 0 && gid < CFG.ideologiesMgr.getIdeologiesSize()) pc.setIdeology(gid);
                    }
                    pc.setGovernmentIntensityAndCategories(overall, vals);
                }
                else if ("setGovernment".equals(k)) {
                    String[] gi = v.split(":");
                    if (gi.length == 2) {
                        int gid = Integer.parseInt(gi[0].trim());
                        int gint = Integer.parseInt(gi[1].trim());
                        if (gid >= 0 && gid < CFG.ideologiesMgr.getIdeologiesSize()) {
                            pc.setIdeology(gid);
                            pc.setGovernmentIntensity(gint);
                        }
                    }
                }
                else if ("clearPortsOnOwned".equals(k)) {
                    for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                        Province prov = CFG.core.getProv(p);
                        if (prov.getCivId() == playerCiv && !prov.getSeaProv()) {
                            if (prov.getLvlOfPort() > 0) prov.setLvlOfPort(0);
                            BuildingCatalog.setConstructionTurns(prov, 0, 0);
                        }
                    }
                }
                else if ("grantPortProvinces".equals(k)) {
                    boolean gotCoastal = false, gotInland = false;
                    for (int p = 0; p < CFG.core.getProvinSize() && (!gotCoastal || !gotInland); ++p) {
                        Province prov = CFG.core.getProv(p);
                        if (prov.getSeaProv() || prov.getWastelandLvl() >= 0 || prov.isOccupied()) continue;
                        if (prov.getCivId() == playerCiv) {
                            boolean coastal = prov.getLvlOfPort() >= 0 && prov.getNeighSeaProvincesSize() > 0;
                            boolean inland = !coastal && prov.getLvlOfPort() < 0;
                            if (coastal) gotCoastal = true;
                            if (inland) gotInland = true;
                            continue;
                        }
                        boolean coastal = prov.getLvlOfPort() >= 0 && prov.getNeighSeaProvincesSize() > 0;
                        boolean inland = prov.getLvlOfPort() < 0 && prov.getNeighSeaProvincesSize() <= 0;
                        if (!gotCoastal && coastal) {
                            prov.setTrueOwnerOfProv(playerCiv);
                            prov.setCivId(playerCiv, false, false);
                            prov.setLvlOfPort(0);
                            BuildingCatalog.setConstructionTurns(prov, 0, 0);
                            gotCoastal = true; granted++;
                        } else if (!gotInland && inland) {
                            prov.setTrueOwnerOfProv(playerCiv);
                            prov.setCivId(playerCiv, false, false);
                            BuildingCatalog.setConstructionTurns(prov, 0, 0);
                            gotInland = true; granted++;
                        }
                    }
                }
                else if ("grantProvs".equals(k)) {
                    int need = Integer.parseInt(v);
                    for (int p = 0; p < CFG.core.getProvinSize() && need > 0; ++p) {
                        Province prov = CFG.core.getProv(p);
                        if (prov.getCivId() == playerCiv || prov.getSeaProv() || prov.getWastelandLvl() >= 0 || prov.isOccupied()) continue;
                        prov.setCivId(playerCiv, false, false);
                        need--;
                        granted++;
                    }
                } else if ("ownProv".equals(k)) {
                    int pid = Integer.parseInt(v);
                    if (pid >= 0 && pid < CFG.core.getProvinSize()) CFG.core.getProv(pid).setCivId(playerCiv, false, false);
                }
                else if ("resetBuilding".equals(k)) {
                    int bid = Integer.parseInt(v);
                    for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                        Province prov = CFG.core.getProv(p);
                        if (prov.getCivId() == playerCiv
                                || CFG.core.getCiv(prov.getCivId()).getPuppetOfCiv() == playerCiv) {
                            BuildingCatalog.setLevel(prov, bid, 0);
                            BuildingCatalog.setConstructionTurns(CFG.core.getProv(p), bid, 0);
                        }
                    }
                    BuildingCatalog.invalidateCache();
                }
                else if ("clearConstruction".equals(k)) {
                    for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                        BuildingCatalog.setConstructionTurns(CFG.core.getProv(p), Integer.parseInt(v), 0);
                    }
                } else if ("setBuildingLevel".equals(k)) {
                    // R14.31 test fixture: id:level on the player's first province.
                    String[] lv = v.split(":");
                    if (lv.length == 2 && pc.getNumOfProvs() > 0) {
                        int bid = Integer.parseInt(lv[0].trim());
                        int level = Integer.parseInt(lv[1].trim());
                        BuildingCatalog.setLevel(CFG.core.getProv(pc.getProvID(0)), bid, level);
                    }
                } else if ("aiBoost".equals(k)) {
                    // R14.31 test fixture: boost the first N alive AI civs so AI building can be exercised.
                    int need = Integer.parseInt(v);
                    for (int c = 1; c < CFG.core.getCivsSize() && need > 0; ++c) {
                        Civilization ac = CFG.core.getCiv(c);
                        if (ac == null || ac.getIsPlayer() || ac.getNumOfProvs() <= 0) continue;
                        ac.setGold(ac.getGold() + 200000L);
                        ac.setMovementPoints(500);
                        ac.setTechLevel(3.0f);
                        need--;
                    }
                } else if ("defensiveJoinChance".equals(k)) {
                    age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAiDeclareWar.OPPORTUNISTIC_DEFENSIVE_JOIN_CHANCE = Float.parseFloat(v);
                } else if ("hostileNeighbours".equals(k)) {
                    // Test fixture (R14.27): give real land-neighbour AI pairs hostile relations
                    // so the casus belli precondition exists in the smoke world.
                    int need = Integer.parseInt(v);
                    java.util.HashSet<String> seenPairs = new java.util.HashSet<String>();
                    for (int p = 0; p < CFG.core.getProvinSize() && need > 0; ++p) {
                        Province prov = CFG.core.getProv(p);
                        int a = prov.getCivId();
                        if (a <= 0 || a >= CFG.core.getCivsSize() || CFG.core.getCiv(a).getIsPlayer()
                                || CFG.core.getCiv(a).getNumOfProvs() <= 0) continue;
                        for (int k2 = 0; k2 < prov.getNeighProvincesSize() && need > 0; ++k2) {
                            int b = CFG.core.getProv(prov.getNeighProvinces(k2)).getCivId();
                            if (b <= 0 || b == a || b >= CFG.core.getCivsSize()
                                    || CFG.core.getCiv(b).getIsPlayer()
                                    || CFG.core.getCiv(b).getNumOfProvs() <= 0) continue;
                            int lo = Math.min(a, b), hi = Math.max(a, b);
                            String key = lo + ":" + hi;
                            if (!seenPairs.add(key)) continue;
                            CFG.core.setCivRelationOfCivB(lo, hi, -80.0f);
                            CFG.core.setCivRelationOfCivB(hi, lo, -80.0f);
                            need--;
                        }
                    }
                } else return "{\"ok\":false,\"error\":\"ERR_BUILDINGS_SETUP_KEY\"}";
            }
            if (CFG.menus.getInGame_ProvincemMore_Visible()) CFG.menus.setVisible_InGame_ProvinceMore(true, true);
            return "{\"ok\":true,\"gold\":" + pc.getGold()
                    + ",\"mp\":" + pc.getMovemPoints()
                    + ",\"year\":" + GameCalendar.currYear
                    + ",\"playerProvinces\":" + pc.getNumOfProvs()
                    + ",\"playerProvID\":" + (pc.getNumOfProvs() > 0 ? pc.getProvID(0) : -1)
                    + ",\"grantedProvs\":" + granted
                    + ",\"techLevel\":\"" + pc.getTechLevel() + "\"}";
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_BUILDINGS_SETUP " + t) + "}";
        }
    }

    /** Real input-path click: exact projected coordinate hit-test + MenuManager.actionElem dispatch. */
    private static String uiClick(int slot, int idx) {
        if (CFG.menus == null || CFG.core == null) return "{\"ok\":false,\"error\":\"ERR_UI_NO_GAME\"}";
        java.util.List<age.of.civilizations2.jakowski.lukasz.Menu> active = CFG.menus.getActiveMenu();
        if (slot < 0 || slot >= active.size()) return "{\"ok\":false,\"error\":\"ERR_UI_BAD_SLOT\"}";
        age.of.civilizations2.jakowski.lukasz.Menu menu = active.get(slot);
        if (menu == null || !menu.getVisibleM()) return "{\"ok\":false,\"error\":\"ERR_UI_MENU_HIDDEN\"}";
        if (idx < 0 || idx >= menu.getMenuElemsSize()) return "{\"ok\":false,\"error\":\"ERR_UI_BAD_ELEM\"}";
        age.of.civilizations2.jakowski.lukasz.Button.MenuElemUI el = menu.getMenuElem(idx);
        if (!el.getVisibleE() || !el.getIsClickable() || el.getWidthE() <= 0 || el.getHeightE() <= 0) {
            return "{\"ok\":false,\"error\":\"ERR_UI_NOT_CLICKABLE\"}";
        }
        int cx = el.getPosXE() + menu.getMenuPosX() + el.getWidthE() / 2;
        int cy = el.getPosY() + menu.getMenuPosY() + el.getHeightE() / 2;
        boolean hitTest = cx >= el.getPosXE() + menu.getMenuPosX()
                && cx <= el.getPosXE() + menu.getMenuPosX() + el.getWidthE()
                && cy >= el.getPosY() + menu.getMenuPosY()
                && cy <= el.getPosY() + menu.getMenuPosY() + el.getHeightE();
        if (!hitTest) return "{\"ok\":false,\"error\":\"ERR_UI_HIT_TEST_MISS\"}";
        int before = age.of.civilizations2.jakowski.lukasz.BuildingMenuState.commandsExecuted;
        CFG.menus.actionElem(slot, idx);
        int after = age.of.civilizations2.jakowski.lukasz.BuildingMenuState.commandsExecuted;
        return "{\"ok\":true,\"menu\":" + slot + ",\"elem\":" + idx
                + ",\"x\":" + cx + ",\"y\":" + cy + ",\"hitTest\":true"
                + ",\"dispatched\":" + (after - before)
                + ",\"lastAction\":" + jsonStr(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.lastAction) + "}";
    }

    /** Complete semantic state dump for zero-touch UI/scenario assertions. */
    private static String buildingsStatusJson() {
        try {
            if (CFG.core == null || CFG.core.getPlayersSize() <= 0) {
                return "{\"ok\":true,\"ready\":false}";
            }
            int playerCiv = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
            Civilization pc = CFG.core.getCiv(playerCiv);
            int portCoastalCandidates = 0, portInlandCandidates = 0;
            int portConstructingCoastal = 0, portConstructingInland = 0;
            int portsBuiltCoastal = 0, portsBuiltInland = 0;
            for (int pi = 0; pi < pc.getNumOfProvs(); ++pi) {
                Province pv = CFG.core.getProv(pc.getProvID(pi));
                if (pv == null || pv.getSeaProv() || pv.isOccupied()) continue;
                boolean coastal = pv.getLvlOfPort() >= 0 && pv.getNeighSeaProvincesSize() > 0;
                boolean portTurns = BuildingCatalog.getConstructionTurns(pv, 0) > 0;
                int portLvl = Math.max(0, pv.getLvlOfPort());
                if (coastal) {
                    portCoastalCandidates++;
                    if (portTurns) portConstructingCoastal++;
                    if (portLvl > 0) portsBuiltCoastal++;
                } else {
                    portInlandCandidates++;
                    if (portTurns) portConstructingInland++;
                    if (portLvl > 0) portsBuiltInland++;
                }
            }
            int selProvID = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.iBuildInProvinceID;
            if (selProvID < 0 || selProvID >= CFG.core.getProvinSize()) selProvID = pc.getNumOfProvs() > 0 ? pc.getProvID(0) : -1;
            Province selProv = selProvID >= 0 ? CFG.core.getProv(selProvID) : null;
            int libLvlFirst = pc.getNumOfProvs() > 0 ? CFG.core.getProv(pc.getProvID(0)).getLvlOfLibrary() : 0;
            float maxTechReqAll = 0.0f;
            for (int bt = 0; bt < BuildingCatalog.TYPE_COUNT; ++bt) {
                BuildingCatalog.BuildingType btt = BuildingCatalog.get(bt);
                if (btt == null) continue;
                float r = BuildingCatalog.techRequirement(bt, btt.maxLevel);
                if (r > maxTechReqAll) maxTechReqAll = r;
            }
            StringBuilder sb = new StringBuilder();
            sb.append("{\"ok\":true,\"ready\":true")
              .append(",\"turn\":").append(GameCalendar.TURNID)
              .append(",\"date\":").append(jsonStr(GameCalendar.getCurrDate()))
              .append(",\"playerCiv\":").append(playerCiv)
              .append(",\"playerProvinces\":").append(pc.getNumOfProvs())
              .append(",\"inGameView\":").append(CFG.menus.getInGameView())
              .append(",\"loadStep\":").append(age.of.civilizations2.jakowski.lukasz.Menus.Load.Menu_LoadSave.loadStepID)
              .append(",\"menuID\":").append(CFG.menus.getMenuID().ordinal())
              .append(",\"gold\":").append(pc.getGold())
              .append(",\"movementPoints\":").append(pc.getMovemPoints())
              .append(",\"techLevel\":").append(pc.getTechLevel())
              .append(",\"techLevelInt\":").append(pc.getTechLevelINT())
              .append(",\"spendingResearchB\":").append(pc.getSpendingResearchB())
                             .append(",\"researchMode\":\"VANILLA_TECH\"")
              .append(",\"infiniteMP\":").append(CFG.settingsGD != null && CFG.settingsGD.INFINITE_MOVEMENT_POINTS_ALL_CIVS)
              .append(",\"aiSampleMovemPoints\":").append(CFG.core.getCiv(1).getMovemPoints())
               .append(",\"selectedTechReq\":").append(BuildingBrush.techRequirement(
                       age.of.civilizations2.jakowski.lukasz.BuildingMenuState.building,
                       BuildingCatalog.getLevel(CFG.core.getProv(age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.iBuildInProvinceID),
                               age.of.civilizations2.jakowski.lukasz.BuildingMenuState.building) + 1))
               .append(",\"selectedConstructionTurns\":").append(BuildingCatalog.getConstructionTurns(
                       CFG.core.getProv(age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.iBuildInProvinceID),
                       age.of.civilizations2.jakowski.lukasz.BuildingMenuState.building))
                .append(",\"selectedHoverSummary\":").append(jsonStr(
                        age.of.civilizations2.jakowski.lukasz.Menus.ProvinceM.More.Menu_InGame_Province_More.buildingsHoverSummary(
                                age.of.civilizations2.jakowski.lukasz.BuildingMenuState.building,
                                age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.iBuildInProvinceID, pc)))
                .append(",\"provinceTotalBuiltLevels\":").append(BuildingCatalog.getProvinceBuildingTotal(
                        CFG.core.getProv(age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.iBuildInProvinceID)))
                .append(",\"provinceExtraBuiltTypes\":").append(provinceExtraBuiltTypes(
                        CFG.core.getProv(age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.iBuildInProvinceID)))
               .append(",\"dropdown\":").append(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.openDropdown)
               .append(",\"category\":").append(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.category)
               .append(",\"building\":").append(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.building)
               .append(",\"showQueue\":").append(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.showQueue)
               .append(",\"selectedMaxLevel\":").append(BuildingCatalog.get(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.building) == null
                       ? 0 : BuildingCatalog.get(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.building).maxLevel)
               .append(",\"brushMaxLevel\":").append(BuildingCatalog.get(age.of.civilizations2.jakowski.lukasz.BuildingBrush.brushBuilding) == null
                       ? 0 : BuildingCatalog.get(age.of.civilizations2.jakowski.lukasz.BuildingBrush.brushBuilding).maxLevel)
               .append(",\"brushSelectionMode\":").append(age.of.civilizations2.jakowski.lukasz.BuildingBrush.selectionMode)
               .append(",\"brushBuilding\":").append(age.of.civilizations2.jakowski.lukasz.BuildingBrush.brushBuilding)
               .append(",\"selectedProvinces\":").append(age.of.civilizations2.jakowski.lukasz.BuildingBrush.selectedProvinceCount())
               .append(",\"provinceMoreVisible\":").append(CFG.menus.getInGame_ProvincemMore_Visible())
               .append(",\"brushToolbarVisible\":").append(CFG.menus.getInGame_BuildingBrush())
               .append(",\"governmentID\":").append(pc.getIdeology())
               .append(",\"governmentName\":").append(jsonStr(CFG.ideologiesMgr.getIdeologyID(pc.getIdeology()).getName()))
               .append(",\"governmentIntensity\":").append(pc.getGovernmentIntensity())
               .append(",\"governmentTier\":").append(jsonStr(IdeologiesManager.getIntensityTier(pc.getGovernmentIntensity())))
               .append(",\"attackBonusPercent\":").append(CFG.ideologiesMgr.getAttackBonusPercent(playerCiv))
               .append(",\"defenseBonusPercent\":").append(CFG.ideologiesMgr.getDefenseBonusPercent(playerCiv))
               .append(",\"stabilityBonus\":").append(CFG.ideologiesMgr.getStabilityBonus(playerCiv))
               .append(",\"researchSpeed\":").append(CFG.ideologiesMgr.getResearchSpeed(playerCiv))
               .append(",\"buildingCostMult\":").append(CFG.ideologiesMgr.getBuildingCost(playerCiv))
               .append(",\"constructionSpeed\":").append(CFG.ideologiesMgr.getConstructionSpeed(playerCiv))
               .append(",\"researchProgress\":").append(pc.getResearchProgressT())
               .append(",\"researchNextLevel\":").append(TechManager.getResearchNextLevel(playerCiv))
               .append(",\"playerPop\":").append(pc.countPop())
               .append(",\"libraryLevelFirstProv\":").append(libLvlFirst)
               .append(",\"techReqSelected\":").append(BuildingBrush.techRequirement(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.building,
                       selProv == null ? 1 : BuildingCatalog.getLevel(selProv, age.of.civilizations2.jakowski.lukasz.BuildingMenuState.building) + 1))
               .append(",\"techReqCastleLv1\":").append(BuildingCatalog.techRequirement(17, 1))
               .append(",\"techReqCastleMax\":").append(BuildingCatalog.techRequirement(17, BuildingCatalog.get(17).maxLevel))
               .append(",\"techReqFarmMax\":").append(BuildingCatalog.techRequirement(3, BuildingCatalog.get(3).maxLevel))
               .append(",\"techReqSpaceCenterMax\":").append(BuildingCatalog.techRequirement(29, BuildingCatalog.get(29).maxLevel))
               .append(",\"maxBuildingTechRequirement\":").append(maxTechReqAll)
               .append(",\"provinceCoastal\":").append(selProv != null && selProv.getLvlOfPort() >= 0 && selProv.getNeighSeaProvincesSize() > 0)
               .append(",\"provinceLvlOfPort\":").append(selProv == null ? 0 : selProv.getLvlOfPort())
               .append(",\"portCoastalCandidates\":").append(portCoastalCandidates)
               .append(",\"portInlandCandidates\":").append(portInlandCandidates)
               .append(",\"portConstructingCoastal\":").append(portConstructingCoastal)
               .append(",\"portConstructingInland\":").append(portConstructingInland)
               .append(",\"portsBuiltCoastal\":").append(portsBuiltCoastal)
               .append(",\"portsBuiltInland\":").append(portsBuiltInland)
               .append(",\"governmentInteractions\":").append(GovernmentPickerUI.interactions)
               .append(",\"governmentCategoryIntensities\":[");
            for (int ci = 0; ci < IdeologiesManager.CATEGORY_COUNT; ++ci) {
                if (ci > 0) sb.append(',');
                sb.append(pc.getGovernmentCategoryIntensity(ci));
            }
            sb.append(']').append(",\"governmentCategoryFactors\":[");
            for (int ci = 0; ci < IdeologiesManager.CATEGORY_COUNT; ++ci) {
                if (ci > 0) sb.append(',');
                sb.append(String.format(java.util.Locale.ROOT, "%.4f", IdeologiesManager.intensityFactor(pc.getGovernmentCategoryIntensity(ci))));
            }
            sb.append(']')
               .append(",\"aiBuildingTypesCovered\":").append(age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiBuildingTypesCovered())
               .append(",\"aiBuildingTypeMask\":\"").append(Long.toBinaryString(age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiBuildingTypeMask)).append("\"")
               .append(",\"aiGovIntensityUpdates\":").append(age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiGovernmentIntensityUpdates)
               .append(",\"governmentEffects\":[");
            java.util.List<IdeologiesManager.EffectLine> geLines = CFG.ideologiesMgr.describeEffects(pc.getIdeology(), pc.getGovernmentCategoryIntensities());
            for (int gi2 = 0; gi2 < geLines.size(); ++gi2) {
                if (gi2 > 0) sb.append(',');
                sb.append(jsonStr(geLines.get(gi2).label + ": " + geLines.get(gi2).value));
            }
            sb.append(']')
               .append(",\"topology\":").append(jsonStr(age.of.civilizations2.jakowski.lukasz.Menus.ProvinceM.More.Menu_InGame_Province_More.buildingsMenuTopology()));
sb.append(",\"orders\":[");
            if (pc.civGD.buildingBuildOrders != null) {
                for (int i = 0; i < pc.civGD.buildingBuildOrders.size(); ++i) {
                    if (i > 0) sb.append(',');
                    age.of.civilizations2.jakowski.lukasz.BuildingBuildOrder o = pc.civGD.buildingBuildOrders.get(i);
                    sb.append("{\"p\":").append(o.provinceID).append(",\"b\":").append(o.buildingID)
                      .append(",\"target\":").append(o.targetLevel).append(",\"remaining\":").append(o.remainingSteps)
                      .append(",\"status\":").append(jsonStr(o.status)).append(",\"block\":").append(jsonStr(o.blockReason))
                      .append(",\"attempts\":").append(o.attempts).append('}');
                }
            }
            sb.append(']');
            int[] referenced = {Images.arDown, Images.bLibrary, Images.bFarm, Images.bFort,
                Images.pattern, Images.sliderGradient,
                Images.bWorkshop, Images.bMarket, Images.bPort, Images.bTower, Images.bArmoury, Images.bSupply,
                Images.time, Images.topGold, Images.topMovementPoints, Images.technology};
            int missing = 0;
            for (int img : referenced) {
                try {
                    if (IMGManager.getIMG(img) == null || IMGManager.getIMG(img).getWidth() <= 0) missing++;
                } catch (Throwable e) { missing++; }
            }
            // R14.31: verify every custom new-type icon + unique effect pairs + boosted levels.
            int extraIconsMissing = 0;
            java.util.HashSet<Integer> extraIconIds = new java.util.HashSet<Integer>();
            for (int id = BuildingCatalog.LEGACY_COUNT; id < BuildingCatalog.TYPE_COUNT; ++id) {
                int img = BuildingCatalog.iconOf(id);
                extraIconIds.add(img);
                try {
                    if (img <= 0 || IMGManager.getIMG(img) == null || IMGManager.getIMG(img).getWidth() <= 0) extraIconsMissing++;
                } catch (Throwable e) { extraIconsMissing++; }
            }
            java.util.HashSet<String> allPairs = new java.util.HashSet<String>();
            java.util.HashSet<String> extraPairs = new java.util.HashSet<String>();
            for (int id = 0; id < BuildingCatalog.TYPE_COUNT; ++id) {
                BuildingCatalog.BuildingType bt = BuildingCatalog.get(id);
                String key = bt.effect + ":" + bt.effect2;
                allPairs.add(key);
                if (id >= BuildingCatalog.LEGACY_COUNT) extraPairs.add(key);
            }
            BuildingCatalog.BuildingType farmBt = BuildingCatalog.get(3);
            BuildingCatalog.BuildingType workshopBt = BuildingCatalog.get(6);
            int farmGrowthAtMax = Math.round(farmBt.effectPerLevel * farmBt.maxLevel * 100.0f);
            int farmGrowthTotalAtMax = Math.round((farmBt.effectPerLevel * farmBt.maxLevel
                    + age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.getFarm_GrowthRateBonus(farmBt.maxLevel)) * 100.0f);
            int workshopProductionAtMax = Math.round(workshopBt.effectPerLevel * workshopBt.maxLevel * 100.0f);
            sb.append(",\"assetsReferenced\":").append(referenced.length + BuildingCatalog.EXTRA_COUNT)
              .append(",\"assetsMissing\":").append(missing + extraIconsMissing)
              .append(",\"extraIconsDistinct\":").append(extraIconIds.size())
              .append(",\"extraIconsMissing\":").append(extraIconsMissing)
              .append(",\"extraUniqueEffectPairs\":").append(extraPairs.size())
              .append(",\"allUniqueEffectPairs\":").append(allPairs.size())
              .append(",\"farmMaxLevel\":").append(farmBt.maxLevel)
              .append(",\"farmGrowthAtMax\":").append(farmGrowthAtMax)
              .append(",\"farmGrowthTotalAtMax\":").append(farmGrowthTotalAtMax)
              .append(",\"workshopMaxLevel\":").append(workshopBt.maxLevel)
              .append(",\"workshopProductionAtMax\":").append(workshopProductionAtMax)
              .append(",\"placeholderFallbacks\":0")
              .append(",\"commandsExecuted\":").append(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.commandsExecuted)
              .append(",\"uiTransitionsVerified\":").append(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.uiTransitionsVerified)
              .append(",\"entitiesMutated\":").append(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.entitiesMutated)
              .append(",\"actionsRegistered\":").append(age.of.civilizations2.jakowski.lukasz.BuildingMenuState.ACTION_COUNT);
            int[] w = worldWarStats();
            sb.append(",\"activeWars\":").append(CFG.core.getWarsSize())
              .append(",\"civsAlive\":").append(w[0])
              .append(",\"civsAtWar\":").append(w[1])
              .append(",\"opportunisticWars\":").append(age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticWarsDeclared)
              .append(",\"coalitionWars\":").append(age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticCoalitionWars)
              .append(",\"worldWars\":").append(age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticWorldWars)
              .append(",\"opportunisticJoinWars\":").append(age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticJoinWars)
              .append(",\"aiExtraBuildingsStarted\":").append(age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiExtraBuildingsStarted)
              .append(",\"opportunisticDefensiveJoinWars\":").append(age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticDefensiveJoinWars)
              .append(",\"opportunisticDefensiveJoinVerified\":").append(age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticDefensiveJoinVerified)
              .append(",\"topTreasuryText\":").append(jsonStr(topTreasuryText()))
              .append(",\"topBarMoneyText\":").append(jsonStr(topBarText(1)))
              .append(",\"topBarMoveText\":").append(jsonStr(topBarText(2)))
              .append(",\"topBarDiploText\":").append(jsonStr(topBarText(3)))
              .append(",\"topBarRankText\":").append(jsonStr(topBarText(6)))
              .append(",\"topBarCivNameText\":").append(jsonStr(topBarText(10)))
              .append(",\"topBarCivNameVisible\":").append(topBarVisible(10))
              .append(",\"viewProvinceBuildingCount\":").append(selProvID < 0 ? 0 : age.of.civilizations2.jakowski.lukasz.Menus.Buildings.Menu_InGame_View_Buildings.countNumOfBuildings(selProvID))
              .append(",\"mapBuildingIconCount\":").append(selProv == null ? 0 : BuildingCatalog.builtTypeIds(selProv).size())
              .append(",").append(BuildingCatalog.aiWorldCoverageJson())
              .append(",\"tradePrepareForWarDefault\":").append(TradeRequest_List.DEFAULT_PREPARE_FOR_WAR_TURNS);
            appendBuildingEffectStatus(sb, pc);
            appendRankStatus(sb, playerCiv);
            sb.append('}');
            return sb.toString();
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_BUILDINGS_STATUS " + t) + "}";
        }
    }

    /** R14.26: runs real opportunistic AI war rounds over every living AI civ. */
    private static String buildingsWarRounds(int rounds) {
        try {
            int wars0 = CFG.core.getWarsSize();
            int opp0 = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticWarsDeclared;
            for (int r = 0; r < rounds; ++r) {
                age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.resetDefensiveJoinCache();
                for (int c = 1; c < CFG.core.getCivsSize(); ++c) {
                    Civilization civ = CFG.core.getCiv(c);
                    if (civ == null || civ.getNumOfProvs() <= 0 || civ.getIsPlayer()) continue;
                    if (civ.civGD == null || civ.civGD.civPlans == null || civ.civGD.civPlans.isPreparingForTheWar()) continue;
                    age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.forceOpportunisticCheck(c);
                    CFG.oAI.getAIStyle(civ.getAIStyleID()).diplomacyActions_OpportunisticWars(c);
                }
            }
            int[] w = worldWarStats();
            return "{\"ok\":true,\"rounds\":" + rounds
                    + ",\"declaredThisRun\":" + (age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticWarsDeclared - opp0)
                    + ",\"activeWarsBefore\":" + wars0 + ",\"activeWarsAfter\":" + CFG.core.getWarsSize()
                    + ",\"civsAlive\":" + w[0] + ",\"civsAtWar\":" + w[1]
                    + ",\"opportunisticWars\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticWarsDeclared
                    + ",\"coalitionWars\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticCoalitionWars
                    + ",\"worldWars\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticWorldWars
                    + ",\"joinWars\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticJoinWars
                    + ",\"defensiveJoinWars\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticDefensiveJoinWars
                    + ",\"defensiveJoinVerified\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticDefensiveJoinVerified
                    + ",\"defScan\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.oppDefScan
                    + ",\"defWarsSeen\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.oppDefWarsSeen
                    + ",\"defWarsLosing\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.oppDefWarsLosing
                    + ",\"defAllowed\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.oppDefAllowed
                    + ",\"defOppBlocked\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.oppDefOppBlocked
                    + ",\"defMaxRatio\":" + String.format(java.util.Locale.ROOT, "%.3f", age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.oppDefMaxRatio)
                    + ",\"defMinOwned\":" + String.format(java.util.Locale.ROOT, "%.3f", age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.oppDefMinOwned)
                    + ",\"dbgChecked\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.oppDbgChecked
                    + ",\"dbgNoChance\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.oppDbgNoChance
                    + ",\"dbgNoTarget\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.oppDbgNoTarget
                    + ",\"dbgTargetsSeen\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.oppDbgTargetsSeen
                    + ",\"dbgBudgetReject\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.oppDbgBudgetReject
                    + ",\"aggression\":" + GameCalendar.AI_AGGRESSIVENESS + "}";
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_WAR_ROUNDS " + t) + "}";
        }
    }

    /** [alive, atWar] over living civs, counted from real war objects. */
    private static int[] worldWarStats() {
        boolean[] fighting = new boolean[CFG.core.getCivsSize()];
        for (int i = 0; i < CFG.core.getWarsSize(); ++i) {
            War_GameData war = CFG.core.getWar(i);
            if (war == null) continue;
            for (int a = 0; a < war.getAggressorsSize(); ++a) {
                int id = war.getAggressorID(a).getCivID();
                if (id > 0 && id < fighting.length) fighting[id] = true;
            }
            for (int d = 0; d < war.getDefendersSize(); ++d) {
                int id = war.getDefenderID(d).getCivID();
                if (id > 0 && id < fighting.length) fighting[id] = true;
            }
        }
        int alive = 0;
        int atWar = 0;
        for (int c = 1; c < CFG.core.getCivsSize(); ++c) {
            Civilization civ = CFG.core.getCiv(c);
            if (civ == null || civ.getNumOfProvs() <= 0) continue;
            alive++;
            if (fighting[c]) atWar++;
        }
        return new int[]{alive, atWar};
    }

    private static boolean joinFixturePairFree(Civilization ca, Civilization cb, int a, int b) {
        if (ca == null || cb == null || a <= 0 || b <= 0 || a == b) return false;
        if (ca.getIsPlayer() || cb.getIsPlayer() || ca.getNumOfProvs() <= 0 || cb.getNumOfProvs() <= 0) return false;
        if (ca.getPuppetOfCiv() != a || cb.getPuppetOfCiv() != b) return false;
        if (CFG.core.getCivsAtWar(a, b) || CFG.core.isAlly(a, b)) return false;
        if (CFG.core.getCivTruce(a, b) > 0 || CFG.core.getCivNonAggressionPact(a, b) > 0) return false;
        if (CFG.core.getGuarantee(a, b) > 0 || CFG.core.getGuarantee(b, a) > 0) return false;
        if (ca.isFriendlyCiv(b) >= 0 || cb.isFriendlyCiv(a) >= 0) return false;
        if (age.of.civilizations2.jakowski.lukasz.DiplomacyCompat.hasSharedWarEnemy(a, b)) return false;
        return true;
    }

    /** Finds a peace-time neighbor triple A (aggressor), B (defender), C (joiner adjacent to B). */
    private static int[] findJoinFixtureTriple() {
        int size = CFG.core.getCivsSize();
        for (int c = 1; c < size; ++c) {
            Civilization cc = CFG.core.getCiv(c);
            if (cc == null || cc.getIsPlayer() || cc.getNumOfProvs() <= 0 || cc.getPuppetOfCiv() != c) continue;
            if (cc.civGD == null || cc.civGD.civPlans == null || cc.civGD.civPlans.isPreparingForTheWar()) continue;
            if (age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.isCivInAnyWar(c)) continue;
            for (int p = 0; p < cc.getNumOfProvs(); ++p) {
                Province cp = CFG.core.getProv(cc.getProvID(p));
                if (cp == null || cp.getSeaProv() || cp.getWastelandLvl() >= 0) continue;
                for (int k = 0; k < cp.getNeighProvincesSize(); ++k) {
                    int b = CFG.core.getProv(cp.getNeighProvinces(k)).getCivId();
                    if (b <= 0 || b == c || b >= size) continue;
                    Civilization cb = CFG.core.getCiv(b);
                    if (cb == null || cb.getIsPlayer() || cb.getNumOfProvs() < 2 || cb.getNumOfProvs() > 10 || cb.getPuppetOfCiv() != b) continue;
                    if (age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.isCivInAnyWar(b)) continue;
                    if (!joinFixturePairFree(cc, cb, c, b)) continue;
                    for (int a = 1; a < size; ++a) {
                        if (a == b || a == c) continue;
                        Civilization ca = CFG.core.getCiv(a);
                        if (ca == null || ca.getIsPlayer() || ca.getNumOfProvs() < 2 || ca.getNumOfProvs() > 10 || ca.getPuppetOfCiv() != a) continue;
                        if (age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.isCivInAnyWar(a)) continue;
                        if (!joinFixturePairFree(ca, cb, a, b)) continue;
                        if (!joinFixturePairFree(ca, cc, a, c)) continue;
                        return new int[]{a, b, c};
                    }
                }
            }
        }
        return null;
    }

    private static int pickFixtureProvince(int civID) {
        int fallback = -1;
        for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
            Province prov = CFG.core.getProv(p);
            if (prov == null || prov.getSeaProv() || prov.getWastelandLvl() >= 0) continue;
            if (prov.getCivId() != civID || prov.getTrueOwnerOfProv() != civID) continue;
            if (!prov.isCapital()) return p;
            if (fallback < 0) fallback = p;
        }
        return fallback;
    }

    private static void forceJoinPassForFixture(int joiner, int focusWarID) {
        float oldChance = age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAiDeclareWar.OPPORTUNISTIC_DEFENSIVE_JOIN_CHANCE;
        try {
            age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAiDeclareWar.OPPORTUNISTIC_DEFENSIVE_JOIN_CHANCE = 1.5f;
            age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.testFocusWarID = focusWarID;
            age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.resetDefensiveJoinBudget();
            age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.forceOpportunisticCheck(joiner);
            Civilization c = CFG.core.getCiv(joiner);
            CFG.oAI.getAIStyle(c.getAIStyleID()).diplomacyActions_OpportunisticWars(joiner);
        } finally {
            age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.testFocusWarID = -1;
            age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvAiDeclareWar.OPPORTUNISTIC_DEFENSIVE_JOIN_CHANCE = oldChance;
        }
    }

    private static int fixtureWarId(int a, int b) {
        for (int w = 0; w < CFG.core.getWarsSize(); ++w) {
            age.of.civilizations2.jakowski.lukasz.War_GameData war = CFG.core.getWar(w);
            if (war == null) continue;
            boolean aAgg = war.getIsInAggressors(a), aDef = war.getIsInDefenders(a);
            boolean bAgg = war.getIsInAggressors(b), bDef = war.getIsInDefenders(b);
            if ((aAgg && bDef) || (aDef && bAgg)) return w;
        }
        return -1;
    }

    /** R14.36 deterministic join fixtures: zero / defender / attacker / shared. */
    private static String buildingsJoinFixture(String mode) {
        try {
            int[] t = findJoinFixtureTriple();
            if (t == null) return "{\"ok\":false,\"error\":\"ERR_JOIN_FIXTURE_NO_TRIPLE\"}";
            int a = t[0], b = t[1], c = t[2];
            CFG.core.setCivRelationOfCivB_Exact(a, b, 0f); CFG.core.setCivRelationOfCivB_Exact(b, a, 0f);
            CFG.core.setCivRelationOfCivB_Exact(a, c, 0f); CFG.core.setCivRelationOfCivB_Exact(c, a, 0f);
            CFG.core.setCivRelationOfCivB_Exact(b, c, 0f); CFG.core.setCivRelationOfCivB_Exact(c, b, 0f);
            if ("zero".equals(mode)) {
                CFG.core.declareWar(a, b, true);
                int w = fixtureWarId(a, b);
                CFG.core.invalidateWarCache();
                age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.resetDefensiveJoinCache();
                int score = w >= 0 ? CFG.core.getCachedWarScore(CFG.core.getWar(w)) : 999;
                int side = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.warLosingSideForTest(w);
                forceJoinPassForFixture(c, w);
                age.of.civilizations2.jakowski.lukasz.War_GameData war = w >= 0 ? CFG.core.getWar(w) : null;
                boolean cInOurWar = war != null && (war.getIsInAggressors(c) || war.getIsInDefenders(c));
                boolean pass = w >= 0 && score == 0 && side == -1 && !cInOurWar;
                return "{\"ok\":true,\"mode\":\"zero\",\"aggr\":" + a + ",\"def\":" + b + ",\"joiner\":" + c
                        + ",\"warID\":" + w + ",\"warScore\":" + score + ",\"losingSide\":" + side
                        + ",\"joinedOurWar\":" + cInOurWar + ",\"passed\":" + pass + "}";
            }
            if ("defender".equals(mode) || "attacker".equals(mode)) {
                boolean defenderLosing = "defender".equals(mode);
                CFG.core.declareWar(a, b, true);
                int w = fixtureWarId(a, b);
                if (w < 0) return "{\"ok\":false,\"error\":\"ERR_JOIN_FIXTURE_NO_WAR\"}";
                int loser = defenderLosing ? b : a;
                int winner = defenderLosing ? a : b;
                int capProv = pickFixtureProvince(loser);
                if (capProv < 0) return "{\"ok\":false,\"error\":\"ERR_JOIN_FIXTURE_NO_PROV\"}";
                CFG.core.getProv(capProv).setCivId(winner, false, false);
                CFG.core.invalidateWarCache();
                age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.resetDefensiveJoinCache();
                int score = CFG.core.getCachedWarScore(CFG.core.getWar(w));
                int side = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.warLosingSideForTest(w);
                forceJoinPassForFixture(c, w);
                age.of.civilizations2.jakowski.lukasz.War_GameData war = CFG.core.getWar(w);
                boolean joined = false;
                if (war != null) {
                    if (defenderLosing) {
                        joined = CFG.core.getCivsAtWar(c, b) && war.getIsInAggressors(c) && war.getIsDefender(b);
                    } else {
                        joined = CFG.core.getCivsAtWar(c, a) && war.getIsInDefenders(c) && war.getIsAggressor(a);
                    }
                }
                boolean pass = (defenderLosing ? (side == 1 && score <= -1) : (side == 0 && score >= 1)) && joined;
                return "{\"ok\":true,\"mode\":\"" + mode + "\",\"aggr\":" + a + ",\"def\":" + b + ",\"joiner\":" + c
                        + ",\"warID\":" + w + ",\"warScore\":" + score + ",\"losingSide\":" + side
                        + ",\"joined\":" + joined + ",\"passed\":" + pass + "}";
            }
            if ("shared".equals(mode)) {
                boolean beforeAllowed = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.isWarTargetAllowedForAi(c, b);
                CFG.core.declareWar(a, b, true);
                CFG.core.declareWar(a, c, true);
                int warFB = fixtureWarId(a, b);
                if (warFB < 0) return "{\"ok\":false,\"error\":\"ERR_JOIN_FIXTURE_NO_SHARED_WAR\"}";
                CFG.core.invalidateWarCache();
                age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.resetDefensiveJoinCache();
                boolean shared = age.of.civilizations2.jakowski.lukasz.DiplomacyCompat.hasSharedWarEnemy(c, b);
                boolean afterAllowed = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.isWarTargetAllowedForAi(c, b);
                int score = CFG.core.getCachedWarScore(CFG.core.getWar(warFB));
                int side = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.warLosingSideForTest(warFB);
                forceJoinPassForFixture(c, warFB);
                age.of.civilizations2.jakowski.lukasz.War_GameData war = CFG.core.getWar(warFB);
                boolean united = war != null && war.getIsInDefenders(c) && war.getIsInDefenders(b)
                        && war.getIsInAggressors(a) && CFG.core.getCivsAtWar(c, a) && !CFG.core.getCivsAtWar(c, b);
                boolean pass = beforeAllowed && shared && !afterAllowed && side == -1 && score == 0 && united;
                return "{\"ok\":true,\"mode\":\"shared\",\"enemy\":" + a + ",\"allyA\":" + b + ",\"allyB\":" + c
                        + ",\"beforeAllowed\":" + beforeAllowed + ",\"sharedEnemy\":" + shared
                        + ",\"afterAllowed\":" + afterAllowed + ",\"warScore\":" + score + ",\"losingSide\":" + side
                        + ",\"united\":" + united + ",\"passed\":" + pass + "}";
            }
            return "{\"ok\":false,\"error\":\"ERR_JOIN_FIXTURE_BAD_MODE\"}";
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_JOIN_FIXTURE " + t) + "}";
        }
    }

    /** R14.34: top-bar treasury label (used to verify instant UI gold refresh). */
    private static String topTreasuryText() {
        return topBarText(1);
    }

    /** R14.37: read any in-game top-bar label text for HUD integrity checks. */
    private static String topBarText(int idx) {
        try {
            return CFG.menus.getInGameMenu().getMenuElem(idx).getTextE();
        } catch (Throwable t) {
            return "";
        }
    }

    private static boolean topBarVisible(int idx) {
        try {
            return CFG.menus.getInGameMenu().getMenuElem(idx).getVisibleE();
        } catch (Throwable t) {
            return false;
        }
    }

    /** R14.34: runs the normal AI turnOrders path on the richest AI civs to prove
     *  the all-50 building pass executes in real turns (not only direct fixtures). */
    private static String buildingsAiTurnRound(int limit) {
        try {
            int before = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiExtraBuildingsStarted;
            int typesBefore = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiBuildingTypesCovered();
            java.util.ArrayList<Integer> ids = new java.util.ArrayList<Integer>();
            for (int c = 1; c < CFG.core.getCivsSize(); ++c) {
                Civilization cv = CFG.core.getCiv(c);
                if (cv == null || cv.getIsPlayer() || cv.getNumOfProvs() <= 0) continue;
                ids.add(c);
            }
            java.util.Collections.sort(ids, new java.util.Comparator<Integer>() {
                @Override public int compare(Integer a, Integer b) {
                    return Long.compare(CFG.core.getCiv(b).getGold(), CFG.core.getCiv(a).getGold());
                }
            });
            int ran = 0;
            for (int i = 0; i < ids.size() && ran < limit; ++i) {
                Civilization cv = CFG.core.getCiv(ids.get(i).intValue());
                if (cv.getGold() < 1000000L) break;
                CFG.oAI.getAIStyle(cv.getAIStyleID()).turnOrders(cv.getCivId());
                ran++;
            }
            int after = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiExtraBuildingsStarted;
            return "{\"ok\":true,\"ran\":" + ran + ",\"started\":" + (after - before)
                    + ",\"typesBefore\":" + typesBefore
                    + ",\"aiBuildingTypesCovered\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiBuildingTypesCovered()
                    + ",\"aiBuildingTypeMask\":\"" + Long.toBinaryString(age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiBuildingTypeMask) + "\"}";
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_AI_TURN_ROUND " + t) + "}";
        }
    }

    /** R14.34: last N opportunistic war ledger entries (join evidence included). */
    private static String buildingsWarLedger(int limit) {
        try {
            java.util.List<String> led = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.opportunisticWarLedger;
            int from = Math.max(0, led.size() - limit);
            StringBuilder sb = new StringBuilder("{\"ok\":true,\"total\":").append(led.size()).append(",\"entries\":[");
            for (int i = from; i < led.size(); ++i) {
                if (i > from) sb.append(',');
                sb.append(led.get(i));
            }
            return sb.append("]}").toString();
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_WAR_LEDGER " + t) + "}";
        }
    }

    /** R14.34: constructs the Buildings Top view off-screen to report all-50 coverage. */
    private static String buildingsViewTopProbe() {
        try {
            age.of.civilizations2.jakowski.lukasz.Menus.Buildings.Menu_InGame_View_BuildingsTop probe =
                    new age.of.civilizations2.jakowski.lukasz.Menus.Buildings.Menu_InGame_View_BuildingsTop();
            boolean[] anyBuilt = new boolean[BuildingCatalog.TYPE_COUNT];
            long sumLevels = 0L;
            for (int p = 0; p < CFG.core.getProvinSize(); ++p) {
                Province pv = CFG.core.getProv(p);
                if (pv == null || pv.getSeaProv()) continue;
                for (int t = 0; t < BuildingCatalog.TYPE_COUNT; ++t) {
                    int lv = BuildingCatalog.getLevel(pv, t);
                    if (lv > 0) { anyBuilt[t] = true; sumLevels += lv; }
                }
            }
            int expectedTypes = 0;
            for (int t = 0; t < BuildingCatalog.TYPE_COUNT; ++t) if (anyBuilt[t]) expectedTypes++;
            int listed = age.of.civilizations2.jakowski.lukasz.Menus.Buildings.Menu_InGame_View_BuildingsTop.lastListedTypes;
            long listedTotal = age.of.civilizations2.jakowski.lukasz.Menus.Buildings.Menu_InGame_View_BuildingsTop.lastTotalBuildings;
            return "{\"ok\":true,\"listedTypes\":" + listed
                    + ",\"expectedTypes\":" + expectedTypes
                    + ",\"match\":" + (listed == expectedTypes && listedTotal == sumLevels)
                    + ",\"totalBuildings\":" + listedTotal
                    + ",\"expectedTotal\":" + sumLevels + "}";
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_VIEW_TOP_PROBE " + t) + "}";
        }
    }

    /** R14.31: runs the real AI new-building logic for every living AI civ. */
    private static String buildingsAiBuildRound() {
        try {
            int before = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiExtraBuildingsStarted;
            int ran = 0;
            // R14.34: exercise the classic AI_Build_Option list (now containing all 50 types)
            // on the boosted AI civs from the fixture (aiBoostCoastal/aiBoost).
            for (int c = 1; c < CFG.core.getCivsSize(); ++c) {
                Civilization civ = CFG.core.getCiv(c);
                if (civ == null || civ.getIsPlayer() || civ.getNumOfProvs() <= 0) continue;
                if (civ.getGold() < 100000000L) continue;
                CFG.oAI.getAIStyle(civ.getAIStyleID()).buildBuildings(c);
                ran++;
            }
            if (ran == 0) {
                for (int c = 1; c < CFG.core.getCivsSize() && ran < 5; ++c) {
                    Civilization civ = CFG.core.getCiv(c);
                    if (civ == null || civ.getIsPlayer() || civ.getNumOfProvs() <= 0) continue;
                    CFG.oAI.getAIStyle(civ.getAIStyleID()).buildBuildings(c);
                    ran++;
                }
            }
            int after = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiExtraBuildingsStarted;
            return "{\"ok\":true,\"ran\":" + ran + ",\"started\":" + (after - before)
                    + ",\"aiExtraBuildingsStarted\":" + after
                    + ",\"aiBuildingTypesCovered\":" + age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiBuildingTypesCovered()
                    + ",\"aiBuildingTypeMask\":\"" + Long.toBinaryString(age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiBuildingTypeMask) + "\"}";
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_AI_BUILD_ROUND " + t) + "}";
        }
    }

    /** R14.33: force AI per-category government intensity policy and report diversity/war split. */
    private static String aiGovernmentIntensityRound() {
        try {
            int before = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiGovernmentIntensityUpdates;
            int warCivs = 0, peaceCivs = 0, inRange = 0;
            double warMil = 0.0, peaceMil = 0.0;
            int maxVal = 0, minVal = 100;
            java.util.HashSet<String> distinct = new java.util.HashSet<String>();
            StringBuilder samples = new StringBuilder();
            for (int c = 1; c < CFG.core.getCivsSize(); ++c) {
                Civilization civ = CFG.core.getCiv(c);
                if (civ == null || civ.getIsPlayer() || civ.getNumOfProvs() <= 0) continue;
                CFG.oAI.getAIStyle(civ.getAIStyleID()).updateGovernmentIntensity(c, true);
                int[] cats = civ.getGovernmentCategoryIntensities();
                boolean ok = true;
                StringBuilder key = new StringBuilder();
                for (int i = 0; i < IdeologiesManager.CATEGORY_COUNT; ++i) {
                    int v = cats[i];
                    if (v < IdeologiesManager.INTENSITY_MIN || v > IdeologiesManager.INTENSITY_MAX) ok = false;
                    if (v > maxVal) maxVal = v;
                    if (v < minVal) minVal = v;
                    if (i > 0) key.append(',');
                    key.append(v);
                }
                if (ok) inRange++;
                distinct.add(key.toString());
                boolean war = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.isCivInAnyWar(c) || (civ.civGD != null && civ.civGD.civPlans != null && civ.civGD.civPlans.isPreparingForTheWar());
                if (war) { warCivs++; warMil += cats[IdeologiesManager.CATEGORY_MILITARY]; }
                else { peaceCivs++; peaceMil += cats[IdeologiesManager.CATEGORY_MILITARY]; }
                if (samples.length() < 260 && distinct.size() <= 4 && (c == 1 || c % 97 == 0)) {
                    if (samples.length() > 0) samples.append(';');
                    samples.append(c).append(':').append(key);
                }
            }
            int after = age.of.civilizations2.jakowski.lukasz.AI.AI_Playstyle.AIPlaystyle.aiGovernmentIntensityUpdates;
            java.util.Locale loc = java.util.Locale.ROOT;
            return "{\"ok\":true,\"updated\":" + (after - before)
                    + ",\"totalUpdates\":" + after
                    + ",\"inRange\":" + inRange
                    + ",\"distinct\":" + distinct.size()
                    + ",\"maxCategory\":" + maxVal
                    + ",\"minCategory\":" + minVal
                    + ",\"warCivs\":" + warCivs
                    + ",\"peaceCivs\":" + peaceCivs
                    + ",\"warMilAvg\":" + String.format(loc, "%.2f", warCivs == 0 ? 0.0 : warMil / warCivs)
                    + ",\"peaceMilAvg\":" + String.format(loc, "%.2f", peaceCivs == 0 ? 0.0 : peaceMil / peaceCivs)
                    + ",\"samples\":" + jsonStr(samples.toString()) + "}";
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_AI_GOV_INTENSITY " + t) + "}";
        }
    }

    /** R14.31: active-province/civ aggregated building effect values [12 effect types]. */
    private static void appendBuildingEffectStatus(StringBuilder sb, Civilization pc) {
        try {
            int pid = age.of.civilizations2.jakowski.lukasz.MapA.BuildingsManager.iBuildInProvinceID;
            if (pid < 0 || pid >= CFG.core.getProvinSize()) pid = pc.getNumOfProvs() > 0 ? pc.getProvID(0) : -1;
            Province prov = pid >= 0 ? CFG.core.getProv(pid) : null;
            sb.append(",\"provinceBuildingEffects\":[");
            for (int e = 0; e < BuildingCatalog.EFFECT_COUNT; ++e) {
                if (e > 0) sb.append(',');
                sb.append(String.format(java.util.Locale.US, "%.4f", prov != null ? BuildingCatalog.getEffect(prov, e) : 0.0f));
            }
            sb.append("],\"civBuildingEffects\":[");
            for (int e = 0; e < BuildingCatalog.EFFECT_COUNT; ++e) {
                if (e > 0) sb.append(',');
                sb.append(String.format(java.util.Locale.US, "%.4f", BuildingCatalog.getCivEffect(pc.getCivId(), e)));
            }
            sb.append(']');
        } catch (Throwable t) {
            sb.append(",\"buildingEffectsError\":").append(jsonStr("ERR_BUILDING_EFFECTS " + t));
        }
    }

    /** R14.29: real ranking + administration-independence telemetry. */
    private static void appendRankStatus(StringBuilder sb, int playerCiv) {
        try {
            Civilization pc = CFG.core.getCiv(playerCiv);
            int alive = 0;
            int ranked = 0;
            int top = 0;
            long topScore = Long.MIN_VALUE;
            boolean scoresValid = true;
            boolean[] used = new boolean[Math.max(2, CFG.core.getCivsSize() + 2)];
            boolean positionsOk = true;
            // Pass 1: find rank #1 score.
            for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
                Civilization c = CFG.core.getCiv(i);
                if (c == null || c.getNumOfProvs() <= 0) continue;
                if (c.getRankPos() == 1) { top = i; topScore = c.getRankScore(); }
            }
            // Pass 2: validate compact alive-only ranks and score ordering.
            for (int i = 1; i < CFG.core.getCivsSize(); ++i) {
                Civilization c = CFG.core.getCiv(i);
                if (c == null || c.getNumOfProvs() <= 0) continue;
                alive++;
                int rp = c.getRankPos();
                if (rp < 1 || rp >= used.length || used[rp]) positionsOk = false;
                else used[rp] = true;
                ranked++;
                if (c.getRankScore() < 0L) scoresValid = false;
                if (rp > 1 && top != 0 && c.getRankScore() > topScore) scoresValid = false;
            }
            if (top == 0) positionsOk = false;
            float techA = pc.getTechLevel();
            float atkNoAdmin = Math.max(0.0f, Math.min(techA * (float)CFG.TECHNOLOGY_LEVEL_BONUS_ARMY_ATTACK, (float)age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBattle.TECHNOLOGY_LEVEL_BONUS_ARMY_ATTACK_LIMIT)
                    + CFG.gameAction.getAttackBonusFromMilitaryExpertise(playerCiv)
                    + age.of.civilizations2.jakowski.lukasz.MilitaryRealism.getAttackBonusPercent(playerCiv));
            float defNoAdmin = Math.max(0.0f, Math.min(techA * (float)CFG.TECHNOLOGY_LEVEL_BONUS_ARMY_DEFENSE, (float)age.of.civilizations2.jakowski.lukasz.GameValues.GameValues.gvBattle.TECHNOLOGY_LEVEL_BONUS_ARMY_DEFENSE_LIMIT)
                    + CFG.gameAction.getDefenseBonusFromMilitaryExpertise(playerCiv)
                    + age.of.civilizations2.jakowski.lukasz.MilitaryRealism.getDefenseBonusPercent(playerCiv));
            float atkActual = CFG.gameAction.getAttackersBonusFromTechnology(playerCiv);
            float defActual = CFG.gameAction.getDefenseBonusFromTechnology(playerCiv);
            float adminEff = CFG.gameUpdate.getAdministrationEfficiency(playerCiv);
            sb.append(",\"rankedCivs\":").append(age.of.civilizations2.jakowski.lukasz.GameAction.RANKED_CIVS_COUNT)
              .append(",\"rankAliveCivs\":").append(alive)
              .append(",\"rankPositionsOk\":").append(positionsOk && age.of.civilizations2.jakowski.lukasz.GameAction.RANKED_CIVS_COUNT == alive)
              .append(",\"rankScoresValid\":").append(scoresValid)
              .append(",\"rankTopScore\":").append(topScore == Long.MIN_VALUE ? 0L : topScore)
              .append(",\"playerRank\":").append(pc.getRankPos())
              .append(",\"playerRankScore\":").append(pc.getRankScore())
              .append(",\"playerAdminEff\":").append(String.format(java.util.Locale.US, "%.4f", adminEff))
              .append(",\"playerAttackBonus\":").append(String.format(java.util.Locale.US, "%.4f", atkActual))
              .append(",\"playerDefenseBonus\":").append(String.format(java.util.Locale.US, "%.4f", defActual))
              .append(",\"attackBonusNoAdmin\":").append(String.format(java.util.Locale.US, "%.4f", atkNoAdmin))
              .append(",\"defenseBonusNoAdmin\":").append(String.format(java.util.Locale.US, "%.4f", defNoAdmin))
              .append(",\"adminInAttackBonus\":").append(Math.abs(atkActual - atkNoAdmin) > 0.01f)
              .append(",\"adminInDefenseBonus\":").append(Math.abs(defActual - defNoAdmin) > 0.01f)
              .append(",\"rankSettings\":{")
              .append("\"military\":").append(age.of.civilizations2.jakowski.lukasz.GameValues.RankingSettings.RANKING_MILITARY)
              .append(",\"prestige\":").append(age.of.civilizations2.jakowski.lukasz.GameValues.RankingSettings.RANKING_PRESTIGE)
              .append(",\"population\":").append(age.of.civilizations2.jakowski.lukasz.GameValues.RankingSettings.RANKING_POPULATION)
              .append(",\"economy\":").append(age.of.civilizations2.jakowski.lukasz.GameValues.RankingSettings.RANKING_ECONOMY)
              .append(",\"happiness\":").append(age.of.civilizations2.jakowski.lukasz.GameValues.RankingSettings.RANKING_HAPPINESS)
              .append(",\"enabled\":").append(age.of.civilizations2.jakowski.lukasz.GameValues.RankingSettings.countEnabled())
              .append('}');
        } catch (Throwable t) {
            sb.append(",\"rankError\":").append(jsonStr("ERR_RANK_STATUS " + t));
        }
    }

    /** R14.29: same toggle the Ranking Settings menu uses, then rebuild ranking. */
    private static String buildingsRankToggle(int idx) {
        try {
            boolean changed = age.of.civilizations2.jakowski.lukasz.GameValues.RankingSettings.toggleComponent(idx);
            if (changed) CFG.gameAction.buildRank_Score();
            int pcId = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
            Civilization pc = CFG.core.getCiv(pcId);
            return "{\"ok\":true,\"changed\":" + changed
                    + ",\"enabled\":" + age.of.civilizations2.jakowski.lukasz.GameValues.RankingSettings.countEnabled()
                    + ",\"playerRankScore\":" + pc.getRankScore()
                    + ",\"playerRank\":" + pc.getRankPos() + "}";
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_RANK_TOGGLE " + t) + "}";
        }
    }

    private static int provinceExtraBuiltTypes(Province prov) {
        if (prov == null || prov.provGD == null) return 0;
        int n = 0;
        for (int id = BuildingCatalog.LEGACY_COUNT; id < BuildingCatalog.TYPE_COUNT; ++id) {
            if (BuildingCatalog.getLevel(prov, id) > 0) n++;
        }
        return n;
    }

    private static String uiDebug(int cx, int cy) {
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"point\":\"" + cx + "," + cy + "\",\"hits\":[");
        boolean first = true;
        java.util.List<age.of.civilizations2.jakowski.lukasz.Menu> menus = CFG.menus.getActiveMenu();
        for (int i = 0; i < menus.size(); ++i) {
            age.of.civilizations2.jakowski.lukasz.Menu m = menus.get(i);
            if (m == null || !m.getVisibleM()) continue;
            if (cx < m.getPosX() || cx > m.getPosX() + m.getWidthM() || cy < m.getPosY() || cy > m.getPosY() + m.getHeightM()) continue;
            if (!first) sb.append(',');
            first = false;
            sb.append("{\"slot\":").append(i).append(",\"order\":").append(CFG.menus.getActiveOrder(i))
              .append(",\"class\":").append(jsonStr(m.getClass().getSimpleName()))
              .append(",\"pos\":\"" + m.getPosX() + "," + m.getPosY() + "\",\"size\":\"" + m.getWidthM() + "x" + m.getHeightM() + "\"")
              .append(",\"menuPosY\":").append(m.getMenuPosY())
              .append(",\"elems\":").append(m.getMenuElemsSize()).append('}');
        }
        return sb.append("],\"cfgWidths\":").append(jsonStr(CFG.CIV_INFO_MENU_WIDTH + "," + CFG.BUTTON_W + ","
                + age.of.civilizations2.jakowski.lukasz.Menus.ProvinceM.More.Menu_InGame_Province_More.getExtraW()))
          .append(",\"langTest\":").append(jsonStr(CFG.lang.get("Port Lv 1, Price 130 (0 yrs)"))).append("}").toString();
    }

    private static String statusJson() {
        try {
            if (CFG.core == null || CFG.menus == null || CFG.core.getPlayersSize() <= 0) {
                return "{\"ok\":true,\"turn\":-1,\"menu\":-1,\"playerCiv\":-1,\"gold\":0"
                        + ",\"aliveCivs\":0,\"wars\":0,\"units\":0"
                        + ",\"uiTheme\":" + (CFG.settingsGD != null ? CFG.settingsGD.UI_THEME : -1)
                        + ",\"uiMix\":" + (CFG.settingsGD != null ? CFG.settingsGD.UI_CUSTOM_MIX : false)
                    + ",\"betterUi\":" + (CFG.settingsGD != null ? CFG.settingsGD.BETTER_UI : false) + "}";
            }
            int playerCiv = CFG.core.getPlayer(CFG.PLAYER_TURN_ID).getCivId();
            Civilization pc = CFG.core.getCiv(playerCiv);
            return "{\"ok\":true,\"turn\":" + GameCalendar.TURNID
                    + ",\"menu\":" + CFG.menus.getMenuID().ordinal()
                    + ",\"playerCiv\":" + playerCiv
                    + ",\"gold\":" + pc.getGold()
                    + ",\"aliveCivs\":" + CFG.core.getAliveCivCount()
                    + ",\"wars\":" + CFG.core.getWarsSize()
                    + ",\"units\":" + pc.getNumberOfUnits()
                    + ",\"uiTheme\":" + CFG.settingsGD.UI_THEME
                    + ",\"uiMix\":" + CFG.settingsGD.UI_CUSTOM_MIX
                    + ",\"betterUi\":" + CFG.settingsGD.BETTER_UI
                    + ",\"buildingBrush\":" + age.of.civilizations2.jakowski.lukasz.BuildingBrush.selectionMode + "}";
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_SERVER_STATUS " + t) + "}";
        }
    }
}
