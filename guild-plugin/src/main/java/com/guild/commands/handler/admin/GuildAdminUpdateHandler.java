package com.guild.commands.handler.admin;

import com.guild.core.config.OperatorCapabilitiesGate;
import com.guild.core.utils.ColorUtils;
import com.guild.core.utils.CompatibleScheduler;
import com.guild.update.ManualDownloadMessages;
import com.guild.update.UpdateManager;
import com.guild.update.UpdateManager.VersionInfo;
import org.bukkit.command.CommandSender;
public class GuildAdminUpdateHandler implements GuildAdminSubCommandHandler {

    @Override
    public void handle(GuildAdminCommandContext ctx, CommandSender sender, String[] args) {
        if (!OperatorCapabilitiesGate.allowCommand(ctx.plugin(), ctx.languageManager(), sender)) {
            return;
        }
        UpdateManager updateManager = ctx.plugin().getUpdateManager();

        boolean nonOfficial = ctx.plugin().getUpdateChecker() != null
                && ctx.plugin().getUpdateChecker().isNonOfficialLocalBuild();

        if (args.length >= 2 && "download".equalsIgnoreCase(args[1])) {
            if (!sender.hasPermission("guild.admin.update")) {
                sender.sendMessage(ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                        "general.no-permission", "&cYou do not have permission!")));
                return;
            }
            if (nonOfficial) {
                sender.sendMessage(ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                        "admin.update.fork-download-caution",
                        "&c[GuildPlugin] Third-party build: official JARs may not match your fork. Back up before replacing.")));
            }
            sender.sendMessage(ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                    "admin.update.download-command-deprecated",
                    "&7&o/guildadmin update download &7no longer downloads files — showing manual links only.")));
            CompatibleScheduler.runTaskAsync(ctx.plugin(), () -> {
                VersionInfo info = updateManager.checkLatestVersion();
                ManualDownloadMessages.sendPluginManualDownload(ctx.languageManager(), sender, info);
            });
            return;
        }

        if (nonOfficial) {
            sender.sendMessage(ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                    "admin.update.fork-manual-hint",
                    "&e[GuildPlugin] Non-official build detected — compare versions carefully; "
                            + "automatic update checks are skipped for forks.")));
        }
        sender.sendMessage(ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                "admin.update.checking-dual", "&6[GuildPlugin] &eChecking for updates from GitHub & Modrinth...")));
        CompatibleScheduler.runTaskAsync(ctx.plugin(), () -> {
            VersionInfo info = updateManager.checkLatestVersion();
            if (info == null) {
                ctx.sendMessage(sender, ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                        "admin.update.unreachable", "&c[GuildPlugin] Unable to check for updates. Both GitHub and Modrinth are unreachable.")));
                return;
            }

            String localVersion = ctx.plugin().getDescription().getVersion();
            int cmp = UpdateManager.compareVersions(localVersion, info.version);

            ctx.sendMessage(sender, ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                    "admin.update.header", "&6======== GuildPlugin Update ========")));
            ctx.sendMessage(sender, ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                    "admin.update.source", "&eSource: &f{source}").replace("{source}", info.source)));
            ctx.sendMessage(sender, ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                    "admin.update.current", "&eCurrent: &fv{version}").replace("{version}", localVersion)));

            UpdateManager.PluginVersion localParsed = UpdateManager.parseVersion(localVersion);
            if (localParsed == null || !localParsed.official) {
                ctx.sendMessage(sender, ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                                "admin.update.third-party-warning",
                                "&c[GuildPlugin] Current version \"{version}\" differs from official naming convention. "
                                        + "This may be a third-party fork not officially maintained.")
                        .replace("{version}", localVersion)));
            }

            ctx.sendMessage(sender, ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                            cmp < 0 ? "admin.update.latest" : "admin.update.latest-up-to-date",
                            "&eLatest: &fv{version}").replace("{version}", info.version)));

            if (cmp < 0) {
                if (!info.changelog.isEmpty()) {
                    ctx.sendMessage(sender, ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                            "admin.update.changelog-title", "&eChangelog:")));
                    for (String line : info.changelog.split("\n")) {
                        ctx.sendMessage(sender, ColorUtils.colorize("&7  " + line));
                    }
                }
                ManualDownloadMessages.sendPluginManualDownload(ctx.languageManager(), sender, info);
            } else {
                ctx.sendMessage(sender, ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                        "admin.update.up-to-date", "&aYou are running the latest version.")));
            }
            ctx.sendMessage(sender, ColorUtils.colorize(ctx.languageManager().getCoreMessage(
                    "admin.update.footer", "&6====================================")));
        });
    }
}
