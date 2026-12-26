package com.guild.testing;

import com.guild.GuildPlugin;
import com.guild.core.cache.GuildPlayerDataCache;
import com.guild.core.economy.EconomyManager;
import com.guild.core.placeholder.GuildPlaceholderExpansion;
import com.guild.core.placeholder.PlaceholderManager;
import com.guild.core.utils.CompatibleScheduler;
import com.guild.core.utils.PlaceholderUtils;
import com.guild.gui.GuildListGUI;
import com.guild.models.Guild;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 针对近期线上问题的游戏内回归：PlaceholderAPI 热路径、公会列表 NPE、主线程看门狗。
 */
public final class OnlineIssueRegression {

    static final long FAIL_MS = 200L;
    static final long SLOW_MS = 50L;

    static final String[] PAPI_KEYS = {
            "name", "tag", "level", "balance", "hasguild", "role", "roleraw",
            "membercount", "contribution", "caninvite", "war_wins", "war_season"
    };

    private OnlineIssueRegression() {
    }

    public static List<RegressionCheckResult> runAll(GuildPlugin plugin, Player player, boolean openGui) {
        List<RegressionCheckResult> results = new ArrayList<>();
        results.addAll(runPapi(plugin, player, null));
        results.addAll(runWatchdog(plugin, player));
        results.addAll(runListGui(plugin, player, openGui));
        results.addAll(runLoading(plugin, player));
        return results;
    }

    public static List<RegressionCheckResult> runPapi(GuildPlugin plugin, Player player, String onlyKey) {
        List<RegressionCheckResult> results = new ArrayList<>();
        if (player == null) {
            results.add(RegressionCheckResult.skip("papi", "player required"));
            return results;
        }

        String[] keys = PAPI_KEYS;
        if (onlyKey != null && !onlyKey.isBlank()) {
            keys = new String[]{normalizePlaceholder(onlyKey)};
        }

        boolean papiPlugin = plugin.getPlaceholderManager() != null
                && plugin.getPlaceholderManager().isPlaceholderApiAvailable();
        results.add(papiPlugin
                ? RegressionCheckResult.pass("papi.plugin", "PlaceholderAPI registered", 0L)
                : RegressionCheckResult.skip("papi.plugin", "PlaceholderAPI not registered; using expansion directly"));

        for (String key : keys) {
            results.add(parseAndTime(plugin, player, key, papiPlugin));
        }

        results.add(checkMembershipConsistency(plugin, player));
        return results;
    }

    public static List<RegressionCheckResult> runWatchdog(GuildPlugin plugin, Player player) {
        List<RegressionCheckResult> results = new ArrayList<>();
        if (player == null) {
            results.add(RegressionCheckResult.skip("watchdog", "player required"));
            return results;
        }

        UUID uuid = player.getUniqueId();
        results.add(timeCall("watchdog.papi.level", () -> resolvePlaceholder(plugin, player, "level", false)));
        results.add(timeCall("watchdog.papi.war_wins", () -> resolvePlaceholder(plugin, player, "war_wins", false)));
        results.add(timeCall("watchdog.query.guild", () -> {
            plugin.getGuildService().getPlayerGuild(uuid);
            return "ok";
        }));
        results.add(timeCall("watchdog.query.member", () -> {
            plugin.getGuildService().getGuildMember(uuid);
            return "ok";
        }));
        if (plugin.getPermissionManager() != null) {
            results.add(timeCall("watchdog.permission.invite", () -> {
                plugin.getPermissionManager().canInviteMembers(player);
                return "ok";
            }));
        }

        long startNs = System.nanoTime();
        try {
            for (int i = 0; i < 20; i++) {
                resolvePlaceholder(plugin, player, "level", false);
                resolvePlaceholder(plugin, player, "war_wins", false);
            }
            long elapsedMs = elapsedMs(startNs);
            results.add(timedStatus("watchdog.papi.burst", "40 placeholder parses", elapsedMs));
        } catch (Exception e) {
            results.add(RegressionCheckResult.fail("watchdog.papi.burst", e.getMessage(), elapsedMs(startNs)));
        }
        return results;
    }

