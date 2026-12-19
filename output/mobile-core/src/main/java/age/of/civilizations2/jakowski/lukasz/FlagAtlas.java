package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import java.util.HashMap;
import java.util.Map;

public class FlagAtlas {
    private static int ATLAS_SIZE = 2048;
    private static int FLAG_SIZE = 64;
    private static int FLAGS_PER_ROW = 32;
    private static int MAX_FLAGS = 1024;
    private static boolean useAdaptiveMali = false;

    private static Pixmap atlasPixmap;
    private static Texture atlasTexture;
    private static boolean initialized = false;
    private static boolean atlasDirty = false;
    // Slots changed since the last upload: only those 64x64 rects are sent to the
    // GPU instead of re-uploading the whole 2048^2 texture (16 MB) every time.
    private static final com.badlogic.gdx.utils.IntArray dirtySlots = new com.badlogic.gdx.utils.IntArray();

    // Fast int[] lookup to avoid HashMap boxing per flag (200* get per frame -> HashMap hit)
    private static int[] civToSlot;
    private static final Map<Integer, FlagRegion> civFlagSlots = new HashMap<Integer, FlagRegion>(1024);
    private static int nextSlot = 0;

    // Per-slot state. A slot is only usable when slotValid is true - a slot whose
    // flag could not be decoded is retried lazily instead of drawing garbage.
    private static boolean[] slotValid;
    private static int[] slotCiv;
    private static long[] slotLastUsed;
    private static Image[] slotSource;
    private static long useCounter = 0L;
    // Bumped whenever slot content changes so the capital-flag renderers can drop
    // their caches (they used to show stale flags forever).
    private static int flagVersion = 0;

    private static class FlagRegion {
        int x, y;
        int civID;
        boolean used;
    }

    private static int slotOf(FlagRegion region) {
        return region.x / FLAG_SIZE + (region.y / FLAG_SIZE) * FLAGS_PER_ROW;
    }

    private static int rawSlotOf(int civID) {
        if (civToSlot != null && civID >= 0 && civID < civToSlot.length) {
            return civToSlot[civID];
        }
        FlagRegion region = civFlagSlots.get(civID);
        return region != null && region.used ? slotOf(region) : -1;
    }

    private static Image getCivFlagSafe(int civID) {
        try {
            Civilization civ = CFG.core != null ? CFG.core.getCiv(civID) : null;
            return civ != null ? civ.getFlagC() : null;
        } catch (Throwable t) {
            return null;
        }
    }

    public static void init() {
        if (initialized) dispose();
        // ADAPTIVE: Mali-G71 (Exynos S8+) has 4096 limit and 2GB GPU mem – 2048×2048 16MB can OOM + GC 33MB thrash.
        // Query GL_MAX_TEXTURE_SIZE if possible, else detect Mali vendor string. No limiting – just smaller atlas with pagination.
        try {
            String renderer = null;
            try { renderer = Gdx.gl != null ? Gdx.gl.glGetString(com.badlogic.gdx.graphics.GL20.GL_RENDERER) : null; } catch (Throwable ignore) {}
            int maxTex = 0;
            try {
                java.nio.IntBuffer buf = java.nio.ByteBuffer.allocateDirect(4).order(java.nio.ByteOrder.nativeOrder()).asIntBuffer();
                Gdx.gl.glGetIntegerv(com.badlogic.gdx.graphics.GL20.GL_MAX_TEXTURE_SIZE, buf);
                maxTex = buf.get(0);
            } catch (Throwable ignore) {}
            if (renderer != null && renderer.contains("Mali")) useAdaptiveMali = true;
            if (maxTex > 0 && maxTex < 4096) useAdaptiveMali = true;
            if (useAdaptiveMali) {
                ATLAS_SIZE = 1024;
                FLAGS_PER_ROW = ATLAS_SIZE / FLAG_SIZE;
                MAX_FLAGS = FLAGS_PER_ROW * FLAGS_PER_ROW;
                Gdx.app.log("FlagAtlas", "Adaptive Mali 1024 atlas (was 2048) renderer=" + renderer + " maxTex=" + maxTex);
            } else {
                ATLAS_SIZE = 2048;
                FLAGS_PER_ROW = ATLAS_SIZE / FLAG_SIZE;
                MAX_FLAGS = FLAGS_PER_ROW * FLAGS_PER_ROW;
            }
        } catch (Throwable ignore) {
            ATLAS_SIZE = 2048; FLAGS_PER_ROW = 32; MAX_FLAGS = 1024;
        }
        Gdx.app.log("FlagAtlas", "[DEBUG] init start ATLAS=" + ATLAS_SIZE + " flagSize=" + FLAG_SIZE + " perRow=" + FLAGS_PER_ROW + " maxFlags=" + MAX_FLAGS + " thread=" + Thread.currentThread().getName());
        try {
            atlasPixmap = new Pixmap(ATLAS_SIZE, ATLAS_SIZE, Pixmap.Format.RGBA8888);
            atlasPixmap.setColor(0, 0, 0, 0);
            atlasPixmap.fill();
            atlasTexture = new Texture(atlasPixmap);
            atlasTexture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            Gdx.app.log("FlagAtlas", "[DEBUG] atlasTexture created " + ATLAS_SIZE + "x" + ATLAS_SIZE + " handle=" + atlasTexture.getTextureObjectHandle());
        } catch (Throwable t) {
            Gdx.app.log("FlagAtlas", "[DEBUG][ERROR] atlas create failed " + t.getClass().getSimpleName() + ": " + t.getMessage());
            t.printStackTrace();
        }
        initialized = true;
        atlasDirty = true;
        nextSlot = 0;
        useCounter = 0L;
        civFlagSlots.clear();
        slotValid = new boolean[MAX_FLAGS];
        slotCiv = new int[MAX_FLAGS];
        slotLastUsed = new long[MAX_FLAGS];
        slotSource = new Image[MAX_FLAGS];
        for (int i = 0; i < MAX_FLAGS; i++) slotCiv[i] = -1;
        ++flagVersion;
        Gdx.app.log("FlagAtlas", "[DEBUG] init done initialized=" + initialized + " dirty=" + atlasDirty);
        int maxCivs = 4096;
        try { if (CFG.core != null) maxCivs = Math.max(4096, CFG.core.getCivsSize() + 16); } catch (Throwable ignore) {}
        civToSlot = new int[maxCivs];
        for (int i = 0; i < civToSlot.length; i++) civToSlot[i] = -1;
        // No eager preload: slots are filled on demand by ensureCivFlag/getFlagUV.
    }

