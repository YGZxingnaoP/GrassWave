package com.grasswave.wave;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 风箱数据的中转站，结构与 {@link WaveRegistry} 一致：每帧 beginFrame → submit × N → endFrame。
 * - 每帧重建；胶片停渲染超过 STALE_MS 后风向强度在 FADE_MS 内平滑淡出到 0，最后 count() 归零。
 * - IdentityHashMap 以 form/实体实例为键，不会撞车。
 * - 推给 shader 的是相机相对坐标，远离原点时不丢精度。
 * - endFrame 只保留离相机最近的 {@link #MAX_REGIONS} 个，其余槽位清零（HX=HY=HZ=0）。
 */
public final class RegionRegistry {
    /** 与补丁里的 uniform 数量必须一致（rg1..rg4）。 */
    public static final int MAX_REGIONS = 4;

    private static final long STALE_MS = 250L;
    private static final long FADE_MS = 250L;
    /** shell 无效（<=0 / NaN）时的兜底值，与补丁里的 GW_SHELL 一致。 */
    private static final float DEFAULT_SHELL = 0.30F;
    private static final float DEFAULT_FALLOFF = 1.5F;

    private static final float[] X = new float[MAX_REGIONS];
    private static final float[] Y = new float[MAX_REGIONS];
    private static final float[] Z = new float[MAX_REGIONS];
    private static final float[] HX = new float[MAX_REGIONS];
    private static final float[] HY = new float[MAX_REGIONS];
    private static final float[] HZ = new float[MAX_REGIONS];
    private static final float[] DX = new float[MAX_REGIONS];
    private static final float[] DY = new float[MAX_REGIONS];
    private static final float[] DZ = new float[MAX_REGIONS];
    private static final float[] E = new float[MAX_REGIONS];
    private static final float[] T = new float[MAX_REGIONS];
    private static final float[] S = new float[MAX_REGIONS];
    private static final float[] M = new float[MAX_REGIONS];
    /* 旋转四元数（世界 ← 箱子局部）：form / actor 转了，箱子就跟着转 */
    private static final float[] QX = new float[MAX_REGIONS];
    private static final float[] QY = new float[MAX_REGIONS];
    private static final float[] QZ = new float[MAX_REGIONS];
    private static final float[] QW = new float[MAX_REGIONS];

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
                              float falloff, float shell, float spread, float flags) {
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
        e.falloff = sanitize(falloff, DEFAULT_FALLOFF);
        e.shell = (shell > 0.001F && shell <= 1.0F) ? shell : DEFAULT_SHELL;
        e.spread = Float.isNaN(spread) ? 0.0F : spread;
        e.flags = flags;
    }

    /** 排序、截断到 {@link #MAX_REGIONS}、发布成相机相对的 float。 */
    public static void endFrame() {
        BUFFER.clear();
        BUFFER.addAll(PENDING.values());
        BUFFER.sort((a, b) -> Double.compare(a.dist2(), b.dist2()));

        int n = Math.min(MAX_REGIONS, BUFFER.size());

        for (int i = 0; i < MAX_REGIONS; i++) {
            if (i < n) {
                Entry e = BUFFER.get(i);

                X[i] = (float) (e.x - camX);
                Y[i] = (float) (e.y - camY);
                Z[i] = (float) (e.z - camZ);
                HX[i] = e.hx;
                HY[i] = e.hy;
                HZ[i] = e.hz;
                DX[i] = e.dx;
                DY[i] = e.dy;
                DZ[i] = e.dz;
                E[i] = e.falloff;
                T[i] = e.shell;
                S[i] = e.spread;
                QX[i] = e.qx;
                QY[i] = e.qy;
                QZ[i] = e.qz;
                QW[i] = e.qw;
                M[i] = e.flags;
            } else {
                X[i] = 0.0F;
                Y[i] = 0.0F;
                Z[i] = 0.0F;
                HX[i] = 0.0F;
                HY[i] = 0.0F;
                HZ[i] = 0.0F;
                DX[i] = 0.0F;
                DY[i] = 0.0F;
                DZ[i] = 0.0F;
                E[i] = DEFAULT_FALLOFF;
                T[i] = DEFAULT_SHELL;
                S[i] = 0.0F;
                QX[i] = 0.0F;
                QY[i] = 0.0F;
                QZ[i] = 0.0F;
                QW[i] = 1.0F;
                M[i] = 0.0F;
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

    /** 1 = 数据新鲜；胶片停渲染后在 FADE_MS 内滑到 0。 */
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

    public static float getX(int i) { return X[i]; }
    public static float getY(int i) { return Y[i]; }
    public static float getZ(int i) { return Z[i]; }
    public static float getHX(int i) { return HX[i]; }
    public static float getHY(int i) { return HY[i]; }
    public static float getHZ(int i) { return HZ[i]; }
    /** 风向量带淡出：与 WaveRegistry.getS 一致，停播后平滑滑到 0，不再硬切。 */
    public static float getDX(int i) { return DX[i] * fade(); }
    public static float getDY(int i) { return DY[i] * fade(); }
    public static float getDZ(int i) { return DZ[i] * fade(); }
    public static float getE(int i) { return E[i]; }
    public static float getT(int i) { return T[i]; }
    public static float getS(int i) { return S[i]; }
    public static float getQX(int i) { return QX[i]; }
    public static float getQY(int i) { return QY[i]; }
    public static float getQZ(int i) { return QZ[i]; }
    public static float getQW(int i) { return QW[i]; }
    public static float getM(int i) { return M[i]; }

    private static float sanitize(float value, float fallback) {
        return (value > 0.0F && !Float.isNaN(value)) ? value : fallback;
    }

    private static final class Entry {
        double x, y, z;
        float hx, hy, hz, dx, dy, dz, qx, qy, qz, qw, falloff, shell, spread, flags;

        double dist2() {
            double dx = x - camX;
            double dy = y - camY;
            double dz = z - camZ;

            return dx * dx + dy * dy + dz * dz;
        }
    }
}
