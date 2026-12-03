package com.grasswave;

import com.grasswave.client.GrassWaveSettings;
import com.grasswave.wave.WaveRegistry;
import mchorse.bbs_mod.api.BBSAddonMod;
import mchorse.bbs_mod.api.Subscribe;
import mchorse.bbs_mod.api.events.RegisterSettingsEvent;
import mchorse.bbs_mod.ui.utils.icons.Icons;

/**
 * BBS 通用插件入口（bbs-addon）：设置页必须在这里注册 —— RegisterSettingsEvent 走通用总线，
 * bbs-client-addon 收不到（IRLights 的设置页同样写在通用插件里）。补丁只由设置页按钮触发。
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
            GrassWaveSettings.followIrl = builder.getBoolean("follow_irl_visibility", true);
            GrassWaveSettings.maxSpheres = builder.getInt("max_spheres", WaveRegistry.MAX);
        });
    }
}