    public static void dispose() {
        if (atlasTexture != null) atlasTexture.dispose();
        if (atlasPixmap != null) atlasPixmap.dispose();
        atlasTexture = null;
        atlasPixmap = null;
        initialized = false;
        civFlagSlots.clear();
        dirtySlots.clear();
        nextSlot = 0;
        useCounter = 0L;
        atlasDirty = false;
        civToSlot = null;
        slotValid = null;
        slotCiv = null;
        slotLastUsed = null;
        slotSource = null;
        ++flagVersion;
    }

    public static Texture getAtlasTexture() { return atlasTexture; }
    public static boolean isInitialized() { return initialized; }
    public static int getFlagVersion() { return flagVersion; }

    private static void removeCivMapping(int civID) {
        civFlagSlots.remove(civID);
        if (civToSlot != null && civID >= 0 && civID < civToSlot.length) civToSlot[civID] = -1;
    }

    private static int allocateSlot(int civID) {
        int slot = -1;
        // Reuse slots freed by civilizations that no longer exist.
        for (int i = 0; i < nextSlot; ++i) {
            if (slotCiv[i] < 0) { slot = i; break; }
        }
        if (slot < 0 && nextSlot < MAX_FLAGS) {
            slot = nextSlot++;
        }
        if (slot < 0) {
            // Atlas full: evict the least recently used slot instead of failing forever.
            long oldest = Long.MAX_VALUE;
            for (int i = 0; i < MAX_FLAGS; ++i) {
                if (slotLastUsed[i] < oldest) { oldest = slotLastUsed[i]; slot = i; }
            }
            if (slot >= 0) {
                int oldCiv = slotCiv[slot];
                if (oldCiv > 0) removeCivMapping(oldCiv);
                slotValid[slot] = false;
                slotSource[slot] = null;
            }
        }
        if (slot < 0) return -1;
        slotCiv[slot] = civID;
        slotLastUsed[slot] = ++useCounter;
        FlagRegion region = new FlagRegion();
        region.x = (slot % FLAGS_PER_ROW) * FLAG_SIZE;
        region.y = (slot / FLAGS_PER_ROW) * FLAG_SIZE;
        region.civID = civID;
        region.used = true;
        civFlagSlots.put(civID, region);
        if (civToSlot != null && civID < civToSlot.length) civToSlot[civID] = slot;
        return slot;
    }

    public static int ensureCivFlag(int civID) {
        if (!initialized || civID <= 0) return -1;
        int slot = rawSlotOf(civID);
        if (slot < 0) {
            if (CFG.core != null && civID >= CFG.core.getCivsSize()) return -1;
            slot = allocateSlot(civID);
            if (slot < 0) return -1;
        }
        if (slotValid[slot]) return slot;
        // Render lazily: also retries flags whose texture was not ready the first time.
        if (renderFlagToAtlas(civID, slot)) {
            slotValid[slot] = true;
            slotSource[slot] = getCivFlagSafe(civID);
            dirtySlots.add(slot);
            atlasDirty = true;
            ++flagVersion;
            return slot;
        }
        return -1;
    }

