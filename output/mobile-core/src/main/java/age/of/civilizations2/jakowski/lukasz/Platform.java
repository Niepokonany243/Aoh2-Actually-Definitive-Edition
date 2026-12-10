package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.Z_Other.ST.sUM;

/** Mobile platform entry point. Desktop services are intentionally unavailable. */
public final class Platform {
    private static Runnable restartAction;

    private Platform() {
    }

    public static void init() {
        sUM.loadSubscribedItems();
    }

    /** Installed by AndroidLauncher so display changes can restart the game cleanly. */
    public static void setRestartAction(Runnable action) {
        restartAction = action;
    }

    /** Restarts the Android app (used after changing interface scale). */
    public static void restartApp() {
        Runnable action = restartAction;
        if (action != null) {
            action.run();
        }
    }

    public static void shutdown() {
    }

    public static int getValue(String key) {
        return 0;
    }

    public static Object getContext() {
        return null;
    }

    public static void store() {
    }
}
