package com.grasswave.client.render;

import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Consumer;

/**
 * 参考线几何（有厚度的环带 + 方管），风球与风箱共用。
 *
 * 不用 RenderLayer.getLines()：1px 线一开光影就被 Iris 覆盖，线宽也常被钳到 1。
 * 轴线不用 Draw.fillBoxTo：它的 yaw/pitch 约定把方向的 Z 分量镜像（实画 (x,y,-z)/len），
 * Z 轴会戳到球外面；这里自己发顶点。
 */
public final class WindSphereGuideRenderer {
    public static final int CIRCLE_SEGMENTS = 48;
    public static final float WIRE_ALPHA = 0.92F;
    public static final float AXIS_ALPHA = 0.75F;

    /* 线粗 t = clamp(r * RATIO, MIN, MAX)（格）：r=1 → 0.008、r=3 → 0.0165、r=10 → 0.05 */
    public static final float THICKNESS_RATIO = 0.0055F;
    public static final float THICKNESS_MIN = 0.008F;
    public static final float THICKNESS_MAX = 0.05F;

    private WindSphereGuideRenderer() {}

    public static float thickness(float radius) {
        return clamp(radius * THICKNESS_RATIO, THICKNESS_MIN, THICKNESS_MAX);
    }

    /** 开一个 POSITION_COLOR 批次 → 发几何 → 提交，GL 状态成对保存/恢复（两个渲染器共用）。 */
    public static void withBuffer(Consumer<BufferBuilder> body) {
        GuideGlState old = GuideGlState.capture();

        try {
            old.applyDrawing();

            BufferBuilder builder = Tessellator.getInstance().getBuffer();

            builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
            body.accept(builder);
            BufferRenderer.drawWithGlobalProgram(builder.end());
        } catch (Throwable ignored) {
            /* 参考线是纯装饰：画失败绝不能影响正常渲染 */
        } finally {
            old.restore();
        }
    }

    /** 点球：3 个环 + 3 条过中心的轴。 */
    public static void renderPointSphere(MatrixStack stack, Color color, float radius) {
        if (stack == null || color == null) {
            return;
        }

        float r = Math.max(radius, 0.05F);
        float t = thickness(r);

        withBuffer(b -> {
            ringEllipse(b, stack, 0, r, r, r, t, color);
            ringEllipse(b, stack, 1, r, r, r, t, color);
            ringEllipse(b, stack, 2, r, r, r, t, color);
            axis(b, stack, -r, 0.0F, 0.0F, r, 0.0F, 0.0F, t, color);
            axis(b, stack, 0.0F, -r, 0.0F, 0.0F, r, 0.0F, t, color);
            axis(b, stack, 0.0F, 0.0F, -r, 0.0F, 0.0F, r, t, color);
        });
    }

    /**
     * 椭圆环带：每段 2 个三角形（内1 外1 外2 / 内1 外2 内2），共 {@link #CIRCLE_SEGMENTS} 段。
     * 环上点按 (sin·u, cos·v) 取，厚度沿该点的径向偏 t/2 —— 正圆时与原实现逐位一致。
     *
     * @param axis 0 = YZ 平面、1 = XZ 平面、2 = XY 平面
     */
    public static void ringEllipse(BufferBuilder builder, MatrixStack stack, int axis, float rx, float ry, float rz, float thickness, Color color) {
        float u;
        float v;

        if (axis == 0) {
            u = ry;
            v = rz;
        } else if (axis == 1) {
            u = rx;
            v = rz;
        } else {
            u = rx;
            v = ry;
        }

        if (u <= 1.0E-4F && v <= 1.0E-4F) {
            return;
        }

        Matrix4f m = stack.peek().getPositionMatrix();
        float halfT = thickness * 0.5F;

        for (int i = 0; i < CIRCLE_SEGMENTS; i++) {
            double a1 = (Math.PI * 2.0) * i / (double) CIRCLE_SEGMENTS;
            double a2 = (Math.PI * 2.0) * (i + 1) / (double) CIRCLE_SEGMENTS;

            float s1 = (float) Math.sin(a1);
            float c1 = (float) Math.cos(a1);
            float s2 = (float) Math.sin(a2);
            float c2 = (float) Math.cos(a2);

            float p1 = s1 * u;
            float q1 = c1 * v;
            float p2 = s2 * u;
            float q2 = c2 * v;
            float l1 = (float) Math.sqrt(p1 * p1 + q1 * q1);
            float l2 = (float) Math.sqrt(p2 * p2 + q2 * q2);

            if (l1 < 1.0E-4F || l2 < 1.0E-4F) {
                continue;
            }

            float i1 = Math.max(l1 - halfT, 0.0F) / l1;
            float o1 = (l1 + halfT) / l1;
            float i2 = Math.max(l2 - halfT, 0.0F) / l2;
            float o2 = (l2 + halfT) / l2;

            plane(builder, m, axis, p1 * i1, q1 * i1, color, WIRE_ALPHA);
            plane(builder, m, axis, p1 * o1, q1 * o1, color, WIRE_ALPHA);
            plane(builder, m, axis, p2 * o2, q2 * o2, color, WIRE_ALPHA);

            plane(builder, m, axis, p1 * i1, q1 * i1, color, WIRE_ALPHA);
            plane(builder, m, axis, p2 * o2, q2 * o2, color, WIRE_ALPHA);
            plane(builder, m, axis, p2 * i2, q2 * i2, color, WIRE_ALPHA);
        }
    }

