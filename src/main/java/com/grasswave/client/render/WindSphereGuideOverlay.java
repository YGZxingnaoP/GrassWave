package com.grasswave.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.List;

/**
 * 世界里的风球参考线"延迟缓冲" —— 照 irlite 的 {@code WorldLightGuideOverlay} 抄的。
 *
 * <h2>为什么需要它</h2>
 * Iris 开启世界着色器时，{@code renderWorld} 里画的所有东西最后都会进 Iris 的
 * composite 管线，被当成"场景"再着色一遍；我们在 Form 渲染阶段直接画的参考线
 * 因此**根本看不见**（被 composite 覆盖 / 丢掉）。
 *
 * IRL 的解法是：在 Form 渲染时**只记录**（pose / modelView / projection / color / 半径），
 * 等 {@code GameRenderer.render()} 里 {@code renderWorld} 返回之后，再把主 framebuffer
 * 重新绑上，逐个回放。这样画出来的东西完全不进 Iris 管线，所以：
 *   - 能看见；
 *   - 类目不写深度 → 能穿过地形看见（跟 IRL 灯参考线一致）。
 *
 * 状态清单与 IRL 完全对齐并成对保存/恢复：
 *   framebuffer draw/read、viewport、projection、modelView+stack、vertexSorting、
 *   shader、shaderColor、depthTest、depthMask、cull、blend、blendFuncSeparate。
 *
 * 只在 {@link BBSRendering#isIrisWorldShadersEnabled()} 为真时 defer（否则直接画）。
 */
public final class WindSphereGuideOverlay {
    /** 防御：beginFrame 万一没被调用（mixin 没注上），也不能无限攒。 */
    private static final int MAX_PENDING = 64;

    private static final List<Guide> PENDING = new ArrayList<>();

    private WindSphereGuideOverlay() {}

    /** 每帧开头清空（GameRenderer.renderWorld 的 HEAD）。 */
    public static void beginFrame() {
        PENDING.clear();
    }

    /**
     * 试着把这根参考线推到 renderWorld 之后画。
     *
     * @return true = 已排队（调用方不要再画）；false = 需要立刻画
     */
    public static boolean defer(MatrixStack stack, Color color, float radius) {
        if (stack == null || color == null) {
            return false;
        }

        if (!irisWorldShaders() || PENDING.size() >= MAX_PENDING) {
            return false;
        }

        try {
            PENDING.add(new Guide(
                new Matrix4f(stack.peek().getPositionMatrix()),
                new Matrix4f(RenderSystem.getModelViewMatrix()),
                new Matrix4f(RenderSystem.getProjectionMatrix()),
                color.copy(),
                radius
            ));

            return true;
        } catch (Throwable t) {
            PENDING.clear();

            return false;
        }
    }

    private static boolean irisWorldShaders() {
        try {
            return BBSRendering.isIrisWorldShadersEnabled();
        } catch (Throwable t) {
            /* 没装 Iris / BBS 内部状态没就绪：当作关闭，直接画 */
            return false;
        }
    }

    /** 在 renderWorld 之后调用（GameRenderer.render 里）。 */
    public static void flush() {
        if (PENDING.isEmpty()) {
            return;
        }

        Matrix4f oldProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        Matrix4f oldModelView = new Matrix4f(RenderSystem.getModelViewMatrix());
        VertexSorter oldSorting = RenderSystem.getVertexSorting();
        ShaderProgram oldShader = RenderSystem.getShader();
        float[] oldShaderColor = RenderSystem.getShaderColor().clone();

        int oldDrawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int oldReadFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int[] oldViewport = new int[4];

        GL11.glGetIntegerv(GL11.GL_VIEWPORT, oldViewport);

        boolean oldDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean oldDepthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean oldCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean oldBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        int oldSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int oldDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int oldSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int oldDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);

        MatrixStack modelView = RenderSystem.getModelViewStack();

        modelView.push();

        try {
            /* 关键：把主 framebuffer 重新绑上（Iris 此刻绑的是它自己的目标） */
            MinecraftClient.getInstance().getFramebuffer().beginWrite(true);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

            for (Guide guide : PENDING) {
                modelView.peek().getPositionMatrix().set(guide.modelView());
                RenderSystem.applyModelViewMatrix();
                RenderSystem.setProjectionMatrix(guide.projection(), VertexSorter.BY_DISTANCE);

                MatrixStack stack = new MatrixStack();

                stack.peek().getPositionMatrix().set(guide.pose());

                WindSphereGuideRenderer.renderPointSphere(stack, guide.color(), guide.radius());
            }
        } catch (Throwable ignored) {
            /* 兜底：这里抛异常绝不能把整帧渲染带崩 */
        } finally {
            PENDING.clear();

            modelView.pop();
            modelView.push();
            modelView.peek().getPositionMatrix().set(oldModelView);
            RenderSystem.applyModelViewMatrix();
            modelView.pop();

            RenderSystem.setProjectionMatrix(oldProjection, oldSorting);
            RenderSystem.setShader(() -> oldShader);
            RenderSystem.setShaderColor(oldShaderColor[0], oldShaderColor[1], oldShaderColor[2], oldShaderColor[3]);

            if (oldDepth) {
                RenderSystem.enableDepthTest();
            } else {
                RenderSystem.disableDepthTest();
            }

            RenderSystem.depthMask(oldDepthWrite);

            if (oldCull) {
                RenderSystem.enableCull();
            } else {
                RenderSystem.disableCull();
            }

            RenderSystem.blendFuncSeparate(oldSrcRgb, oldDstRgb, oldSrcAlpha, oldDstAlpha);

            if (oldBlend) {
                RenderSystem.enableBlend();
            } else {
                RenderSystem.disableBlend();
            }

            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, oldDrawFramebuffer);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, oldReadFramebuffer);
            RenderSystem.viewport(oldViewport[0], oldViewport[1], oldViewport[2], oldViewport[3]);
        }
    }

    private record Guide(Matrix4f pose, Matrix4f modelView, Matrix4f projection, Color color, float radius) {}
}
