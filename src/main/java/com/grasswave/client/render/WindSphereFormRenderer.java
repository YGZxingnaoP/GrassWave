package com.grasswave.client.render;

import com.grasswave.client.GrassWaveSettings;
import com.grasswave.form.WindSphereForm;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.util.math.MatrixStack;

/**
 * 风球渲染器。
 *
 * 风球本身没有几何体，它的作用全在 shader 里（数据由 FilmWindCollector 每帧提交）。
 * 这里只负责一件事：画出参考线球（3 环 + 3 方管轴），方便对准球心 / 看半径。
 *
 * 参考线的画法与可见性与 irlite 的灯参考线完全一致（v1.0.1 起）：
 *   - 几何走 {@link WindSphereGuideRenderer}（48 段环带 + fillBoxTo 方管，有厚度）；
 *   - Iris 世界着色器开启时，延后到 renderWorld 之后由 {@link WindSphereGuideOverlay} 回放，
 *     否则会被 composite 覆盖 —— 这正是 v1.0.0「开着光影就看不见线」的原因；
 *   - 阴影 pass 不画（否则会往 shader 的 shadow map 里塞几何）。
 *
 * 早期版本还在这里通过渲染矩阵提交球心，那是"球跟视角乱跳"的根源，已经彻底删掉。
 */
public class WindSphereFormRenderer extends FormRenderer<WindSphereForm> {
    public WindSphereFormRenderer(WindSphereForm form) {
        super(form);
    }

    @Override
    protected void render3D(FormRenderingContext context) {
        if (context == null || context.stack == null) {
            return;
        }

        if (!GrassWaveSettings.guides()) {
            return;
        }

        try {
            /* 阴影 pass：画进去会污染 shadow map */
            if (BBSRendering.isIrisShadowPass()) {
                return;
            }

            /* picking（stencil/拾取）pass 不画；本模组不做拖拽手柄 */
            if (context.isPicking()) {
                return;
            }

            boolean editor = context.type == FormRenderType.PREVIEW || context.modelRenderer || context.ui;

            if (editor) {
                /* 编辑预览不看 Cubed 开关，否则在 Cubed 里关掉 IRL 后就再也调不了风球了 */
                if (this.form.radius.get() > 0.01F) {
                    this.guide(context, false);
                }

                return;
            }

            if (context.type != FormRenderType.ENTITY && context.type != FormRenderType.MODEL_BLOCK) {
                return;
            }

            if (GrassWaveSettings.guideVisible(this.form)) {
                this.guide(context, true);
            }
        } catch (Throwable ignored) {
            /* 参考线是纯装饰，画失败不能影响正常渲染 */
        }
    }

    /**
     * @param world true = 世界里的线（Iris 开着要延后到 renderWorld 之后画）
     */
    private void guide(FormRenderingContext context, boolean world) {
        float radius = this.form.radius.get();

        if (radius <= 0.01F) {
            return;
        }

        Color color = this.guideColor();
        MatrixStack stack = context.stack;

        /* 与 IRL 的 renderGuide() 同一句：defer 成功就别当场画 */
        if (world && WindSphereGuideOverlay.defer(stack, color, radius)) {
            return;
        }

        WindSphereGuideRenderer.renderPointSphere(stack, color, radius);
    }

    /** 吸入（strength < 0）= 橙红，吹出（>= 0）= 青蓝 */
    private Color guideColor() {
        return this.form.strength.get() < 0.0F
            ? new Color(1.00F, 0.45F, 0.35F)
            : new Color(0.45F, 0.80F, 1.00F);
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
