package com.guild.metrics;

import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

/**
 * bStats metrics wrapper（仅在 {@link TelemetryService} 获得 OP 同意后创建）。
 */
public class GuildMetrics {

    private Metrics metrics;

    private GuildMetrics() {
    }

    public static GuildMetrics enable(JavaPlugin plugin, int pluginId) {
        applyBStatsEnabledFlag(plugin, true);
        GuildMetrics wrapper = new GuildMetrics();
        wrapper.metrics = new Metrics(plugin, pluginId);
        wrapper.registerCustomCharts(plugin);
        return wrapper;
    }

    public void shutdown() {
        metrics = null;
    }

    static void applyBStatsEnabledFlag(JavaPlugin plugin, boolean enabled) {
        File bStatsDir = new File(plugin.getDataFolder().getParentFile(), "bStats");
        if (!bStatsDir.exists()) {
            bStatsDir.mkdirs();
        }
        File configFile = new File(bStatsDir, "config.yml");
        try (FileWriter writer = new FileWriter(configFile)) {
            writer.write("# bStats configuration (managed by GuildPlugin telemetry opt-in)\n");
            writer.write("enabled: " + enabled + "\n");
            writer.write("logFailedRequests: false\n");
            writer.write("logSentData: false\n");
            writer.write("logResponseStatusText: false\n");
        } catch (IOException ignored) {
        }
    }

    private void registerCustomCharts(JavaPlugin plugin) {
        if (metrics == null) {
            return;
        }
        metrics.addCustomChart(new SimplePie("server_type", () -> {
            try {
                Class.forName("io.papermc.paper.threadedregions.scheduler.FoliaScheduler");
                return "Folia";
            } catch (ClassNotFoundException e) {
                return "Spigot/Paper";
            }
        }));

        metrics.addCustomChart(new SimplePie("server_version", () ->
                plugin.getServer().getBukkitVersion()));

        metrics.addCustomChart(new SimplePie("plugin_version", () ->
                plugin.getDescription().getVersion()));
    }
}