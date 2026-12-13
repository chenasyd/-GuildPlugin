package com.guild.core.config;

import com.guild.GuildPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Logger;

/**
 * 对比磁盘配置与 JAR 内默认配置，提示服主可能仍在使用旧版 config.yml。
 */
public final class ConfigDefaultsInspector {

    private static final int MAX_KEYS_LOGGED = 12;

    private ConfigDefaultsInspector() {
    }

    /**
     * 返回默认配置中存在、但 {@code actual} 中不存在的叶子键（有序）。
     */
    public static List<String> findMissingLeafKeys(FileConfiguration defaults, FileConfiguration actual) {
        if (defaults == null || actual == null) {
            return Collections.emptyList();
        }
        List<String> missing = new ArrayList<>();
        for (String key : defaults.getKeys(true)) {
            if (defaults.isConfigurationSection(key)) {
                continue;
            }
            if (!actual.contains(key)) {
                missing.add(key);
            }
        }
        Collections.sort(missing);
        return missing;
    }

    /**
     * 若 {@code fileName} 相对 JAR 默认配置缺少键，向控制台输出提示（不修改磁盘文件）。
     */
    public static void warnIfStale(GuildPlugin plugin, Logger logger, String fileName,
                                   FileConfiguration actual) {
        if (plugin == null || logger == null || fileName == null || actual == null) {
            return;
        }
        FileConfiguration defaults = loadDefaultsFromJar(plugin, fileName);
        if (defaults == null) {
            return;
        }
        List<String> missing = findMissingLeafKeys(defaults, actual);
        if (missing.isEmpty()) {
            return;
        }
        String sample = formatKeySample(missing);
        logger.warning("[GuildPlugin] 当前 " + fileName + " 缺少 " + missing.size()
                + " 项配置，可能仍为旧版文件（更新插件时未删除原 config）。");
        logger.warning("[GuildPlugin] 缺少项示例: " + sample);
        logger.warning("[GuildPlugin] 缺少项将使用内置默认值。若要获得完整默认配置，请先备份并删除 plugins/GuildPlugin/"
                + fileName + "，再重启服务器重新生成。");
    }

    static FileConfiguration loadDefaultsFromJar(GuildPlugin plugin, String fileName) {
        try (InputStream in = plugin.getResource(fileName)) {
            if (in == null) {
                return null;
            }
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (Exception e) {
            plugin.getLogger().warning("[GuildPlugin] Could not read default " + fileName + " from JAR: " + e.getMessage());
            return null;
        }
    }

    private static String formatKeySample(List<String> missing) {
        if (missing.isEmpty()) {
            return "(none)";
        }
        int limit = Math.min(missing.size(), MAX_KEYS_LOGGED);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < limit; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(missing.get(i));
        }
        if (missing.size() > MAX_KEYS_LOGGED) {
            sb.append(", ... (+").append(missing.size() - MAX_KEYS_LOGGED).append(" more)");
        }
        return sb.toString();
    }
}