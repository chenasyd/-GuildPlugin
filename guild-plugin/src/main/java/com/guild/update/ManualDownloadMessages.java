package com.guild.update;

import com.guild.core.language.LanguageManager;
import com.guild.core.utils.ColorUtils;
import com.guild.update.UpdateManager.VersionInfo;
import org.bukkit.command.CommandSender;

/**
 * Chat output for manual-download policy (no automatic JAR writes).
 */
public final class ManualDownloadMessages {

    private ManualDownloadMessages() {
    }

    public static void sendPluginManualDownload(LanguageManager lang, CommandSender sender, VersionInfo latest) {
        sender.sendMessage(ColorUtils.colorize(coreMessage(lang, sender,
                "admin.update.manual-download-policy",
                "&6[GuildPlugin] &eAutomatic download is disabled. Download the JAR manually from the links below:")));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage(
                "admin.update.link-github",
                "&eGitHub Releases: &f{0}", ManualDownloadUrls.GUILD_PLUGIN_GITHUB_RELEASES)));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage(
                "admin.update.link-modrinth",
                "&eModrinth: &f{0}", ManualDownloadUrls.GUILD_PLUGIN_MODRINTH)));
        if (latest != null && latest.downloadUrl != null && !latest.downloadUrl.isBlank()) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage(
                    "admin.update.link-direct",
                    "&eSuggested build ({0} v{1}): &f{2}",
                    latest.source, latest.version, latest.downloadUrl)));
        }
        sender.sendMessage(ColorUtils.colorize(coreMessage(lang, sender,
                "admin.update.manual-steps",
                "&7Remove all old GuildPlugin JARs from &fplugins/&7, place the new file, then restart the server.")));
    }

    private static String coreMessage(LanguageManager lang, CommandSender sender, String path, String fallback) {
        if (sender instanceof org.bukkit.entity.Player player) {
            return lang.getCoreMessage(player, path, fallback);
        }
        return lang.getCoreMessage(path, fallback);
    }
}