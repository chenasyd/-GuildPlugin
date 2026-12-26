package com.guild.testing;

import be.seeseemelk.mockbukkit.MockBukkit;
import com.guild.GuildPlugin;
import com.guild.core.cache.GuildPlayerDataCache;
import com.guild.core.economy.EconomyManager;
import com.guild.core.language.LanguageManager;
import com.guild.core.permissions.PermissionManager;
import com.guild.core.placeholder.PlaceholderManager;
import com.guild.models.Guild;
import com.guild.models.GuildMember;
import com.guild.services.GuildService;
import com.guild.war.season.WarSeasonService;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OnlineIssueRegressionTest {

    private GuildPlugin previousInstance;
    private GuildPlugin plugin;
    private GuildService guildService;
    private GuildPlayerDataCache cache;
    private Player player;
    private UUID playerUuid;
    private Guild guild;

    @BeforeEach
    void setUp() throws Exception {
        MockBukkit.mock();
        previousInstance = GuildPlugin.getInstance();

        plugin = mock(GuildPlugin.class);
        guildService = mock(GuildService.class);
        LanguageManager languageManager = mock(LanguageManager.class);
        EconomyManager economyManager = mock(EconomyManager.class);
        PermissionManager permissionManager = mock(PermissionManager.class);
        PlaceholderManager placeholderManager = mock(PlaceholderManager.class);
        WarSeasonService warSeasonService = mock(WarSeasonService.class);

        playerUuid = UUID.randomUUID();
        guild = new Guild("Alpha", "ALP", "desc", playerUuid, "Leader");
        guild.setId(9);
        guild.setLevel(4);
        GuildMember member = new GuildMember(9, playerUuid, "Steve", GuildMember.Role.LEADER);

        when(plugin.getLanguageManager()).thenReturn(languageManager);
        when(plugin.getGuildService()).thenReturn(guildService);
        when(plugin.getEconomyManager()).thenReturn(economyManager);
        when(plugin.getPermissionManager()).thenReturn(permissionManager);
        when(plugin.getPlaceholderManager()).thenReturn(placeholderManager);
        when(plugin.getWarSeasonService()).thenReturn(warSeasonService);
        when(plugin.getLogger()).thenReturn(java.util.logging.Logger.getLogger("OnlineIssueRegressionTest"));
        when(plugin.getGuildLevelPolicy()).thenReturn(null);
        when(languageManager.getCoreMessage(anyString(), anyString())).thenAnswer(inv -> inv.getArgument(1));
        when(languageManager.getCoreMessage(anyString(), anyString(), anyString()))
                .thenAnswer(inv -> inv.getArgument(2));
        when(economyManager.isVaultAvailable()).thenReturn(true);
        when(economyManager.getCurrencyName()).thenReturn("Coins");
        when(economyManager.getCurrencyNameSingular()).thenReturn("Coin");
        when(economyManager.format(anyDouble())).thenReturn("0.00");
        when(placeholderManager.isPlaceholderApiAvailable()).thenReturn(false);
        when(placeholderManager.getExpansion()).thenReturn(null);
        when(permissionManager.canInviteMembers(org.mockito.ArgumentMatchers.any())).thenReturn(true);
        when(warSeasonService.currentSeasonId()).thenReturn("s1");
        when(warSeasonService.getGuildStatsAsync(anyInt(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(
                        new WarSeasonService.SeasonRow(9, "Alpha", "s1", 2, 1, 0, 5, 3)));

        cache = new GuildPlayerDataCache(plugin, 3000L);
        when(plugin.getGuildPlayerDataCache()).thenReturn(cache);
        when(guildService.getPlayerGuildAsync(playerUuid)).thenReturn(CompletableFuture.completedFuture(guild));
        when(guildService.getGuildMemberAsync(playerUuid)).thenReturn(CompletableFuture.completedFuture(member));
        when(guildService.getGuildContributionNetByPlayerAsync(anyInt()))
                .thenReturn(CompletableFuture.completedFuture(Map.of()));
        when(guildService.getGuildMemberCountAsync(anyInt())).thenReturn(CompletableFuture.completedFuture(1));
        when(guildService.isPlayerMembershipReady(playerUuid)).thenReturn(true);
        when(guildService.getPlayerGuild(playerUuid)).thenReturn(guild);
        when(guildService.getGuildMember(playerUuid)).thenReturn(member);
        when(guildService.getEffectiveMaxMembers(guild)).thenReturn(20);

        cache.refreshAsync(playerUuid);
        awaitCache();

        player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(playerUuid);
        when(player.getName()).thenReturn("Steve");
        when(player.getDisplayName()).thenReturn("Steve");

        setPluginInstance(plugin);
        PlaceholderUtilsSafeLanguage(languageManager);
    }

    @AfterEach
    void tearDown() throws Exception {
        setPluginInstance(previousInstance);
        MockBukkit.unmock();
    }

    @Test
    void papiAndWatchdogAndListGui_passForRecentOnlineFixes() {
        List<RegressionCheckResult> papi = OnlineIssueRegression.runPapi(plugin, player, null);
        List<RegressionCheckResult> watchdog = OnlineIssueRegression.runWatchdog(plugin, player);
        List<RegressionCheckResult> listGui = OnlineIssueRegression.runListGui(plugin, player, false);

        assertFalse(hasFail(papi), summarize(papi));
        assertFalse(hasFail(watchdog), summarize(watchdog));
        assertFalse(hasFail(listGui), summarize(listGui));
        assertTrue(papi.stream().anyMatch(r -> r.name().equals("papi.level") && "4".equals(r.detail())));
        assertTrue(listGui.stream().anyMatch(r -> r.name().equals("list-gui.replace")
                && r.status() == RegressionCheckResult.Status.PASS));
    }

    @Test
    void loadingHotPath_doesNotBlockAfterEvict() {
        List<RegressionCheckResult> results = OnlineIssueRegression.runLoading(plugin, player);
        assertFalse(hasFail(results), summarize(results));
        RegressionCheckResult first = results.stream()
                .filter(r -> r.name().equals("loading.first-query"))
                .findFirst()
                .orElseThrow();
        assertTrue(first.elapsedMs() < 200, "first query blocked for " + first.elapsedMs() + "ms");
    }

    @Test
    void normalizePlaceholder_acceptsPapiSyntax() {
        assertEquals("name", OnlineIssueRegression.normalizePlaceholder("%guild_name%"));
        assertEquals("war_wins", OnlineIssueRegression.normalizePlaceholder("guild_war_wins"));
        assertEquals("level", OnlineIssueRegression.normalizePlaceholder("level"));
    }

    private static boolean hasFail(List<RegressionCheckResult> results) {
        return results.stream().anyMatch(RegressionCheckResult::failed);
    }

    private static String summarize(List<RegressionCheckResult> results) {
        StringBuilder sb = new StringBuilder();
        for (RegressionCheckResult result : results) {
            sb.append(result.status()).append(' ').append(result.name())
                    .append(' ').append(result.detail()).append("; ");
        }
        return sb.toString();
    }

    private void awaitCache() {
        for (int i = 0; i < 50; i++) {
            if (cache.getIfPresent(playerUuid) != null) {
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

    private static void setPluginInstance(GuildPlugin plugin) throws Exception {
        Field field = GuildPlugin.class.getDeclaredField("instance");
        field.setAccessible(true);
        field.set(null, plugin);
    }

    private static void PlaceholderUtilsSafeLanguage(LanguageManager languageManager) {
        com.guild.core.utils.PlaceholderUtils.setLanguageManager(languageManager);
    }
}
