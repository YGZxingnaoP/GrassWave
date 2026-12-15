package com.grasswave.client.patch;

import com.grasswave.GrassWaveClient;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 光影补丁器。
 *
 * 设计原则：
 * - 不做正则/模糊匹配：源包由玩家在设置页手选，补丁也由玩家手选；
 * - 把选中的包复制成 "<包名>_GrassWave"，再在副本上注入补丁，从不修改源包；
 * - 任意一条规则未命中 → 删除整个副本（绝不留半成品）。
 */
public final class Patcher {
    public static final String SUFFIX = "_GrassWave";

    /** 补丁内容版本：改动注入内容时 +1，.gw 里的 @version 必须与它一致。 */
    public static final int VERSION = 43;

    /** 内置补丁（玩家在设置页里选）。 */
    public static final String[] PATCHES = { "complementary.gw", "iterationrp.gw" };

    private static final String MARKER = "grasswave.marker";

    private Patcher() {}

    public static Path shaderpacksDir() {
        return FabricLoader.getInstance().getGameDir().resolve("shaderpacks");
    }

    /** 列出 shaderpacks 目录下所有可选包名（目录或 zip），不排序猜测、不过滤名字。 */
    public static List<String> listShaderpacks() {
        List<String> out = new ArrayList<>();
        Path dir = shaderpacksDir();

        if (!Files.isDirectory(dir)) {
            return out;
        }

        try (Stream<Path> stream = Files.list(dir)) {
            for (Path p : stream.sorted(Comparator.comparing(q -> q.getFileName().toString())).collect(Collectors.toList())) {
                String name = p.getFileName().toString();

                if (name.startsWith(".") || name.endsWith(SUFFIX) || name.endsWith(".txt") || name.endsWith(".md")) {
                    continue;
                }

                if (Files.isDirectory(p) || name.toLowerCase().endsWith(".zip")) {
                    out.add(name);
                }
            }
        } catch (IOException e) {
            System.out.println(GrassWaveClient.LOG + "list shaderpacks failed: " + e);
        }

        return out;
    }

    /** 扫描 shaderpacks 目录中所有版本号与当前 VERSION 不匹配的 *_GrassWave 副本。 */
    public static List<String> listOutdatedCopies() {
        List<String> out = new ArrayList<>();
        Path dir = shaderpacksDir();

        if (!Files.isDirectory(dir)) {
            return out;
        }

        try (Stream<Path> stream = Files.list(dir)) {
            for (Path p : stream.sorted(Comparator.comparing(q -> q.getFileName().toString())).collect(Collectors.toList())) {
                String name = p.getFileName().toString();

                if (!Files.isDirectory(p) || !name.endsWith(SUFFIX)) {
                    continue;
                }

                int ver = readMarkerVersion(p);

                if (ver != VERSION) {
                    out.add(name + (ver > 0 ? " (v" + ver + ")" : " (无版本标记)"));
                }
            }
        } catch (IOException ignored) {
        }

        return out;
    }

    /** 已存在的副本对应的补丁版本；没有副本返回 0，无标记或损坏返回 -1。 */
    public static int existingVersion(String sourceName) {
        if (sourceName == null || sourceName.isEmpty()) {
            return 0;
        }

        Path copy = copyPath(sourceName);

        if (copy == null || !Files.isDirectory(copy)) {
            return 0;
        }

        return readMarkerVersion(copy);
    }

    private static int readMarkerVersion(Path copyDir) {
        Path marker = copyDir.resolve(MARKER);

        if (!Files.isRegularFile(marker)) {
            return -1;
        }

        try {
            String text = new String(Files.readAllBytes(marker), StandardCharsets.UTF_8);

            for (String line : text.split("\\r?\\n")) {
                int at = line.indexOf(" v");

                if (at >= 0) {
                    return Integer.parseInt(line.substring(at + 2).trim());
                }
            }
        } catch (Exception ignored) {
        }

        return -1;
    }

