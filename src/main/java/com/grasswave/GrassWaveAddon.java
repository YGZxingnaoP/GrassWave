package com.grasswave;

import com.grasswave.client.GrassWaveSettings;
import com.grasswave.wave.WaveRegistry;
import mchorse.bbs_mod.api.BBSAddonMod;
import mchorse.bbs_mod.api.Subscribe;
import mchorse.bbs_mod.api.events.RegisterSettingsEvent;
import mchorse.bbs_mod.ui.utils.icons.Icons;

/**
 * BBS 通用插件入口（bbs-addon）。
 *
 * 设置页必须在这里注册：RegisterSettingsEvent 由 BBSMod 在通用总线上 post，
 * bbs-client-addon 收不到（IRLights 的设置页同样写在通用插件里）。
 *
 * 注意：这里不触发任何打补丁动作——补丁只由设置页里的按钮（UISettingsOverlayPanelMixin）触发。
 */
public class GrassWaveAddon implements BBSAddonMod {
    public GrassWaveAddon() {
        System.out.println(GrassWaveClient.LOG + "bbs-addon loaded");
    }

    @Subscribe
    public void onRegisterSettings(RegisterSettingsEvent event) {
        event.register(Icons.SPHERE, "grasswave", (builder) -> {
            builder.category("general", Icons.SPHERE);

            GrassWaveSettings.showGuides = builder.getBoolean("show_guides", true);
            GrassWaveSettings.maxSpheres = builder.getInt("max_spheres", WaveRegistry.MAX);
            GrassWaveSettings.sourcePack = builder.getString("source_pack", "");
            GrassWaveSettings.patchName = builder.getString("patch_name", "complementary.gw");
            GrassWaveSettings.status = builder.getString("status", "");
        });
    }
}