    public static List<RegressionCheckResult> runListGui(GuildPlugin plugin, Player player, boolean openGui) {
        List<RegressionCheckResult> results = new ArrayList<>();
        Guild sample = new Guild("RegressionList", "RL", "npe-check",
                player != null ? player.getUniqueId() : UUID.randomUUID(),
                player != null ? player.getName() : "Tester");
        sample.setId(0);

        long startNs = System.nanoTime();
        try {
            // GuildListGUI.createEntryItem 实际以 viewer=null 调用 replaceGuildPlaceholders。
            String tag = PlaceholderUtils.replaceGuildPlaceholders("&7Tag: {guild_tag}", sample, null);
            String leader = PlaceholderUtils.replaceGuildPlaceholders("&7Leader: {leader_name}", sample, null);
            String created = PlaceholderUtils.replaceGuildPlaceholders("&7Created: {guild_created_time}", sample, null);
            String name = PlaceholderUtils.replaceGuildPlaceholders("&e{guild_name}", sample, null);
            String currency = PlaceholderUtils.replaceGuildPlaceholders("{guild_currency_name}", sample, null);
            String withPlayer = player != null
                    ? PlaceholderUtils.replaceGuildPlaceholders("&7Tag: {guild_tag} {player_display_name}", sample, player)
                    : name;
            if (tag == null || leader == null || created == null || name == null || currency == null || withPlayer == null) {
                results.add(RegressionCheckResult.fail("list-gui.replace", "placeholder result is null", elapsedMs(startNs)));
            } else if (currency.contains("{guild_currency_name}")) {
                results.add(RegressionCheckResult.fail("list-gui.currency", "currency placeholder not replaced", elapsedMs(startNs)));
            } else {
                results.add(RegressionCheckResult.pass("list-gui.replace",
                        "lore replaced, currency=" + currency, elapsedMs(startNs)));
            }
        } catch (Exception e) {
            results.add(RegressionCheckResult.fail("list-gui.replace",
                    e.getClass().getSimpleName() + ": " + e.getMessage(), elapsedMs(startNs)));
        }

        EconomyManager economy = plugin.getEconomyManager();
        if (economy != null) {
            try {
                String currencyName = economy.getCurrencyName();
                if (currencyName == null || currencyName.isBlank()) {
                    results.add(RegressionCheckResult.fail("list-gui.vault-currency", "currency name is blank", 0L));
                } else {
                    results.add(RegressionCheckResult.pass("list-gui.vault-currency", currencyName, 0L));
                }
            } catch (Exception e) {
                results.add(RegressionCheckResult.fail("list-gui.vault-currency", e.getMessage(), 0L));
            }
        } else {
            results.add(RegressionCheckResult.skip("list-gui.vault-currency", "economy manager missing"));
        }

        if (openGui && player != null && plugin.getGuiManager() != null) {
            long guiStart = System.nanoTime();
            try {
                plugin.getGuiManager().openGUI(player, new GuildListGUI(plugin, player));
                results.add(RegressionCheckResult.pass("list-gui.open", "GuildListGUI opened", elapsedMs(guiStart)));
            } catch (Exception e) {
                results.add(RegressionCheckResult.fail("list-gui.open",
                        e.getClass().getSimpleName() + ": " + e.getMessage(), elapsedMs(guiStart)));
            }
        } else {
            results.add(RegressionCheckResult.skip("list-gui.open", "GUI open skipped"));
        }
        return results;
    }

    public static List<RegressionCheckResult> runLoading(GuildPlugin plugin, Player player) {
        List<RegressionCheckResult> results = new ArrayList<>();
        if (player == null) {
            results.add(RegressionCheckResult.skip("loading", "player required"));
            return results;
        }
        GuildPlayerDataCache cache = plugin.getGuildPlayerDataCache();
        if (cache == null) {
            results.add(RegressionCheckResult.skip("loading", "player cache missing"));
            return results;
        }

        UUID uuid = player.getUniqueId();
        cache.evict(uuid);
        long startNs = System.nanoTime();
        try {
            GuildPlayerDataCache.Snapshot snap = cache.getForHotPath(uuid);
            plugin.getGuildService().getPlayerGuild(uuid);
            plugin.getGuildService().getGuildMember(uuid);
            resolvePlaceholder(plugin, player, "name", false);
            long elapsedMs = elapsedMs(startNs);
            String detail = "hot path after evict, loaded=" + snap.isLoaded()
                    + ", primary=" + CompatibleScheduler.isPrimaryThread();
            results.add(timedStatus("loading.first-query", detail, elapsedMs));
        } catch (Exception e) {
            results.add(RegressionCheckResult.fail("loading.first-query", e.getMessage(), elapsedMs(startNs)));
        } finally {
            cache.refreshAsync(uuid);
        }
        return results;
    }

