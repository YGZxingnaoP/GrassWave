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
import java.util.Map;

/**
 * 设置页里的光影补丁面板：列表选择源包与补丁、检测旧版本不匹配并醒目提示重打。
 */
public final class UIPatcherSection {
    private static final int OK_COLOR = 0x55FF55;
    private static final int WARN_COLOR = 0xFFAA00;
    private static final int ERR_COLOR = 0xFF5555;
    private static final int META_COLOR = 0xAAAAAA;

    private static UIText metaLabel;
    private static UIText statusLabel;

    private UIPatcherSection() {}

    /** 由 UISettingsOverlayPanelMixin 在 refresh() 末尾调用。 */
    public static void append(UIScrollView options, Runnable rebuild) {
        final String selected = PatchSelection.pack();

        options.add(header(rebuild));

        /* ── 全局过期副本提醒（只要存在版本 != Patcher.VERSION 的副本就置顶标红） ── */
        List<String> outdated = Patcher.listOutdatedCopies();

        if (!outdated.isEmpty()) {
            String summary = outdated.get(0) + (outdated.size() > 1 ? " 等 " + outdated.size() + " 个" : "");
            UIText banner = new UIText(IKey.constant(
                "⚠ 检测到旧版补丁副本（与当前 v" + Patcher.VERSION + " 不匹配，需要重新打补丁并重载光影）：" + summary
            )).color(ERR_COLOR, true);

            options.add(banner);
        }

        /* ── 源包 ──────────────────────────────────────────────── */
        options.add(UI.label(IKey.constant("源包")));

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
            packs.emptyState(IKey.constant("shaderpacks 里没有光影包"));
        }

        options.add(packs);

        /* ── 补丁 ──────────────────────────────────────────────── */
        options.add(UI.label(IKey.constant("补丁")));

        UILabelList<String> patches = new UILabelList<>((list) -> {
            if (!list.isEmpty()) {
                PatchSelection.patch(list.get(0).value);
                updateMeta();
            }
        });

        patches.background();
        patches.h(52);

        for (String name : Patcher.PATCHES) {
            patches.add(IKey.constant(Patcher.label(name)), name);
        }

        patches.setCurrentValue(PatchSelection.patch());
        options.add(patches);

        /* ── 版本信息（版本不匹配时高亮标红提示重打） ─────────────── */
        metaLabel = new UIText(IKey.constant("")).color(META_COLOR, true);
        options.add(metaLabel);
        updateMeta();

        /* ── 一键补丁 ──────────────────────────────────────────── */
        options.add(UI.row(3, 0, 20, new UIButton(IKey.constant("一键补丁"), (b) -> {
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

    /** 展示补丁兼容版本，并对选定源包的旧副本做显著版本不匹配提示。 */
    private static void updateMeta() {
        if (metaLabel == null) {
            return;
        }

        String pack = PatchSelection.pack();

        if (pack.isEmpty()) {
            setMeta("先选源包（只复制，不改原包；当前补丁版本 v" + Patcher.VERSION + "）", META_COLOR);

            return;
        }

        Map<String, String> info = Patcher.describe(PatchSelection.patch());
        StringBuilder sb = new StringBuilder("最低 ").append(info.getOrDefault("minpack", "?"));

        String tested = info.get("tested");

        if (tested != null && !tested.isEmpty()) {
            sb.append(" · 已验证 ").append(tested);
        }

        int existing = Patcher.existingVersion(pack);

        if (existing == -1) {
            setMeta("⚠ 该包副本无版本标记（当前需要 v" + Patcher.VERSION + "），请重新打补丁！", ERR_COLOR);
        } else if (existing > 0 && existing != Patcher.VERSION) {
            setMeta("⚠ 版本不匹配：现有副本为 v" + existing + "，当前模组需要 v" + Patcher.VERSION + "，请点击「一键补丁」重打！", ERR_COLOR);
        } else if (existing == Patcher.VERSION) {
            setMeta(sb + " · 已是最新补丁 v" + Patcher.VERSION, OK_COLOR);
        } else {
            setMeta(sb + " · 尚未生成副本（将写入 v" + Patcher.VERSION + "）", WARN_COLOR);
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

        statusLabel.text(IKey.constant(text.isEmpty() ? "还没打过" : text));
        statusLabel.color(ok ? OK_COLOR : (text.isEmpty() ? META_COLOR : ERR_COLOR), true);
    }

    private static UIElement header(Runnable rebuild) {
        UIIcon refresh = new UIIcon(Icons.REFRESH, (b) -> {
            if (rebuild != null) {
                rebuild.run();
            }
        });

        refresh.tooltip(IKey.constant("刷新列表"));

        UIIcon folder = new UIIcon(Icons.FOLDER, (b) -> openFolder());
        folder.tooltip(IKey.constant("打开目录"));

        UIElement row = new UIElement();

        row.row(4).preferred(0).height(18);

        UILabel title = UI.label(IKey.constant("光影补丁 v" + Patcher.VERSION), 18);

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
