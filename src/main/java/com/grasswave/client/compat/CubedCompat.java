package com.grasswave.client.compat;

import java.lang.reflect.Method;

/**
 * BBS Cubed 兼容层：反射读它的「IRL」可见性开关（静态方法、不持久化 + 面板右键菜单切换）。
 * 三种情况一律视为可见：没装 Cubed、反射失败、结果不是 Boolean。结果缓存 500ms，
 * 免得每个风球每帧都反射一次（右键点一下最多 0.5 秒才生效，够用）。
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