    static String normalizePlaceholder(String raw) {
        String key = raw == null ? "" : raw.trim();
        if (key.startsWith("%") && key.endsWith("%") && key.length() >= 2) {
            key = key.substring(1, key.length() - 1);
        }
        if (key.toLowerCase(Locale.ROOT).startsWith("guild_")) {
            key = key.substring("guild_".length());
        }
        return key;
    }

    private static RegressionCheckResult parseAndTime(GuildPlugin plugin, Player player,
                                                      String key, boolean papiPlugin) {
        long startNs = System.nanoTime();
        try {
            String value = resolvePlaceholder(plugin, player, key, papiPlugin);
            long elapsedMs = elapsedMs(startNs);
            if (value == null) {
                return RegressionCheckResult.fail("papi." + key, "null result", elapsedMs);
            }
            return timedStatus("papi." + key, value, elapsedMs);
        } catch (Exception e) {
            return RegressionCheckResult.fail("papi." + key,
                    e.getClass().getSimpleName() + ": " + e.getMessage(), elapsedMs(startNs));
        }
    }

    private static RegressionCheckResult checkMembershipConsistency(GuildPlugin plugin, Player player) {
        try {
            if (!plugin.getGuildService().isPlayerMembershipReady(player.getUniqueId())) {
                return RegressionCheckResult.skip("papi.consistency", "membership snapshot not ready");
            }
            boolean inGuild = plugin.getGuildService().getPlayerGuild(player.getUniqueId()) != null;
            String hasGuild = resolvePlaceholder(plugin, player, "hasguild", false);
            String expected = inGuild ? "True" : "False";
            if (expected.equalsIgnoreCase(hasGuild)) {
                return RegressionCheckResult.pass("papi.consistency", "hasguild=" + hasGuild, 0L);
            }
            return RegressionCheckResult.fail("papi.consistency",
                    "hasguild=" + hasGuild + ", expected=" + expected, 0L);
        } catch (Exception e) {
            return RegressionCheckResult.fail("papi.consistency", e.getMessage(), 0L);
        }
    }

    private static String resolvePlaceholder(GuildPlugin plugin, Player player, String key, boolean papiPlugin) {
        String params = normalizePlaceholder(key);
        if (papiPlugin) {
            try {
                String parsed = PlaceholderAPI.setPlaceholders(player, "%guild_" + params + "%");
                if (parsed != null && !parsed.equals("%guild_" + params + "%")) {
                    return parsed;
                }
            } catch (Throwable ignored) {
                // Fall through to the guild expansion when PlaceholderAPI is present but not ready.
            }
        }
        GuildPlaceholderExpansion expansion = null;
        PlaceholderManager manager = plugin.getPlaceholderManager();
        if (manager != null) {
            expansion = manager.getExpansion();
        }
        if (expansion == null && plugin.getGuildService() != null) {
            expansion = new GuildPlaceholderExpansion(plugin, plugin.getGuildService());
        }
        if (expansion == null) {
            throw new IllegalStateException("Guild placeholder expansion unavailable");
        }
        return expansion.onPlaceholderRequest(player, params);
    }

    private static RegressionCheckResult timeCall(String name, TimedCall call) {
        long startNs = System.nanoTime();
        try {
            String detail = call.run();
            return timedStatus(name, detail, elapsedMs(startNs));
        } catch (Exception e) {
            return RegressionCheckResult.fail(name, e.getClass().getSimpleName() + ": " + e.getMessage(), elapsedMs(startNs));
        }
    }

    private static RegressionCheckResult timedStatus(String name, String detail, long elapsedMs) {
        if (elapsedMs >= FAIL_MS) {
            return RegressionCheckResult.fail(name, detail + " blocked " + elapsedMs + "ms", elapsedMs);
        }
        if (elapsedMs >= SLOW_MS) {
            return RegressionCheckResult.slow(name, detail, elapsedMs);
        }
        return RegressionCheckResult.pass(name, detail, elapsedMs);
    }

    private static long elapsedMs(long startNs) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);
    }

    @FunctionalInterface
    private interface TimedCall {
        String run() throws Exception;
    }
}
