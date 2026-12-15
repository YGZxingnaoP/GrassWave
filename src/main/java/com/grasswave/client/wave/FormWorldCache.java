package com.grasswave.client.wave;

import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Form 在世界里的真实原点 / 缩放 / 旋转，通过反解 MC 相机视图矩阵得到：E = V⁻¹ × M。
 *
 * - 以 (entity, form) 双层索引，隔离多 Actor 复用同一 Form。
 * - 分解 3×3 基底时执行 Gram-Schmidt 正交化并修正 det < 0 负缩放镜像，保证四元数合法。
 * - toModel() 使用 transformInverse()，绝不原地篡改缓存中的四元数。
 */
public final class FormWorldCache {
    private static final long STALE_MS = 500L;
    private static final float DEG = (float) (Math.PI / 180.0);
    private static final Object NO_ENTITY = new Object();

    private static final Map<Object, Map<Form, Entry>> CACHE = new IdentityHashMap<>();

    private FormWorldCache() {}

    /** 只在世界渲染（非 UI / 预览）时调用。 */
    public static void update(Form form, FormRenderingContext context) {
        if (form == null || context == null || context.stack == null) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        Camera camera = client == null || client.gameRenderer == null ? null : client.gameRenderer.getCamera();

        if (camera == null || context.ui || context.modelRenderer) {
            return;
        }

        Matrix4f invView = new Matrix4f()
            .rotationX(camera.getPitch() * DEG)
            .rotateY((camera.getYaw() + 180.0F) * DEG)
            .invert();

        Matrix4f m = invView.mul(context.stack.peek().getPositionMatrix());
        Object entityKey = context.entity != null ? context.entity : NO_ENTITY;
        Map<Form, Entry> byForm = CACHE.computeIfAbsent(entityKey, k -> new IdentityHashMap<>());
        Entry e = byForm.get(form);

        if (e == null) {
            e = new Entry();
            byForm.put(form, e);
        }

        decompose(m, camera.getPos().x, camera.getPos().y, camera.getPos().z, e);
        e.time = System.currentTimeMillis();

        if (CACHE.size() > 64) {
            prune();
        }
    }

    /** 将 4×4 仿射矩阵分解为世界原点、三轴缩放与合法 SO(3) 旋转四元数（局部 → 世界）。 */
    public static void decompose(Matrix4f m, double offsetX, double offsetY, double offsetZ, Entry out) {
        out.x = m.m30() + offsetX;
        out.y = m.m31() + offsetY;
        out.z = m.m32() + offsetZ;

        Vector3f cx = new Vector3f(m.m00(), m.m01(), m.m02());
        Vector3f cy = new Vector3f(m.m10(), m.m11(), m.m12());
        Vector3f cz = new Vector3f(m.m20(), m.m21(), m.m22());

        out.sx = cx.length();
        out.sy = cy.length();
        out.sz = cz.length();

        if (out.sx <= 1.0E-5F || out.sy <= 1.0E-5F || out.sz <= 1.0E-5F) {
            out.rot.identity();

            return;
        }

        cx.div(out.sx);
        cy.div(out.sy);
        cz.div(out.sz);

        /* Gram-Schmidt 正交化，抵消父级非等比缩放 + 旋转带来的切变 */
        cy.fma(-cy.dot(cx), cx);

        if (cy.lengthSquared() <= 1.0E-8F) {
            out.rot.identity();

            return;
        }

        cy.normalize();
        cz.fma(-cz.dot(cx), cx);
        cz.fma(-cz.dot(cy), cy);

        if (cz.lengthSquared() <= 1.0E-8F) {
            cz.set(cx).cross(cy);
        } else {
            cz.normalize();
        }

        /* 负缩放（镜像）会使 det < 0，翻转一轴恢复右手系 SO(3) */
        if (new Vector3f(cx).cross(cy).dot(cz) < 0.0F) {
            cx.negate();
        }

        Matrix3f basis = new Matrix3f(
            cx.x, cx.y, cx.z,
            cy.x, cy.y, cy.z,
            cz.x, cz.y, cz.z
        );

        basis.getNormalizedRotation(out.rot);
    }

    /** 新鲜的话返回真实变换，否则 null。 */
    public static Entry get(IEntity entity, Form form) {
        if (form == null) {
            return null;
        }

        Object entityKey = entity != null ? entity : NO_ENTITY;
        Map<Form, Entry> byForm = CACHE.get(entityKey);

        if (byForm == null) {
            return null;
        }

        Entry e = byForm.get(form);

        if (e == null || System.currentTimeMillis() - e.time > STALE_MS) {
            return null;
        }

        return e;
    }

    /** 世界方向 → 模型空间方向（只读，不修改缓存的 e.rot）。 */
    public static void toModel(IEntity entity, Form form, Vector3f dir) {
        Entry e = get(entity, form);

        if (e != null) {
            e.rot.transformInverse(dir);
        }
    }

    private static void prune() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<Object, Map<Form, Entry>>> outer = CACHE.entrySet().iterator();

        while (outer.hasNext()) {
            Map<Form, Entry> byForm = outer.next().getValue();

            byForm.entrySet().removeIf(entry -> now - entry.getValue().time > STALE_MS);

            if (byForm.isEmpty()) {
                outer.remove();
            }
        }
    }

    public static final class Entry {
        public double x;
        public double y;
        public double z;
        public float sx = 1.0F;
        public float sy = 1.0F;
        public float sz = 1.0F;
        /** 模型局部 → 世界。 */
        public final Quaternionf rot = new Quaternionf();
        long time;
    }
}
