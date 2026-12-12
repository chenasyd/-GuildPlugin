package com.guild.metrics;

import com.guild.GuildPlugin;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 持久化遥测同意结果（与 {@code config.yml} 主开关分离）。
 */
public final class TelemetryConsentStore {

    private static final String KEY_CONSENT = "consent";

    private final File file;
    private final Logger logger;
    private TelemetryConsent consent = TelemetryConsent.UNSET;

    public TelemetryConsentStore(GuildPlugin plugin) {
        this.file = new File(plugin.getDataFolder(), "telemetry-consent.yml");
        this.logger = plugin.getLogger();
        load();
    }

    public TelemetryConsent getConsent() {
        return consent;
    }

    public void setConsent(TelemetryConsent value) {
        this.consent = value == null ? TelemetryConsent.UNSET : value;
        save();
    }

    private void load() {
        if (!file.exists()) {
            consent = TelemetryConsent.UNSET;
            return;
        }
        try {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            consent = TelemetryConsent.fromString(yaml.getString(KEY_CONSENT));
        } catch (Exception e) {
            logger.log(Level.WARNING, "[Telemetry] Failed to load consent file: " + e.getMessage());
            consent = TelemetryConsent.UNSET;
        }
    }

    private void save() {
        try {
            if (!file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.set(KEY_CONSENT, consent.toStorageValue());
            yaml.save(file);
        } catch (IOException e) {
            logger.log(Level.WARNING, "[Telemetry] Failed to save consent: " + e.getMessage());
        }
    }
}