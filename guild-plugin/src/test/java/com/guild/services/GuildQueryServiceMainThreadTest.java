package com.guild.services;

import be.seeseemelk.mockbukkit.MockBukkit;
import com.guild.GuildPlugin;
import com.guild.core.cache.GuildPlayerDataCache;
import com.guild.core.database.DatabaseManager;
import com.guild.models.Guild;
import com.guild.models.GuildMember;
import org.bukkit.Bukkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

class GuildQueryServiceMainThreadTest {

    private GuildService guildService;
    private UUID playerUuid;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();

        GuildPlugin plugin = mock(GuildPlugin.class);
        when(plugin.getDatabaseManager()).thenReturn(mock(DatabaseManager.class));
        when(plugin.getLogger()).thenReturn(Logger.getLogger("GuildQueryServiceMainThreadTest"));

        guildService = spy(new GuildService(plugin));
        guildService.ctx.serviceRef = guildService;
        GuildPlayerDataCache cache = new GuildPlayerDataCache(plugin, 500L);
        when(plugin.getGuildPlayerDataCache()).thenReturn(cache);
        when(plugin.getGuildService()).thenReturn(guildService);

        playerUuid = UUID.randomUUID();

        doReturn(new CompletableFuture<Guild>()).when(guildService).getPlayerGuildAsync(playerUuid);
        doReturn(new CompletableFuture<GuildMember>()).when(guildService).getGuildMemberAsync(playerUuid);
        doReturn(CompletableFuture.completedFuture(Map.of()))
                .when(guildService).getGuildContributionNetByPlayerAsync(anyInt());
        doReturn(CompletableFuture.completedFuture(1))
                .when(guildService).getGuildMemberCountAsync(anyInt());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void firstLoad_doesNotBlockPrimaryThread() {
        assertTrue(Bukkit.isPrimaryThread(), "MockBukkit test thread should be primary");
        long startNs = System.nanoTime();
        Guild guild = guildService.getPlayerGuild(playerUuid);
        GuildMember member = guildService.getGuildMember(playerUuid);
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);

        assertTrue(elapsedMs < 200, "primary-thread first load blocked for " + elapsedMs + "ms");
        assertNull(guild);
        assertNull(member);
        assertTrue(!guildService.isPlayerMembershipReady(playerUuid));
    }
}
