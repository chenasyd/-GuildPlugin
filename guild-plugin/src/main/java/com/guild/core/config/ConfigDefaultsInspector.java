package com.guild.core.config;

import com.guild.GuildPlugin;
import com.guild.core.language.LanguageManager;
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
 * 对比磁盘配置与 JAR 内默认配置，提示服主可能仍在使用旧版配置文件。
 */
public final class ConfigDefaultsInspector {

    private static final int MAX_KEYS_LOGGED = 12;

    private static final String FB_STALE_SUMMARY =
            "[GuildPlugin] {0} is missing {1} option(s) from the current default — you may be using an outdated file from a previous plugin version.";
    private static final String FB_STALE_SAMPLE = "[GuildPlugin] Missing (sample): {0}";
    private static final String FB_STALE_REGENERATE =
            "[GuildPlugin] Missing keys use built-in defaults. To regenerate the full default file, back up and delete plugins/GuildPlugin/{0}, then restart the server.";
    private static final String FB_JAR_READ_FAILED = "[GuildPlugin] Could not read default {0} from JAR: {1}";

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
                                   FileConfiguration actual, LanguageManager lang) {
        if (plugin == null || logger == null || fileName == null || actual == null) {
            return;
        }
        FileConfiguration defaults = loadDefaultsFromJar(plugin, logger, fileName, lang);
        if (defaults == null) {
            return;
        }
        List<String> missing = findMissingLeafKeys(defaults, actual);
        if (missing.isEmpty()) {
            return;
        }
        String sample = formatMissingKeySample(missing);
        logger.warning(ConfigConsoleTexts.indexed(lang, "config.defaults.stale-summary", FB_STALE_SUMMARY,
                fileName, String.valueOf(missing.size())));
        logger.warning(ConfigConsoleTexts.indexed(lang, "config.defaults.stale-sample", FB_STALE_SAMPLE, sample));
        logger.warning(ConfigConsoleTexts.indexed(lang, "config.defaults.stale-regenerate", FB_STALE_REGENERATE,
                fileName));
    }

    static FileConfiguration loadDefaultsFromJar(GuildPlugin plugin, Logger logger, String fileName,
                                                 LanguageManager lang) {
        try (InputStream in = plugin.getResource(fileName)) {
            if (in == null) {
                return null;
            }
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (Exception e) {
            logger.warning(ConfigConsoleTexts.indexed(lang, "config.defaults.jar-read-failed", FB_JAR_READ_FAILED,
                    fileName, e.getMessage()));
            return null;
        }
    }

    public static String formatMissingKeySample(List<String> missing) {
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