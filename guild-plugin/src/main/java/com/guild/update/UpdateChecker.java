package com.guild.update;

import com.guild.GuildPlugin;
import com.guild.core.utils.CompatibleScheduler;
import com.guild.update.UpdateManager.VersionInfo;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Logger;

/**
 * 按配置对 GitHub + Modrinth 做版本检查；二改/非官方构建可跳过自动联网检查。
 */
public class UpdateChecker {

    private final JavaPlugin plugin;
    private final UpdateManager updateManager;
    private final Logger logger;
    private volatile UpdateCheckSettings settings = UpdateCheckSettings.defaults();
    private boolean versionValidated;
    private int scheduleGeneration;

    public UpdateChecker(JavaPlugin plugin, UpdateManager updateManager) {
        this.plugin = plugin;
        this.updateManager = updateManager;
        this.logger = plugin.getLogger();
    }

    public void reloadFromConfig() {
        scheduleGeneration++;
        start();
    }

    /**
     * 读取配置并启动（或跳过）自动检查。
     */
    public void start() {
        settings = loadSettings();
        if (plugin instanceof GuildPlugin guild && !guild.getOperatorCapabilitiesSettings().isEnabled()) {
            logger.info("[UpdateChecker] Skipped: operator-capabilities.enabled is false.");
            return;
        }
        if (!settings.isEnabled()) {
            logger.info("[UpdateChecker] Automatic update checks are disabled (update-check.enabled: false).");
            return;
        }

        String localVersion = plugin.getDescription().getVersion();
        if (!versionValidated) {
            versionValidated = true;
            updateManager.validateLocalVersion(localVersion);
        }

        if (!shouldRunAutomaticRemoteCheck(localVersion)) {
            logger.info("[UpdateChecker] Skipping automatic remote update check for non-official build \""
                    + localVersion + "\" (update-check.skip-automatic-for-forks). "
                    + "Use /guildadmin update to check manually.");
            return;
        }

        if (settings.isCheckOnStartup()) {
            CompatibleScheduler.runTaskAsync(plugin, () -> doRemoteCheck(localVersion));
        }

        if (settings.isPeriodicEnabled()) {
            scheduleNext(++scheduleGeneration);
        }
    }

    private void scheduleNext(int generation) {
        long delay = settings.getIntervalTicks();
        CompatibleScheduler.runTaskLater(plugin, () -> {
            if (generation != scheduleGeneration || !plugin.isEnabled()) {
                return;
            }
            UpdateCheckSettings current = settings;
            if (!current.isEnabled() || !current.isPeriodicEnabled()) {
                return;
            }
            String localVersion = plugin.getDescription().getVersion();
            if (shouldRunAutomaticRemoteCheck(localVersion)) {
                CompatibleScheduler.runTaskAsync(plugin, () -> doRemoteCheck(localVersion));
            }
            scheduleNext(generation);
        }, delay);
    }

    /**
     * 手动或周期任务触发的联网检查。
     */
    public void doRemoteCheck(String localVersion) {
        if (localVersion == null) {
            localVersion = plugin.getDescription().getVersion();
        }
        try {
            VersionInfo latest = updateManager.checkLatestVersion();
            if (latest == null) {
                logger.warning("[UpdateChecker] Failed to check for updates from any source.");
                return;
            }

            int comparison = UpdateManager.compareVersions(localVersion, latest.version);
            if (comparison < 0) {
                logger.info("[UpdateChecker] New version available: v" + latest.version
                        + " (current: v" + localVersion + ", source: " + latest.source + ")");
                if (!latest.changelog.isEmpty()) {
                    logger.info("[UpdateChecker] Changelog: " + latest.changelog);
                }
            } else {
                logger.info("[UpdateChecker] You are running the latest version (v" + localVersion + ").");
            }
        } catch (Exception e) {
            logger.warning("[UpdateChecker] Update check failed: " + e.getMessage());
        }
    }

    /**
     * 是否应对当前版本执行<strong>自动</strong>联网检查（手动 /guildadmin update 不受此限）。
     */
    public boolean shouldRunAutomaticRemoteCheck(String localVersion) {
        if (!settings.isEnabled()) {
            return false;
        }
        if (!settings.isSkipAutomaticForForks()) {
            return true;
        }
        UpdateManager.PluginVersion parsed = UpdateManager.parseVersion(localVersion);
        if (parsed == null) {
            return false;
        }
        return parsed.official;
    }

    public boolean isNonOfficialLocalBuild() {
        UpdateManager.PluginVersion parsed = UpdateManager.parseVersion(plugin.getDescription().getVersion());
        return parsed == null || !parsed.official;
    }

    private UpdateCheckSettings loadSettings() {
        if (plugin instanceof GuildPlugin guild) {
            if (guild.getConfigManager() != null) {
                return UpdateCheckSettings.from(guild.getConfigManager().getMainConfig());
            }
        }
        return UpdateCheckSettings.from(plugin.getConfig());
    }
}