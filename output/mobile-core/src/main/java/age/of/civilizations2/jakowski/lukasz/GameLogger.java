package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

public class GameLogger {
    private static PrintStream originalOut = System.out;
    private static PrintStream originalErr = System.err;
    private static FileHandle logFile = null;
    private static boolean initialized = false;

    /** Same folder as the perf report, same text format, written the same way (MediaStore on Android 10+). */
    public static final String LOG_FILE_NAME = "game_log.txt";
    // High threshold: the game thread must never block on MediaStore I/O.
    // The background flush thread drains the buffer every FLUSH_INTERVAL_MS.
    private static final int FLUSH_THRESHOLD_BYTES = 512 * 1024;
    private static final int PENDING_CAP_BYTES = 4 * 1024 * 1024;
    private static final long FLUSH_INTERVAL_MS = 2000L;
    private static final long MAX_LOG_FILE_BYTES = 8L * 1024L * 1024L;
    private static final java.io.ByteArrayOutputStream pendingBytes = new java.io.ByteArrayOutputStream(64 * 1024);
    private static boolean logFileStarted = false;
    private static long logFileBytes = 0L;
    private static Thread flushThread;

    // Rate limit for the file mirror (logcat still gets everything). The game can
    // emit hundreds of debug lines per turn; the file is for diagnosis, not a dump.
    private static final int LOG_LINES_PER_SECOND = 30;
    private static final int LOG_LINE_BURST = 60;
    private static final int MAX_LOG_LINE_CHARS = 2000;
    private static double logTokens = LOG_LINE_BURST;
    private static long logTokensTimeMs = System.currentTimeMillis();
    private static int suppressedLines = 0;
    private static String lastLine = null;
    private static int lastLineRepeats = 0;

    public static void init() {
        if (initialized) return;
        try {
            if (Gdx.app.getType() == Application.ApplicationType.Android) {
                Gdx.app.setLogLevel(Application.LOG_INFO);
                requestAndroidPermissions();
                // Fresh log per launch, exactly like the perf reports: remove the old
                // MediaStore entry first so appending never creates duplicates.
                MobileReportStorage.deleteText(LOG_FILE_NAME);
                logFile = MobileReportStorage.getReportFolder().child(LOG_FILE_NAME);
            } else {
                logFile = Gdx.files.local("logs/game.log");
            }

            if (!logFile.parent().exists()) {
                logFile.parent().mkdirs();
            }

            startFlushThread();

            PrintStream dualOut = new PrintStream(new TeeStream(originalOut), true);
            PrintStream dualErr = new PrintStream(new TeeStream(originalErr), true);

            System.setOut(dualOut);
            System.setErr(dualErr);

            if (Gdx.app.getType() == Application.ApplicationType.Android) {
                installApplicationLoggerTee();
            }

            System.out.println("--- Game Logger Initialized ---");
            System.out.println("Platform: " + Gdx.app.getType());
            System.out.println("Log file: " + logFile.path());

            initialized = true;
        } catch (Exception ex) {
            originalErr.println("Failed to initialize GameLogger: " + ex.getMessage());
            ex.printStackTrace(originalErr);
        }
    }

    /**
     * CFG.LOG goes through Gdx.app.log, not System.out. Tee the libGDX application
     * logger so the game's own log ends up in game_log.txt too, while logcat keeps
     * receiving everything through the original logger.
     */
    private static void installApplicationLoggerTee() {
        try {
            final com.badlogic.gdx.ApplicationLogger delegate = Gdx.app.getApplicationLogger();
            if (delegate == null || delegate instanceof FileTeeLogger) return;
            Gdx.app.setApplicationLogger(new FileTeeLogger(delegate));
        } catch (Throwable ignore) {
        }
    }

    private static final class FileTeeLogger implements com.badlogic.gdx.ApplicationLogger {
        private final com.badlogic.gdx.ApplicationLogger delegate;

        FileTeeLogger(com.badlogic.gdx.ApplicationLogger delegate) {
            this.delegate = delegate;
        }

