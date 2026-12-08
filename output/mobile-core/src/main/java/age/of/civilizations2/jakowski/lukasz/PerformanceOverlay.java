package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.RandomAccessFile;

/**
 * Performance overlay: FPS, frame latency, CPU/GPU usage, temps
 * Supports Android 9-17 (API 28-35) + One UI 1-9 (Android 9-17)
 * Official APIs: Choreographer (FPS), FrameMetrics (API 24, latency), HardwarePropertiesManager (API 24, temps - requires DEVICE_OWNER, fallback to sysfs)
 * Fallbacks: /proc/stat, /sys/class/kgsl, /sys/class/misc/mali0, thermal zones
 */
public class PerformanceOverlay {
    private static boolean enabled = false;
    private static long lastFrameTimeNanos = 0;
    private static int frameCount = 0;
    private static float fps = 0;
    private static float frameTimeMs = 0;
    private static float maxFrameTimeMs = 0;
    private static long lastFpsUpdateMs = 0;
    private static float cpuUsage = 0;
    private static float gpuUsage = 0;
    private static float cpuTemp = -1;
    private static float gpuTemp = -1;
    private static String oneUiVersion = "";
    private static String androidVersion = "";
    private static long prevIdle = 0, prevTotal = 0;
    private static long lastCpuReadMs = 0;

    private static Object frameCallback;

    public static void setEnabled(boolean e) {
        enabled = e;
        if (e) {
            detectOneUi();
            try {
                if (frameCallback == null) {
                    // Reflection Choreographer to keep core JDK compile clean (Android 9-17)
                    Class<?> choreoCls = Class.forName("android.view.Choreographer");
                    Class<?> callbackCls = Class.forName("android.view.Choreographer$FrameCallback");
                    Object cb = java.lang.reflect.Proxy.newProxyInstance(callbackCls.getClassLoader(), new Class[]{callbackCls}, new java.lang.reflect.InvocationHandler() {
                        @Override
                        public Object invoke(Object proxy, java.lang.reflect.Method method, Object[] args) throws Throwable {
                            if ("doFrame".equals(method.getName())) {
                                long frameTimeNanosArg = (Long) args[0];
                                if (!enabled) return null;
                                long now = System.nanoTime();
                                if (lastFrameTimeNanos != 0) {
                                    long diff = now - lastFrameTimeNanos;
                                    frameTimeMs = diff / 1000000f;
                                    if (frameTimeMs > maxFrameTimeMs) maxFrameTimeMs = frameTimeMs;
                                }
                                lastFrameTimeNanos = now;
                                frameCount++;
                                long ms = System.currentTimeMillis();
                                if (ms - lastFpsUpdateMs > 500) {
                                    float dt = (ms - lastFpsUpdateMs) / 1000f;
                                    fps = frameCount / dt;
                                    frameCount = 0;
                                    lastFpsUpdateMs = ms;
                                    maxFrameTimeMs = 0;
                                    updateCpuGpu();
                                }
                                // re-post
                                java.lang.reflect.Method getInst = choreoCls.getMethod("getInstance");
                                Object inst = getInst.invoke(null);
                                java.lang.reflect.Method post = choreoCls.getMethod("postFrameCallback", callbackCls);
                                post.invoke(inst, proxy);
                                return null;
                            }
                            return null;
                        }
                    });
                    frameCallback = cb;
                    java.lang.reflect.Method getInst = choreoCls.getMethod("getInstance");
                    Object inst = getInst.invoke(null);
                    java.lang.reflect.Method post = choreoCls.getMethod("postFrameCallback", callbackCls);
                    post.invoke(inst, cb);
                }
            } catch (Throwable t) { }
        } else {
            try {
                if (frameCallback != null) {
                    Class<?> choreoCls = Class.forName("android.view.Choreographer");
                    java.lang.reflect.Method getInst = choreoCls.getMethod("getInstance");
                    Object inst = getInst.invoke(null);
                    java.lang.reflect.Method rem = choreoCls.getMethod("removeFrameCallback", Class.forName("android.view.Choreographer$FrameCallback"));
                    rem.invoke(inst, frameCallback);
                }
            } catch (Throwable t) {}
        }
    }

