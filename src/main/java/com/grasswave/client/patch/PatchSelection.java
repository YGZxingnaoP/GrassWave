package com.grasswave.client.patch;

import com.grasswave.GrassWaveClient;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 补丁器的选择状态（源包 / 补丁 / 上次结果）。
 *
 * 为什么不放在 BBS 设置里：这三项在设置页里会变成三个**文本输入框**，
 * 而实际选择入口是下面的两个列表 —— 两套控件改同一份数据 = 冗余且容易看错。
 * 这里改成"只活在补丁面板里"，直接落盘到 {@code config/grasswave/patcher.txt}：
 *
 * <pre>
 *   pack=ComplementaryUnbound_r5.9.3.zip
 *   patch=complementary.gw
 * </pre>
 *
 * 结果状态（status）是纯运行时的，不落盘。
 */
public final class PatchSelection {
    private static final String DIR = GrassWaveClient.MOD_ID;
    private static final String FILE = "patcher.txt";

    private static String pack = "";
    private static String patch = Patcher.PATCHES[0];
    private static String status = "";

    private static boolean loaded;

    private PatchSelection() {}

    private static void load() {
        if (loaded) {
            return;
        }

        loaded = true;

        Path file = file();

        if (!Files.isRegularFile(file)) {
            return;
        }

        try {
            for (String line : new String(Files.readAllBytes(file), StandardCharsets.UTF_8).split("\r?\n")) {
                int at = line.indexOf('=');

                if (at <= 0) {
                    continue;
                }

                String key = line.substring(0, at).trim();
                String value = line.substring(at + 1).trim();

                if ("pack".equals(key)) {
                    pack = value;
                } else if ("patch".equals(key) && !value.isEmpty()) {
                    patch = value;
                }
            }
        } catch (Throwable t) {
            System.out.println(GrassWaveClient.LOG + "read patcher.txt failed: " + t);
        }
    }

    private static void save() {
        try {
            Path file = file();

            Files.createDirectories(file.getParent());
            Files.write(file, ("pack=" + pack + "\npatch=" + patch + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (Throwable t) {
            System.out.println(GrassWaveClient.LOG + "write patcher.txt failed: " + t);
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getGameDir().resolve("config").resolve(DIR).resolve(FILE);
    }

    public static String pack() {
        load();

        return pack;
    }

    public static void pack(String value) {
        load();

        pack = value == null ? "" : value;
        save();
    }

    public static String patch() {
        load();

        return patch;
    }

    public static void patch(String value) {
        load();

        if (value != null && !value.isEmpty()) {
            patch = value;
            save();
        }
    }

    public static String status() {
        return status;
    }

    public static void status(String value) {
        status = value == null ? "" : value;
    }
}