        @Override
        public void log(String tag, String message) {
            delegate.log(tag, message);
            appendLine(tag, message);
        }

        @Override
        public void log(String tag, String message, Throwable exception) {
            delegate.log(tag, message, exception);
            appendLine(tag, message);
            appendThrowable(exception);
        }

        @Override
        public void error(String tag, String message) {
            delegate.error(tag, message);
            appendLine(tag, message);
            // Errors are rare and may be the last thing before a crash: get them on disk now.
            flush();
        }

        @Override
        public void error(String tag, String message, Throwable exception) {
            delegate.error(tag, message, exception);
            appendLine(tag, message);
            appendThrowable(exception);
            flush();
        }

        @Override
        public void debug(String tag, String message) {
            delegate.debug(tag, message);
        }

        @Override
        public void debug(String tag, String message, Throwable exception) {
            delegate.debug(tag, message, exception);
        }
    }

    private static void appendThrowable(Throwable throwable) {
        if (throwable == null) return;
        try {
            java.io.StringWriter sw = new java.io.StringWriter();
            throwable.printStackTrace(new java.io.PrintWriter(sw));
            String stack = sw.toString();
            if (stack.length() > 4000) {
                stack = stack.substring(0, 4000) + "...";
            }
            synchronized (logLimiterLock) {
                if (takeLogToken()) {
                    writeUtf8(stack);
                }
            }
            flush();
        } catch (Throwable ignore) {
        }
    }

    private static final Object logLimiterLock = new Object();

    private static void appendLine(String tag, String message) {
        if (message == null) return;
        String line = "[" + tag + "] " + message;
        if (line.length() > MAX_LOG_LINE_CHARS) {
            line = line.substring(0, MAX_LOG_LINE_CHARS) + "...";
        }
        synchronized (logLimiterLock) {
            if (line.equals(lastLine)) {
                ++lastLineRepeats;
                return;
            }
            StringBuilder sb = new StringBuilder(line.length() + 64);
            if (lastLineRepeats > 0) {
                sb.append("    (previous line repeated ").append(lastLineRepeats).append(" times)\n");
                lastLineRepeats = 0;
            }
            lastLine = line;
            if (takeLogToken()) {
                sb.append(line).append('\n');
            } else {
                ++suppressedLines;
            }
            writeUtf8(sb);
        }
    }

    private static boolean takeLogToken() {
        long now = System.currentTimeMillis();
        long elapsedMs = now - logTokensTimeMs;
        if (elapsedMs > 0) {
            logTokens = Math.min((double)LOG_LINE_BURST,
                    logTokens + (double)elapsedMs * (double)LOG_LINES_PER_SECOND / 1000.0);
            logTokensTimeMs = now;
        }
        if (logTokens >= 1.0) {
            logTokens -= 1.0;
            return true;
        }
        return false;
    }

    private static void writeUtf8(CharSequence text) {
        if (text.length() == 0) return;
        try {
            byte[] bytes = text.toString().getBytes("UTF-8");
            buffer(bytes, 0, bytes.length);
        } catch (java.io.UnsupportedEncodingException ignore) {
        }
    }

    /** Buffers everything written to System.out/err and mirrors it into the diagnostics folder. */
    private static final class TeeStream extends OutputStream {
        private final PrintStream delegate;

        TeeStream(PrintStream delegate) {
            this.delegate = delegate;
        }

        @Override
        public void write(int b) {
            delegate.write(b);
            buffer(new byte[]{ (byte) b }, 0, 1);
        }

        @Override
        public void write(byte[] b, int off, int len) {
            delegate.write(b, off, len);
            buffer(b, off, len);
        }

        @Override
        public void flush() {
            delegate.flush();
        }
    }

    private static void buffer(byte[] b, int off, int len) {
        boolean flushNow;
        synchronized (pendingBytes) {
            if (pendingBytes.size() + len > PENDING_CAP_BYTES) {
                // Diagnostics must never take the game down; drop rather than grow unchecked.
                return;
            }
            pendingBytes.write(b, off, len);
            flushNow = pendingBytes.size() >= FLUSH_THRESHOLD_BYTES;
        }
        if (flushNow) {
            flush();
        }
    }