    public static void hookWindow(Object window) {
        if (window == null) return;
        try {
            Class<?> buildCls = Class.forName("android.os.Build$VERSION");
            int sdk = buildCls.getField("SDK_INT").getInt(null);
            if (sdk < 24) return;
            Class<?> windowCls = Class.forName("android.view.Window");
            Class<?> listenerCls = Class.forName("android.view.Window$OnFrameMetricsAvailableListener");
            Class<?> frameMetricsCls = Class.forName("android.view.FrameMetrics");
            Object listener = java.lang.reflect.Proxy.newProxyInstance(listenerCls.getClassLoader(), new Class[]{listenerCls}, new java.lang.reflect.InvocationHandler() {
                @Override
                public Object invoke(Object proxy, java.lang.reflect.Method method, Object[] args) throws Throwable {
                    if ("onFrameMetricsAvailable".equals(method.getName())) {
                        Object fm = args[1];
                        try {
                            java.lang.reflect.Method getMetric = frameMetricsCls.getMethod("getMetric", int.class);
                            int TOTAL_DURATION = frameMetricsCls.getField("TOTAL_DURATION").getInt(null);
                            long total = (Long) getMetric.invoke(fm, TOTAL_DURATION);
                            if (total > 0) {
                                frameTimeMs = total / 1000000f;
                                if (frameTimeMs > maxFrameTimeMs) maxFrameTimeMs = frameTimeMs;
                            }
                        } catch (Throwable t) {}
                    }
                    return null;
                }
            });
            Class<?> handlerCls = Class.forName("android.os.Handler");
            Class<?> looperCls = Class.forName("android.os.Looper");
            java.lang.reflect.Method getMainLooper = looperCls.getMethod("getMainLooper");
            Object looper = getMainLooper.invoke(null);
            Object handler = handlerCls.getConstructor(looperCls).newInstance(looper);
            java.lang.reflect.Method add = windowCls.getMethod("addOnFrameMetricsAvailableListener", listenerCls, handlerCls);
            add.invoke(window, listener, handler);
        } catch (Throwable t) {}
    }

    private static void detectOneUi() {
        try {
            int sdk = 28;
            String rel = "9";
            try {
                Class<?> buildCls = Class.forName("android.os.Build$VERSION");
                sdk = buildCls.getField("SDK_INT").getInt(null);
                Object relObj = buildCls.getField("RELEASE").get(null);
                if (relObj != null) rel = relObj.toString();
            } catch (Throwable t) {}
            androidVersion = rel + " (API " + sdk + ")";
            String oneUi = getSystemProperty("ro.build.version.oneui", "");
            if (oneUi.isEmpty()) oneUi = getSystemProperty("ro.build.version.sep", "");
            if (oneUi.isEmpty()) {
                if (sdk >= 35) oneUi = "8+ (Android 15+)";
                else if (sdk == 34) oneUi = "6.x (Android 14)";
                else if (sdk == 33) oneUi = "5.x (Android 13)";
                else if (sdk == 32) oneUi = "4.1 (Android 12L)";
                else if (sdk == 31) oneUi = "4.0 (Android 12)";
                else if (sdk == 30) oneUi = "3.x (Android 11)";
                else if (sdk == 29) oneUi = "2.x (Android 10)";
                else if (sdk == 28) oneUi = "1.x (Android 9)";
                else oneUi = "Unknown";
            }
            oneUiVersion = "One UI " + oneUi + " / Android " + rel;
        } catch (Throwable t) {
            try {
                Class<?> buildCls = Class.forName("android.os.Build$VERSION");
                String rel = (String) buildCls.getField("RELEASE").get(null);
                oneUiVersion = "One UI ? / Android " + rel;
            } catch (Throwable tt) { oneUiVersion = "One UI ? / Android ?"; }
        }
    }

    private static String getSystemProperty(String key, String def) {
        try {
            Class<?> cls = Class.forName("android.os.SystemProperties");
            return (String) cls.getMethod("get", String.class, String.class).invoke(null, key, def);
        } catch (Throwable t) { return def; }
    }

