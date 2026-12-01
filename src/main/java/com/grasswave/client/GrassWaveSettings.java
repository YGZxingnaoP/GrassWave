package com.grasswave.client;

import com.grasswave.wave.WaveRegistry;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

/**
 * 设置项引用（在 BBS 设置面板里显示，注册见 GrassWaveAddon）。
 *
 * show_guides   编辑/场景里画不画线框球
 * max_spheres   同时生效的风球上限（0 = 关闭，最大 8，受 shader 端数量限制）
 * source_pack   玩家选中的光影包（原样名字，不做任何猜测）
 * patch_name    玩家选中的补丁文件
 * status        上次打补丁的结果
 */
public final class GrassWaveSettings {
    public static ValueBoolean showGuides;
    public static ValueInt maxSpheres;
    public static ValueString sourcePack;
    public static ValueString patchName;
    public static ValueString status;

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

    public static String sourcePack() {
        return sourcePack == null || sourcePack.get() == null ? "" : sourcePack.get();
    }

    public static String patchName() {
        String value = patchName == null ? null : patchName.get();

        return value == null || value.isEmpty() ? "complementary.gw" : value;
    }

    public static String status() {
        String value = status == null ? null : status.get();

        return value == null ? "" : value;
    }
}
