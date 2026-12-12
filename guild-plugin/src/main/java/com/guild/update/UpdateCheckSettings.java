package com.guild.update;

import org.bukkit.configuration.file.FileConfiguration;

/**
 * {@code config.yml} → {@code update-check.*}
 */
public final class UpdateCheckSettings {

    static final String PREFIX = "update-check.";

    private final boolean enabled;
    private final boolean checkOnStartup;
    private final boolean periodicEnabled;
    private final boolean skipAutomaticForForks;
    private final long intervalHours;

    private UpdateCheckSettings(boolean enabled, boolean checkOnStartup, boolean periodicEnabled,
                              boolean skipAutomaticForForks, long intervalHours) {
        this.enabled = enabled;
        this.checkOnStartup = checkOnStartup;
        this.periodicEnabled = periodicEnabled;
        this.skipAutomaticForForks = skipAutomaticForForks;
        this.intervalHours = intervalHours;
    }

    public static UpdateCheckSettings from(FileConfiguration cfg) {
        if (cfg == null) {
            return defaults();
        }
        boolean enabled = cfg.getBoolean(PREFIX + "enabled", true);
        boolean onStartup = cfg.getBoolean(PREFIX + "check-on-startup", true);
        boolean periodic = cfg.getBoolean(PREFIX + "periodic-enabled", true);
        boolean skipForks = cfg.getBoolean(PREFIX + "skip-automatic-for-forks", true);
        long hours = Math.max(1L, cfg.getLong(PREFIX + "interval-hours", 24L));
        return new UpdateCheckSettings(enabled, onStartup, periodic, skipForks, hours);
    }

    public static UpdateCheckSettings defaults() {
        return new UpdateCheckSettings(true, true, true, true, 24L);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isCheckOnStartup() {
        return checkOnStartup;
    }

    public boolean isPeriodicEnabled() {
        return periodicEnabled;
    }

    public boolean isSkipAutomaticForForks() {
        return skipAutomaticForForks;
    }

    public long getIntervalTicks() {
        return intervalHours * 60L * 60L * 20L;
    }
}