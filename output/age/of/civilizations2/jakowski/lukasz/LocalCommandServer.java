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
                    || "better_ui".equals(cmd) || "ui_mix".equals(cmd) || "buildings".equals(cmd))) {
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
            final StringBuilder result = new StringBuilder();
            Runnable r = () -> {
                try {
                    for (String c : cmds) {
                        int sp = c.indexOf(' ');
                        String verb = sp < 0 ? c : c.substring(0, sp);
                        String a = sp < 0 ? "" : c.substring(sp + 1);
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
                            CFG.saveSettings();
                        } else if ("better_ui".equals(verb)) {
                            CFG.settingsGD.BETTER_UI = "1".equals(a.trim()) || "true".equalsIgnoreCase(a.trim());
                            CFG.applyUITheme();
                            CFG.saveSettings();
                        } else if ("ui_mix".equals(verb)) {
                            CFG.settingsGD.UI_CUSTOM_MIX = "1".equals(a.trim()) || "true".equalsIgnoreCase(a.trim());
                            CFG.applyUITheme();
                            CFG.saveSettings();
                        } else if ("buildings".equals(verb)) {
                            CFG.menus.setMenuID(View.eINGAME_BUILDINGS);
                        }
                    }
                    result.append("{\"ok\":true,\"executed\":").append(cmds.length).append("}");
                } catch (Throwable t) {
                    result.append("{\"ok\":false,\"error\":").append(jsonStr("ERR_SERVER_EXEC " + t)).append("}");
                } finally {
                    latch.countDown();
                }
            };
            if (Gdx.app != null) Gdx.app.postRunnable(r);
            else r.run();
            if (!latch.await(10, TimeUnit.SECONDS)) {
                return "{\"ok\":false,\"error\":\"ERR_SERVER_TIMEOUT\"}";
            }
            return result.toString();
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_SERVER_EXCEPTION " + t) + "}";
        }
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
                    + ",\"buildingResearchPoints\":" + (pc.civGD != null && pc.civGD.techPoints != null ? pc.civGD.techPoints.buildingResearchPoints : 0)
                    + ",\"buildingBrush\":" + age.of.civilizations2.jakowski.lukasz.BuildingBrush.enabled + "}";
        } catch (Throwable t) {
            return "{\"ok\":false,\"error\":" + jsonStr("ERR_SERVER_STATUS " + t) + "}";
        }
    }
}
