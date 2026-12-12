package com.guild.commands.handler;

import com.guild.GuildPlugin;
import org.bukkit.entity.Player;

/**
 * {@code /guild telemetry accept|decline|reset} — 服务器级遥测同意（仅 OP）。
 */
public class GuildTelemetryHandler implements GuildSubCommandHandler {

    @Override
    public void handle(GuildCommandContext ctx, Player player, String[] args) {
        if (args.length < 2) {
            return;
        }
        var telemetry = ctx.plugin().getTelemetryService();
        if (telemetry == null) {
            return;
        }
        telemetry.handleCommand(player, args[1]);
    }
}