    public static void updateCivFlag(int civID) {
        if (!initialized) return;
        int slot = rawSlotOf(civID);
        if (slot < 0) return;
        slotValid[slot] = false;
        slotSource[slot] = null;
        ++flagVersion;
    }

    public static void removeCivFlag(int civID) {
        int slot = rawSlotOf(civID);
        removeCivMapping(civID);
        if (slot >= 0) {
            slotCiv[slot] = -1;
            slotValid[slot] = false;
            slotSource[slot] = null;
            if (atlasPixmap != null) {
                atlasPixmap.setColor(0, 0, 0, 0);
                atlasPixmap.fillRectangle((slot % FLAGS_PER_ROW) * FLAG_SIZE, (slot / FLAGS_PER_ROW) * FLAG_SIZE, FLAG_SIZE, FLAG_SIZE);
                dirtySlots.add(slot);
                atlasDirty = true;
            }
            ++flagVersion;
        }
    }

    public static int getFlagSlot(int civID) {
        if (!initialized || civID <= 0) return -1;
        int slot = rawSlotOf(civID);
        if (slot < 0) return -1;
        slotLastUsed[slot] = ++useCounter;
        // Self-healing: a civilization flag can be replaced at any time (ideology,
        // vassalization, revolution, forming a nation). If the source image changed,
        // the cached cell is stale - report it missing so it gets re-rendered.
        if (slotValid[slot] && slotSource[slot] != getCivFlagSafe(civID)) {
            slotValid[slot] = false;
        }
        return slotValid[slot] ? slot : -1;
    }

    public static void getFlagUV(int civID, float[] outUV) {
        if (outUV == null || outUV.length < 4) return;
        int slot = getFlagSlot(civID);
        if (slot < 0) {
            // Lazy allocation: flags are added to the atlas when first needed
            // instead of rendering every civilization at startup.
            slot = ensureCivFlag(civID);
        }
        if (slot < 0) {
            // Never leave stale UVs from a previous civilization in the scratch array.
            outUV[0] = 0.0f; outUV[1] = 0.0f; outUV[2] = 0.0f; outUV[3] = 0.0f;
            return;
        }
        int fx = (slot % FLAGS_PER_ROW) * FLAG_SIZE;
        int fy = (slot / FLAGS_PER_ROW) * FLAG_SIZE;
        float invW = 1.0f / ATLAS_SIZE;
        float invH = 1.0f / ATLAS_SIZE;
        outUV[0] = fx * invW;
        outUV[1] = (fy + FLAG_SIZE) * invH;
        outUV[2] = (fx + FLAG_SIZE) * invW;
        outUV[3] = fy * invH;
    }

    public static boolean isDirty() { return atlasDirty; }

    public static void flush() {
        if (!initialized || !atlasDirty || atlasTexture == null || atlasPixmap == null) return;
        boolean uploaded = false;
        if (Gdx.gl30 != null && Gdx.gl != null && dirtySlots.size > 0) {
            java.nio.ByteBuffer pixels = atlasPixmap.getPixels();
            int oldPosition = pixels.position();
            int oldLimit = pixels.limit();
            try {
                Gdx.gl.glActiveTexture(com.badlogic.gdx.graphics.GL20.GL_TEXTURE0);
                atlasTexture.bind();
                Gdx.gl.glPixelStorei(com.badlogic.gdx.graphics.GL20.GL_UNPACK_ALIGNMENT, 1);
                Gdx.gl.glPixelStorei(com.badlogic.gdx.graphics.GL30.GL_UNPACK_ROW_LENGTH, ATLAS_SIZE);
                for (int k = 0; k < dirtySlots.size; k++) {
                    int slot = dirtySlots.get(k);
                    int fx = (slot % FLAGS_PER_ROW) * FLAG_SIZE;
                    int fy = (slot / FLAGS_PER_ROW) * FLAG_SIZE;
                    int start = (fy * ATLAS_SIZE + fx) * 4;
                    pixels.position(start);
                    pixels.limit(pixels.capacity());
                    java.nio.ByteBuffer slice = pixels.slice();
                    Gdx.gl.glTexSubImage2D(com.badlogic.gdx.graphics.GL20.GL_TEXTURE_2D, 0, fx, fy, FLAG_SIZE, FLAG_SIZE,
                            com.badlogic.gdx.graphics.GL20.GL_RGBA, com.badlogic.gdx.graphics.GL20.GL_UNSIGNED_BYTE, slice);
                }
                uploaded = true;
            } catch (Throwable t) {
                uploaded = false;
            } finally {
                try {
                    pixels.position(oldPosition);
                    pixels.limit(oldLimit);
                    Gdx.gl.glPixelStorei(com.badlogic.gdx.graphics.GL30.GL_UNPACK_ROW_LENGTH, 0);
                    Gdx.gl.glPixelStorei(com.badlogic.gdx.graphics.GL20.GL_UNPACK_ALIGNMENT, 4);
                } catch (Throwable ignore) {
                }
            }
        }
        if (!uploaded) {
            try {
                atlasTexture.draw(atlasPixmap, 0, 0);
            } catch (Throwable t) {
                return;
            }
        }
        dirtySlots.clear();
        atlasDirty = false;
    }

