package com.grasswave.client.ui;

import com.grasswave.client.patch.PatchSelection;
import com.grasswave.client.patch.Patcher;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.list.UILabelList;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.List;

/**
 * 设置页里的光影补丁面板（**列表式**，抄 irlite 的 UIPatcherSection）。
 *
 * 以前的版本是「每个光影包一个按钮 + 每个补丁一个按钮」，包一多按钮就刷满整页。
 * 现在只有两个 {@link UILabelList}：
 *
 * <pre>
 *   光影补丁器 v33                        [刷新] [打开目录]
 *   ┌ 源光影包 ────────────────────────────────┐
 *   │ ComplementaryUnbound_r5.9.3.zip          │   滚动列表（h=80）
 *   └─────────────────────────────────────────┘
 *   ┌ 补丁 ───────────────────────────────────┐
 *   │ Complementary 公共包 · 最低 r5.5+         │   （h=56）
 *   │ IterationRP 公共包 · 最低 v0.8.26         │
 *   └─────────────────────────────────────────┘
 *   目标 Complementary · 最低光影包版本 r5.5+（已验证 …）   ← 一行灰字
 *   [立即打补丁]
 *   结果：完成 …                                ← 成功绿 / 失败红
 * </pre>
 *
 * 「最低支持版本」全部来自 .gw 头部的 {@code @name / @minpack / @tested}，
 * 改补丁内容不用改 Java。
 */
public final class UIPatcherSection {
    private static final int OK_COLOR = 0x55FF55;
    private static final int ERR_COLOR = 0xFF5555;
    private static final int META_COLOR = 0xAAAAAA;

    private static UIText metaLabel;
    private static UIText statusLabel;

    private UIPatcherSection() {}

    /** 由 UISettingsOverlayPanelMixin 在 refresh() 末尾调用。 */
    public static void append(UIScrollView options, Runnable rebuild) {
        final String selected = PatchSelection.pack();

        options.add(header(rebuild));

        /* ── 源光影包 ───────────────────────────────────────────── */
        UILabelList<String> packs = new UILabelList<>((list) -> {
            if (!list.isEmpty()) {
                PatchSelection.pack(list.get(0).value);
                updateMeta();
            }
        });

        packs.background();
        packs.h(80);

        List<String> names = Patcher.listShaderpacks();

        for (String name : names) {
            packs.add(IKey.constant(name), name);
        }

        if (!selected.isEmpty()) {
            packs.setCurrentValue(selected);
        }

        if (names.isEmpty()) {
            packs.emptyState(IKey.constant("shaderpacks 目录里没有光影包"));
        }

        options.add(packs);

        /* ── 补丁 ──────────────────────────────────────────────── */
        UILabelList<String> patches = new UILabelList<>((list) -> {
            if (!list.isEmpty()) {
                PatchSelection.patch(list.get(0).value);
                updateMeta();
            }
        });

        patches.background();
        patches.h(56);

        for (String name : Patcher.PATCHES) {
            patches.add(IKey.constant(Patcher.label(name)), name);
        }

        patches.setCurrentValue(PatchSelection.patch());
        options.add(patches);

        /* ── 目标 / 最低支持版本 ──────────────────────────────── */
        metaLabel = new UIText(IKey.constant("")).color(META_COLOR, true);
        options.add(metaLabel);
        updateMeta();

        /* ── 执行 ──────────────────────────────────────────────── */
        options.add(UI.row(3, 0, 20, new UIButton(IKey.constant("立即打补丁"), (b) -> {
            String result = Patcher.patch(PatchSelection.pack(), PatchSelection.patch());

            PatchSelection.status(result);
            setStatus(result);

            if (rebuild != null) {
                rebuild.run();
            }
        })));

        statusLabel = new UIText(IKey.constant("")).color(META_COLOR, true);
        options.add(statusLabel);
        setStatus(PatchSelection.status());
    }

    /** 一行灰字：这个补丁打给谁、最低支持到哪个光影包版本、在哪些版本上验证过。 */
    private static void updateMeta() {
        if (metaLabel == null) {
            return;
        }

        String patch = PatchSelection.patch();
        String pack = PatchSelection.pack();

        if (pack.isEmpty()) {
            setMeta("先在下面的列表里选一个源光影包（不会改它，只会复制一份加后缀的副本）。", META_COLOR);

            return;
        }

        java.util.Map<String, String> info = Patcher.describe(patch);
        StringBuilder sb = new StringBuilder();

        sb.append("补丁 v").append(info.getOrDefault("version", "?"));
        sb.append(" · 目标 ").append(info.getOrDefault("target", "?"));
        sb.append(" · 最低光影包版本 ").append(info.getOrDefault("minpack", "?"));

        String tested = info.get("tested");

        if (tested != null) {
            sb.append("（已验证：").append(tested).append("）");
        }

        int existing = Patcher.existingVersion(pack);

        if (existing == -1) {
            setMeta(sb + "\n已有同名副本但没有版本标记，建议重新打一次。", ERR_COLOR);
        } else if (existing > 0 && existing != Patcher.VERSION) {
            setMeta(sb + "\n副本是 v" + existing + "（旧），请重新打补丁。", ERR_COLOR);
        } else {
            setMeta(sb.toString(), META_COLOR);
        }
    }

    private static void setMeta(String text, int color) {
        metaLabel.text(IKey.constant(text));
        metaLabel.color(color, true);
    }

    private static void setStatus(String text) {
        if (statusLabel == null) {
            return;
        }

        boolean ok = text.startsWith("完成");

        statusLabel.text(IKey.constant(text.isEmpty() ? "（还没打过补丁）" : "结果：" + text));
        statusLabel.color(ok ? OK_COLOR : ERR_COLOR, true);
    }

    private static UIElement header(Runnable rebuild) {
        UIIcon refresh = new UIIcon(Icons.REFRESH, (b) -> {
            if (rebuild != null) {
                rebuild.run();
            }
        });

        refresh.tooltip(IKey.constant("重新扫描 shaderpacks 目录"));

        UIIcon folder = new UIIcon(Icons.FOLDER, (b) -> openFolder());
        folder.tooltip(IKey.constant("打开 shaderpacks 目录"));

        UIElement row = new UIElement();

        row.row(4).preferred(0).height(18);

        UILabel title = UI.label(IKey.constant("光影补丁器 v" + Patcher.VERSION), 18);

        title.labelAnchor(0.0F, 0.5F);

        refresh.wh(20, 18);
        folder.wh(20, 18);

        row.add(title, refresh, folder);

        return row;
    }

    private static void openFolder() {
        try {
            net.minecraft.util.Util.getOperatingSystem().open(Patcher.shaderpacksDir().toFile());
        } catch (Throwable t) {
            System.out.println("[GrassWave] open shaderpacks folder failed: " + t);
        }
    }
}
