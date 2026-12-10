package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

/**
 * Single owner of the mobile diagnostics folder (the same folder that holds the
 * performance reports). Everything the game writes for diagnostics - perf reports
 * and the game log - goes through here so it always lands in one place:
 *
 *   Android: Download/AoH2/performance/   (public Downloads via MediaStore on API 29+)
 *   Desktop: logs/performance/
 */
public final class MobileReportStorage {
    public static final String REPORT_DIR_ANDROID = "Download/AoH2/performance";
    public static final String REPORT_DIR_DESKTOP = "logs/performance";

    private MobileReportStorage() {
    }

    public static boolean isAndroid() {
        try {
            return Gdx.app != null && Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.Android;
        } catch (Throwable t) {
            return false;
        }
    }

    public static int getAndroidSdkInt() {
        try {
            Class<?> v = Class.forName("android.os.Build$VERSION");
            return v.getField("SDK_INT").getInt(null);
        } catch (Throwable t) {
            return -1;
        }
    }

    /** Folder that holds perf reports and the game log. */
    public static FileHandle getReportFolder() {
        try {
            if (isAndroid()) {
                int sdk = getAndroidSdkInt();
                if (sdk >= 29) {
                    // App-scoped external dir is always writable; public Download is
                    // written through MediaStore by writeText(...).
                    return Gdx.files.external(REPORT_DIR_ANDROID);
                }
                try {
                    Class<?> env = Class.forName("android.os.Environment");
                    java.lang.reflect.Method mPub = env.getMethod("getExternalStoragePublicDirectory", String.class);
                    java.lang.reflect.Field fDown = env.getField("DIRECTORY_DOWNLOADS");
                    String downType = (String) fDown.get(null);
                    java.io.File pubDir = (java.io.File) mPub.invoke(null, downType);
                    java.io.File target = new java.io.File(pubDir, "AoH2/performance");
                    return Gdx.files.absolute(target.getAbsolutePath());
                } catch (Throwable reflectFail) {
                    return Gdx.files.external(REPORT_DIR_ANDROID);
                }
            }
            return Gdx.files.local(REPORT_DIR_DESKTOP);
        } catch (Throwable t) {
            return Gdx.files.local(REPORT_DIR_DESKTOP);
        }
    }

