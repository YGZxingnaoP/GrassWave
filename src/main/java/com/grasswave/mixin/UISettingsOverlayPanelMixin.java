package com.grasswave.mixin;

import com.grasswave.client.GrassWaveSettings;
import com.grasswave.client.patch.Patcher;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.Settings;
import mchorse.bbs_mod.settings.ui.UISettingsOverlayPanel;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.utils.UI;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 设置页里的光影补丁区。
 *
 * 完全由玩家选择：
 *   - 源包列表：直接列出 shaderpacks 目录里的每一个包（不做任何名字猜测/正则匹配）
 *   - 补丁列表：内置补丁文件（complementary.gw / iterationrp.gw）
 *   - 点按钮才执行，开机不会自动跑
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
    public abstract void refresh();

    @Inject(method = "refresh", at = @At("TAIL"), remap = false, require = 0)
    private void grasswave$appendPatcherSection(CallbackInfo ci) {
        try {
            if (this.settings == null || !"grasswave".equals(this.settings.getId())) {
                return;
            }

            if (this.category == null || !"general".equals(this.category.getId())) {
                return;
            }

            String selected = GrassWaveSettings.sourcePack();
            String patch = GrassWaveSettings.patchName();

            this.options.add(UI.label(IKey.constant("—— 光影补丁器 v" + Patcher.VERSION + " ——")));
            this.options.add(UI.label(IKey.constant("源包：" + (selected.isEmpty() ? "（未选择）" : selected))));

            String target = Patcher.describe(patch).get("target");

            this.options.add(UI.label(IKey.constant("补丁：" + patch + "（" + (target == null ? "未知目标" : target) + "）")));

            this.options.add(UI.label(IKey.constant("先点下面的包，再点补丁，最后点「立即打补丁」。")));

            List<String> packs = Patcher.listShaderpacks();

            if (packs.isEmpty()) {
                this.options.add(UI.label(IKey.constant("shaderpacks 目录里没有可选的光影包")));
            }

            for (String name : packs) {
                boolean active = name.equals(selected);
                String caption = (active ? "> " : "") + name;

                this.options.add(new UIButton(IKey.constant(caption), (b) -> {
                    if (GrassWaveSettings.sourcePack != null) {
                        GrassWaveSettings.sourcePack.set(name);
                    }

                    this.refresh();
                }));
            }

            this.options.add(UI.label(IKey.constant("—— 选择补丁 ——")));

            for (String name : Patcher.PATCHES) {
                boolean active = name.equals(patch);

                this.options.add(new UIButton(IKey.constant((active ? "> " : "") + name), (b) -> {
                    if (GrassWaveSettings.patchName != null) {
                        GrassWaveSettings.patchName.set(name);
                    }

                    this.refresh();
                }));
            }

            this.options.add(new UIButton(IKey.constant("立即打补丁"), (b) -> {
                String status = Patcher.patch(GrassWaveSettings.sourcePack(), GrassWaveSettings.patchName());

                if (GrassWaveSettings.status != null) {
                    GrassWaveSettings.status.set(status);
                }

                this.refresh();
            }));

            int existing = Patcher.existingVersion(selected);

            if (existing != 0) {
                String text = existing < 0
                    ? "提示：已存在同名副本但没有版本标记，建议重新打一次补丁"
                    : (existing == Patcher.VERSION
                        ? "提示：副本已是 v" + existing + "，如需刷新可以直接再打一次"
                        : "警告：副本是 v" + existing + "，和当前 v" + Patcher.VERSION + " 不一致，请重新打补丁");

                this.options.add(UI.label(IKey.constant(text)));
            }

            String status = GrassWaveSettings.status();

            if (!status.isEmpty()) {
                this.options.add(UI.label(IKey.constant("上次结果：" + status)));
            }
        } catch (Throwable t) {
            System.out.println("[GrassWave] settings section FAILED: " + t);
        }
    }
}
