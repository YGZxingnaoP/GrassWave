package com.grasswave;

import com.grasswave.client.render.WindSphereFormRenderer;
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
 * GrassWave 客户端入口。
 *
 * 1. 把 jar 内置的图标释放到 config/grasswave，并注册成 BBS 外部资源包；
 * 2. 注册风球 Form 与渲染器。
 *
 * 光影补丁不在这里跑：只有设置页里的「Patch shaders now」按钮会触发（见 UISettingsOverlayPanelMixin）。
 */
public class GrassWaveClient implements ClientModInitializer {
    public static final String MOD_ID = "grasswave";
    public static final String LOG = "[GrassWave] ";

    public static final Link FORM_ID = new Link(MOD_ID, "wind_sphere");

    private static final String ICON_RESOURCE = "/assets/grasswave/textures/icons/wind_sphere.png";
    private static final String ICON_PATH = "textures/icons/wind_sphere.png";

    @Override
    public void onInitializeClient() {
        System.out.println(LOG + "client initializer loaded");

        registerIconAssets();

        try {
            BBSMod.getForms().register(FORM_ID, WindSphereForm.class, null);
            FormUtilsClient.register(WindSphereForm.class, WindSphereFormRenderer::new);
        } catch (Throwable t) {
            System.out.println(LOG + "form registration FAILED: " + t);
            t.printStackTrace();
        }
    }

    /** 释放图标资源并注册成 BBS 资源包（供 Form 图标使用）。 */
    private static void registerIconAssets() {
        try (InputStream in = GrassWaveClient.class.getResourceAsStream(ICON_RESOURCE)) {
            if (in == null) {
                System.out.println(LOG + "icon resource missing in jar");

                return;
            }

            Path dir = FabricLoader.getInstance().getGameDir().resolve("config").resolve(MOD_ID);
            Path png = dir.resolve(ICON_PATH);

            Files.createDirectories(png.getParent());
            Files.copy(in, png, StandardCopyOption.REPLACE_EXISTING);

            BBSMod.getProvider().register(new ExternalAssetsSourcePack(MOD_ID, dir.toFile()));
        } catch (Throwable t) {
            System.out.println(LOG + "icon pack FAILED: " + t);
        }
    }
}