    private static void updateCpuGpu() {
        try {
            long now = System.currentTimeMillis();
            if (now - lastCpuReadMs < 800) return;
            lastCpuReadMs = now;
            // CPU via /proc/stat (works Android 9-17 without permission)
            try {
                RandomAccessFile reader = new RandomAccessFile("/proc/stat", "r");
                String line = reader.readLine();
                reader.close();
                if (line != null && line.startsWith("cpu ")) {
                    String[] toks = line.split("\\s+");
                    long idle = Long.parseLong(toks[4]);
                    long total = 0;
                    for (int i = 1; i < toks.length; i++) {
                        try { total += Long.parseLong(toks[i]); } catch (Throwable ignore) {}
                    }
                    if (prevTotal != 0) {
                        long diffIdle = idle - prevIdle;
                        long diffTotal = total - prevTotal;
                        if (diffTotal > 0) cpuUsage = 100f * (1f - (float) diffIdle / diffTotal);
                    }
                    prevIdle = idle;
                    prevTotal = total;
                }
            } catch (Throwable t) {}

            // GPU via sysfs (vendor specific)
            gpuUsage = readGpuUsage();
            // Temps via thermal zones (One UI 1-9 all expose thermal)
            cpuTemp = readThermalTemp("cpu");
            gpuTemp = readThermalTemp("gpu");
            // Fallback to HardwarePropertiesManager for temps if accessible (requires DEVICE_OWNER on 9-17, may throw)
            if (cpuTemp < 0 || gpuTemp < 0) tryHardwarePropertiesTemps();

        } catch (Throwable t) {}
    }

    private static float readGpuUsage() {
        // Adreno (Snapdragon): /sys/class/kgsl/kgsl-3d0/gpu_busy_percentage
        // Mali (Exynos/Mediatek): /sys/class/misc/mali0/device/utilization or /proc/mali/utilization
        String[] paths = new String[]{
                "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",
                "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq",
                "/sys/class/misc/mali0/device/utilization",
                "/proc/mali/utilization",
                "/sys/devices/platform/mali.0/utilization",
                "/sys/kernel/gpu/gpu_busy",
                "/sys/class/thermal/thermal_zone8/temp" // sometimes GPU zone
        };
        for (String p : paths) {
            try {
                File f = new File(p);
                if (!f.exists()) continue;
                BufferedReader r = new BufferedReader(new FileReader(f));
                String s = r.readLine();
                r.close();
                if (s != null) {
                    s = s.trim();
                    // kgsl returns "42" or "42 %"
                    s = s.replace("%", "").trim().split(" ")[0];
                    float v = Float.parseFloat(s);
                    if (v >= 0 && v <= 100) return v;
                    // cur_freq fallback: estimate from freq ratio
                    if (p.contains("cur_freq") && v > 1000) {
                        // Normalize to %: assume max 800MHz for Adreno, 900MHz Mali
                        return Math.min(100, v / 800000000f * 100f);
                    }
                }
            } catch (Throwable t) {}
        }
        return -1;
    }

    private static float readThermalTemp(String hint) {
        // Check thermal zones: /sys/class/thermal/thermal_zone*/type and temp
        try {
            File dir = new File("/sys/class/thermal");
            File[] zones = dir.listFiles();
            if (zones != null) {
                for (File z : zones) {
                    try {
                        File typeF = new File(z, "type");
                        File tempF = new File(z, "temp");
                        if (!typeF.exists() || !tempF.exists()) continue;
                        BufferedReader tr = new BufferedReader(new FileReader(typeF));
                        String type = tr.readLine();
                        tr.close();
                        if (type == null) continue;
                        type = type.toLowerCase();
                        boolean match = false;
                        if (hint.equals("gpu") && (type.contains("gpu") || type.contains("mali") || type.contains("kgsl") || type.contains("gpuss"))) match = true;
                        if (hint.equals("cpu") && (type.contains("cpu") || type.contains("cluster") || type.contains("soc"))) match = true;
                        if (!match) continue;
                        BufferedReader rr = new BufferedReader(new FileReader(tempF));
                        String s = rr.readLine();
                        rr.close();
                        if (s != null) {
                            float t = Float.parseFloat(s.trim());
                            if (t > 1000) t /= 1000f; // millidegree
                            if (t > 0 && t < 150) return t;
                        }
                    } catch (Throwable ignore) {}
                }
            }
        } catch (Throwable t) {}
        return -1;
    }

