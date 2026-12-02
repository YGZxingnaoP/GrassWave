package com.grasswave.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/**
 * 风球的参考线（guide）几何 —— 完全照 irlite 的 {@code LightGuideRenderer.renderPointLight()}
 * 抄的（圆柱环带 + 方管轴线），只是配色换成风球自己的青蓝 / 橙红。
 *
 * 为什么不用 {@code RenderLayer.getLines()}：那是 1px 的线，靠 GL 的 line width 画，
 * 一开光影就被 Iris 的 composite 覆盖、而且线宽在多数驱动上被钳到 1。IRL 用的是
 * **三角形环带**（48 段 × 内外径），有真实厚度，跟光影无关。
 *
 * 几何（与 IRL 逐字对齐，别自己改数学）：
 *   3 个环：ax = 0 → YZ 平面（绕 X 轴）、1 → XZ、2 → XY
 *           线粗 t = clamp(r * 0.0055, 0.008, 0.05)（比 IRL 粗约 2 倍，见下面的常量注释），
 *           环画成 [r - t/2, r + t/2] 的环带
 *   3 条方管轴线：X / Y / Z 各一条，同样的 t
 *   环 alpha 0.92、轴 alpha 0.75
 *
 * ★ 轴线为什么不用 {@code Draw.fillBoxTo}（v1.0.1 的 bug）：
 *   反编译后它的数学模型是 {@code Angle.angle(dx,dy,dz)} →
 *   {@code yaw = atan2(z,x)+90°、pitch = -atan2(y,√(x²+z²))}，
 *   再用 {@code R_y(yaw)·R_x(pitch)} 把局部 +Z 转到方向。代入化简后，实际画出的方向是
 *   <pre>(x, y, -z) / len          ← Z 被镜像了</pre>
 *   于是 X 轴对、Y 轴对、**Z 轴反了**：从 (0,0,-r) 往 -Z 画到 (0,0,-2r)，
 *   表现为"有一根线戳到球外面、球里却没有 Z 轴"。IRL 的聚光灯锥线也吃同一个约定，
 *   只是它的形状近似对称所以没人发现。
 *   结论：自己发顶点（{@link #tube}），不依赖 BBS 的 yaw/pitch 约定。
 *
 * GL 状态全部成对保存/恢复（见 {@link Gl}）。这里还额外保存了 shader / shaderColor /
 * blendFuncSeparate，比 IRL 原版更严一点 —— 因为它会被 {@link WindSphereGuideOverlay}
 * 在 renderWorld 之后的"裸"状态里调用，任何泄漏都会污染后面的 UI 绘制。
 */
public final class WindSphereGuideRenderer {
    public static final int CIRCLE_SEGMENTS = 48;
    public static final float WIRE_ALPHA = 0.92F;
    public static final float AXIS_ALPHA = 0.75F;

    /* 线粗：t = clamp(r * RATIO, MIN, MAX)，单位是方块。
       IRL 原版是 0.0025 / [0.002, 0.009]，但灯半径只有 0.5~2，线看着还行；
       风球默认半径 3（常用的 1~10），照抄的话 0.0075 格 ≈ 5 格距离上只有 1 像素 → 太细。
       这里取 0.0055 / [0.008, 0.05]：按"在自然观察距离上看 ≈ 2.5 像素"调出来的，
       r=1 → 0.008、r=3 → 0.0165、r=10 → 0.05（之后封顶，远处大球会显得细一点，不影响判读）。 */
    public static final float THICKNESS_RATIO = 0.0055F;
    public static final float THICKNESS_MIN = 0.008F;
    public static final float THICKNESS_MAX = 0.05F;

    private WindSphereGuideRenderer() {}

    /** 画一个"点球"参考线（3 环 + 3 轴），原点在 stack 当前变换的位置。 */
    public static void renderPointSphere(MatrixStack stack, Color color, float radius) {
        if (stack == null || color == null) {
            return;
        }

        float r = Math.max(radius, 0.05F);
        float t = thickness(r);

        Gl old = Gl.capture();

        try {
            Gl.beforeDrawing();
            emit(stack, color, r, t);
        } catch (Throwable ignored) {
            /* 参考线是纯装饰：画失败绝不能影响正常渲染 */
        } finally {
            old.restore();
        }
    }

