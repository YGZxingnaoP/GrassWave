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
 * 风箱渲染器：仅画参考线框 + 风向箭头。
 * 可见性四道门与风球一致：guides() / 阴影 pass / picking pass / guideVisible()；
 * Iris 开着时延迟到 renderWorld 之后回放。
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

        if (world && !context.isPicking() && !BBSRendering.isIrisShadowPass()) {
            FormWorldCache.update(this.form, context);
        }

        if (!GrassWaveSettings.guides()) {
            return;
        }

        try {
            if (BBSRendering.isIrisShadowPass() || context.isPicking()) {
                return;
            }

            boolean editor = context.type == FormRenderType.PREVIEW || context.modelRenderer || context.ui;

            if (editor) {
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
        }
    }

    private void guide(FormRenderingContext context, boolean world) {
        float half = WindRegionForm.BASE_HALF;
        MatrixStack stack = context.stack;

        boolean box = this.form.box.get();
        Color color = this.form.replace.get() ? WindRegionGuideRenderer.COLOR_REPLACE : WindRegionGuideRenderer.COLOR;

        Vector3f dir = this.form.windVector(new Vector3f());

        /* 世界风向在世界渲染态需转回模型局部空间；局部风向或编辑预览态已在模型空间，无需反旋 */
        if (world && !this.form.localDir.get()) {
            FormWorldCache.toModel(context.entity, this.form, dir);
        }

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