    /** Writes a text file into the report folder, preferring public Downloads on Android 10+. */
    public static boolean writeText(String fileName, String content, boolean append) {
        if (isAndroid() && getAndroidSdkInt() >= 29) {
            try {
                if (tryWriteViaMediaStore(fileName, content, append)) {
                    return true;
                }
            } catch (Throwable ignore) {
            }
        }
        try {
            FileHandle dir = getReportFolder();
            if (!dir.exists()) dir.mkdirs();
            dir.child(fileName).writeString(content, append);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Removes one diagnostics file from the report folder (public Downloads entry included). */
    public static void deleteText(String fileName) {
        if (isAndroid() && getAndroidSdkInt() >= 29) {
            try {
                Object context = Gdx.app;
                Object resolver = context.getClass().getMethod("getContentResolver").invoke(context);
                Class<?> downloadsClass = Class.forName("android.provider.MediaStore$Downloads");
                Object downloadsUri = downloadsClass.getField("EXTERNAL_CONTENT_URI").get(null);
                Class<?> uriClass = Class.forName("android.net.Uri");
                String colRelative = (String) Class.forName("android.provider.MediaStore$MediaColumns").getField("RELATIVE_PATH").get(null);
                String colDisplay = (String) Class.forName("android.provider.MediaStore$MediaColumns").getField("DISPLAY_NAME").get(null);
                java.lang.reflect.Method delete = resolver.getClass().getMethod("delete", uriClass, String.class, String[].class);
                delete.invoke(resolver, downloadsUri, colRelative + "=? AND " + colDisplay + "=?",
                        new String[]{ "Download/AoH2/performance/", fileName });
            } catch (Throwable ignore) {
            }
        }
        try {
            FileHandle file = getReportFolder().child(fileName);
            if (file.exists()) file.delete();
        } catch (Throwable ignore) {
        }
    }

    private static boolean tryWriteViaMediaStore(String fileName, String content, boolean append) {
        try {
            Object context = Gdx.app;
            Class<?> cvClass = Class.forName("android.content.ContentValues");
            Object cv = cvClass.getConstructor().newInstance();
            java.lang.reflect.Method putString = cvClass.getMethod("put", String.class, String.class);
            java.lang.reflect.Method putInt = cvClass.getMethod("put", String.class, Integer.class);

            Class<?> resolverClass = Class.forName("android.content.ContentResolver");
            Object resolver = context.getClass().getMethod("getContentResolver").invoke(context);

            Class<?> mediaStore = Class.forName("android.provider.MediaStore");
            Class<?> downloadsClass = Class.forName("android.provider.MediaStore$Downloads");
            Object downloadsUri = downloadsClass.getField("EXTERNAL_CONTENT_URI").get(null);
            Class<?> uriClass = Class.forName("android.net.Uri");

            String colDisplay = (String) Class.forName("android.provider.MediaStore$MediaColumns").getField("DISPLAY_NAME").get(null);
            String colMime = (String) Class.forName("android.provider.MediaStore$MediaColumns").getField("MIME_TYPE").get(null);
            String colRelative = (String) Class.forName("android.provider.MediaStore$MediaColumns").getField("RELATIVE_PATH").get(null);
            String colPending = null;
            try {
                colPending = (String) Class.forName("android.provider.MediaStore$MediaColumns").getField("IS_PENDING").get(null);
            } catch (Throwable ignore) {
            }

            Object existingUri = null;
            if (append) {
                try {
                    java.lang.reflect.Method query = null;
                    for (java.lang.reflect.Method m : resolverClass.getMethods()) {
                        if (m.getName().equals("query") && m.getParameterTypes().length == 5) {
                            query = m;
                            break;
                        }
                    }
                    if (query != null) {
                        String[] proj = new String[]{ "_id" };
                        String sel = colDisplay + "=? AND " + colRelative + "=?";
                        String[] args = new String[]{ fileName, "Download/AoH2/performance/" };
                        Object cursor = query.invoke(resolver, downloadsUri, proj, sel, args, null);
                        if (cursor != null) {
                            java.lang.reflect.Method moveFirst = cursor.getClass().getMethod("moveToFirst");
                            Boolean has = (Boolean) moveFirst.invoke(cursor);
                            if (has != null && has) {
                                java.lang.reflect.Method getLong = cursor.getClass().getMethod("getLong", int.class);
                                long id = (Long) getLong.invoke(cursor, 0);
                                Class<?> contentUris = Class.forName("android.content.ContentUris");
                                java.lang.reflect.Method withId = contentUris.getMethod("withAppendedId", uriClass, long.class);
                                existingUri = withId.invoke(null, downloadsUri, id);
                            }
                            try {
                                cursor.getClass().getMethod("close").invoke(cursor);
                            } catch (Throwable ignore) {
                            }
                        }
                    }
                } catch (Throwable ignore) {
                }
            }

            Object targetUri = existingUri;
            if (targetUri == null) {
                putString.invoke(cv, colDisplay, fileName);
                putString.invoke(cv, colMime, "text/plain");
                putString.invoke(cv, colRelative, "Download/AoH2/performance");
                if (colPending != null) putInt.invoke(cv, colPending, Integer.valueOf(1));
                java.lang.reflect.Method insert = resolverClass.getMethod("insert", uriClass, cvClass);
                targetUri = insert.invoke(resolver, downloadsUri, cv);
                if (targetUri == null) return false;
            }

            java.lang.reflect.Method openOut = null;
            for (java.lang.reflect.Method m : resolverClass.getMethods()) {
                if (m.getName().equals("openOutputStream") && m.getParameterTypes().length == 2) {
                    openOut = m;
                    break;
                }
            }
            if (openOut == null) {
                openOut = resolverClass.getMethod("openOutputStream", uriClass, String.class);
            }
            java.io.OutputStream os;
            if (openOut.getParameterTypes().length == 2) {
                os = (java.io.OutputStream) openOut.invoke(resolver, targetUri, append ? "wa" : "w");
            } else {
                os = (java.io.OutputStream) resolverClass.getMethod("openOutputStream", uriClass).invoke(resolver, targetUri);
            }
            if (os == null) return false;
            os.write(content.getBytes("UTF-8"));
            os.flush();
            os.close();

            if (colPending != null) {
                Object cv2 = cvClass.getConstructor().newInstance();
                putInt.invoke(cv2, colPending, Integer.valueOf(0));
                resolverClass.getMethod("update", uriClass, cvClass, String.class, String[].class)
                        .invoke(resolver, targetUri, cv2, null, null);
            }
            return true;
        } catch (Throwable th) {
            return false;
        }
    }
}
