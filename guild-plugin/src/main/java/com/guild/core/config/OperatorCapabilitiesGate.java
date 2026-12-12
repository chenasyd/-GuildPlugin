package com.guild.core.config;

import com.guild.GuildPlugin;
import com.guild.core.language.LanguageManager;
import com.guild.core.utils.ColorUtils;
import org.bukkit.command.CommandSender;

import java.util.logging.Logger;

/**
 * Enforces {@link OperatorCapabilitiesSettings} for sensitive / outbound operator features.
 */
public final class OperatorCapabilitiesGate {

    private OperatorCapabilitiesGate() {
    }

    public static boolean isEnabled(GuildPlugin plugin) {
        if (plugin == null) {
            return false;
        }
        OperatorCapabilitiesSettings settings = plugin.getOperatorCapabilitiesSettings();
        return settings != null && settings.isEnabled();
    }

    /**
     * @return true if allowed; otherwise sends a localized denial to the sender.
     */
    public static boolean allowCommand(GuildPlugin plugin, LanguageManager lang, CommandSender sender) {
        if (isEnabled(plugin)) {
            return true;
        }
        if (sender != null && lang != null) {
            String fallback = "&cThis command uses external integrations. Set &foperator-capabilities.enabled: true "
                    + "&cin config.yml and accept the console disclaimer on reload.";
            String msg = sender instanceof org.bukkit.entity.Player player
                    ? lang.getCoreMessage(player, "operator-capabilities.command-blocked", fallback)
                    : lang.getCoreMessage("operator-capabilities.command-blocked", fallback);
            sender.sendMessage(ColorUtils.colorize(msg));
        }
        return false;
    }

    public static void logEnabledDisclaimer(GuildPlugin plugin) {
        if (plugin == null) {
            return;
        }
        Logger logger = plugin.getLogger();
        LanguageManager lang = plugin.getLanguageManager();
        logger.warning("======== Operator capabilities ENABLED ========");
        for (int i = 1; i <= 5; i++) {
            String key = "operator-capabilities.console-line-" + i;
            String fallback = fallbackConsoleLine(i);
            String line = lang != null ? lang.getCoreMessage(key, fallback) : fallback;
            logger.warning(ColorUtils.stripColor(line));
        }
        logger.warning("=============================================");
    }

    private static String fallbackConsoleLine(int index) {
        return switch (index) {
            case 1 -> "You enabled operator-capabilities.enabled.";
            case 2 -> "This allows: remote version checks, /guildadmin update, /guildmodule cloud, and telemetry opt-in (if telemetry.enabled).";
            case 3 -> "You are responsible for player notice, regional law, and third-party terms (GitHub, Modrinth, bStats).";
            case 4 -> "GuildPlugin authors are not liable for how you use outbound features on this server.";
            case 5 -> "Set operator-capabilities.enabled: false to disable these integrations again.";
            default -> "";
        };
    }
}