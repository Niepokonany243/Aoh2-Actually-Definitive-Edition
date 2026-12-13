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

    private static class FlagRegion {
        int x, y;
        int civID;
        boolean used;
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
        civFlagSlots.clear();
        Gdx.app.log("FlagAtlas", "[DEBUG] init done initialized=" + initialized + " dirty=" + atlasDirty);
        int maxCivs = 4096;
        try { if (CFG.core != null) maxCivs = Math.max(4096, CFG.core.getCivsSize() + 16); } catch (Throwable ignore) {}
        civToSlot = new int[maxCivs];
        for (int i = 0; i < civToSlot.length; i++) civToSlot[i] = -1;
        // No eager preload: slots are filled on demand by ensureCivFlag/getFlagUV.
    }

    private static void preloadAllFlags() {
        if (CFG.core == null) return;
        int civs = CFG.core.getCivsSize();
        if (civs <= 1) return;
        for (int civID = 1; civID < civs && nextSlot < MAX_FLAGS; civID++) {
            try {
                Civilization civ = CFG.core.getCiv(civID);
                if (civ == null) continue;
                if (civToSlot != null && civID < civToSlot.length && civToSlot[civID] >= 0) continue;
                int slot = nextSlot++;
                int fx = (slot % FLAGS_PER_ROW) * FLAG_SIZE;
                int fy = (slot / FLAGS_PER_ROW) * FLAG_SIZE;
                FlagRegion region = new FlagRegion();
                region.x = fx;
                region.y = fy;
                region.civID = civID;
                region.used = true;
                civFlagSlots.put(civID, region);
                if (civID < civToSlot.length) civToSlot[civID] = slot;
                renderFlagToAtlas(civID, fx, fy);
            } catch (Throwable t) { }
        }
        atlasDirty = true;
        flush();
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
        atlasDirty = false;
        civToSlot = null;
    }

    public static Texture getAtlasTexture() { return atlasTexture; }
    public static boolean isInitialized() { return initialized; }

    public static int ensureCivFlag(int civID) {
        if (!initialized || civID <= 0) return -1;
        if (civToSlot != null && civID < civToSlot.length) {
            int s = civToSlot[civID];
            if (s >= 0) return s;
        } else {
            FlagRegion r = civFlagSlots.get(civID);
            if (r != null && r.used) return r.x / FLAG_SIZE + (r.y / FLAG_SIZE) * FLAGS_PER_ROW;
        }
        if (CFG.core != null && civID >= CFG.core.getCivsSize()) return -1;
        if (nextSlot >= MAX_FLAGS) {
            Gdx.app.log("FlagAtlas", "Atlas full, cannot add civ " + civID + " MAX=" + MAX_FLAGS);
            return -1;
        }
        int slot = nextSlot++;
        int fx = (slot % FLAGS_PER_ROW) * FLAG_SIZE;
        int fy = (slot / FLAGS_PER_ROW) * FLAG_SIZE;
        FlagRegion region = new FlagRegion();
        region.x = fx;
        region.y = fy;
        region.civID = civID;
        region.used = true;
        civFlagSlots.put(civID, region);
        if (civID < civToSlot.length) civToSlot[civID] = slot;
        renderFlagToAtlas(civID, fx, fy);
        dirtySlots.add(slot);
        atlasDirty = true;
        return slot;
    }

    public static void updateCivFlag(int civID) {
        if (!initialized) return;
        int slot = -1;
        if (civToSlot != null && civID < civToSlot.length) slot = civToSlot[civID];
        if (slot < 0) {
            FlagRegion region = civFlagSlots.get(civID);
            if (region == null || !region.used) return;
            slot = region.x / FLAG_SIZE + (region.y / FLAG_SIZE) * FLAGS_PER_ROW;
        }
        FlagRegion region = civFlagSlots.get(civID);
        if (region == null) return;
        renderFlagToAtlas(civID, region.x, region.y);
        dirtySlots.add(slot);
        atlasDirty = true;
    }

    public static void removeCivFlag(int civID) {
        FlagRegion region = civFlagSlots.remove(civID);
        if (civID < civToSlot.length && civID >= 0) civToSlot[civID] = -1;
        if (region != null && atlasPixmap != null) {
            atlasPixmap.setColor(0, 0, 0, 0);
            atlasPixmap.fillRectangle(region.x, region.y, FLAG_SIZE, FLAG_SIZE);
            dirtySlots.add(region.x / FLAG_SIZE + (region.y / FLAG_SIZE) * FLAGS_PER_ROW);
            atlasDirty = true;
        }
    }

    public static int getFlagSlot(int civID) {
        if (civToSlot != null && civID >= 0 && civID < civToSlot.length) {
            int s = civToSlot[civID];
            if (s >= 0) return s;
        }
        FlagRegion region = civFlagSlots.get(civID);
        if (region == null || !region.used) return -1;
        return region.x / FLAG_SIZE + (region.y / FLAG_SIZE) * FLAGS_PER_ROW;
    }

    public static void getFlagUV(int civID, float[] outUV) {
        int slot = getFlagSlot(civID);
        if (slot < 0) {
            // Lazy allocation: flags are added to the atlas when first needed
            // instead of rendering every civilization at startup.
            slot = ensureCivFlag(civID);
        }
        if (slot < 0 || outUV == null || outUV.length < 4) return;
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
            atlasTexture.draw(atlasPixmap, 0, 0);
        }
        dirtySlots.clear();
        atlasDirty = false;
    }

    private static void renderFlagToAtlas(int civID, int dstX, int dstY) {
        try {
            Civilization civ = CFG.core.getCiv(civID);
            if (civ == null) return;
            Image flagImg = civ.getFlagC();
            if (flagImg == null || flagImg.getTexture() == null) {
                atlasPixmap.setColor(0, 0, 0, 0);
                atlasPixmap.fillRectangle(dstX, dstY, FLAG_SIZE, FLAG_SIZE);
                return;
            }
            Pixmap flagPixmap = null;
            boolean needsDispose = false;
            try {
                // Try direct pixmap from Image if already a Pixmap-backed texture
                com.badlogic.gdx.graphics.Texture tex = flagImg.getTexture();
                if (tex.getTextureData() != null && tex.getTextureData().isPrepared()) {
                    // For PixmapTextureData this would be fast, but for FileTextureData prepare decodes
                    flagPixmap = tex.getTextureData().consumePixmap();
                    needsDispose = true;
                } else {
                    // Fallback: load from file handle cache if available – try to get path from flag
                    // Last resort: prepare then consume
                    if (!tex.getTextureData().isPrepared()) tex.getTextureData().prepare();
                    flagPixmap = tex.getTextureData().consumePixmap();
                    needsDispose = true;
                }
            } catch (Throwable t) {
                flagPixmap = null;
            }
            if (flagPixmap == null) return;
            try {
                int fw = Math.min(flagPixmap.getWidth(), FLAG_SIZE);
                int fh = Math.min(flagPixmap.getHeight(), FLAG_SIZE);
                atlasPixmap.drawPixmap(flagPixmap, dstX, dstY, 0, 0, fw, fh);
            } finally {
                if (needsDispose) try { flagPixmap.dispose(); } catch (Throwable ignore) {}
            }
        } catch (Exception ex) {
            Gdx.app.log("FlagAtlas", "Error rendering flag for civ " + civID + ": " + ex.getMessage());
        }
    }

    public static int getAtlasSize() { return ATLAS_SIZE; }
    public static int getFlagSize() { return FLAG_SIZE; }
    public static int getFlagsPerRow() { return FLAGS_PER_ROW; }
    public static void clear() {
        civFlagSlots.clear();
        if (civToSlot != null) for (int i=0;i<civToSlot.length;i++) civToSlot[i]=-1;
        nextSlot = 0;
        if (atlasPixmap != null) {
            atlasPixmap.setColor(0, 0, 0, 0);
            atlasPixmap.fill();
            atlasDirty = true;
        }
    }
}
