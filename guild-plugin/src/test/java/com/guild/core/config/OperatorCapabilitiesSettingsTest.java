package com.guild.core.config;

import com.guild.core.language.LanguageConfigMerge;
import org.bukkit.configuration.file.FileConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OperatorCapabilitiesSettingsTest {

    @Test
    void defaultsDisabled() {
        assertFalse(OperatorCapabilitiesSettings.defaults().isEnabled());
    }

    @Test
    void readsEnabledFlag() {
        FileConfiguration cfg = LanguageConfigMerge.loadYaml("""
                operator-capabilities:
                  enabled: true
                """);
        assertTrue(OperatorCapabilitiesSettings.from(cfg).isEnabled());
    }

    @Test
    void missingSectionDefaultsDisabled() {
        assertFalse(OperatorCapabilitiesSettings.from(LanguageConfigMerge.loadYaml("guild: {}")).isEnabled());
    }
}