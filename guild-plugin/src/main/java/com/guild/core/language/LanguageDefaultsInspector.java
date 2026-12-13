package com.guild.core.language;

import com.guild.core.config.ConfigConsoleTexts;
import com.guild.core.config.ConfigDefaultsInspector;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;
import java.util.logging.Logger;

/**
 * 对比磁盘语言 YAML 与 JAR 内默认语言包，提示可能仍为旧版文件。
 */
public final class LanguageDefaultsInspector {

    private static final String FB_STALE_SUMMARY =
            "[GuildPlugin] Language file {0} is missing {1} key(s) from the current plugin default — you may be using an outdated lang file.";
    private static final String FB_STALE_SAMPLE = "[GuildPlugin] Missing keys (sample): {0}";
    private static final String FB_STALE_REGENERATE =
            "[GuildPlugin] Missing keys fall back to built-in defaults at runtime. To get the full file, back up and delete plugins/GuildPlugin/{0}, then restart or copy from the new JAR.";

    private LanguageDefaultsInspector() {
    }

  public static void warnIfStale(Logger logger, LanguageManager languageManager,
                                 String relativeDataPath,
                                 FileConfiguration disk, FileConfiguration bundledDefaults) {
        if (logger == null || relativeDataPath == null || disk == null || bundledDefaults == null) {
            return;
        }
        List<String> missing = ConfigDefaultsInspector.findMissingLeafKeys(bundledDefaults, disk);
        if (missing.isEmpty()) {
            return;
        }
        String sample = ConfigDefaultsInspector.formatMissingKeySample(missing);
        logger.warning(ConfigConsoleTexts.indexed(languageManager, "lang.defaults.stale-summary", FB_STALE_SUMMARY,
                relativeDataPath, String.valueOf(missing.size())));
        logger.warning(ConfigConsoleTexts.indexed(languageManager, "lang.defaults.stale-sample", FB_STALE_SAMPLE,
                sample));
        logger.warning(ConfigConsoleTexts.indexed(languageManager, "lang.defaults.stale-regenerate",
                FB_STALE_REGENERATE, relativeDataPath));
    }
}