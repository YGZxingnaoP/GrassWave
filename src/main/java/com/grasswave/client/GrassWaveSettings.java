package com.grasswave.client;

import com.grasswave.client.compat.CubedCompat;
import com.grasswave.form.WindSphereForm;
import com.grasswave.wave.WaveRegistry;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

/** 设置项引用（注册见 GrassWaveAddon）；「源光影包 / 补丁」不在这里，只由补丁面板编辑。 */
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

    /** 世界里的参考线画不画。编辑预览只看 guides()，否则关了 IRL 就再也调不了风球 / 风箱。 */
    public static boolean guideVisible() {
        return guides() && (!followIrl() || CubedCompat.isIrlVisible());
    }

    /** 风球：退化半径（<= 0.01）不画，画出来是个噪点。 */
    public static boolean guideVisible(WindSphereForm form) {
        return form != null && form.radius.get() > 0.01F && guideVisible();
    }

    public static int maxSpheres() {
        if (maxSpheres == null) {
            return WaveRegistry.MAX;
        }

        return Math.max(0, Math.min(WaveRegistry.MAX, maxSpheres.get()));
    }
}
