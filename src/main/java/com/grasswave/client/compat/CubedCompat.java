package com.grasswave.client.compat;

import java.lang.reflect.Method;

/**
 * BBS Cubed 兼容层：读它的「IRL」可见性开关。
 *
 * Cubed 的开关是 {@code gbeic.bbsplusplus.ui.film.FilmVisibilityController.isIrlVisible()}：
 * 静态方法、**不持久化**（每次启动重置为 true），由光影面板右键菜单的「IRL」项切换。
 * IRL 自己也是被 Cubed 用 mixin 打断实现的（{@code IRLiteGuideVisibilityMixin}），
 * 我们不去 mixin Cubed 的类，只用反射读一下这个静态查询方法。
 *
 * 三条铁律：
 *   1. 没有 Cubed（ClassNotFoundException / NoSuchMethodException）→ 视为可见；
 *   2. 反射抛任何异常 → 视为可见；
 *   3. 结果缓存 ~500ms，免得每个风球每帧都反射一次（右键点一下最多 0.5 秒才生效，够用）。
 */
public final class CubedCompat {
    private static final String CONTROLLER = "gbeic.bbsplusplus.ui.film.FilmVisibilityController";
    private static final long CACHE_MS = 500L;

    private static Method isIrlVisible;
    private static boolean resolved;
    private static long lastCheck;
    private static boolean cached = true;

    private CubedCompat() {}

    public static boolean isIrlVisible() {
        long now = System.currentTimeMillis();

        if (now - lastCheck < CACHE_MS) {
            return cached;
        }

        lastCheck = now;
        cached = query();

        return cached;
    }

    private static boolean query() {
        try {
            Method method = resolve();

            if (method == null) {
                return true;
            }

            Object result = method.invoke(null);

            return !(result instanceof Boolean) || (Boolean) result;
        } catch (Throwable t) {
            return true;
        }
    }

    private static Method resolve() {
        if (resolved) {
            return isIrlVisible;
        }

        resolved = true;

        try {
            isIrlVisible = Class.forName(CONTROLLER).getMethod("isIrlVisible");
            isIrlVisible.setAccessible(true);
        } catch (Throwable t) {
            isIrlVisible = null;
        }

        return isIrlVisible;
    }
}
