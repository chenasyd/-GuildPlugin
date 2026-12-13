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
        if (sender != null) {
            String fallback = "&cThis command uses external integrations. Set &foperator-capabilities.enabled: true "
                    + "&cin config.yml and read the console responsibility disclaimer on reload.";
            String msg;
            if (lang != null) {
                msg = sender instanceof org.bukkit.entity.Player player
                        ? lang.getCoreMessage(player, "operator-capabilities.command-blocked", fallback)
                        : lang.getCoreMessage("operator-capabilities.command-blocked", fallback);
            } else {
                msg = fallback;
            }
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
        logger.warning(ConfigConsoleTexts.plain(lang, "operator-capabilities.console-banner-start",
                "======== Operator capabilities ENABLED ========"));
        for (int i = 1; i <= 5; i++) {
            String key = "operator-capabilities.console-line-" + i;
            String fallback = fallbackConsoleLine(i);
            logger.warning(ConfigConsoleTexts.plain(lang, key, fallback));
        }
        logger.warning(ConfigConsoleTexts.plain(lang, "operator-capabilities.console-banner-end",
                "============================================="));
    }

    private static String fallbackConsoleLine(int index) {
        return switch (index) {
            case 1 -> "[GuildPlugin] operator-capabilities.enabled is TRUE.";
            case 2 -> "Allows: remote version checks, /guildadmin update, /guildmodule cloud, telemetry prompt (if telemetry.enabled).";
            case 3 -> "You (server owner) must inform players where required, comply with applicable law, and respect GitHub/Modrinth/bStats terms.";
            case 4 -> "Plugin authors are not liable for how outbound features are used on this server.";
            case 5 -> "Set operator-capabilities.enabled: false to disable these integrations again.";
            default -> "";
        };
    }
}