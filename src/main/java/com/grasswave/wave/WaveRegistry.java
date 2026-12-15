package com.grasswave.wave;

import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 风球数据的中转站：每帧 beginFrame → submit × N → endFrame。
 * 数据打包成 vec4（wave{i}A/B + waveCount，共 17 个 uniform）供 Iris 每帧读取。
 */
public final class WaveRegistry {
    /** 与补丁里的 uniform 数量必须一致（wave1..wave8）。 */
    public static final int MAX = 8;

    private static final long STALE_MS = 250L;
    private static final long FADE_MS = 250L;
    private static final float DEFAULT_SHELL = 0.30F;

    private static final float[] S = new float[MAX];
    private static final float[] E = new float[MAX];
    private static final float[] T = new float[MAX];
    private static final float[] SPD = new float[MAX];

    /** wave{i}A = (X, Y, Z, R)，相机相对坐标 + 半径。 */
    private static final Vector4f[] VEC_A = new Vector4f[MAX];
    /** wave{i}B = (S * fade, E, T, Spd * fade)。 */
    private static final Vector4f[] VEC_B = new Vector4f[MAX];

    static {
        for (int i = 0; i < MAX; i++) {
            VEC_A[i] = new Vector4f();
            VEC_B[i] = new Vector4f(0.0F, 1.0F, DEFAULT_SHELL, 0.0F);
        }
    }

    private static final Map<Object, Entry> PENDING = new IdentityHashMap<>();
    private static final List<Entry> BUFFER = new ArrayList<>(MAX);

    private static double camX;
    private static double camY;
    private static double camZ;

    private static int active;
    private static long stamp;

    private WaveRegistry() {}

    public static void beginFrame(double x, double y, double z) {
        camX = x;
        camY = y;
        camZ = z;
        PENDING.clear();
    }

    public static void submit(Object key, double x, double y, double z, float radius, float strength, float falloff,
                              float shell, float frontSpeed) {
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
        e.radius = radius;
        e.strength = strength;
        e.falloff = falloff;
        e.shell = (shell > 0.001F && shell <= 1.0F) ? shell : DEFAULT_SHELL;
        e.speed = (frontSpeed > 0.0F && !Float.isNaN(frontSpeed)) ? frontSpeed : 0.0F;
    }

    /** 排序、截断到 {@code max} 个、发布成打包的 vec4 uniform 数据。 */
    public static void endFrame(int max) {
        BUFFER.clear();
        BUFFER.addAll(PENDING.values());
        BUFFER.sort((a, b) -> Double.compare(a.dist2(), b.dist2()));

        int n = Math.min(Math.min(max, MAX), BUFFER.size());

        for (int i = 0; i < MAX; i++) {
            if (i < n) {
                Entry e = BUFFER.get(i);

                VEC_A[i].set((float) (e.x - camX), (float) (e.y - camY), (float) (e.z - camZ), e.radius);
                S[i] = e.strength;
                E[i] = e.falloff;
                T[i] = e.shell;
                SPD[i] = e.speed;
            } else {
                VEC_A[i].set(0.0F, 0.0F, 0.0F, 0.0F);
                S[i] = 0.0F;
                E[i] = 1.0F;
                T[i] = DEFAULT_SHELL;
                SPD[i] = 0.0F;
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

    public static Vector4f getA(int i) {
        return VEC_A[i];
    }

    /** 强度与波前速度带淡出，停播后平滑收风。 */
    public static Vector4f getB(int i) {
        float f = fade();

        return VEC_B[i].set(S[i] * f, E[i], T[i], SPD[i] * f);
    }

    private static final class Entry {
        double x, y, z;
        float radius, strength, falloff, shell, speed;

        double dist2() {
            double dx = x - camX;
            double dy = y - camY;
            double dz = z - camZ;

            return dx * dx + dy * dy + dz * dz;
        }
    }
}