    private static float thickness(float radius) {
        return clamp(radius * THICKNESS_RATIO, THICKNESS_MIN, THICKNESS_MAX);
    }

    private static void emit(MatrixStack stack, Color color, float radius, float t) {
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        ring(builder, stack, 0, radius, t, color);
        ring(builder, stack, 1, radius, t, color);
        ring(builder, stack, 2, radius, t, color);

        /* 方管轴线：自己发顶点，不用 Draw.fillBoxTo（原因见类注释里的 Z 镜像 bug） */
        axis(builder, stack, -radius, 0.0F, 0.0F, radius, 0.0F, 0.0F, t, color);
        axis(builder, stack, 0.0F, -radius, 0.0F, 0.0F, radius, 0.0F, t, color);
        axis(builder, stack, 0.0F, 0.0F, -radius, 0.0F, 0.0F, radius, t, color);

        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    /**
     * 环带：每段 2 个三角形（内1 外1 外2 / 内1 外2 内2），共 CIRCLE_SEGMENTS 段。
     *
     * @param axis 0 = 绕 X 轴的环（YZ 平面）、1 = 绕 Y 轴（XZ）、2 = 绕 Z 轴（XY）
     */
    private static void ring(BufferBuilder builder, MatrixStack stack, int axis, float radius, float thickness, Color color) {
        if (radius <= 1.0E-4F) {
            return;
        }

        Matrix4f m = stack.peek().getPositionMatrix();
        float halfT = thickness * 0.5F;
        float rIn = Math.max(radius - halfT, 0.0F);
        float rOut = radius + halfT;

        for (int i = 0; i < CIRCLE_SEGMENTS; i++) {
            double a1 = (Math.PI * 2.0) * i / (double) CIRCLE_SEGMENTS;
            double a2 = (Math.PI * 2.0) * (i + 1) / (double) CIRCLE_SEGMENTS;

            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);
            float c2 = (float) Math.cos(a2);
            float s2 = (float) Math.sin(a2);

            float ix1, iy1, iz1;
            float ox1, oy1, oz1;
            float ix2, iy2, iz2;
            float ox2, oy2, oz2;

            if (axis == 0) {
                ix1 = 0.0F; iy1 = s1 * rIn;  iz1 = c1 * rIn;
                ox1 = 0.0F; oy1 = s1 * rOut; oz1 = c1 * rOut;
                ix2 = 0.0F; iy2 = s2 * rIn;  iz2 = c2 * rIn;
                ox2 = 0.0F; oy2 = s2 * rOut; oz2 = c2 * rOut;
            } else if (axis == 1) {
                ix1 = s1 * rIn;  iy1 = 0.0F; iz1 = c1 * rIn;
                ox1 = s1 * rOut; oy1 = 0.0F; oz1 = c1 * rOut;
                ix2 = s2 * rIn;  iy2 = 0.0F; iz2 = c2 * rIn;
                ox2 = s2 * rOut; oy2 = 0.0F; oz2 = c2 * rOut;
            } else {
                ix1 = s1 * rIn;  iy1 = c1 * rIn;  iz1 = 0.0F;
                ox1 = s1 * rOut; oy1 = c1 * rOut; oz1 = 0.0F;
                ix2 = s2 * rIn;  iy2 = c2 * rIn;  iz2 = 0.0F;
                ox2 = s2 * rOut; oy2 = c2 * rOut; oz2 = 0.0F;
            }

            vertex(builder, m, ix1, iy1, iz1, color, WIRE_ALPHA);
            vertex(builder, m, ox1, oy1, oz1, color, WIRE_ALPHA);
            vertex(builder, m, ox2, oy2, oz2, color, WIRE_ALPHA);

            vertex(builder, m, ix1, iy1, iz1, color, WIRE_ALPHA);
            vertex(builder, m, ox2, oy2, oz2, color, WIRE_ALPHA);
            vertex(builder, m, ix2, iy2, iz2, color, WIRE_ALPHA);
        }
    }

