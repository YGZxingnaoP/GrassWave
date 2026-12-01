package com.grasswave.l10n;

import mchorse.bbs_mod.l10n.L10n;

/**
 * 设置页中文文案。
 *
 * BBS 设置项的键名规则（见 UIValueFactory）：
 *   &lt;配置id&gt;.config.title                          页面标题
 *   &lt;配置id&gt;.config.&lt;分类id&gt;.title                 分类标题
 *   &lt;配置id&gt;.config.&lt;分类id&gt;.&lt;值id&gt;                每个值的标签
 *   &lt;配置id&gt;.config.&lt;分类id&gt;.&lt;值id&gt;-comment        值下面的注释（注意是 -comment）
 *
 * 分类标题的键在两个版本里拼法不完全一样，所以两种都注册一遍，不会有害。
 */
public final class GrassWaveL10n {
    private GrassWaveL10n() {}

    public static void register(L10n l10n) {
        if (l10n == null) {
            return;
        }

        key(l10n, "grasswave.config.title", "风球（GrassWave）");

        key(l10n, "grasswave.config.general.title", "通用");
        key(l10n, "grasswave.general.title", "通用");
        key(l10n, "general.title", "通用");

        value(l10n, "show_guides", "显示线框球",
            "在编辑器和场景里画出风球的线框，方便对准球心");
        value(l10n, "max_spheres", "风球数量上限",
            "同时生效的风球数量（0 = 关闭）。光影端最多 8 个，超出的按离相机最近的保留");
        value(l10n, "source_pack", "源光影包",
            "要复制的光影包，在下面的列表里点选（源包永远只读，不会被改）");
        value(l10n, "patch_name", "补丁文件",
            "Complementary 用 complementary.gw，IterationRP 用 iterationrp.gw");
        value(l10n, "status", "上次结果",
            "上一次打补丁的结果");
    }

    private static void value(L10n l10n, String id, String label, String comment) {
        key(l10n, "grasswave.config.general." + id, label);
        key(l10n, "grasswave.config.general." + id + "-comment", comment);
        /* 旧版 BBS 用 .comment，留着不吃亏 */
        key(l10n, "grasswave.config.general." + id + ".comment", comment);
    }

    private static void key(L10n l10n, String key, String text) {
        l10n.getKey(key, text);
    }
}
