package com.grasswave.client;

import com.grasswave.client.compat.CubedCompat;
import com.grasswave.form.WindSphereForm;
import com.grasswave.wave.WaveRegistry;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

/**
 * 设置项引用（在 BBS 设置面板里显示，注册见 GrassWaveAddon）。
 *
 * 设置页只留**三个真正需要手调的开关**：
 *   show_guides            编辑/场景里画不画参考线（3 环 + 3 轴）
 *   follow_irl_visibility  参考线是否跟随 BBS Cubed 右键菜单里的「IRL」开关
 *   max_spheres            同时生效的风球上限（0 = 关闭，最大 8，受 shader 端数量限制）
 *
 * 「源光影包 / 补丁 / 上次结果」原来也是三项 BBS 设置（= 三个文本输入框），
 * 但它们真正的入口是补丁面板里的两个列表 —— 两套控件改同一份数据只会让人看花眼，
 * 所以搬到了 {@link com.grasswave.client.patch.PatchSelection}（落盘 config/grasswave/patcher.txt）。
 */
public final class GrassWaveSettings {
    public static ValueBoolean showGuides;
    public static ValueBoolean followIrl;
    public static ValueInt maxSpheres;

    private GrassWaveSettings() {}

    public static boolean guides() {
        return showGuides == null || showGuides.get();
    }

    /** 默认跟随（未注册 / 未安装 Cubed 时都是 true） */
    public static boolean followIrl() {
        return followIrl == null || followIrl.get();
    }

    /**
     * 世界里的风球到底画不画参考线。
     *
     * 与 IRL 灯参考线行为一致：
     *   - show_guides 关掉 → 全消失；
     *   - 半径 <= 0.01 的退化球不画（画出来是个噪点）；
     *   - follow_irl_visibility 打开时，再叠一层 Cubed 的「IRL」开关
     *     （Cubed 没装 → {@link CubedCompat#isIrlVisible()} 恒 true，无副作用）。
     *
     * 注意：**编辑预览**（PREVIEW / modelRenderer / ui）不走这里，那边只看 show_guides，
     * 否则在 Cubed 里关掉 IRL 之后就再也没法调风球了。
     */
    public static boolean guideVisible(WindSphereForm form) {
        if (form == null || !guides() || form.radius.get() <= 0.01F) {
            return false;
        }

        return !followIrl() || CubedCompat.isIrlVisible();
    }

    public static int maxSpheres() {
        if (maxSpheres == null) {
            return WaveRegistry.MAX;
        }

        int value = maxSpheres.get();

        return Math.max(0, Math.min(WaveRegistry.MAX, value));
    }
}
