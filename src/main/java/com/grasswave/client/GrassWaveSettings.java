package com.grasswave.client;

import com.grasswave.wave.WaveRegistry;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

/**
 * 设置项引用（在 BBS 设置面板里显示，注册见 GrassWaveAddon）。
 *
 * 设置页只留**两个真正需要手调的开关**：
 *   show_guides   编辑/场景里画不画线框球
 *   max_spheres   同时生效的风球上限（0 = 关闭，最大 8，受 shader 端数量限制）
 *
 * 「源光影包 / 补丁 / 上次结果」原来也是三项 BBS 设置（= 三个文本输入框），
 * 但它们真正的入口是补丁面板里的两个列表 —— 两套控件改同一份数据只会让人看花眼，
 * 所以搬到了 {@link com.grasswave.client.patch.PatchSelection}（落盘 config/grasswave/patcher.txt）。
 */
public final class GrassWaveSettings {
    public static ValueBoolean showGuides;
    public static ValueInt maxSpheres;

    private GrassWaveSettings() {}

    public static boolean guides() {
        return showGuides == null || showGuides.get();
    }

    public static int maxSpheres() {
        if (maxSpheres == null) {
            return WaveRegistry.MAX;
        }

        int value = maxSpheres.get();

        return Math.max(0, Math.min(WaveRegistry.MAX, value));
    }
}