    /**
     * 有厚度的方管（A → B），4 个侧面 × 2 三角形。
     *
     * 自己算正交基 + 发顶点，**不经过** {@code Draw.fillBoxTo}：
     * 那个函数的 yaw/pitch 约定会把方向的 Z 分量镜像（见类注释），
     * 用它画 Z 轴会跑到球外面去。
     *
     * 不需要端盖：管壁只有 t/2 宽，又关了深度测试，看不见断面。
     */
    private static void axis(BufferBuilder builder, MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float t, Color color) {
        Vector3f d = new Vector3f(x2 - x1, y2 - y1, z2 - z1);

        if (d.lengthSquared() < 1.0E-12F) {
            return;
        }

        d.normalize();

        /* 任取一个与 d 不共线的轴，两次叉乘得到正交基 (u, v) */
        Vector3f helper = Math.abs(d.y) < 0.9F ? new Vector3f(0.0F, 1.0F, 0.0F) : new Vector3f(1.0F, 0.0F, 0.0F);
        Vector3f u = new Vector3f(d).cross(helper).normalize();
        Vector3f v = new Vector3f(d).cross(u).normalize();

        float h = t * 0.5F;

        /* 截面的 4 个角，**按环序**排列，相邻两点构成一个侧面 */
        float[] ox = new float[4];
        float[] oy = new float[4];
        float[] oz = new float[4];
        float[][] signs = { { 1.0F, 1.0F }, { 1.0F, -1.0F }, { -1.0F, -1.0F }, { -1.0F, 1.0F } };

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

            /* 四边形 (A+i, A+j, B+j, B+i) = 2 个三角形；关着剔除，绕序无所谓 */
            vertex(builder, m, x1 + ox[i], y1 + oy[i], z1 + oz[i], color, AXIS_ALPHA);
            vertex(builder, m, x1 + ox[j], y1 + oy[j], z1 + oz[j], color, AXIS_ALPHA);
            vertex(builder, m, x2 + ox[j], y2 + oy[j], z2 + oz[j], color, AXIS_ALPHA);

            vertex(builder, m, x1 + ox[i], y1 + oy[i], z1 + oz[i], color, AXIS_ALPHA);
            vertex(builder, m, x2 + ox[j], y2 + oy[j], z2 + oz[j], color, AXIS_ALPHA);
            vertex(builder, m, x2 + ox[i], y2 + oy[i], z2 + oz[i], color, AXIS_ALPHA);
        }
    }

    private static void vertex(BufferBuilder builder, Matrix4f m, float x, float y, float z, Color color, float alpha) {
        builder.vertex(m, x, y, z).color(color.r, color.g, color.b, alpha).next();
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * 本渲染器动过的全部 GL 状态。capture → beforeDrawing → restore 三步成对使用。
     *
     * 直接问 GL（glGet*）而不是问 GlStateManager，是因为 Iris 的 composite 会绕过
     * GlStateManager 的缓存自己改状态，只有真值可信（IRL 也是这么干的）。
     */
    private static final class Gl {
        private ShaderProgram shader;
        private float[] shaderColor;
        private boolean depthTest;
        private boolean depthWrite;
        private boolean cull;
        private boolean blend;
        private int srcRgb;
        private int dstRgb;
        private int srcAlpha;
        private int dstAlpha;

        static Gl capture() {
            Gl g = new Gl();

            g.shader = RenderSystem.getShader();
            g.shaderColor = RenderSystem.getShaderColor().clone();

            g.depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
            g.depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
            g.cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
            g.blend = GL11.glIsEnabled(GL11.GL_BLEND);

            g.srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
            g.dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
            g.srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
            g.dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);

            return g;
        }

        static void beforeDrawing() {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.depthMask(false);
            RenderSystem.disableDepthTest();
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }

        void restore() {
            RenderSystem.setShaderColor(this.shaderColor[0], this.shaderColor[1], this.shaderColor[2], this.shaderColor[3]);
            RenderSystem.setShader(() -> this.shader);

            if (this.depthTest) {
                RenderSystem.enableDepthTest();
            } else {
                RenderSystem.disableDepthTest();
            }

            RenderSystem.depthMask(this.depthWrite);

            if (this.cull) {
                RenderSystem.enableCull();
            } else {
                RenderSystem.disableCull();
            }

            RenderSystem.blendFuncSeparate(this.srcRgb, this.dstRgb, this.srcAlpha, this.dstAlpha);

            if (this.blend) {
                RenderSystem.enableBlend();
            } else {
                RenderSystem.disableBlend();
            }
        }
    }
}
