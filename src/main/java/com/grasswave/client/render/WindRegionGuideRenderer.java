package com.grasswave.client.render;

import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;

/**
 * 风箱参考线：方状 12 条边 + 3 条过中心轴，球状 3 个椭球环 + 3 轴，外加减一根风向箭头。
 *
 * 一律走 {@link WindSphereGuideRenderer#axis}：{@code Draw.fillBoxTo} 会把方向的 Z 分量镜像
 * （实画 (x,y,-z)/len），用它画 Z 向的边会戳到箱子外面。
 */
public final class WindRegionGuideRenderer {
    public static final Color COLOR = new Color(0.75F, 0.95F, 0.55F);
    /** 替换模式加亮：一眼看出这块会把全局风接管掉。 */
    public static final Color COLOR_REPLACE = new Color(1.00F, 1.00F, 0.72F);

    /** 倒钩箭头：从尖端往回退 ARROW_BACK、张开 ARROW_SPREAD（都是相对风箱长度的比例）。 */
    private static final float ARROW_BACK = 0.28F;
    private static final float ARROW_SPREAD = 0.16F;

    private WindRegionGuideRenderer() {}

    /**
     * @param dir 已经是**模型空间**的风向（调用方用矩阵的逆旋转把世界风向转进来）。
     *            不再需要任何"翻轴"常量：模型空间是什么朝向由 form / actor 的矩阵决定。
     */
    public static void render(MatrixStack stack, Color color, boolean box, float hx, float hy, float hz, Vector3f dir) {
        if (stack == null || color == null) {
            return;
        }

        float ax = Math.abs(hx);
        float ay = Math.abs(hy);
        float az = Math.abs(hz);

        if (Math.max(ax, Math.max(ay, az)) <= 0.01F) {
            return;
        }

        float t = WindSphereGuideRenderer.thickness(Math.min(ax, Math.min(ay, az)));

        WindSphereGuideRenderer.withBuffer(b -> {
            if (box) {
                edges(b, stack, ax, ay, az, t, color);
            } else {
                WindSphereGuideRenderer.ringEllipse(b, stack, 0, ax, ay, az, t, color);
                WindSphereGuideRenderer.ringEllipse(b, stack, 1, ax, ay, az, t, color);
                WindSphereGuideRenderer.ringEllipse(b, stack, 2, ax, ay, az, t, color);
            }

            WindSphereGuideRenderer.axis(b, stack, -ax, 0.0F, 0.0F, ax, 0.0F, 0.0F, t, color);
            WindSphereGuideRenderer.axis(b, stack, 0.0F, -ay, 0.0F, 0.0F, ay, 0.0F, t, color);
            WindSphereGuideRenderer.axis(b, stack, 0.0F, 0.0F, -az, 0.0F, 0.0F, az, t, color);

            arrow(b, stack, dir, Math.min(ax, Math.min(ay, az)), t, color);
        });
    }

    /** 12 条棱：沿 X / Y / Z 各 4 条。 */
    private static void edges(BufferBuilder b, MatrixStack stack, float hx, float hy, float hz, float t, Color color) {
        for (int i = 0; i < 4; i++) {
            float p = (i & 1) == 0 ? -1.0F : 1.0F;
            float q = (i & 2) == 0 ? -1.0F : 1.0F;

            WindSphereGuideRenderer.axis(b, stack, -hx, q * hy, p * hz, hx, q * hy, p * hz, t, color);
            WindSphereGuideRenderer.axis(b, stack, p * hx, -hy, q * hz, p * hx, hy, q * hz, t, color);
            WindSphereGuideRenderer.axis(b, stack, p * hx, q * hy, -hz, p * hx, q * hy, hz, t, color);
        }
    }

    /** 杆 + 4 根倒钩箭头，长度 = min(H)，方向 = 模型空间的风向。 */
    private static void arrow(BufferBuilder b, MatrixStack stack, Vector3f dir, float length, float t, Color color) {
        if (dir == null || dir.lengthSquared() < 1.0E-8F) {
            return;
        }

        Vector3f d = new Vector3f(dir).normalize();
        float len = Math.max(length, 0.5F);
        float tx = d.x * len;
        float ty = d.y * len;
        float tz = d.z * len;

        WindSphereGuideRenderer.axis(b, stack, 0.0F, 0.0F, 0.0F, tx, ty, tz, t, color);

        Vector3f helper = Math.abs(d.y) < 0.9F ? new Vector3f(0.0F, 1.0F, 0.0F) : new Vector3f(1.0F, 0.0F, 0.0F);
        Vector3f u = new Vector3f(d).cross(helper).normalize();
        Vector3f v = new Vector3f(d).cross(u).normalize();
        float back = len * ARROW_BACK;
        float spread = len * ARROW_SPREAD;
        float[][] signs = { { 1.0F, 0.0F }, { -1.0F, 0.0F }, { 0.0F, 1.0F }, { 0.0F, -1.0F } };

        for (int i = 0; i < 4; i++) {
            float su = signs[i][0] * spread;
            float sv = signs[i][1] * spread;

            WindSphereGuideRenderer.axis(b, stack,
                tx - d.x * back + u.x * su + v.x * sv,
                ty - d.y * back + u.y * su + v.y * sv,
                tz - d.z * back + u.z * su + v.z * sv,
                tx, ty, tz, t, color);
        }
    }
}
