package com.grasswave.client.wave;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Form 在世界里的真实原点 / 缩放 / 旋转，靠**反解 MC 的视图矩阵**得到。
 *
 * ★ 1.20.1 的渲染链（读字节码确认）：
 *   GameRenderer.renderWorld:  stack.multiply(Rx(camera.pitch)); stack.multiply(Ry(camera.yaw + 180));
 *   EntityRenderDispatcher:    stack.translate(x - camX, y - camY, z - camZ);
 *   BBS FormRenderer:          applyTransform(form.translate → rotate → scale)
 *   即 form 看到的 M = V × T(相机相对) × 实体旋转 × form。
 *   把 M 直接当世界坐标 = 相机相对 + 带视图旋转（实测：风球风箱全废）；
 *   自己猜 actor 旋转（Ry(180 - yaw)）= MC 并不在这里乘，X/Z 一直镜像。
 * 唯一正确做法：E = V⁻¹ × M —— 平移给原点、三轴列长给缩放、归一化 3×3 给旋转，全都不带任何猜测。
 */
public final class FormWorldCache {
    /** 超过这个时间没刷新就当过期（form 出屏后回落到实体位置，忽略 translate）。 */
    private static final long STALE_MS = 500L;
    private static final float DEG = (float) (Math.PI / 180.0);

    private static final Map<Form, Entry> CACHE = new IdentityHashMap<>();

    private FormWorldCache() {}

    /** 只在世界渲染（非 UI/预览）时调用。 */
    public static void update(Form form, FormRenderingContext context) {
        if (form == null || context == null || context.stack == null) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        Camera camera = client == null || client.gameRenderer == null ? null : client.gameRenderer.getCamera();

        if (camera == null || context.ui || context.modelRenderer) {
            return;
        }

        Matrix4f view = new Matrix4f()
            .rotationX(camera.getPitch() * DEG)
            .rotateY((camera.getYaw() + 180.0F) * DEG);

        Matrix4f m = new Matrix4f(new Matrix4f(view).invert())
            .mul(context.stack.peek().getPositionMatrix());

        Entry e = CACHE.get(form);

        if (e == null) {
            e = new Entry();
            CACHE.put(form, e);
        }

        e.x = m.m30() + camera.getPos().x;
        e.y = m.m31() + camera.getPos().y;
        e.z = m.m32() + camera.getPos().z;
        e.sx = len(m.m00(), m.m01(), m.m02());
        e.sy = len(m.m10(), m.m11(), m.m12());
        e.sz = len(m.m20(), m.m21(), m.m22());

        if (e.sx > 1.0E-5F && e.sy > 1.0E-5F && e.sz > 1.0E-5F) {
            /* 去掉缩放后取旋转（列归一化 → 四元数） */
            Matrix3f basis = new Matrix3f(m)
                .scale(1.0F / e.sx, 1.0F / e.sy, 1.0F / e.sz);

            basis.getNormalizedRotation(e.rot);
        } else {
            e.rot.identity();
        }

        e.time = System.currentTimeMillis();

        if (CACHE.size() > 64) {
            prune();
        }
    }

    /** 新鲜的话返回真实变换，否则 null（调用方回落到实体位置）。 */
    public static Entry get(Form form) {
        if (form == null) {
            return null;
        }

        Entry e = CACHE.get(form);

        if (e == null || System.currentTimeMillis() - e.time > STALE_MS) {
            return null;
        }

        return e;
    }

    /** 供渲染器用：世界方向转成 form 的模型空间方向（箭头要用）。 */
    public static void toModel(Form form, Vector3f dir) {
        Entry e = get(form);

        if (e != null) {
            e.rot.conjugate().transform(dir);
        }
    }

    private static void prune() {
        long now = System.currentTimeMillis();

        CACHE.entrySet().removeIf(entry -> now - entry.getValue().time > STALE_MS);
    }

    private static float len(float x, float y, float z) {
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    public static final class Entry {
        public double x;
        public double y;
        public double z;
        public float sx = 1.0F;
        public float sy = 1.0F;
        public float sz = 1.0F;
        /** 模型 → 世界。 */
        public final Quaternionf rot = new Quaternionf();
        long time;
    }
}
