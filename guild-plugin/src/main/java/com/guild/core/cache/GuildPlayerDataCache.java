package com.guild.core.cache;

import com.guild.GuildPlugin;
import com.guild.models.Guild;
import com.guild.models.GuildMember;
import com.guild.services.GuildService;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Short-TTL cache to cut sync JDBC on PlaceholderAPI / permission / GUI hot paths.
 * <p>
 * {@link #invalidate(UUID)} marks membership dirty, keeps the last snapshot, and
 * reloads in the background. {@link #evict(UUID)} drops the snapshot entirely
 * (player quit). PlaceholderAPI and other main-thread callers must use
 * {@link #getForHotPath(UUID)} so a cache miss never {@code join()}s JDBC on the
 * server thread.
 */
public final class GuildPlayerDataCache {

    public static final class Snapshot {
        public final Guild guild;
        public final GuildMember member;
        public final Double contributionNet;
        public final Integer memberCount;
        public final long loadedAtMs;

        public Snapshot(Guild guild, GuildMember member, Double contributionNet,
                        Integer memberCount, long loadedAtMs) {
            this.guild = guild;
            this.member = member;
            this.contributionNet = contributionNet;
            this.memberCount = memberCount;
            this.loadedAtMs = loadedAtMs;
        }

        public Snapshot withContribution(Double net) {
            return new Snapshot(guild, member, net, memberCount, loadedAtMs);
        }

        public Snapshot withMemberCount(Integer count) {
            return new Snapshot(guild, member, contributionNet, count, loadedAtMs);
        }

        /** {@code false} for the empty placeholder used before the first successful load. */
        public boolean isLoaded() {
            return loadedAtMs != 0L;
        }
    }

    private final GuildPlugin plugin;
    private final long ttlMs;
    private final ConcurrentHashMap<UUID, Snapshot> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Boolean> dirty = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Boolean> contributionLoading = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, Boolean> memberCountLoading = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Integer> snapshotLoading = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Integer> loadGeneration = new ConcurrentHashMap<>();
    private final AtomicInteger epoch = new AtomicInteger();
    /** Prevent recursive load when GuildService sync wrappers consult this cache. */
    private final ThreadLocal<Boolean> loading = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public GuildPlayerDataCache(GuildPlugin plugin, long ttlMs) {
        this.plugin = plugin;
        this.ttlMs = Math.max(500L, ttlMs);
    }

    /**
     * Membership changed: keep the last snapshot for display, mark it dirty, and reload.
     * In-flight loads from the previous generation are discarded.
     */
    public void invalidate(UUID playerUuid) {
        if (playerUuid == null) return;
        dirty.put(playerUuid, Boolean.TRUE);
        contributionLoading.remove(playerUuid);
        snapshotLoading.remove(playerUuid);
        loadGeneration.merge(playerUuid, 1, Integer::sum);
        refreshAsync(playerUuid);
    }

    /** Drop the snapshot completely. Used when the player leaves the server. */
    public void evict(UUID playerUuid) {
        if (playerUuid == null) return;
        cache.remove(playerUuid);
        dirty.remove(playerUuid);
        contributionLoading.remove(playerUuid);
        snapshotLoading.remove(playerUuid);
        loadGeneration.merge(playerUuid, 1, Integer::sum);
    }

    public void invalidateAll() {
        epoch.incrementAndGet();
        cache.clear();
        dirty.clear();
        contributionLoading.clear();
        memberCountLoading.clear();
        snapshotLoading.clear();
        loadGeneration.replaceAll((uuid, gen) -> gen + 1);
    }

    public boolean isDirty(UUID playerUuid) {
        return playerUuid != null && dirty.containsKey(playerUuid);
    }

    /** Return cached snapshot only if still within TTL and not dirty; never hits JDBC. */
    public Snapshot getIfPresent(UUID playerUuid) {
        if (playerUuid == null) return null;
        if (isDirty(playerUuid)) return null;
        Snapshot cached = cache.get(playerUuid);
        if (cached == null) return null;
        if (System.currentTimeMillis() - cached.loadedAtMs >= ttlMs) return null;
        return cached;
    }

    /**
     * Main-thread / PlaceholderAPI snapshot. Never blocks on JDBC.
     * Returns a fresh snapshot when present, otherwise a stale snapshot (if any)
     * and schedules a background reload.
     */
    public Snapshot getForHotPath(UUID playerUuid) {
        if (playerUuid == null) return empty();
        Snapshot present = getIfPresent(playerUuid);
        if (present != null) {
            maybeRefreshContributionAsync(playerUuid, present);
            maybeRefreshMemberCountAsync(playerUuid, present);
            return present;
        }

        Snapshot stale = cache.get(playerUuid);
        refreshAsync(playerUuid);
        if (stale != null) {
            maybeRefreshContributionAsync(playerUuid, stale);
            maybeRefreshMemberCountAsync(playerUuid, stale);
            return stale;
        }
        return empty();
    }

    /**
     * Load guild+member off-thread and populate the cache. Coalesces in-flight
     * requests for the same player. Safe to call from the main thread.
     */
    public void refreshAsync(UUID playerUuid) {
        if (playerUuid == null) return;
        if (getIfPresent(playerUuid) != null) return;

        GuildService gs = plugin.getGuildService();
        if (gs == null) {
            return;
        }

        int startEpoch = epoch.get();
        int startGen = loadGeneration.getOrDefault(playerUuid, 0);
        if (snapshotLoading.putIfAbsent(playerUuid, startGen) != null) return;

        try {
            CompletableFuture<Guild> guildFut = gs.getPlayerGuildAsync(playerUuid);
            CompletableFuture<GuildMember> memberFut = gs.getGuildMemberAsync(playerUuid);
            guildFut.thenCombine(memberFut, (guild, member) -> {
                if (!isCurrentLoad(playerUuid, startEpoch, startGen)) {
                    return null;
                }
                long now = System.currentTimeMillis();
                Snapshot prev = cache.get(playerUuid);
                Snapshot snap = new Snapshot(guild, member,
                        prev != null ? prev.contributionNet : null,
                        prev != null ? prev.memberCount : null,
                        now);
                cache.put(playerUuid, snap);
                dirty.remove(playerUuid);
                maybeRefreshContributionAsync(playerUuid, snap);
                maybeRefreshMemberCountAsync(playerUuid, snap);
                return snap;
            }).whenComplete((snap, err) -> snapshotLoading.remove(playerUuid, startGen));
        } catch (Exception e) {
            snapshotLoading.remove(playerUuid, startGen);
        }
    }

    /**
     * Load-through snapshot. Uses async JDBC once (both guild+member), not sync wrappers,
     * so {@link com.guild.services.GuildService#getPlayerGuild} can safely prefer this cache.
     * Blocks the calling thread; do not use from PlaceholderAPI or other main-thread hot paths.
     */
    public Snapshot get(UUID playerUuid) {
        if (playerUuid == null) return empty();
        Snapshot present = getIfPresent(playerUuid);
        if (present != null) {
            maybeRefreshContributionAsync(playerUuid, present);
            maybeRefreshMemberCountAsync(playerUuid, present);
            return present;
        }

        GuildService gs = plugin.getGuildService();
        if (gs == null) return empty();

        if (Boolean.TRUE.equals(loading.get())) {
            // Nested call while already loading — avoid deadlock/recursion.
            return empty();
        }

        long now = System.currentTimeMillis();
        Snapshot prev = cache.get(playerUuid);
        loading.set(Boolean.TRUE);
        try {
            CompletableFuture<Guild> guildFut = gs.getPlayerGuildAsync(playerUuid);
            CompletableFuture<GuildMember> memberFut = gs.getGuildMemberAsync(playerUuid);
            Guild guild = guildFut.join();
            GuildMember member = memberFut.join();
            Snapshot snap = new Snapshot(guild, member,
                    prev != null ? prev.contributionNet : null,
                    prev != null ? prev.memberCount : null,
                    now);
            cache.put(playerUuid, snap);
            dirty.remove(playerUuid);
            maybeRefreshContributionAsync(playerUuid, snap);
            maybeRefreshMemberCountAsync(playerUuid, snap);
            return snap;
        } catch (Exception e) {
            return empty();
        } finally {
            loading.set(Boolean.FALSE);
        }
    }

    public Guild getGuild(UUID playerUuid) {
        return get(playerUuid).guild;
    }

    public GuildMember getMember(UUID playerUuid) {
        return get(playerUuid).member;
    }

    private boolean isCurrentLoad(UUID playerUuid, int startEpoch, int startGen) {
        return epoch.get() == startEpoch
                && loadGeneration.getOrDefault(playerUuid, 0) == startGen;
    }

    private void maybeRefreshContributionAsync(UUID playerUuid, Snapshot snap) {
        if (snap.guild == null) return;
        if (snap.contributionNet != null && System.currentTimeMillis() - snap.loadedAtMs < ttlMs) {
            return;
        }
        if (contributionLoading.putIfAbsent(playerUuid, Boolean.TRUE) != null) return;

        GuildService gs = plugin.getGuildService();
        if (gs == null) {
            contributionLoading.remove(playerUuid);
            return;
        }
        int guildId = snap.guild.getId();
        gs.getGuildContributionNetByPlayerAsync(guildId).whenComplete((map, err) -> {
            try {
                double net = 0;
                if (map != null) {
                    net = map.getOrDefault(playerUuid, 0.0);
                }
                Snapshot cur = cache.get(playerUuid);
                if (cur != null) {
                    cache.put(playerUuid, cur.withContribution(net));
                }
            } finally {
                contributionLoading.remove(playerUuid);
            }
        });
    }

    private void maybeRefreshMemberCountAsync(UUID playerUuid, Snapshot snap) {
        if (snap.guild == null) return;
        if (snap.memberCount != null && System.currentTimeMillis() - snap.loadedAtMs < ttlMs) {
            return;
        }
        int guildId = snap.guild.getId();
        if (memberCountLoading.putIfAbsent(guildId, Boolean.TRUE) != null) return;

        GuildService gs = plugin.getGuildService();
        if (gs == null) {
            memberCountLoading.remove(guildId);
            return;
        }
        gs.getGuildMemberCountAsync(guildId).whenComplete((count, err) -> {
            try {
                if (count == null) return;
                Snapshot cur = cache.get(playerUuid);
                if (cur != null && cur.guild != null && cur.guild.getId() == guildId) {
                    cache.put(playerUuid, cur.withMemberCount(count));
                }
            } finally {
                memberCountLoading.remove(guildId);
            }
        });
    }

    public static Snapshot empty() {
        return new Snapshot(null, null, null, null, 0L);
    }
}