    /**
     * 有厚度的方管（A → B）：4 个侧面 × 2 三角形，不要端盖（管壁只有 t/2 宽，断面看不见）。
     * 自己算正交基，不经过 Draw.fillBoxTo（原因见类注释）。
     */
    public static void axis(BufferBuilder builder, MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float t, Color color) {
        Vector3f d = new Vector3f(x2 - x1, y2 - y1, z2 - z1);

        if (d.lengthSquared() < 1.0E-12F) {
            return;
        }

        d.normalize();

        Vector3f helper = Math.abs(d.y) < 0.9F ? new Vector3f(0.0F, 1.0F, 0.0F) : new Vector3f(1.0F, 0.0F, 0.0F);
        Vector3f u = new Vector3f(d).cross(helper).normalize();
        Vector3f v = new Vector3f(d).cross(u).normalize();

        float h = t * 0.5F;
        float[][] signs = { { 1.0F, 1.0F }, { 1.0F, -1.0F }, { -1.0F, -1.0F }, { -1.0F, 1.0F } };
        float[] ox = new float[4];
        float[] oy = new float[4];
        float[] oz = new float[4];

        for (int i = 0; i < 4; i++) {
            float su = signs[i][0] * h;
            float sv = signs[i][1] * h;

            ox[i] = u.x * su + v.x * sv;
            oy[i] = u.y * su + v.y * sv;
            oz[i] = u.z * su + v.z * sv;
        }

        Matrix4f m = stack.peek().getPositionMatrix();

        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;

            vertex(builder, m, x1 + ox[i], y1 + oy[i], z1 + oz[i], color, AXIS_ALPHA);
            vertex(builder, m, x1 + ox[j], y1 + oy[j], z1 + oz[j], color, AXIS_ALPHA);
            vertex(builder, m, x2 + ox[j], y2 + oy[j], z2 + oz[j], color, AXIS_ALPHA);

            vertex(builder, m, x1 + ox[i], y1 + oy[i], z1 + oz[i], color, AXIS_ALPHA);
            vertex(builder, m, x2 + ox[j], y2 + oy[j], z2 + oz[j], color, AXIS_ALPHA);
            vertex(builder, m, x2 + ox[i], y2 + oy[i], z2 + oz[i], color, AXIS_ALPHA);
        }
    }

    /** 平面内两点 → 世界三轴（axis 0 走 YZ、1 走 XZ、2 走 XY）。 */
    private static void plane(BufferBuilder builder, Matrix4f m, int axis, float p, float q, Color color, float alpha) {
        if (axis == 0) {
            vertex(builder, m, 0.0F, p, q, color, alpha);
        } else if (axis == 1) {
            vertex(builder, m, p, 0.0F, q, color, alpha);
        } else {
            vertex(builder, m, p, q, 0.0F, color, alpha);
        }
    }

    private static void vertex(BufferBuilder builder, Matrix4f m, float x, float y, float z, Color color, float alpha) {
        builder.vertex(m, x, y, z).color(color.r, color.g, color.b, alpha).next();
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
