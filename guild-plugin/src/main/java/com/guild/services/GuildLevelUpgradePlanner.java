package com.guild.services;

import java.util.function.IntToDoubleFunction;

/**
 * Computes guild level from cumulative balance thresholds (no balance deduction on level-up).
 */
public final class GuildLevelUpgradePlanner {

    private GuildLevelUpgradePlanner() {
    }

    /**
     * @param currentLevel     guild level before upgrade check
     * @param balance          current guild bank balance
     * @param maxLevel         inclusive maximum level
     * @param requirementForLevel returns funds required to advance FROM the given level (level 1 → 2 uses level 1)
     * @return target level after applying all eligible upgrades (may equal {@code currentLevel})
     */
    public static int resolveTargetLevel(int currentLevel, double balance, int maxLevel,
                                         IntToDoubleFunction requirementForLevel) {
        if (currentLevel < 1) {
            currentLevel = 1;
        }
        int level = currentLevel;
        while (level < maxLevel) {
            double required = requirementForLevel.applyAsDouble(level);
            if (required <= 0 || balance < required) {
                break;
            }
            level++;
        }
        return level;
    }
}