    /** Writes everything buffered so far into the log file (called every 2 s and when the buffer fills). */
    public static void flush() {
        String chunk;
        int chunkBytes;
        // Summarize rate-limited lines at most once per flush (never per line).
        String summary = null;
        synchronized (logLimiterLock) {
            if (suppressedLines > 0) {
                summary = "[logger] " + suppressedLines + " lines suppressed by rate limit\n";
                suppressedLines = 0;
            }
        }
        synchronized (pendingBytes) {
            if (summary != null) {
                try {
                    byte[] s = summary.getBytes("UTF-8");
                    pendingBytes.write(s, 0, s.length);
                } catch (java.io.UnsupportedEncodingException ignore) {
                }
            }
            if (pendingBytes.size() == 0) return;
            byte[] data = pendingBytes.toByteArray();
            pendingBytes.reset();
            chunkBytes = data.length;
            try {
                chunk = new String(data, "UTF-8");
            } catch (java.io.UnsupportedEncodingException ex) {
                chunk = new String(data);
            }
        }
        try {
            if (logFileStarted && logFileBytes + chunkBytes > MAX_LOG_FILE_BYTES) {
                // Keep the diagnostics folder bounded across a long session.
                if (MobileReportStorage.isAndroid()) {
                    MobileReportStorage.deleteText(LOG_FILE_NAME);
                } else {
                    try { logFile.delete(); } catch (Throwable ignore) {}
                }
                logFileStarted = false;
                logFileBytes = 0L;
            }
            boolean append = logFileStarted;
            boolean ok;
            if (MobileReportStorage.isAndroid()) {
                ok = MobileReportStorage.writeText(LOG_FILE_NAME, chunk, append);
            } else {
                logFile.writeString(chunk, append);
                ok = true;
            }
            if (ok) {
                logFileStarted = true;
                logFileBytes += chunkBytes;
            }
        } catch (Throwable ignore) {
        }
    }

