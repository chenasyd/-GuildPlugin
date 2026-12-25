package com.guild.core.cache;

import com.guild.GuildPlugin;
import com.guild.core.utils.ColorUtils;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Game-thread helper: membership writes must wait until the player snapshot is
 * loaded and not dirty. Unready callers get a loading prompt instead of a false
 * "not in guild" result.
 */
public final class PlayerMembershipGate {

    private PlayerMembershipGate() {
    }

    public static boolean isReady(GuildPlugin plugin, UUID playerUuid) {
        if (plugin == null || playerUuid == null || plugin.getGuildService() == null) {
            return false;
        }
        return plugin.getGuildService().isPlayerMembershipReady(playerUuid);
    }

    /**
     * @return {@code true} when membership data is ready; {@code false} after prompting the player
     */
    public static boolean promptIfLoading(GuildPlugin plugin, Player player) {
        if (player == null) {
            return false;
        }
        if (isReady(plugin, player.getUniqueId())) {
            return true;
        }
        if (plugin != null && plugin.getGuildPlayerDataCache() != null) {
            plugin.getGuildPlayerDataCache().refreshAsync(player.getUniqueId());
        }
        String message = plugin != null && plugin.getLanguageManager() != null
                ? plugin.getLanguageManager().getCoreMessage(player, "general.data-loading",
                "&eGuild data is loading, please try again in a moment.")
                : "&eGuild data is loading, please try again in a moment.";
        player.sendMessage(ColorUtils.colorize(message));
        return false;
    }
}
