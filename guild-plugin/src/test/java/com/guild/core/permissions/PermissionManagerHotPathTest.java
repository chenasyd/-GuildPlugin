package com.guild.core.permissions;

import com.guild.GuildPlugin;
import com.guild.core.ServiceContainer;
import com.guild.core.cache.GuildPlayerDataCache;
import com.guild.core.config.ConfigManager;
import com.guild.models.Guild;
import com.guild.models.GuildMember;
import com.guild.services.GuildService;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PermissionManagerHotPathTest {

    private static final String MATRIX = """
            permissions:
              default:
                can-create: true
                can-invite: false
                can-kick: false
              leader:
                can-create: true
                can-invite: true
                can-kick: true
              member:
                can-create: true
                can-invite: false
                can-kick: false
            """;

    private GuildPlugin plugin;
    private GuildService guildService;
    private GuildPlayerDataCache cache;
    private PermissionManager permissionManager;
    private UUID leaderUuid;
    private Guild guild;
    private GuildMember leaderMember;

    @BeforeEach
    void setUp() throws InvalidConfigurationException {
        plugin = mock(GuildPlugin.class);
        ConfigManager configManager = mock(ConfigManager.class);
        ServiceContainer container = mock(ServiceContainer.class);
        guildService = mock(GuildService.class);

        YamlConfiguration cfg = new YamlConfiguration();
        cfg.loadFromString(MATRIX);
        when(configManager.getMainConfig()).thenReturn(cfg);
        when(plugin.getConfigManager()).thenReturn(configManager);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("PermissionManagerHotPathTest"));
        when(plugin.getServiceContainer()).thenReturn(container);
        when(container.get(GuildService.class)).thenReturn(guildService);
        when(plugin.getGuildService()).thenReturn(guildService);

        cache = new GuildPlayerDataCache(plugin, 3000L);
        when(plugin.getGuildPlayerDataCache()).thenReturn(cache);

        permissionManager = new PermissionManager(plugin);

        leaderUuid = UUID.randomUUID();
        guild = new Guild("Alpha", "ALP", "desc", leaderUuid, "Leader");
        guild.setId(3);
        leaderMember = new GuildMember(3, leaderUuid, "Leader", GuildMember.Role.LEADER);

        when(guildService.getGuildContributionNetByPlayerAsync(anyInt()))
                .thenReturn(CompletableFuture.completedFuture(Map.of()));
        when(guildService.getGuildMemberCountAsync(anyInt()))
                .thenReturn(CompletableFuture.completedFuture(1));
    }

    @Test
    void permissionChecks_doNotBlockOrSyncQueryWhenJdbcHangs() {
        CompletableFuture<Guild> hangingGuild = new CompletableFuture<>();
        CompletableFuture<GuildMember> hangingMember = new CompletableFuture<>();
        when(guildService.getPlayerGuildAsync(leaderUuid)).thenReturn(hangingGuild);
        when(guildService.getGuildMemberAsync(leaderUuid)).thenReturn(hangingMember);

        Player player = mockPlayer(leaderUuid);

        long startNs = System.nanoTime();
        boolean canInvite = permissionManager.canInviteMembers(player);
        boolean canCreate = permissionManager.canCreateGuild(player);
        boolean territory = permissionManager.hasPermission(player, "guild.territory.info");
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);

        assertTrue(elapsedMs < 200, "permission hot path blocked for " + elapsedMs + "ms");
        assertFalse(canInvite);
        assertFalse(canCreate);
        assertFalse(territory);
        verify(guildService, never()).getPlayerGuild(leaderUuid);
        verify(guildService, never()).getGuildMember(leaderUuid);
    }

    @Test
    void unresolvedPermissions_areNotCached_andApplyAfterAsyncLoad() {
        CompletableFuture<Guild> hangingGuild = new CompletableFuture<>();
        CompletableFuture<GuildMember> hangingMember = new CompletableFuture<>();
        when(guildService.getPlayerGuildAsync(leaderUuid)).thenReturn(hangingGuild);
        when(guildService.getGuildMemberAsync(leaderUuid)).thenReturn(hangingMember);

        Player player = mockPlayer(leaderUuid);
        assertFalse(permissionManager.canInviteMembers(player));

        hangingGuild.complete(guild);
        hangingMember.complete(leaderMember);
        awaitLoaded();

        assertTrue(permissionManager.canInviteMembers(player));
        assertFalse(permissionManager.canCreateGuild(player));
        assertTrue(permissionManager.hasPermission(player, "guild.territory.info"));
    }

    @Test
    void loadedNonMember_canCreateGuild() {
        when(guildService.getPlayerGuildAsync(leaderUuid))
                .thenReturn(CompletableFuture.completedFuture(null));
        when(guildService.getGuildMemberAsync(leaderUuid))
                .thenReturn(CompletableFuture.completedFuture(null));

        cache.refreshAsync(leaderUuid);
        awaitLoaded();

        Player player = mockPlayer(leaderUuid);
        assertTrue(permissionManager.canCreateGuild(player));
        assertFalse(permissionManager.canInviteMembers(player));
    }

    private Player mockPlayer(UUID uuid) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(uuid);
        when(player.hasPermission(anyString())).thenReturn(false);
        return player;
    }

    private void awaitLoaded() {
        for (int i = 0; i < 50; i++) {
            if (cache.getIfPresent(leaderUuid) != null) {
                return;
            }
            try {
                Thread.sleep(20L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
