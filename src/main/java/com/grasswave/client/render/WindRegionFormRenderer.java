package com.grasswave.client.render;

import com.grasswave.client.GrassWaveSettings;
import com.grasswave.client.wave.FormWorldCache;
import com.grasswave.form.WindRegionForm;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;

/**
 * 风箱渲染器：风箱没有几何体（作用全在 shader 里），这里只画参考线框 + 风向箭头。
 * 可见性四道门与风球一致：guides() 关 → 不画；阴影 pass / picking pass → 不画；
 * 世界内的线还要过 guideVisible()（Cubed 的 IRL 开关）。Iris 开着时延迟到 renderWorld 之后。
 */
public class WindRegionFormRenderer extends FormRenderer<WindRegionForm> {
    public WindRegionFormRenderer(WindRegionForm form) {
        super(form);
    }

    @Override
    protected void render3D(FormRenderingContext context) {
        if (context == null || context.stack == null) {
            return;
        }

        boolean world = context.type == FormRenderType.ENTITY || context.type == FormRenderType.MODEL_BLOCK;

        /* ★ 真实原点每帧都要（风箱靠它定位），跟参考线开关无关：
           guides() 关掉时只是不画线，受力范围仍然必须正确。 */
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
                /* 编辑预览不看 Cubed 开关，否则关掉 IRL 后就再也调不了风箱了 */
                this.guide(context, false);

                return;
            }

            if (!world) {
                return;
            }

            if (GrassWaveSettings.guideVisible()) {
                this.guide(context, true);
            }
        } catch (Throwable ignored) {
            /* 参考线是纯装饰，画失败不能影响正常渲染 */
        }
    }

    /** @param world true = 世界里的线（Iris 开着要延后到 renderWorld 之后画） */
    private void guide(FormRenderingContext context, boolean world) {
        /* 尺寸完全由 form 的 transform 决定：线框画的就是基准半长，
           栈里已经带着 scale，所以放大缩小时线框和实际受力范围一起变。 */
        float half = WindRegionForm.BASE_HALF;
        MatrixStack stack = context.stack;

        boolean box = this.form.box.get();
        Color color = this.form.replace.get() ? WindRegionGuideRenderer.COLOR_REPLACE : WindRegionGuideRenderer.COLOR;

        /* 世界风向 → 模型空间：用反解出来的真实旋转的逆（和 shader 端 conj(rot) 完全同一个） */
        Vector3f dir = new Vector3f(this.form.dirX.get(), this.form.dirY.get(), this.form.dirZ.get());
        FormWorldCache.toModel(this.form, dir);

        if (world && WindSphereGuideOverlay.defer(stack, color, s -> WindRegionGuideRenderer.render(s, color, box, half, half, half, dir))) {
            return;
        }

        WindRegionGuideRenderer.render(stack, color, box, half, half, half, dir);
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2) {
        FormPreviewIcon.draw(context, this.form.getIcon(), x1, y1, x2, y2);
    }
}
