package com.guild.metrics;

import com.guild.GuildPlugin;
import com.guild.core.config.OperatorCapabilitiesGate;
import com.guild.core.language.LanguageManager;
import com.guild.core.utils.ColorUtils;
import com.guild.core.utils.CompatibleScheduler;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.server.ServerLoadEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * bStats 遥测 opt-in：{@code config.yml} 主开关 + OP 聊天栏同意/拒绝。
 */
public final class TelemetryService implements Listener {

    private static final String CFG_ENABLED = "telemetry.enabled";
    private static final String CFG_BSTATS_ID = "telemetry.bstats-plugin-id";

    private final GuildPlugin plugin;
    private final Logger logger;
    private final LanguageManager languageManager;
    private final TelemetryConsentStore consentStore;
    private final int defaultBstatsId;
    private final Set<UUID> promptedThisSession = ConcurrentHashMap.newKeySet();

    private volatile GuildMetrics activeMetrics;

    public TelemetryService(GuildPlugin plugin, int defaultBstatsId) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.languageManager = plugin.getLanguageManager();
        this.consentStore = new TelemetryConsentStore(plugin);
        this.defaultBstatsId = defaultBstatsId;
    }

    public void start() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        reloadFromConfig();
    }

    public GuildMetrics getMetrics() {
        return activeMetrics;
    }

    public boolean isFeatureEnabledInConfig() {
        if (!OperatorCapabilitiesGate.isEnabled(plugin)) {
            return false;
        }
        return plugin.getConfigManager().getMainConfig().getBoolean(CFG_ENABLED, false);
    }

    public void reloadFromConfig() {
        shutdownMetrics();
        if (!isFeatureEnabledInConfig()) {
            GuildMetrics.applyBStatsEnabledFlag(plugin, false);
            return;
        }
        if (consentStore.getConsent() == TelemetryConsent.ACCEPTED) {
            enableMetrics();
        } else if (consentStore.getConsent() == TelemetryConsent.DECLINED) {
            GuildMetrics.applyBStatsEnabledFlag(plugin, false);
        }
    }

    public boolean shouldPrompt(Player player) {
        if (player == null || !player.isOnline()) {
            return false;
        }
        if (!isFeatureEnabledInConfig()) {
            return false;
        }
        if (consentStore.getConsent() != TelemetryConsent.UNSET) {
            return false;
        }
        return player.isOp();
    }

    public void maybePromptOperator(Player player) {
        if (!shouldPrompt(player)) {
            return;
        }
        if (!promptedThisSession.add(player.getUniqueId())) {
            return;
        }
        CompatibleScheduler.runTaskLater(plugin, player, () -> sendPrompt(player), 40L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        maybePromptOperator(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onServerLoad(ServerLoadEvent event) {
        if (event.getType() != ServerLoadEvent.LoadType.STARTUP) {
            return;
        }
        CompatibleScheduler.runTaskLater(plugin, () -> {
            for (Player online : plugin.getServer().getOnlinePlayers()) {
                maybePromptOperator(online);
            }
        }, 60L);
    }

    private void sendPrompt(Player player) {
        if (!shouldPrompt(player)) {
            return;
        }
        String header = languageManager.getCoreMessage(player, "telemetry.prompt-header",
                "&6[GuildPlugin] &eAnonymous server statistics (bStats)");
        String body = languageManager.getCoreMessage(player, "telemetry.prompt-body",
                "&7Help improve the plugin. No player names or chats are sent. "
                        + "OPs may choose once for this server:");
        player.sendMessage(ColorUtils.colorize(header));
        player.sendMessage(ColorUtils.colorize(body));

        String acceptLabel = languageManager.getCoreMessage(player, "telemetry.btn-accept", "&a[Allow]");
        String declineLabel = languageManager.getCoreMessage(player, "telemetry.btn-decline", "&c[Decline]");
        String acceptHover = languageManager.getCoreMessage(player, "telemetry.hover-accept",
                "&aEnable anonymous telemetry for this server");
        String declineHover = languageManager.getCoreMessage(player, "telemetry.hover-decline",
                "&cDo not send telemetry from this server");

        TextComponent accept = new TextComponent(ColorUtils.colorize(acceptLabel));
        accept.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/guild telemetry accept"));
        accept.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                new ComponentBuilder(ColorUtils.colorize(acceptHover)).create()));

        TextComponent sep = new TextComponent(ColorUtils.colorize(" &8| "));

        TextComponent decline = new TextComponent(ColorUtils.colorize(declineLabel));
        decline.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/guild telemetry decline"));
        decline.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                new ComponentBuilder(ColorUtils.colorize(declineHover)).create()));

        TextComponent row = new TextComponent("");
        row.addExtra(accept);
        row.addExtra(sep);
        row.addExtra(decline);
        player.spigot().sendMessage(row);
    }

    public boolean handleCommand(Player player, String action) {
        if (player == null) {
            return false;
        }
        if (!player.isOp()) {
            player.sendMessage(ColorUtils.colorize(languageManager.getCoreMessage(player,
                    "telemetry.op-only", "&cOnly server operators can decide telemetry for this server.")));
            return true;
        }
        if (!isFeatureEnabledInConfig()) {
            player.sendMessage(ColorUtils.colorize(languageManager.getCoreMessage(player,
                    "telemetry.feature-disabled",
                    "&7Telemetry is disabled in config.yml (telemetry.enabled: false).")));
            return true;
        }
        return switch (action.toLowerCase()) {
            case "accept", "allow" -> accept(player);
            case "decline", "deny" -> decline(player);
            case "reset" -> reset(player);
            default -> false;
        };
    }

    private boolean accept(Player player) {
        if (consentStore.getConsent() == TelemetryConsent.ACCEPTED) {
            player.sendMessage(ColorUtils.colorize(languageManager.getCoreMessage(player,
                    "telemetry.already-accepted", "&aTelemetry is already enabled for this server.")));
            return true;
        }
        consentStore.setConsent(TelemetryConsent.ACCEPTED);
        enableMetrics();
        broadcastToOps(languageManager.getCoreMessage(player, "telemetry.accepted-broadcast",
                "&a[GuildPlugin] &f{player} &aallowed anonymous telemetry (bStats).", "{player}",
                player.getName()));
        player.sendMessage(ColorUtils.colorize(languageManager.getCoreMessage(player,
                "telemetry.accepted", "&aThank you. Anonymous statistics collection is enabled.")));
        return true;
    }

    private boolean decline(Player player) {
        if (consentStore.getConsent() == TelemetryConsent.DECLINED) {
            player.sendMessage(ColorUtils.colorize(languageManager.getCoreMessage(player,
                    "telemetry.already-declined", "&7Telemetry is already declined for this server.")));
            return true;
        }
        consentStore.setConsent(TelemetryConsent.DECLINED);
        shutdownMetrics();
        GuildMetrics.applyBStatsEnabledFlag(plugin, false);
        broadcastToOps(languageManager.getCoreMessage(player, "telemetry.declined-broadcast",
                "&7[GuildPlugin] &f{player} &7declined anonymous telemetry.", "{player}",
                player.getName()));
        player.sendMessage(ColorUtils.colorize(languageManager.getCoreMessage(player,
                "telemetry.declined", "&7Understood. No telemetry will be sent from this server.")));
        return true;
    }

    private boolean reset(CommandSender sender) {
        if (sender instanceof Player p && !p.isOp() && !sender.hasPermission("guild.admin")) {
            sender.sendMessage(ColorUtils.colorize(languageManager.getCoreMessage(
                    "general.no-permission", "&cYou do not have permission to perform this action!")));
            return true;
        }
        consentStore.setConsent(TelemetryConsent.UNSET);
        promptedThisSession.clear();
        shutdownMetrics();
        GuildMetrics.applyBStatsEnabledFlag(plugin, false);
        sender.sendMessage(ColorUtils.colorize(languageManager.getCoreMessage(
                "telemetry.reset", "&eTelemetry consent cleared. An operator will be prompted again on join.")));
        if (isFeatureEnabledInConfig()) {
            for (Player online : plugin.getServer().getOnlinePlayers()) {
                maybePromptOperator(online);
            }
        }
        return true;
    }

    private void enableMetrics() {
        if (activeMetrics != null) {
            return;
        }
        FileConfiguration cfg = plugin.getConfigManager().getMainConfig();
        int pluginId = cfg.getInt(CFG_BSTATS_ID, defaultBstatsId);
        try {
            activeMetrics = GuildMetrics.enable(plugin, pluginId);
            logger.info("[Telemetry] bStats enabled (plugin id " + pluginId + ").");
        } catch (Exception e) {
            logger.warning("[Telemetry] Failed to enable bStats: " + e.getMessage());
        }
    }

    private void shutdownMetrics() {
        if (activeMetrics != null) {
            activeMetrics.shutdown();
            activeMetrics = null;
        }
    }

    private void broadcastToOps(String message) {
        String colored = ColorUtils.colorize(message);
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            if (p.isOp()) {
                p.sendMessage(colored);
            }
        }
    }
}