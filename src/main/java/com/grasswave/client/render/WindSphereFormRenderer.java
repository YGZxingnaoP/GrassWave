package com.grasswave.client.render;

import com.grasswave.client.GrassWaveSettings;
import com.grasswave.client.wave.FormWorldCache;
import com.grasswave.form.WindSphereForm;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.util.math.MatrixStack;

/**
 * 风球渲染器：风球没有几何体（作用全在 shader 里），这里只画参考线。
 * 阴影 pass 不画（会污染 shadow map），picking pass 不画（本模组没有拖拽手柄）。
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

        boolean world = context.type == FormRenderType.ENTITY || context.type == FormRenderType.MODEL_BLOCK;

        /* ★ 球心每帧都要（手感全靠它），跟参考线开关无关 */
        if (world && !context.isPicking() && !BBSRendering.isIrisShadowPass()) {
            FormWorldCache.update(this.form, context);
        }

        if (!GrassWaveSettings.guides()) {
            return;
        }

        try {
            if (BBSRendering.isIrisShadowPass()) {
                return;
            }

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

            if (!world) {
                return;
            }

            if (GrassWaveSettings.guideVisible(this.form)) {
                this.guide(context, true);
            }
        } catch (Throwable ignored) {
            /* 参考线是纯装饰，画失败不能影响正常渲染 */
        }
    }

    /** @param world true = 世界里的线（Iris 开着要延后到 renderWorld 之后画） */
    private void guide(FormRenderingContext context, boolean world) {
        float radius = this.form.radius.get();

        if (radius <= 0.01F) {
            return;
        }

        Color color = this.guideColor();
        MatrixStack stack = context.stack;

        if (world && WindSphereGuideOverlay.defer(stack, color, s -> WindSphereGuideRenderer.renderPointSphere(s, color, radius))) {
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
        FormPreviewIcon.draw(context, WindSphereForm.ICON, x1, y1, x2, y2);
    }
}
