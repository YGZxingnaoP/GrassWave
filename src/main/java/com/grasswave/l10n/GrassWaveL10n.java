package com.grasswave.l10n;

import mchorse.bbs_mod.l10n.L10n;

/**
 * 设置页中文文案。BBS 的键名规则（见 UIValueFactory）：
 * &lt;配置id&gt;.config.title / .&lt;分类id&gt;.title / .&lt;分类id&gt;.&lt;值id&gt;，注释是值id + "-comment"。
 * 分类标题的键在 BBS 各版本里拼法不完全一样，所以两种都注册一遍（多注册无害）。
 */
public final class GrassWaveL10n {
    private GrassWaveL10n() {}

    public static void register(L10n l10n) {
        if (l10n == null) {
            return;
        }

        key(l10n, "grasswave.config.title", "风球 / 风箱（GrassWave）");

        key(l10n, "grasswave.config.general.title", "通用");
        key(l10n, "grasswave.general.title", "通用");
        key(l10n, "general.title", "通用");

        value(l10n, "show_guides", "显示线框",
            "在编辑器和场景里画出风球 / 风箱的线框，方便对准中心与边界");
        value(l10n, "follow_irl_visibility", "参考线跟随 Cubed 的 IRL 开关",
            "开启时，参考线还会跟随 BBS Cubed 右键菜单里的「IRL」开关；关掉则只认上面的「显示线框」。没装 Cubed 时这项无效");
        value(l10n, "max_spheres", "风球数量上限",
            "同时生效的风球数量（0 = 关闭）。光影端最多 8 个，超出的按离相机最近的保留。风箱另有固定上限 4 个");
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