    private static boolean renderFlagToAtlas(int civID, int slot) {
        try {
            if (atlasPixmap == null) return false;
            int dstX = (slot % FLAGS_PER_ROW) * FLAG_SIZE;
            int dstY = (slot / FLAGS_PER_ROW) * FLAG_SIZE;
            // Clear first: a smaller new flag must not keep pixels of the old one.
            atlasPixmap.setColor(0, 0, 0, 0);
            atlasPixmap.fillRectangle(dstX, dstY, FLAG_SIZE, FLAG_SIZE);
            Civilization civ = CFG.core != null ? CFG.core.getCiv(civID) : null;
            if (civ == null) { debugLog(civID, "no civ"); return false; }
            Image flagImg = civ.getFlagC();
            if (flagImg == null || flagImg.getTexture() == null) {
                debugLog(civID, "null flag texture");
                return false;
            }
            Pixmap flagPixmap = null;
            boolean needsDispose = false;
            try {
                com.badlogic.gdx.graphics.Texture tex = flagImg.getTexture();
                if (tex.getTextureData() != null) {
                    if (!tex.getTextureData().isPrepared()) tex.getTextureData().prepare();
                    flagPixmap = tex.getTextureData().consumePixmap();
                    needsDispose = true;
                }
            } catch (Throwable t) {
                debugLog(civID, "consumePixmap failed " + t.getClass().getSimpleName() + " " + t.getMessage());
                flagPixmap = null;
            }
            if (flagPixmap == null) { debugLog(civID, "null pixmap"); return false; }
            try {
                // Scale the whole flag into the cell. Copying a FLAG_SIZE x FLAG_SIZE
                // crop of a (e.g.) 154x100 flag only kept its top-left corner, which is
                // often one solid colour - that is why army flags looked like a color.
                atlasPixmap.drawPixmap(flagPixmap, 0, 0, flagPixmap.getWidth(), flagPixmap.getHeight(),
                        dstX, dstY, FLAG_SIZE, FLAG_SIZE);
                debugLog(civID, "ok slot=" + slot + " src=" + flagPixmap.getWidth() + "x" + flagPixmap.getHeight());
            } finally {
                if (needsDispose) try { flagPixmap.dispose(); } catch (Throwable ignore) {}
            }
            return true;
        } catch (Exception ex) {
            Gdx.app.log("FlagAtlas", "Error rendering flag for civ " + civID + ": " + ex.getMessage());
            return false;
        }
    }

    private static final java.util.HashSet<Integer> debugLogged = new java.util.HashSet<Integer>();

    private static void debugLog(int civID, String message) {
        if (!CFG.LOGs) return;
        if (debugLogged.size() < 200 && debugLogged.add(Integer.valueOf(civID))) {
            Gdx.app.log("FlagAtlas", "render civ=" + civID + " " + message);
        }
    }

    public static int getAtlasSize() { return ATLAS_SIZE; }
    public static int getFlagSize() { return FLAG_SIZE; }
    public static int getFlagsPerRow() { return FLAGS_PER_ROW; }

    public static void clear() {
        civFlagSlots.clear();
        if (civToSlot != null) for (int i = 0; i < civToSlot.length; i++) civToSlot[i] = -1;
        nextSlot = 0;
        useCounter = 0L;
        if (slotValid != null) java.util.Arrays.fill(slotValid, false);
        if (slotCiv != null) java.util.Arrays.fill(slotCiv, -1);
        if (slotLastUsed != null) java.util.Arrays.fill(slotLastUsed, 0L);
        if (slotSource != null) java.util.Arrays.fill(slotSource, null);
        dirtySlots.clear();
        if (atlasPixmap != null) {
            atlasPixmap.setColor(0, 0, 0, 0);
            atlasPixmap.fill();
            atlasDirty = true;
        }
        ++flagVersion;
    }
}
