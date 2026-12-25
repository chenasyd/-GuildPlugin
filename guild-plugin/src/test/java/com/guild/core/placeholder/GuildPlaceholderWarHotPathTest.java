package com.guild.core.placeholder;

import com.guild.GuildPlugin;
import com.guild.core.cache.GuildPlayerDataCache;
import com.guild.core.language.LanguageManager;
import com.guild.models.Guild;
import com.guild.models.GuildMember;
import com.guild.services.GuildService;
import com.guild.war.season.WarSeasonService;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GuildPlaceholderWarHotPathTest {

    private GuildPlugin plugin;
    private GuildService guildService;
    private GuildPlayerDataCache cache;
    private WarSeasonService warSeasonService;
    private GuildPlaceholderExpansion expansion;
    private Player player;
    private UUID playerUuid;
    private Guild guild;

    @BeforeEach
    void setUp() {
        plugin = mock(GuildPlugin.class);
        guildService = mock(GuildService.class);
        warSeasonService = mock(WarSeasonService.class);
        LanguageManager languageManager = mock(LanguageManager.class);

        when(plugin.getLanguageManager()).thenReturn(languageManager);
        when(plugin.getGuildService()).thenReturn(guildService);
        when(plugin.getWarSeasonService()).thenReturn(warSeasonService);
        when(plugin.getLogger()).thenReturn(java.util.logging.Logger.getLogger("GuildPlaceholderWarHotPathTest"));
        when(warSeasonService.currentSeasonId()).thenReturn("s1");

        cache = new GuildPlayerDataCache(plugin, 3000L);
        when(plugin.getGuildPlayerDataCache()).thenReturn(cache);

        playerUuid = UUID.randomUUID();
        guild = new Guild("Alpha", "ALP", "desc", UUID.randomUUID(), "Leader");
        guild.setId(5);
        GuildMember member = new GuildMember(5, playerUuid, "Steve", GuildMember.Role.MEMBER);

        when(guildService.getPlayerGuildAsync(playerUuid))
                .thenReturn(CompletableFuture.completedFuture(guild));
        when(guildService.getGuildMemberAsync(playerUuid))
                .thenReturn(CompletableFuture.completedFuture(member));
        when(guildService.getGuildContributionNetByPlayerAsync(anyInt()))
                .thenReturn(CompletableFuture.completedFuture(Map.of()));
        when(guildService.getGuildMemberCountAsync(anyInt()))
                .thenReturn(CompletableFuture.completedFuture(1));

        cache.refreshAsync(playerUuid);
        awaitCache();

        player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(playerUuid);

        expansion = new GuildPlaceholderExpansion(plugin, guildService);
    }

    @Test
    void warPlaceholder_doesNotSyncQueryWhenStatsHang() {
        CompletableFuture<WarSeasonService.SeasonRow> hanging = new CompletableFuture<>();
        when(warSeasonService.getGuildStatsAsync(5, "s1")).thenReturn(hanging);

        long startNs = System.nanoTime();
        String wins = expansion.onPlaceholderRequest(player, "war_wins");
        String season = expansion.onPlaceholderRequest(player, "war_season");
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);

        assertTrue(elapsedMs < 200, "war placeholder blocked for " + elapsedMs + "ms");
        assertEquals("0", wins);
        assertEquals("s1", season);
        verify(warSeasonService, never()).getGuildStats(anyInt(), anyString());
    }

    @Test
    void warPlaceholder_returnsCachedStatsAfterAsyncFill() {
        WarSeasonService.SeasonRow row = new WarSeasonService.SeasonRow(5, "Alpha", "s1", 4, 1, 0, 12, 5);
        when(warSeasonService.getGuildStatsAsync(5, "s1"))
                .thenReturn(CompletableFuture.completedFuture(row));

        expansion.onPlaceholderRequest(player, "war_wins");
        awaitWarFill();

        assertEquals("4", expansion.onPlaceholderRequest(player, "war_wins"));
        assertEquals("12", expansion.onPlaceholderRequest(player, "war_kills"));
        verify(warSeasonService, never()).getGuildStats(anyInt(), anyString());
    }

    private void awaitCache() {
        for (int i = 0; i < 50; i++) {
            if (cache.getIfPresent(playerUuid) != null) {
                return;
            }
            sleepQuietly(20L);
        }
    }

    private void awaitWarFill() {
        for (int i = 0; i < 50; i++) {
            String wins = expansion.onPlaceholderRequest(player, "war_wins");
            if ("4".equals(wins)) {
                return;
            }
            sleepQuietly(20L);
        }
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
