package com.guild.services;

import com.guild.models.Guild;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * 公会等级、升级门槛与成员上限的单一配置来源（{@code config.yml} → 运行时）。
 */
public final class GuildLevelPolicy {

    private final Map<Integer, Double> levelRequirements = new HashMap<>();
    private final Map<Integer, Integer> membersPerLevel = new HashMap<>();
    private int maxGuildLevel = 10;
    private int globalMaxMembersCap = 100;

    public void reload(FileConfiguration cfg, Logger logger) {
        levelRequirements.clear();
        membersPerLevel.clear();
        if (cfg == null) {
            applyBuiltInDefaults(logger, "config null");
            return;
        }
        try {
            maxGuildLevel = Math.max(1, cfg.getInt("guild.max-level", 10));
            globalMaxMembersCap = Math.max(1, cfg.getInt("guild.max-members", 100));
            for (int lvl = 1; lvl < maxGuildLevel; lvl++) {
                double req = cfg.getDouble("guild.levels." + lvl, defaultRequirementForLevel(lvl));
                levelRequirements.put(lvl, req);
                int members = cfg.getInt("guild.members-per-level." + lvl,
                        defaultMembersForLevel(lvl));
                membersPerLevel.put(lvl, Math.max(1, members));
            }
            int maxTier = cfg.getInt("guild.members-per-level." + maxGuildLevel,
                    defaultMembersForLevel(maxGuildLevel));
            membersPerLevel.put(maxGuildLevel, Math.max(1, maxTier));
        } catch (Exception e) {
            applyBuiltInDefaults(logger, e.getMessage());
        }
    }

    private void applyBuiltInDefaults(Logger logger, String reason) {
        if (logger != null) {
            logger.warning("Guild level policy reload failed (" + reason + "), using built-in defaults");
        }
        maxGuildLevel = 10;
        globalMaxMembersCap = 100;
        for (int lvl = 1; lvl < maxGuildLevel; lvl++) {
            levelRequirements.put(lvl, defaultRequirementForLevel(lvl));
            membersPerLevel.put(lvl, defaultMembersForLevel(lvl));
        }
        membersPerLevel.put(maxGuildLevel, defaultMembersForLevel(maxGuildLevel));
    }

    public int getMaxGuildLevel() {
        return maxGuildLevel;
    }

    public int getGlobalMaxMembersCap() {
        return globalMaxMembersCap;
    }

    /**
     * 从当前等级升到下一级所需的公会资金（已达 {@link #getMaxGuildLevel()} 时返回 0）。
     */
    public double getRequirementForNextLevel(int currentLevel) {
        if (currentLevel >= maxGuildLevel) {
            return 0;
        }
        return levelRequirements.getOrDefault(currentLevel, defaultRequirementForLevel(currentLevel));
    }

    /**
     * 该等级在配置中的成员容量（未套用 {@code guild.max-members} 全局顶）。
     */
    public int getMaxMembersForLevel(int level) {
        int safe = Math.max(1, Math.min(level, maxGuildLevel));
        return membersPerLevel.getOrDefault(safe, defaultMembersForLevel(safe));
    }

    /**
     * 按等级计算成员上限，并受 {@code guild.max-members} 截断。
     */
    public int capMembersForLevel(int level) {
        return Math.min(getMaxMembersForLevel(level), globalMaxMembersCap);
    }

    /**
     * 入会容量：公会表存的上限与全局顶取较小值（不踢现存超员成员）。
     */
    public int getEffectiveMaxMembers(Guild guild) {
        if (guild == null) {
            return globalMaxMembersCap;
        }
        int guildMax = guild.getMaxMembers();
        if (guildMax <= 0) {
            guildMax = capMembersForLevel(Math.max(1, guild.getLevel()));
        }
        return Math.min(guildMax, globalMaxMembersCap);
    }

    public boolean isAtMaxLevel(int level) {
        return level >= maxGuildLevel;
    }

    public String formatLevelProgressPercent(int level, double balance) {
        if (isAtMaxLevel(level)) {
            return "100%";
        }
        double required = getRequirementForNextLevel(level);
        if (required <= 0) {
            return "0.0%";
        }
        double progress = (balance / required) * 100;
        return String.format("%.1f%%", Math.min(progress, 100));
    }

    public static double defaultRequirementForLevel(int level) {
        return switch (level) {
            case 1 -> 5000;
            case 2 -> 10000;
            case 3 -> 20000;
            case 4 -> 35000;
            case 5 -> 50000;
            case 6 -> 75000;
            case 7 -> 100000;
            case 8 -> 150000;
            case 9 -> 200000;
            default -> 0;
        };
    }

    public static int defaultMembersForLevel(int level) {
        return switch (level) {
            case 1 -> 6;
            case 2 -> 12;
            case 3 -> 18;
            case 4 -> 25;
            case 5 -> 35;
            case 6 -> 45;
            case 7 -> 60;
            case 8 -> 75;
            case 9 -> 90;
            case 10 -> 100;
            default -> 100;
        };
    }
}