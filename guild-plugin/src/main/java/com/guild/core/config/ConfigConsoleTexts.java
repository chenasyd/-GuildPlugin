package com.guild.core.config;

import com.guild.core.language.LanguageManager;
import com.guild.core.language.MessageResolver;
import com.guild.core.utils.ColorUtils;

/**
 * 控制台提示文案：使用默认语言包，无 LanguageManager 时回退英文。
 */
public final class ConfigConsoleTexts {

    private ConfigConsoleTexts() {
    }

    public static String indexed(LanguageManager lang, String key, String fallbackEn, String... args) {
        String raw = lang != null
                ? lang.getCoreIndexedMessage(key, fallbackEn, args)
                : MessageResolver.withIndexedArgs(fallbackEn, args);
        return ColorUtils.stripColor(raw);
    }

    public static String plain(LanguageManager lang, String key, String fallbackEn) {
        String raw = lang != null ? lang.getCoreMessage(key, fallbackEn) : fallbackEn;
        return ColorUtils.stripColor(raw);
    }
}