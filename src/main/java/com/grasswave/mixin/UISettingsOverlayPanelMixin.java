package com.grasswave.mixin;

import com.grasswave.client.ui.UIPatcherSection;
import mchorse.bbs_mod.settings.Settings;
import mchorse.bbs_mod.settings.ui.UISettingsOverlayPanel;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 把补丁面板塞进 BBS 设置页（{@code grasswave / general} 分类的最下面）。
 *
 * 注入点与 irlite 一致：{@code UISettingsOverlayPanel.refresh()} 的 TAIL。
 * 界面本体在 {@link UIPatcherSection}（两个列表 + 一个按钮），
 * 这里只做三件事：判断是不是我们的分类、追加控件、重新布局。
 *
 * BBS 官方 API 没有"往设置页插控件"的入口，所以这一处只能用 mixin
 * （另一个 mixin 是往 Iris 塞 uniform，同理）。
 */
@Mixin(value = UISettingsOverlayPanel.class, remap = false)
public abstract class UISettingsOverlayPanelMixin {
    @Shadow
    public UIScrollView options;

    @Shadow
    private ValueGroup category;

    @Shadow
    private Settings settings;

    @Shadow
    private String filter;

    @Shadow
    public abstract void refresh();

    @Inject(method = "refresh", at = @At("TAIL"), remap = false, require = 0)
    private void grasswave$appendPatcherSection(CallbackInfo ci) {
        try {
            if (this.filter != null && !this.filter.isEmpty()) {
                return; /* 搜索状态不插，免得结果里混进无关控件 */
            }

            if (this.settings == null || !"grasswave".equals(this.settings.getId())) {
                return;
            }

            if (this.category == null || !"general".equals(this.category.getId())) {
                return;
            }

            UIPatcherSection.append(this.options, this::refresh);

            this.options.resize();
        } catch (Throwable t) {
            System.out.println("[GrassWave] settings section FAILED: " + t);
        }
    }
}
