package com.guild.update;

import com.guild.update.UpdateManager.PluginVersion;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateCheckSettingsTest {

    @Test
    void fromConfig_readsDefaults() {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("update-check.enabled", false);
        cfg.set("update-check.interval-hours", 12);
        UpdateCheckSettings s = UpdateCheckSettings.from(cfg);
        assertFalse(s.isEnabled());
        assertEquals(12 * 60 * 60 * 20, s.getIntervalTicks());
    }

    @Test
    void forkBuild_skippedWhenSkipAutomaticForForks() {
        UpdateCheckSettings settings = UpdateCheckSettings.from(new YamlConfiguration());
        assertTrue(settings.isSkipAutomaticForForks());
        PluginVersion fork = UpdateManager.parseVersion("1.6.4-elaria.1");
        assertTrue(fork != null && fork.isFork());
        assertFalse(fork.official);
        PluginVersion release = UpdateManager.parseVersion("1.6.7");
        assertTrue(release != null && release.official);
    }
}