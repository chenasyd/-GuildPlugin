package com.guild.core.cache;

import com.guild.GuildPlugin;
import com.guild.models.Guild;
import com.guild.models.GuildMember;
import com.guild.services.GuildService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GuildPlayerDataCacheTest {

    private GuildPlugin plugin;
    private GuildService guildService;
    private GuildPlayerDataCache cache;
    private UUID playerUuid;
    private Guild guild;
    private GuildMember member;

    @BeforeEach
    void setUp() {
        plugin = mock(GuildPlugin.class);
        guildService = mock(GuildService.class);
        when(plugin.getGuildService()).thenReturn(guildService);
        cache = new GuildPlayerDataCache(plugin, 500L);

        playerUuid = UUID.randomUUID();
        guild = new Guild("Alpha", "ALP", "desc", UUID.randomUUID(), "Leader");
        guild.setId(7);
        guild.setLevel(3);
        member = new GuildMember(7, playerUuid, "Steve", GuildMember.Role.MEMBER);

        when(guildService.getGuildContributionNetByPlayerAsync(anyInt()))
                .thenReturn(CompletableFuture.completedFuture(Map.of()));
        when(guildService.getGuildMemberCountAsync(anyInt()))
                .thenReturn(CompletableFuture.completedFuture(1));
    }

    @Test
    void getForHotPath_doesNotWaitForHangingJdbc() {
        CompletableFuture<Guild> hangingGuild = new CompletableFuture<>();
        CompletableFuture<GuildMember> hangingMember = new CompletableFuture<>();
        when(guildService.getPlayerGuildAsync(playerUuid)).thenReturn(hangingGuild);
        when(guildService.getGuildMemberAsync(playerUuid)).thenReturn(hangingMember);

        long startNs = System.nanoTime();
        GuildPlayerDataCache.Snapshot snap = cache.getForHotPath(playerUuid);
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);

        assertTrue(elapsedMs < 200, "hot path blocked for " + elapsedMs + "ms");
        assertNull(snap.guild);
        assertNull(cache.getIfPresent(playerUuid));

        hangingGuild.complete(guild);
        hangingMember.complete(member);
        GuildPlayerDataCache.Snapshot loaded = awaitPresent();
        assertNotNull(loaded);
        assertSame(guild, loaded.guild);
        assertSame(member, loaded.member);
    }

    @Test
    void getForHotPath_returnsStaleSnapshotWhileRefreshing() throws Exception {
        when(guildService.getPlayerGuildAsync(playerUuid))
                .thenReturn(CompletableFuture.completedFuture(guild));
        when(guildService.getGuildMemberAsync(playerUuid))
                .thenReturn(CompletableFuture.completedFuture(member));

        cache.refreshAsync(playerUuid);
        assertNotNull(awaitPresent());

        Thread.sleep(550L);
        assertNull(cache.getIfPresent(playerUuid));

        CompletableFuture<Guild> hangingGuild = new CompletableFuture<>();
        CompletableFuture<GuildMember> hangingMember = new CompletableFuture<>();
        when(guildService.getPlayerGuildAsync(playerUuid)).thenReturn(hangingGuild);
        when(guildService.getGuildMemberAsync(playerUuid)).thenReturn(hangingMember);

        long startNs = System.nanoTime();
        GuildPlayerDataCache.Snapshot stale = cache.getForHotPath(playerUuid);
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);

        assertTrue(elapsedMs < 200, "stale hot path blocked for " + elapsedMs + "ms");
        assertSame(guild, stale.guild);
        assertEquals(3, stale.guild.getLevel());
    }

    @Test
    void refreshAsync_coalescesInFlightLoads() {
        CompletableFuture<Guild> hangingGuild = new CompletableFuture<>();
        CompletableFuture<GuildMember> hangingMember = new CompletableFuture<>();
        AtomicInteger guildCalls = new AtomicInteger();
        when(guildService.getPlayerGuildAsync(playerUuid)).thenAnswer(inv -> {
            guildCalls.incrementAndGet();
            return hangingGuild;
        });
        when(guildService.getGuildMemberAsync(playerUuid)).thenReturn(hangingMember);

        cache.getForHotPath(playerUuid);
        cache.getForHotPath(playerUuid);
        cache.refreshAsync(playerUuid);

        assertEquals(1, guildCalls.get());
        verify(guildService, times(1)).getPlayerGuildAsync(playerUuid);

        hangingGuild.complete(guild);
        hangingMember.complete(member);
        assertNotNull(awaitPresent());
    }

    @Test
    void invalidate_dropsCompletedLoadAfterMembershipChange() {
        CompletableFuture<Guild> firstGuild = new CompletableFuture<>();
        CompletableFuture<GuildMember> firstMember = new CompletableFuture<>();
        when(guildService.getPlayerGuildAsync(playerUuid)).thenReturn(firstGuild);
        when(guildService.getGuildMemberAsync(playerUuid)).thenReturn(firstMember);

        cache.refreshAsync(playerUuid);

        CompletableFuture<Guild> secondGuild = new CompletableFuture<>();
        CompletableFuture<GuildMember> secondMember = new CompletableFuture<>();
        when(guildService.getPlayerGuildAsync(playerUuid)).thenReturn(secondGuild);
        when(guildService.getGuildMemberAsync(playerUuid)).thenReturn(secondMember);

        cache.invalidate(playerUuid);

        firstGuild.complete(guild);
        firstMember.complete(member);
        sleepQuietly(80L);
        assertNull(cache.getIfPresent(playerUuid));
        assertTrue(cache.isDirty(playerUuid));

        Guild nextGuild = new Guild("Beta", "BET", "desc", UUID.randomUUID(), "Leader");
        nextGuild.setId(8);
        GuildMember nextMember = new GuildMember(8, playerUuid, "Steve", GuildMember.Role.OFFICER);
        secondGuild.complete(nextGuild);
        secondMember.complete(nextMember);

        GuildPlayerDataCache.Snapshot loaded = awaitPresent();
        assertNotNull(loaded);
        assertSame(nextGuild, loaded.guild);
        assertSame(nextMember, loaded.member);
    }

    @Test
    void invalidate_keepsStaleSnapshotForHotPath() {
        when(guildService.getPlayerGuildAsync(playerUuid))
                .thenReturn(CompletableFuture.completedFuture(guild));
        when(guildService.getGuildMemberAsync(playerUuid))
                .thenReturn(CompletableFuture.completedFuture(member));

        cache.refreshAsync(playerUuid);
        assertNotNull(awaitPresent());

        CompletableFuture<Guild> hangingGuild = new CompletableFuture<>();
        CompletableFuture<GuildMember> hangingMember = new CompletableFuture<>();
        when(guildService.getPlayerGuildAsync(playerUuid)).thenReturn(hangingGuild);
        when(guildService.getGuildMemberAsync(playerUuid)).thenReturn(hangingMember);

        cache.invalidate(playerUuid);

        long startNs = System.nanoTime();
        GuildPlayerDataCache.Snapshot stale = cache.getForHotPath(playerUuid);
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);

        assertTrue(elapsedMs < 200, "dirty hot path blocked for " + elapsedMs + "ms");
        assertSame(guild, stale.guild);
        assertTrue(stale.isLoaded());
        assertNull(cache.getIfPresent(playerUuid));
        assertTrue(cache.isDirty(playerUuid));
    }

    @Test
    void evict_dropsSnapshotCompletely() {
        when(guildService.getPlayerGuildAsync(playerUuid))
                .thenReturn(CompletableFuture.completedFuture(guild));
        when(guildService.getGuildMemberAsync(playerUuid))
                .thenReturn(CompletableFuture.completedFuture(member));

        cache.refreshAsync(playerUuid);
        assertNotNull(awaitPresent());

        cache.evict(playerUuid);
        assertNull(cache.getIfPresent(playerUuid));
        assertTrue(!cache.isDirty(playerUuid));
    }

    private GuildPlayerDataCache.Snapshot awaitPresent() {
        for (int i = 0; i < 50; i++) {
            GuildPlayerDataCache.Snapshot snap = cache.getIfPresent(playerUuid);
            if (snap != null) {
                return snap;
            }
            sleepQuietly(20L);
        }
        return cache.getIfPresent(playerUuid);
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
