package com.grasswave;

import com.grasswave.client.render.WindRegionFormRenderer;
import com.grasswave.client.render.WindSphereFormRenderer;
import com.grasswave.form.WindRegionForm;
import com.grasswave.form.WindSphereForm;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.resources.packs.ExternalAssetsSourcePack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * GrassWave 客户端入口：释放 jar 内置图标并注册成 BBS 外部资源包，注册风球 / 风箱 Form 与渲染器。
 * 光影补丁不在这里跑 —— 只有设置页里的「Patch shaders now」按钮会触发（见 UISettingsOverlayPanelMixin）。
 */
public class GrassWaveClient implements ClientModInitializer {
    public static final String MOD_ID = "grasswave";
    public static final String LOG = "[GrassWave] ";

    public static final Link SPHERE_ID = new Link(MOD_ID, "wind_sphere");
    public static final Link REGION_ID = new Link(MOD_ID, "wind_region");

    private static final String[] ICONS = {
        "textures/icons/wind_sphere.png",
        "textures/icons/wind_region_box.png",
        "textures/icons/wind_region_sphere.png"
    };

    @Override
    public void onInitializeClient() {
        System.out.println(LOG + "client initializer loaded");

        registerIconAssets();

        try {
            BBSMod.getForms().register(SPHERE_ID, WindSphereForm.class, null);
            BBSMod.getForms().register(REGION_ID, WindRegionForm.class, null);
            FormUtilsClient.register(WindSphereForm.class, WindSphereFormRenderer::new);
            FormUtilsClient.register(WindRegionForm.class, WindRegionFormRenderer::new);
        } catch (Throwable t) {
            System.out.println(LOG + "form registration FAILED: " + t);
            t.printStackTrace();
        }
    }

    /** 释放图标资源并注册成 BBS 资源包（供 Form 图标使用）。少一个图标就少一个 form 的图标。 */
    private static void registerIconAssets() {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("config").resolve(MOD_ID);
        boolean any = false;

        for (String icon : ICONS) {
            Path png = dir.resolve(icon);

            try (InputStream in = GrassWaveClient.class.getResourceAsStream("/assets/" + MOD_ID + "/" + icon)) {
                if (in == null) {
                    System.out.println(LOG + "icon resource missing in jar: " + icon);

                    continue;
                }

                Files.createDirectories(png.getParent());
                Files.copy(in, png, StandardCopyOption.REPLACE_EXISTING);
                any = true;
            } catch (Throwable t) {
                System.out.println(LOG + "icon copy FAILED (" + icon + "): " + t);
            }
        }

        if (!any) {
            return;
        }

        try {
            BBSMod.getProvider().register(new ExternalAssetsSourcePack(MOD_ID, dir.toFile()));
        } catch (Throwable t) {
            System.out.println(LOG + "icon pack FAILED: " + t);
        }
    }
}
