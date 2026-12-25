package com.guild.services;

import com.guild.GuildPlugin;
import com.guild.core.cache.GuildPlayerDataCache;
import com.guild.core.database.DatabaseManager;
import com.guild.models.Guild;
import com.guild.models.GuildMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

class GuildQueryServiceHotPathTest {

    private GuildPlugin plugin;
    private GuildService guildService;
    private GuildPlayerDataCache cache;
    private UUID playerUuid;
    private Guild guild;
    private GuildMember member;

    @BeforeEach
    void setUp() {
        plugin = mock(GuildPlugin.class);
        when(plugin.getDatabaseManager()).thenReturn(mock(DatabaseManager.class));
        when(plugin.getLogger()).thenReturn(Logger.getLogger("GuildQueryServiceHotPathTest"));

        guildService = spy(new GuildService(plugin));
        guildService.ctx.serviceRef = guildService;
        cache = new GuildPlayerDataCache(plugin, 500L);
        when(plugin.getGuildPlayerDataCache()).thenReturn(cache);
        when(plugin.getGuildService()).thenReturn(guildService);

        playerUuid = UUID.randomUUID();
        guild = new Guild("Alpha", "ALP", "desc", UUID.randomUUID(), "Leader");
        guild.setId(11);
        member = new GuildMember(11, playerUuid, "Steve", GuildMember.Role.OFFICER);

        doReturn(CompletableFuture.completedFuture(Map.of()))
                .when(guildService).getGuildContributionNetByPlayerAsync(anyInt());
        doReturn(CompletableFuture.completedFuture(1))
                .when(guildService).getGuildMemberCountAsync(anyInt());
    }

    @Test
    void firstLoad_returnsAuthoritativeMembership() {
        stubAsyncMembership(CompletableFuture.completedFuture(guild),
                CompletableFuture.completedFuture(member));

        assertSame(guild, guildService.getPlayerGuild(playerUuid));
        assertSame(member, guildService.getGuildMember(playerUuid));
    }

    @Test
    void staleSnapshot_doesNotBlockWhenRefreshHangs() throws Exception {
        stubAsyncMembership(CompletableFuture.completedFuture(guild),
                CompletableFuture.completedFuture(member));

        assertSame(guild, guildService.getPlayerGuild(playerUuid));
        assertSame(member, guildService.getGuildMember(playerUuid));

        Thread.sleep(550L);

        stubAsyncMembership(new CompletableFuture<>(), new CompletableFuture<>());

        long startNs = System.nanoTime();
        Guild staleGuild = guildService.getPlayerGuild(playerUuid);
        GuildMember staleMember = guildService.getGuildMember(playerUuid);
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);

        assertTrue(elapsedMs < 200, "stale query blocked for " + elapsedMs + "ms");
        assertSame(guild, staleGuild);
        assertSame(member, staleMember);
        assertEquals(GuildMember.Role.OFFICER, staleMember.getRole());
    }

    @Test
    void dirtySnapshot_waitsForAuthoritativeReloadOffGameThread() {
        stubAsyncMembership(CompletableFuture.completedFuture(guild),
                CompletableFuture.completedFuture(member));
        assertSame(guild, guildService.getPlayerGuild(playerUuid));

        CompletableFuture<Guild> hangingGuild = new CompletableFuture<>();
        CompletableFuture<GuildMember> hangingMember = new CompletableFuture<>();
        stubAsyncMembership(hangingGuild, hangingMember);

        cache.invalidate(playerUuid);
        assertFalse(guildService.isPlayerMembershipReady(playerUuid));

        Guild nextGuild = new Guild("Beta", "BET", "desc", UUID.randomUUID(), "Leader");
        nextGuild.setId(12);
        GuildMember nextMember = new GuildMember(12, playerUuid, "Steve", GuildMember.Role.MEMBER);
        hangingGuild.complete(nextGuild);
        hangingMember.complete(nextMember);

        Guild loaded = awaitGuild();
        assertSame(nextGuild, loaded);
        assertTrue(guildService.isPlayerMembershipReady(playerUuid));
        assertSame(nextMember, guildService.getGuildMember(playerUuid));
    }

    private Guild awaitGuild() {
        for (int i = 0; i < 50; i++) {
            if (guildService.isPlayerMembershipReady(playerUuid)) {
                return guildService.getPlayerGuild(playerUuid);
            }
            try {
                Thread.sleep(20L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return guildService.getPlayerGuild(playerUuid);
    }

    private void stubAsyncMembership(CompletableFuture<Guild> guildFut,
                                     CompletableFuture<GuildMember> memberFut) {
        doReturn(guildFut).when(guildService).getPlayerGuildAsync(playerUuid);
        doReturn(memberFut).when(guildService).getGuildMemberAsync(playerUuid);
    }
}