    /** 用玩家选的源包 + 补丁生成副本，返回状态字符串。 */
    public static String patch(String sourceName, String patchResource) {
        if (sourceName == null || sourceName.isEmpty()) {
            return "先选源包";
        }

        if (patchResource == null || patchResource.isEmpty()) {
            return "先选补丁";
        }

        if (!isSafeName(sourceName)) {
            return "包名不合法: " + sourceName;
        }

        if (sourceName.endsWith(SUFFIX)) {
            return "这是已经打过补丁的副本，请选源包: " + sourceName;
        }

        Path dir = shaderpacksDir();
        Path src = dir.resolve(sourceName);

        if (!Files.exists(src)) {
            return "找不到: " + sourceName;
        }

        Path dst = copyPath(sourceName);

        try {
            Patch patch = loadPatch(patchResource);

            if (patch.version != VERSION) {
                return "补丁版本不匹配（补丁 v" + patch.version + "，模组 v" + VERSION + "）";
            }

            if (Files.exists(dst)) {
                deleteRecursively(dst);
            }

            copyPack(src, dst);

            List<String> misses = applyPatch(dst, patch);

            if (!misses.isEmpty()) {
                deleteRecursively(dst);

                String detail = misses.get(0) + (misses.size() > 1 ? " 等 " + misses.size() + " 处" : "");
                String status = "不适用（已删副本）：" + detail;

                System.out.println(GrassWaveClient.LOG + "patcher: " + status);
                misses.forEach(m -> System.out.println(GrassWaveClient.LOG + "  miss: " + m));

                return status;
            }

            Files.write(
                dst.resolve(MARKER),
                ("GrassWave patch v" + VERSION + "\npatch " + patchResource + "\nfrom " + sourceName + "\n").getBytes(StandardCharsets.UTF_8)
            );

            String status = "完成：" + dst.getFileName() + "（光影菜单里选它）";

            System.out.println(GrassWaveClient.LOG + "patcher: " + status);

            return status;
        } catch (Exception e) {
            System.out.println(GrassWaveClient.LOG + "patch failed: " + e);
            e.printStackTrace();

            return "失败: " + e;
        }
    }

    private static Path copyPath(String sourceName) {
        String base = sourceName.toLowerCase().endsWith(".zip") ? sourceName.substring(0, sourceName.length() - 4) : sourceName;

        if (!isSafeName(base)) {
            return null;
        }

        return shaderpacksDir().resolve(base + SUFFIX);
    }

    private static boolean isSafeName(String name) {
        if (name == null || name.isEmpty() || name.equals(".") || name.equals("..")) {
            return false;
        }

        return name.indexOf('/') < 0 && name.indexOf('\\') < 0 && name.indexOf(':') < 0;
    }

    private static void copyPack(Path src, Path dst) throws IOException {
        if (Files.isDirectory(src)) {
            copyDirectory(src, dst);
        } else {
            unzip(src, dst);
        }
    }