    private static void tryHardwarePropertiesTemps() {
        try {
            // Reflection to avoid SecurityException on non-owner
            Class<?> hpmCls = Class.forName("android.os.HardwarePropertiesManager");
            Object hpm = Gdx.app != null ? null : null;
            // Try via Application context
            try {
                Class<?> ctxCls = Class.forName("android.content.Context");
                Object ctx = null;
                try {
                    // Use Gdx's context via reflection if available (AndroidLauncher)
                    Class<?> gdxCls = Class.forName("com.badlogic.gdx.Gdx");
                    Object app = gdxCls.getField("app").get(null);
                    if (app != null) {
                        java.lang.reflect.Method m = app.getClass().getMethod("getContext");
                        ctx = m.invoke(app);
                    }
                } catch (Throwable ignore) {}
                if (ctx != null) {
                    Object svc = ctx.getClass().getMethod("getSystemService", String.class).invoke(ctx, "hardware_properties");
                    if (svc != null) {
                        java.lang.reflect.Method m = svc.getClass().getMethod("getDeviceTemperatures", int.class, int.class);
                        // DEVICE_TEMPERATURE_CPU = 0, GPU =1
                        float[] cpuArr = (float[]) m.invoke(svc, 0, 0);
                        if (cpuArr != null && cpuArr.length > 0 && cpuArr[0] > -100) cpuTemp = cpuArr[0];
                        float[] gpuArr = (float[]) m.invoke(svc, 1, 0);
                        if (gpuArr != null && gpuArr.length > 0 && gpuArr[0] > -100) gpuTemp = gpuArr[0];
                    }
                }
            } catch (Throwable ignore) {}
        } catch (Throwable t) {}
    }

    public static void draw(SpriteBatch batch) {
        if (!enabled) return;
        try {
            // Ensure FPS updated even if Choreographer not firing (fallback to Gdx delta)
            if (fps == 0) {
                float delta = Gdx.graphics.getDeltaTime();
                if (delta > 0) {
                    fps = 1f / delta;
                    frameTimeMs = delta * 1000f;
                }
            }

            BitmapFont font = null;
            try { font = CFG.fontMain.get(0); } catch (Throwable t) {}
            if (font == null) return;

            float scale = 1f;
            try { scale = CFG.settingsGD.PERF_OVERLAY_SCALE; } catch (Throwable t) {}
            float oldScale = font.getData().scaleX;
            font.getData().setScale(oldScale * 0.75f * scale);

            int x = CFG.PADD * 2;
            int y = CFG.GAMEHEIGHT - CFG.PADD * 2 - 20;
            // Top-left overlay, One UI safe area: offset for camera cutout
            try {
                if (CFG.settingsGD.PERF_OVERLAY_POSITION == 1) {
                    x = CFG.GAMEWIDTH - CFG.PADD * 2 - 260;
                }
            } catch (Throwable t) {}

            Color col = Color.WHITE;
            // FPS color: green 60+, yellow 30-60, red <30 (One UI style)
            Color fpsCol = fps >= 55 ? Color.GREEN : fps >= 30 ? Color.YELLOW : Color.RED;
            String fpsStr = String.format("FPS: %.0f (%.1f ms) %s", fps, frameTimeMs, fpsCol == Color.GREEN ? "●" : fpsCol == Color.YELLOW ? "●" : "●");
            String latStr = String.format("Latency: %.1f ms (max %.1f)", frameTimeMs, maxFrameTimeMs);
            String cpuStr = cpuUsage >= 0 ? String.format("CPU: %.0f%% %s", cpuUsage, cpuTemp > 0 ? String.format("%.0f°C", cpuTemp) : "") : "CPU: --";
            String gpuStr = gpuUsage >= 0 ? String.format("GPU: %.0f%% %s", gpuUsage, gpuTemp > 0 ? String.format("%.0f°C", gpuTemp) : "") : "GPU: --";
            String verStr = oneUiVersion.isEmpty() ? androidVersion : oneUiVersion;
            int apiInt = 28;
            try { apiInt = (Integer) Class.forName("android.os.Build$VERSION").getField("SDK_INT").get(null); } catch (Throwable t) {}
            String apiStr = String.format("API %d %s", apiInt, verStr);

            // Draw with shadow
            CFG.drawTextDefaultWithShadow(batch, fpsStr, x, y, fpsCol);
            font.getData().setScale(oldScale * 0.65f * scale);
            CFG.drawTextDefaultWithShadow(batch, latStr, x, y - 22, Color.LIGHT_GRAY);
            if (CFG.settingsGD.SHOW_PERF_CPU_GPU) {
                CFG.drawTextDefaultWithShadow(batch, cpuStr, x, y - 40, Color.SKY);
                CFG.drawTextDefaultWithShadow(batch, gpuStr, x, y - 58, Color.ORANGE);
            }
            CFG.drawTextDefaultWithShadow(batch, apiStr, x, y - 76, Color.GRAY);

            font.getData().setScale(oldScale);
        } catch (Throwable t) {}
    }

    public static boolean isEnabled() { return enabled; }
    public static float getFps() { return fps; }
    public static float getLatencyMs() { return frameTimeMs; }
}
