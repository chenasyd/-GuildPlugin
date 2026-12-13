package com.guild.core.language;

import com.guild.core.config.ConfigDefaultsInspector;
import org.bukkit.configuration.file.FileConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LanguageDefaultsInspectorTest {

    @Test
    void findMissingLeafKeys_detectsNewLangKeys() {
        FileConfiguration bundled = LanguageConfigMerge.loadYaml("""
                lang.defaults.stale-summary: "a"
                guild.help.title: "b"
                """);
        FileConfiguration disk = LanguageConfigMerge.loadYaml("""
                guild.help.title: "b"
                """);
        List<String> missing = ConfigDefaultsInspector.findMissingLeafKeys(bundled, disk);
        assertEquals(1, missing.size());
        assertEquals("lang.defaults.stale-summary", missing.get(0));
    }
}