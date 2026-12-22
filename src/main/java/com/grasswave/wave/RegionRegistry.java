package com.grasswave.wave;

import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 风箱数据的中转站：每帧 beginFrame → submit × N → endFrame。
 * 数据打包成 vec4（rg{i}Pos/Half/Dir/Rot/Ext/Vel + regionCount，共 25 个 uniform），
 * 支持单风箱停用 / 移出时按自身 exitFade / exitRebound 独立平滑淡出。
 */
public final class RegionRegistry {
    /** 与补丁里的 uniform 数量必须一致（rg1..rg4）。 */
    public static final int MAX_REGIONS = 4;

    private static final long STALE_MS = 250L;
    private static final long FADE_MS = 250L;
    private static final float DEFAULT_SHELL = 0.30F;
    private static final float DEFAULT_FALLOFF = 1.5F;
    private static final float DEFAULT_GUST_FREQ = 1.0F;
    private static final float REBOUND_OMEGA_MAX = 9.424778F;

    private static final float[] WX = new float[MAX_REGIONS];
    private static final float[] WY = new float[MAX_REGIONS];
    private static final float[] WZ = new float[MAX_REGIONS];
    private static final float[] FADE_SCALE = new float[MAX_REGIONS];

    /** rg{i}Pos  = (X, Y, Z, M)，相机相对中心 + flags。 */
    private static final Vector4f[] VEC_POS = new Vector4f[MAX_REGIONS];
    /** rg{i}Half = (HX, HY, HZ, S)，半长 + 扩散。 */
    private static final Vector4f[] VEC_HALF = new Vector4f[MAX_REGIONS];
    /** rg{i}Dir  = (DX, DY, DZ, E)，风向量 + 锐度。 */
    private static final Vector4f[] VEC_DIR = new Vector4f[MAX_REGIONS];
    /** rg{i}Rot  = (QX, QY, QZ, QW)，旋转四元数（局部 → 世界）。 */
    private static final Vector4f[] VEC_ROT = new Vector4f[MAX_REGIONS];
    /** rg{i}Ext  = (T, gust, gustFreq, exitRebound)，软边 + 阵风 + 离箱回弹。 */
    private static final Vector4f[] VEC_EXT = new Vector4f[MAX_REGIONS];
    /** rg{i}Vel  = (WX, WY, WZ, fadeScale * fade)，局部归一化定向尾流向量 + 淡出系数。 */
    private static final Vector4f[] VEC_VEL = new Vector4f[MAX_REGIONS];

    static {
        for (int i = 0; i < MAX_REGIONS; i++) {
            VEC_POS[i] = new Vector4f();
            VEC_HALF[i] = new Vector4f();
            VEC_DIR[i] = new Vector4f(0.0F, 0.0F, 0.0F, DEFAULT_FALLOFF);
            VEC_ROT[i] = new Vector4f(0.0F, 0.0F, 0.0F, 1.0F);
            VEC_EXT[i] = new Vector4f(DEFAULT_SHELL, 0.0F, DEFAULT_GUST_FREQ, 0.0F);
            VEC_VEL[i] = new Vector4f();
        }
    }

