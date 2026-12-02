package com.grasswave.client.render;

import com.grasswave.client.GrassWaveSettings;
import com.grasswave.form.WindSphereForm;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import org.joml.Matrix4f;

/**
 * 风球渲染器。
 *
 * 风球本身没有几何体，它的作用全在 shader 里（数据由 FilmWindCollector 每帧提交）。
 * 这里只负责一件事：在编辑预览和场景里画出线框球，方便对准球心。
 *
 * 早期版本还在这里通过渲染矩阵提交球心，那是"球跟视角乱跳"的根源，已经彻底删掉。
 */
public class WindSphereFormRenderer extends FormRenderer<WindSphereForm> {
    private static final int SEGMENTS = 64;

    public WindSphereFormRenderer(WindSphereForm form) {
        super(form);
    }

    @Override
    protected void render3D(FormRenderingContext context) {
        if (!GrassWaveSettings.guides()) {
            return;
        }

        if (context.type != FormRenderType.PREVIEW && context.type != FormRenderType.ENTITY) {
            return;
        }

        try {
            this.drawGuide(context);
        } catch (Throwable ignored) {
            /* 线框是纯装饰，画失败不能影响正常渲染 */
        }
    }

    private void drawGuide(FormRenderingContext context) {
        float radius = this.form.radius.get();

        if (radius <= 0.01F) {
            return;
        }

        boolean intake = this.form.strength.get() < 0.0F;

        float r = intake ? 1.0F : 0.45F;
        float g = intake ? 0.45F : 0.80F;
        float b = intake ? 0.35F : 1.0F;

        Matrix4f m = context.stack.peek().getPositionMatrix();
        VertexConsumerProvider provider = FormUtilsClient.getProvider();

        if (provider == null) {
            return;
        }

        VertexConsumer buf = provider.getBuffer(RenderLayer.getLines());

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);

        try {
            this.circle(buf, m, radius, 0, r, g, b);
            this.circle(buf, m, radius, 1, r, g, b);
            this.circle(buf, m, radius, 2, r, g, b);

            float ax = 0.35F;

            this.line(buf, m, -radius, 0, 0, radius, 0, 0, r, g, b, ax);
            this.line(buf, m, 0, -radius, 0, 0, radius, 0, r, g, b, ax);
            this.line(buf, m, 0, 0, -radius, 0, 0, radius, r, g, b, ax);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    /** axis: 0 = XZ 平面, 1 = XY, 2 = YZ */
    private void circle(VertexConsumer buf, Matrix4f m, float radius, int axis, float r, float g, float b) {
        float alpha = 0.55F;

        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / SEGMENTS);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / SEGMENTS);

            float x0, y0, z0, x1, y1, z1, nx, ny, nz;

            if (axis == 0) {
                x0 = (float) Math.cos(a0) * radius; z0 = (float) Math.sin(a0) * radius; y0 = 0.0F;
                x1 = (float) Math.cos(a1) * radius; z1 = (float) Math.sin(a1) * radius; y1 = 0.0F;
                nx = 0.0F; ny = 1.0F; nz = 0.0F;
            } else if (axis == 1) {
                x0 = (float) Math.cos(a0) * radius; y0 = (float) Math.sin(a0) * radius; z0 = 0.0F;
                x1 = (float) Math.cos(a1) * radius; y1 = (float) Math.sin(a1) * radius; z1 = 0.0F;
                nx = 0.0F; ny = 0.0F; nz = 1.0F;
            } else {
                y0 = (float) Math.sin(a0) * radius; z0 = (float) Math.cos(a0) * radius; x0 = 0.0F;
                y1 = (float) Math.sin(a1) * radius; z1 = (float) Math.cos(a1) * radius; x1 = 0.0F;
                nx = 1.0F; ny = 0.0F; nz = 0.0F;
            }

            buf.vertex(m, x0, y0, z0).color(r, g, b, alpha).normal(nx, ny, nz).next();
            buf.vertex(m, x1, y1, z1).color(r, g, b, alpha).normal(nx, ny, nz).next();
        }
    }

    private void line(VertexConsumer buf, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float r, float g, float b, float alpha) {
        buf.vertex(m, x0, y0, z0).color(r, g, b, alpha).normal(0.0F, 1.0F, 0.0F).next();
        buf.vertex(m, x1, y1, z1).color(r, g, b, alpha).normal(0.0F, 1.0F, 0.0F).next();
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2) {
        /* 表单项列表里那一格画什么，走的是这条路：
           FormCellRenderer.render() → FormUtilsClient.renderPreview() → FormRenderer.renderInUI()。
           **不是** Form.getIcon()（那个只用在状态栏之类的地方），所以这里不画 → 格子就是空白。

           画法照 irlite 的 AbstractLightFormRenderer.renderInUI()：把 jar 里的 16×16 图标
           按格子大小居中贴上去。icon.textureW/H 必须是 16（Icon 的 5 参数构造器默认 256，
           UV 会只取到左上 1 像素 → 全透明 → 看起来"没有图标"）。 */
        int cw = x2 - x1;
        int ch = y2 - y1;

        if (cw <= 0 || ch <= 0) {
            return;
        }

        Icon icon = WindSphereForm.ICON;
        Texture texture = BBSModClient.getTextures().getTexture(icon.texture);

        if (texture == null) {
            return;
        }

        /* 上限 40：16×16 的图标用 GL_NEAREST 放大到整格会变成一块糊掉的色块，
           留点留白反而更像"图标"（irlite 也是居中 + 留白）。 */
        int size = Math.min(Math.min(cw, ch) - 6, 40);

        if (size < 12) {
            size = Math.min(cw, ch);
        }

        if (size <= 0) {
            return;
        }

        float ix = x1 + (cw - size) / 2.0F;
        float iy = y1 + (ch - size) / 2.0F;

        context.batcher.texturedBox(
            texture, 0xFFFFFFFF, ix, iy, size, size,
            icon.x, icon.y, icon.x + icon.w, icon.y + icon.h, icon.textureW, icon.textureH
        );
    }
}
