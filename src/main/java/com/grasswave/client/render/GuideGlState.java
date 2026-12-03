package com.grasswave.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.GameRenderer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

/**
 * 参考线用到的全部 GL 状态快照：capture → applyDrawing → restore，全项目只此一份。
 *
 * 坑 1：不能问 GlStateManager —— Iris 的 composite 会绕过缓存自己改状态，只有 glGet* 的真值可信。
 * 坑 2：Iris 开着时 DRAW/READ 绑的是它自己的目标，恢复时必须连 framebuffer + viewport 一起还原，
 *       否则后面的 UI / composite 会画进错误的缓冲。
 */
public final class GuideGlState {
    private final ShaderProgram shader;
    private final float[] shaderColor;
    private final boolean depthTest;
    private final boolean depthWrite;
    private final boolean cull;
    private final boolean blend;
    private final int srcRgb;
    private final int dstRgb;
    private final int srcAlpha;
    private final int dstAlpha;
    private final int drawFramebuffer;
    private final int readFramebuffer;
    private final int[] viewport = new int[4];

    private GuideGlState() {
        this.shader = RenderSystem.getShader();
        this.shaderColor = RenderSystem.getShaderColor().clone();

        this.depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        this.depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        this.cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        this.blend = GL11.glIsEnabled(GL11.GL_BLEND);
        this.srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        this.dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        this.srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        this.dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        this.drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        this.readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);

        GL11.glGetIntegerv(GL11.GL_VIEWPORT, this.viewport);
    }

    public static GuideGlState capture() {
        return new GuideGlState();
    }

    /** 画参考线的统一状态：混合开、不剔除、不测/不写深度、POSITION_COLOR、纯白。 */
    public void applyDrawing() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** 把主 framebuffer 重新绑上（Iris 此刻绑的是它自己的目标），顺带重设 viewport。 */
    public static void bindMainTarget() {
        MinecraftClient client = MinecraftClient.getInstance();

        if (client != null && client.getFramebuffer() != null) {
            client.getFramebuffer().beginWrite(true);
        }
    }

    public void restore() {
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

        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.drawFramebuffer);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, this.readFramebuffer);
        RenderSystem.viewport(this.viewport[0], this.viewport[1], this.viewport[2], this.viewport[3]);
    }
}
