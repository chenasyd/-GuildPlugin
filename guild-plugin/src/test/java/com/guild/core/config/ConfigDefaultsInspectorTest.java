package com.guild.core.config;

import com.guild.core.language.LanguageConfigMerge;
import org.bukkit.configuration.file.FileConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigDefaultsInspectorTest {

    @Test
    void findMissingLeafKeys_reportsOnlyAbsentLeaves() {
        FileConfiguration defaults = LanguageConfigMerge.loadYaml("""
                operator-capabilities:
                  enabled: false
                telemetry:
                  enabled: false
                guild:
                  max-level: 10
                """);
        FileConfiguration actual = LanguageConfigMerge.loadYaml("""
                guild:
                  max-level: 10
                """);
        List<String> missing = ConfigDefaultsInspector.findMissingLeafKeys(defaults, actual);
        assertEquals(2, missing.size());
        assertTrue(missing.contains("operator-capabilities.enabled"));
        assertTrue(missing.contains("telemetry.enabled"));
    }

    @Test
    void findMissingLeafKeys_emptyWhenActualMatches() {
        FileConfiguration yaml = LanguageConfigMerge.loadYaml("""
                a: 1
                b:
                  c: true
                """);
        assertTrue(ConfigDefaultsInspector.findMissingLeafKeys(yaml, yaml).isEmpty());
    }
}