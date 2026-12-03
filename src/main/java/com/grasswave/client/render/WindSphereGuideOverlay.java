package com.grasswave.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 参考线的"延迟缓冲"：Iris 开着时 renderWorld 里画的东西会被 composite 覆盖，
 * 所以先记录 pose / modelView / projection / 画法，等 renderWorld 返回后重绑主 framebuffer 再回放。
 * 回放出来的几何不进 Iris 管线 → 能看见，而且不写深度（能穿过地形）。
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
    public static boolean defer(MatrixStack stack, Color color, Consumer<MatrixStack> draw) {
        if (stack == null || color == null || draw == null) {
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
                draw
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
        GuideGlState state = GuideGlState.capture();
        MatrixStack modelView = RenderSystem.getModelViewStack();

        modelView.push();

        try {
            /* 关键：把主 framebuffer 重新绑上（Iris 此刻绑的是它自己的目标） */
            GuideGlState.bindMainTarget();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

            for (Guide guide : PENDING) {
                modelView.peek().getPositionMatrix().set(guide.modelView());
                RenderSystem.applyModelViewMatrix();
                RenderSystem.setProjectionMatrix(guide.projection(), VertexSorter.BY_DISTANCE);

                MatrixStack stack = new MatrixStack();

                stack.peek().getPositionMatrix().set(guide.pose());
                guide.draw().accept(stack);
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
            state.restore();
        }
    }

    private record Guide(Matrix4f pose, Matrix4f modelView, Matrix4f projection, Consumer<MatrixStack> draw) {}
}
