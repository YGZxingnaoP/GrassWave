package com.grasswave.wave;

import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 风箱数据的中转站：每帧 beginFrame → submit × N → endFrame。
 * 数据打包成 vec4（rg{i}Pos/Half/Dir/Rot/Ext + regionCount，共 21 个 uniform）。
 */
public final class RegionRegistry {
    /** 与补丁里的 uniform 数量必须一致（rg1..rg4）。 */
    public static final int MAX_REGIONS = 4;

    private static final long STALE_MS = 250L;
    private static final long FADE_MS = 250L;
    private static final float DEFAULT_SHELL = 0.30F;
    private static final float DEFAULT_FALLOFF = 1.5F;
    private static final float DEFAULT_GUST_FREQ = 1.0F;

    private static final float[] DX = new float[MAX_REGIONS];
    private static final float[] DY = new float[MAX_REGIONS];
    private static final float[] DZ = new float[MAX_REGIONS];
    private static final float[] E = new float[MAX_REGIONS];

    /** rg{i}Pos  = (X, Y, Z, M)，相机相对中心 + flags。 */
    private static final Vector4f[] VEC_POS = new Vector4f[MAX_REGIONS];
    /** rg{i}Half = (HX, HY, HZ, S)，半长 + 扩散。 */
    private static final Vector4f[] VEC_HALF = new Vector4f[MAX_REGIONS];
    /** rg{i}Dir  = (DX * fade, DY * fade, DZ * fade, E)，风向量 + 锐度。 */
    private static final Vector4f[] VEC_DIR = new Vector4f[MAX_REGIONS];
    /** rg{i}Rot  = (QX, QY, QZ, QW)，旋转四元数（局部 → 世界）。 */
    private static final Vector4f[] VEC_ROT = new Vector4f[MAX_REGIONS];
    /** rg{i}Ext  = (T, gust, gustFreq, 0)，软边 + 行进阵风幅度与频率。 */
    private static final Vector4f[] VEC_EXT = new Vector4f[MAX_REGIONS];

    static {
        for (int i = 0; i < MAX_REGIONS; i++) {
            VEC_POS[i] = new Vector4f();
            VEC_HALF[i] = new Vector4f();
            VEC_DIR[i] = new Vector4f(0.0F, 0.0F, 0.0F, DEFAULT_FALLOFF);
            VEC_ROT[i] = new Vector4f(0.0F, 0.0F, 0.0F, 1.0F);
            VEC_EXT[i] = new Vector4f(DEFAULT_SHELL, 0.0F, DEFAULT_GUST_FREQ, 0.0F);
        }
    }

    private static final Map<Object, Entry> PENDING = new IdentityHashMap<>();
    private static final List<Entry> BUFFER = new ArrayList<>(MAX_REGIONS);

    private static double camX;
    private static double camY;
    private static double camZ;

    private static int active;
    private static long stamp;

    private RegionRegistry() {}

    public static void beginFrame(double x, double y, double z) {
        camX = x;
        camY = y;
        camZ = z;
        PENDING.clear();
    }

    public static void submit(Object key, double x, double y, double z,
                              float hx, float hy, float hz,
                              float dx, float dy, float dz,
                              float qx, float qy, float qz, float qw,
                              float falloff, float shell, float spread, float flags,
                              float gust, float gustFreq) {
        if (key == null) {
            return;
        }

        Entry e = PENDING.get(key);

        if (e == null) {
            e = new Entry();
            PENDING.put(key, e);
        }

        e.x = x;
        e.y = y;
        e.z = z;
        e.hx = hx;
        e.hy = hy;
        e.hz = hz;
        e.dx = dx;
        e.dy = dy;
        e.dz = dz;
        e.qx = qx;
        e.qy = qy;
        e.qz = qz;
        e.qw = qw;
        e.falloff = sanitizePositive(falloff, DEFAULT_FALLOFF);
        e.shell = (shell > 0.001F && shell <= 1.0F) ? shell : DEFAULT_SHELL;
        e.spread = Float.isNaN(spread) ? 0.0F : spread;
        e.flags = flags;
        e.gust = (gust > 0.0F && !Float.isNaN(gust)) ? gust : 0.0F;
        e.gustFreq = sanitizePositive(gustFreq, DEFAULT_GUST_FREQ);
    }

    /** 排序、截断到 {@link #MAX_REGIONS}、发布成打包的 vec4 uniform 数据。 */
    public static void endFrame() {
        BUFFER.clear();
        BUFFER.addAll(PENDING.values());
        BUFFER.sort((a, b) -> Double.compare(a.dist2(), b.dist2()));

        int n = Math.min(MAX_REGIONS, BUFFER.size());

        for (int i = 0; i < MAX_REGIONS; i++) {
            if (i < n) {
                Entry e = BUFFER.get(i);

                VEC_POS[i].set((float) (e.x - camX), (float) (e.y - camY), (float) (e.z - camZ), e.flags);
                VEC_HALF[i].set(e.hx, e.hy, e.hz, e.spread);
                DX[i] = e.dx;
                DY[i] = e.dy;
                DZ[i] = e.dz;
                E[i] = e.falloff;
                VEC_ROT[i].set(e.qx, e.qy, e.qz, e.qw);
                VEC_EXT[i].set(e.shell, e.gust, e.gustFreq, 0.0F);
            } else {
                VEC_POS[i].set(0.0F, 0.0F, 0.0F, 0.0F);
                VEC_HALF[i].set(0.0F, 0.0F, 0.0F, 0.0F);
                DX[i] = 0.0F;
                DY[i] = 0.0F;
                DZ[i] = 0.0F;
                E[i] = DEFAULT_FALLOFF;
                VEC_ROT[i].set(0.0F, 0.0F, 0.0F, 1.0F);
                VEC_EXT[i].set(DEFAULT_SHELL, 0.0F, DEFAULT_GUST_FREQ, 0.0F);
            }
        }

        active = n;
        stamp = System.currentTimeMillis();
    }

    public static void clear() {
        PENDING.clear();
        active = 0;
        stamp = 0L;
    }

    private static float fade() {
        if (active <= 0) {
            return 0.0F;
        }

        long age = System.currentTimeMillis() - stamp;

        if (age <= STALE_MS) {
            return 1.0F;
        }

        float k = 1.0F - (age - STALE_MS) / (float) FADE_MS;

        return k <= 0.0F ? 0.0F : k;
    }

    public static float count() {
        return fade() <= 0.0F ? 0.0F : active;
    }

    public static Vector4f getPos(int i) { return VEC_POS[i]; }
    public static Vector4f getHalf(int i) { return VEC_HALF[i]; }
    /** 风向量带淡出：与 WaveRegistry.getB 一致，停播后平滑滑到 0。 */
    public static Vector4f getDir(int i) {
        float f = fade();

        return VEC_DIR[i].set(DX[i] * f, DY[i] * f, DZ[i] * f, E[i]);
    }
    public static Vector4f getRot(int i) { return VEC_ROT[i]; }
    public static Vector4f getExt(int i) { return VEC_EXT[i]; }

    private static float sanitizePositive(float value, float fallback) {
        return (value > 0.0F && !Float.isNaN(value)) ? value : fallback;
    }

    private static final class Entry {
        double x, y, z;
        float hx, hy, hz;
        float dx, dy, dz;
        float qx, qy, qz, qw;
        float falloff, shell, spread, flags;
        float gust, gustFreq;

        double dist2() {
            double ex = x - camX;
            double ey = y - camY;
            double ez = z - camZ;

            return ex * ex + ey * ey + ez * ez;
        }
    }
}
