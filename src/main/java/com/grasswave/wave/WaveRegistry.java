package com.grasswave.wave;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 风球数据的中转站。
 *
 * 每帧由 {@code FilmWindCollector} 重建一次：
 * <pre>
 *   beginFrame(相机) → submit(球…) × N → endFrame(上限)
 * </pre>
 * Iris 的 uniform supplier 从这里读数组。
 *
 * 设计要点：
 * - **每帧重建**，不做"多久没提交就过期"的猜测：只要胶片在渲染，数据就是新的；
 *   胶片停了（RENDER_AFTER 不再触发）超过 {@link #STALE_MS} 就自动归零。
 * - 以 form/实体实例本身为键（IdentityHashMap），不会像 identityHashCode 那样撞车。
 * - 传给 shader 的是**相机相对坐标**，避免远离原点时 float 精度把球糊掉。
 * - 重叠时各球力矢量相加（在 shader 里做），这里只负责"取最近的 N 个"。
 */
public final class WaveRegistry {
    /** 与补丁里的 uniform 数量必须一致（wave1..wave8）。 */
    public static final int MAX = 8;

    /** 超过这么久没被重建就视为"胶片停了"，开始淡出。 */
    private static final long STALE_MS = 250L;

    /** 淡出时长：胶片停渲染（开菜单 / 暂停 / 切场景）时风球平滑收掉，而不是"啪"一下没风。 */
    private static final long FADE_MS = 250L;

    private static final float[] X = new float[MAX];
    private static final float[] Y = new float[MAX];
    private static final float[] Z = new float[MAX];
    private static final float[] R = new float[MAX];
    private static final float[] S = new float[MAX];
    private static final float[] E = new float[MAX];
    private static final float[] T = new float[MAX];
    /** 波前速度（格/秒，标量）= |球心速度| + |半径变化率|。
     *  用它把"回落时间 τ"折算成"内侧回落带宽度"，全程连续，不会像逐 tick 速度那样跳。 */
    private static final float[] SPD = new float[MAX];

    /** shell 无效（<=0 / NaN）时的兜底值，与补丁里的 GW_SHELL 一致。 */
    private static final float DEFAULT_SHELL = 0.30F;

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

    public static void submit(Object key, double x, double y, double z, float radius, float strength, float falloff, float shell,
                              float frontSpeed) {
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

    /** 排序、截断到 {@code max} 个、发布成相机相对的 float。 */
    public static void endFrame(int max) {
        BUFFER.clear();
        BUFFER.addAll(PENDING.values());
        BUFFER.sort((a, b) -> Double.compare(a.dist2(), b.dist2()));

        int n = Math.min(Math.min(max, MAX), BUFFER.size());

        for (int i = 0; i < MAX; i++) {
            if (i < n) {
                Entry e = BUFFER.get(i);

                X[i] = (float) (e.x - camX);
                Y[i] = (float) (e.y - camY);
                Z[i] = (float) (e.z - camZ);
                R[i] = e.radius;
                S[i] = e.strength;
                E[i] = e.falloff;
                T[i] = e.shell;
                SPD[i] = e.speed;
            } else {
                X[i] = 0.0F;
                Y[i] = 0.0F;
                Z[i] = 0.0F;
                R[i] = 0.0F;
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
    public static float getR(int i) { return R[i]; }

    /** 强度带淡出：球数不变、强度滑到 0，shader 侧的 smoothstep 权重也跟着滑，视觉上没有跳变。 */
    public static float getS(int i) { return S[i] * fade(); }

    public static float getE(int i) { return E[i]; }

    /** 壳层厚度（相对半径）。 */
    public static float getT(int i) { return T[i]; }

    /** 波前速度（格/秒，标量）。 */
    public static float getSPD(int i) { return SPD[i] * fade(); }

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