    private static void copyDirectory(Path src, Path dst) throws IOException {
        Files.createDirectories(dst);

        try (Stream<Path> stream = Files.list(src)) {
            for (Path p : stream.collect(Collectors.toList())) {
                Path target = dst.resolve(p.getFileName().toString());

                if (Files.isDirectory(p)) {
                    copyDirectory(p, target);
                } else {
                    Files.copy(p, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    /** 解压光影 zip；若包内多套了一层唯一顶层目录（不含根级 shaders/），自动剥离，与校验脚本一致。 */
    private static void unzip(Path zipFile, Path dst) throws IOException {
        String stripPrefix = detectSingleWrapperPrefix(zipFile);

        Files.createDirectories(dst);

        try (ZipInputStream zin = new ZipInputStream(Files.newInputStream(zipFile), StandardCharsets.UTF_8)) {
            ZipEntry entry;

            while ((entry = zin.getNextEntry()) != null) {
                String name = entry.getName().replace('\\', '/');

                if (!stripPrefix.isEmpty()) {
                    if (!name.startsWith(stripPrefix)) {
                        continue;
                    }

                    name = name.substring(stripPrefix.length());
                }

                if (name.isEmpty()) {
                    continue;
                }

                Path out = dst.resolve(name).normalize();

                if (!out.startsWith(dst)) {
                    continue;
                }

                if (entry.isDirectory()) {
                    Files.createDirectories(out);
                } else {
                    Files.createDirectories(out.getParent());
                    Files.copy(zin, out, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static String detectSingleWrapperPrefix(Path zipFile) throws IOException {
        String commonTop = null;
        boolean hasShadersInsideTop = false;

        try (ZipInputStream zin = new ZipInputStream(Files.newInputStream(zipFile), StandardCharsets.UTF_8)) {
            ZipEntry entry;

            while ((entry = zin.getNextEntry()) != null) {
                String name = entry.getName().replace('\\', '/');

                while (name.startsWith("/")) {
                    name = name.substring(1);
                }

                if (name.isEmpty() || name.startsWith("__MACOSX/")) {
                    continue;
                }

                int slash = name.indexOf('/');

                if (slash <= 0) {
                    return "";
                }

                String top = name.substring(0, slash);

                if (top.equalsIgnoreCase("shaders")) {
                    return "";
                }

                if (commonTop == null) {
                    commonTop = top;
                } else if (!commonTop.equals(top)) {
                    return "";
                }

                if (name.regionMatches(true, slash + 1, "shaders/", 0, 8)) {
                    hasShadersInsideTop = true;
                }
            }
        }

        return (commonTop != null && hasShadersInsideTop) ? (commonTop + "/") : "";
    }

    private static void deleteRecursively(Path p) throws IOException {
        if (!Files.exists(p)) {
            return;
        }

        try (Stream<Path> walk = Files.walk(p)) {
            for (Path q : walk.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) {
                Files.deleteIfExists(q);
            }
        }
    }

    /* ------------------------------------------------------------------ .gw */

    private static final class Rule {
        boolean writeFile;
        boolean optional;
        boolean noEol;
        String path;
        String from;
        String to;
    }

    private static final class Patch {
        int version;
        final List<Rule> rules = new ArrayList<>();
    }

    private static Patch loadPatch(String resource) throws IOException {
        String text;

        try (InputStream in = Patcher.class.getResourceAsStream("/assets/grasswave/patches/" + resource)) {
            if (in == null) {
                throw new IOException("内置补丁缺失: " + resource);
            }

            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        String[] lines = text.split("\\r?\\n");
        Patch patch = new Patch();
        int[] i = { 0 };

        while (i[0] < lines.length) {
            String line = lines[i[0]].trim();

            if (line.startsWith("@version ")) {
                patch.version = Integer.parseInt(line.substring(9).trim());
                i[0]++;
            } else if (line.startsWith("@file ")) {
                Rule rule = new Rule();

                rule.writeFile = true;
                rule.path = line.substring(6).trim();
                i[0]++;
                rule.from = readBlock(lines, i);
                patch.rules.add(rule);
            } else if (line.startsWith("@swap-nolf ")) {
                Rule rule = new Rule();

                rule.noEol = true;
                rule.path = line.substring(11).trim();
                i[0]++;
                rule.from = readBlock(lines, i);
                rule.to = readBlock(lines, i);
                patch.rules.add(rule);
            } else if (line.startsWith("@swap-optional ")) {
                Rule rule = new Rule();

                rule.optional = true;
                rule.path = line.substring(15).trim();
                i[0]++;
                rule.from = readBlock(lines, i);
                rule.to = readBlock(lines, i);
                patch.rules.add(rule);
            } else if (line.startsWith("@swap ")) {
                Rule rule = new Rule();

                rule.path = line.substring(6).trim();
                i[0]++;
                rule.from = readBlock(lines, i);
                rule.to = readBlock(lines, i);
                patch.rules.add(rule);
            } else {
                i[0]++;
            }
        }

        if (patch.version <= 0) {
            throw new IOException("补丁缺少 @version: " + resource);
        }

        if (patch.rules.isEmpty()) {
            throw new IOException("补丁没有任何规则: " + resource);
        }

        return patch;
    }

    /** 应用补丁，返回未命中的规则说明（空 = 全部命中）。 */
    private static List<String> applyPatch(Path root, Patch patch) throws IOException {
        List<String> misses = new ArrayList<>();

        for (Rule rule : patch.rules) {
            Path file = resolveInside(root, rule.path);

            if (file == null) {
                misses.add("非法路径: " + rule.path);

                continue;
            }

            if (rule.writeFile) {
                Files.createDirectories(file.getParent());
                Files.write(file, rule.from.getBytes(StandardCharsets.UTF_8));

                continue;
            }

            String from = rule.noEol ? stripEol(rule.from) : rule.from;
            String to = rule.noEol ? stripEol(rule.to) : rule.to;

            if (!Files.isRegularFile(file)) {
                misses.add("文件不存在: " + rule.path);

                continue;
            }

            String raw = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            boolean crlf = raw.contains("\r\n");
            String text = raw.replace("\r\n", "\n");

            if (!text.contains(from)) {
                if (text.contains(to)) {
                    System.out.println(GrassWaveClient.LOG + "  already: " + rule.path);

                    continue;
                }

                if (rule.optional) {
                    System.out.println(GrassWaveClient.LOG + "  optional skip: " + rule.path);

                    continue;
                }

                String head = from.trim().split("\n")[0];

                misses.add("锚点未命中: " + rule.path + " -> " + (head.length() > 60 ? head.substring(0, 60) : head));

                continue;
            }

            String out = text.replace(from, to);

            Files.write(file, (crlf ? out.replace("\n", "\r\n") : out).getBytes(StandardCharsets.UTF_8));
        }

        return misses;
    }

    private static String stripEol(String text) {
        return text.endsWith("\n") ? text.substring(0, text.length() - 1) : text;
    }

    private static Path resolveInside(Path root, String relative) {
        if (relative == null || relative.isEmpty()) {
            return null;
        }

        Path out = root.resolve(relative).normalize();

        return out.startsWith(root) ? out : null;
    }

    private static String readBlock(String[] lines, int[] i) {
        StringBuilder sb = new StringBuilder();
        boolean started = false;

        while (i[0] < lines.length) {
            String l = lines[i[0]];

            if (!started) {
                if (l.trim().equals("<<<")) {
                    started = true;
                }

                i[0]++;
                continue;
            }

            if (l.trim().equals(">>>")) {
                i[0]++;
                break;
            }

            sb.append(l).append('\n');
            i[0]++;
        }

        return sb.toString();
    }

    /** 补丁头的展示信息（设置页用）。 */
    public static Map<String, String> describe(String resource) {
        Map<String, String> out = new HashMap<>();

        out.put("version", Integer.toString(VERSION));

        try (InputStream in = Patcher.class.getResourceAsStream("/assets/grasswave/patches/" + resource)) {
            if (in == null) {
                return out;
            }

            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);

            for (String line : text.split("\\r?\\n")) {
                String t = line.trim();

                if (t.startsWith("@target ")) {
                    out.put("target", t.substring(8).trim());
                } else if (t.startsWith("@name ")) {
                    out.put("name", t.substring(6).trim());
                } else if (t.startsWith("@minpack ")) {
                    out.put("minpack", t.substring(9).trim());
                } else if (t.startsWith("@tested ")) {
                    out.put("tested", t.substring(8).trim());
                } else if (t.startsWith("@version ")) {
                    out.put("version", t.substring(9).trim());
                } else if (t.startsWith("@file ") || t.startsWith("@swap ")) {
                    break;
                }
            }
        } catch (Exception ignored) {
        }

        return out;
    }

    public static String label(String resource) {
        Map<String, String> info = describe(resource);
        String name = info.get("name");
        String minpack = info.get("minpack");

        if (name == null) {
            name = resource;
        }

        return minpack == null ? name : name + "（最低 " + minpack + "）";
    }
}