    private static final Map<Object, Entry> PENDING = new IdentityHashMap<>();
    private static final Map<Object, Entry> LIVE = new IdentityHashMap<>();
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
                              float gust, float gustFreq,
                              float wx, float wy, float wz,
                              float exitFade, float exitRebound) {
        if (key == null) {
            return;
        }

        Entry e = LIVE.get(key);

        if (e == null) {
            e = new Entry();
            LIVE.put(key, e);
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
        e.wx = Float.isFinite(wx) ? wx : 0.0F;
        e.wy = Float.isFinite(wy) ? wy : 0.0F;
        e.wz = Float.isFinite(wz) ? wz : 0.0F;
        e.exitFade = (exitFade > 0.0F && Float.isFinite(exitFade)) ? exitFade : 0.0F;
        e.exitRebound = (exitRebound > 0.0F && Float.isFinite(exitRebound)) ? Math.min(exitRebound, 1.0F) : 0.0F;
        e.leaving = false;
        e.leaveAge = 0.0F;
        e.fadeScale = 1.0F;

        PENDING.put(key, e);
    }

    /** 更新淡出残影、排序截断到 {@link #MAX_REGIONS}、发布成打包的 vec4 uniform 数据。 */
    public static void endFrame(double dt, boolean resetFade) {
        Iterator<Map.Entry<Object, Entry>> it = LIVE.entrySet().iterator();

        while (it.hasNext()) {
            Map.Entry<Object, Entry> pair = it.next();

            if (PENDING.containsKey(pair.getKey())) {
                continue;
            }

            Entry e = pair.getValue();

            if (resetFade || e.exitFade <= 1.0E-4F) {
                it.remove();
                continue;
            }

            e.leaving = true;
            e.leaveAge += (float) Math.max(dt, 0.0);

            float s = e.leaveAge / e.exitFade;

            if (s >= 1.0F) {
                it.remove();
                continue;
            }

            float win = 1.0F - s * s;

            win *= win;

            float decay = (float) Math.exp(-2.4 * s) * win;
            boolean isReplace = (((int) e.flags) & 4) != 0;

            if (isReplace || e.exitRebound <= 1.0E-5F) {
                e.fadeScale = decay * (1.0F + 2.4F * s);
            } else {
                float om = REBOUND_OMEGA_MAX * e.exitRebound;

                e.fadeScale = decay * (float) (Math.cos(om * s) + (2.4 / om) * Math.sin(om * s));
            }

            if (dt > 0.0) {
                float atten = (float) Math.exp(-dt * 4.0 / e.exitFade);

                e.wx *= atten;
                e.wy *= atten;
                e.wz *= atten;
            }
        }

        BUFFER.clear();
        BUFFER.addAll(LIVE.values());
        BUFFER.sort((a, b) -> {
            int cmp = Boolean.compare(a.leaving, b.leaving);

            return cmp != 0 ? cmp : Double.compare(a.dist2(), b.dist2());
        });

        int n = Math.min(MAX_REGIONS, BUFFER.size());

        for (int i = 0; i < MAX_REGIONS; i++) {
            if (i < n) {
                Entry e = BUFFER.get(i);
                float gustEff = e.leaving ? e.gust * Math.max(0.0F, e.fadeScale) : e.gust;

                VEC_POS[i].set((float) (e.x - camX), (float) (e.y - camY), (float) (e.z - camZ), e.flags);
                VEC_HALF[i].set(e.hx, e.hy, e.hz, e.spread);
                VEC_DIR[i].set(e.dx, e.dy, e.dz, e.falloff);
                VEC_ROT[i].set(e.qx, e.qy, e.qz, e.qw);
                VEC_EXT[i].set(e.shell, gustEff, e.gustFreq, e.exitRebound);
                WX[i] = e.wx;
                WY[i] = e.wy;
                WZ[i] = e.wz;
                FADE_SCALE[i] = e.fadeScale;
            } else {
                VEC_POS[i].set(0.0F, 0.0F, 0.0F, 0.0F);
                VEC_HALF[i].set(0.0F, 0.0F, 0.0F, 0.0F);
                VEC_DIR[i].set(0.0F, 0.0F, 0.0F, DEFAULT_FALLOFF);
                VEC_ROT[i].set(0.0F, 0.0F, 0.0F, 1.0F);
                VEC_EXT[i].set(DEFAULT_SHELL, 0.0F, DEFAULT_GUST_FREQ, 0.0F);
                WX[i] = 0.0F;
                WY[i] = 0.0F;
                WZ[i] = 0.0F;
                FADE_SCALE[i] = 0.0F;
            }
        }

        active = n;
        stamp = System.currentTimeMillis();
    }

    public static void clear() {
        PENDING.clear();
        LIVE.clear();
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
    public static Vector4f getDir(int i) { return VEC_DIR[i]; }
    public static Vector4f getRot(int i) { return VEC_ROT[i]; }
    public static Vector4f getExt(int i) { return VEC_EXT[i]; }
    /** 尾流向量 + 淡出权重（停用 / 停播时叠加与替换模式均按此权重平滑退出）。 */
    public static Vector4f getVel(int i) {
        return VEC_VEL[i].set(WX[i], WY[i], WZ[i], FADE_SCALE[i] * fade());
    }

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
        float wx, wy, wz;
        float exitFade, exitRebound;
        boolean leaving;
        float leaveAge;
        float fadeScale = 1.0F;

        double dist2() {
            double ex = x - camX;
            double ey = y - camY;
            double ez = z - camZ;

            return ex * ex + ey * ey + ez * ez;
        }
    }
}