    private static void startFlushThread() {
        if (flushThread != null) return;
        flushThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (true) {
                    try {
                        Thread.sleep(FLUSH_INTERVAL_MS);
                    } catch (InterruptedException interrupted) {
                        return;
                    }
                    try {
                        flush();
                    } catch (Throwable ignore) {
                    }
                }
            }
        }, "GameLoggerFlush");
        flushThread.setDaemon(true);
        flushThread.start();
    }

    public static void clearPerformanceFolderOnStartup() {
        try {
            // Desktop: logs/performance
            FileHandle perfDesktop = Gdx.files.local("logs/performance");
            if (perfDesktop.exists()) {
                for (FileHandle f : perfDesktop.list()) {
                    if (LOG_FILE_NAME.equals(f.name())) continue;
                    try { if (f.isDirectory()) f.deleteDirectory(); else f.delete(); } catch (Throwable ignore) {}
                }
            }
            // Android: Download/AoH2/performance via external
            if (Gdx.app != null && Gdx.app.getType() == Application.ApplicationType.Android) {
                FileHandle perfAndroid = MobileReportStorage.getReportFolder();
                if (perfAndroid.exists()) {
                    for (FileHandle f : perfAndroid.list()) {
                        if (LOG_FILE_NAME.equals(f.name())) continue;
                        try { if (f.isDirectory()) f.deleteDirectory(); else f.delete(); } catch (Throwable ignore) {}
                    }
                }
            }
        } catch (Throwable ignore) {}
    }

    private static void requestAndroidPermissions() {
        try {
            int sdk = -1;
            try {
                Class<?> v2 = Class.forName("android.os.Build$VERSION");
                sdk = v2.getField("SDK_INT").getInt(null);
            } catch (Throwable ignore) {
                try {
                    Class<?> buildClass = Class.forName("android.os.Build");
                    java.lang.reflect.Field ver = buildClass.getField("VERSION");
                    Object verObj = ver.get(null);
                    sdk = verObj.getClass().getField("SDK_INT").getInt(verObj);
                } catch (Throwable ignore2) {}
            }
            // targetSdk 35 + scoped storage: public Download via MediaStore (API 29+) needs no permission for own files.
            // Only legacy File path on API 23-28 needs WRITE. On 29-32 legacy path would need READ but we use MediaStore instead.
            String[] permissions;
            if (sdk >= 29) {
                // Scoped storage: MediaStore handles public Download, app-specific external is always writable.
                // No storage permission needed; log and return. This fixes "doesnt ask for storage permission" spam on Android 10+
                // while still saving to Download/AoH2 via MediaStore (PerfAnalyzer.tryWriteViaMediaStore).
                System.out.println("GameLogger: Scoped storage API " + sdk + " - using MediaStore/app-specific, no legacy storage permission needed.");
                return;
            } else if (sdk >= 23) {
                permissions = new String[]{"android.permission.WRITE_EXTERNAL_STORAGE", "android.permission.READ_EXTERNAL_STORAGE"};
            } else {
                // API <23 no runtime permissions
                System.out.println("GameLogger: API " + sdk + " no runtime permission required.");
                return;
            }

            // First try libGDX Gdx.app.requestPermissions (PermissionsListener interface)
            Method requestMethod = null;
            for (Method m : Gdx.app.getClass().getMethods()) {
                if (!m.getName().equals("requestPermissions")) continue;
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length != 2) continue;
                if (!pt[0].equals(String[].class)) continue;
                if (pt[1].isPrimitive()) continue;
                if (!pt[1].isInterface()) continue;
                boolean hasGranted = false;
                try { pt[1].getMethod("granted"); hasGranted = true; } catch (Throwable ignore) { }
                if (!hasGranted) continue;
                requestMethod = m;
                break;
            }
            if (requestMethod != null) {
                Class<?> listenerClass = requestMethod.getParameterTypes()[1];
                Object listenerProxy = Proxy.newProxyInstance(
                    listenerClass.getClassLoader(),
                    new Class<?>[]{listenerClass},
                    (proxy, method, args) -> {
                        if (method.getName().equals("granted")) System.out.println("Android permissions granted.");
                        else if (method.getName().equals("rejected")) System.out.println("Android permissions rejected.");
                        return null;
                    }
                );
                System.out.println("GameLogger: Requesting permissions " + java.util.Arrays.toString(permissions));
                requestMethod.invoke(Gdx.app, (Object) permissions, listenerProxy);
                return;
            }
            // Fallback: direct Activity.requestPermissions(String[], int) via ContextCompat check
            try {
                Object activity = Gdx.app;
                // Try to check permission via Context.checkSelfPermission
                java.lang.reflect.Method checkPerm = null;
                try { checkPerm = activity.getClass().getMethod("checkSelfPermission", String.class); } catch (Throwable t) { checkPerm = Class.forName("android.content.Context").getMethod("checkSelfPermission", String.class); }
                boolean needRequest = false;
                for (String p : permissions) {
                    int granted = (Integer) checkPerm.invoke(activity, p);
                    // PackageManager.PERMISSION_GRANTED == 0
                    if (granted != 0) { needRequest = true; break; }
                }
                if (needRequest) {
                    java.lang.reflect.Method reqPerm = null;
                    try { reqPerm = activity.getClass().getMethod("requestPermissions", String[].class, int.class); } catch (Throwable t) { reqPerm = Class.forName("android.app.Activity").getMethod("requestPermissions", String[].class, int.class); }
                    System.out.println("GameLogger: Requesting permissions via Activity " + java.util.Arrays.toString(permissions));
                    reqPerm.invoke(activity, (Object) permissions, Integer.valueOf(9001));
                } else {
                    System.out.println("GameLogger: Permissions already granted " + java.util.Arrays.toString(permissions));
                }
            } catch (Throwable fallbackEx) {
                System.out.println("GameLogger: No valid requestPermissions found, fallback failed: " + fallbackEx.getMessage());
            }
        } catch (Throwable ex) {
            System.err.println("Error requesting Android permissions via reflection: " + ex.getMessage());
            ex.printStackTrace(System.err);
        }
    }
}
