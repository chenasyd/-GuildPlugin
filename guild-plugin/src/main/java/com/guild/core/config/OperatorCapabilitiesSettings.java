package com.guild.core.config;

import org.bukkit.configuration.file.FileConfiguration;

/**
 * {@code config.yml} → {@code operator-capabilities.*}
 * <p>
 * Master gate for outbound network integrations and related operator commands.
 */
public final class OperatorCapabilitiesSettings {

    public static final String PREFIX = "operator-capabilities.";

    private final boolean enabled;

    private OperatorCapabilitiesSettings(boolean enabled) {
        this.enabled = enabled;
    }

    public static OperatorCapabilitiesSettings from(FileConfiguration cfg) {
        if (cfg == null) {
            return defaults();
        }
        return new OperatorCapabilitiesSettings(cfg.getBoolean(PREFIX + "enabled", false));
    }

    public static OperatorCapabilitiesSettings defaults() {
        return new OperatorCapabilitiesSettings(false);
    }

    public boolean isEnabled() {
        return enabled;
    }
}