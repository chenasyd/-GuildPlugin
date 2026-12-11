package com.guild.services;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GuildLevelUpgradePlannerTest {

    @Test
    void resolveTargetLevel_noChangeWhenBelowThreshold() {
        int target = GuildLevelUpgradePlanner.resolveTargetLevel(1, 4999, 10, level -> 5000);
        assertEquals(1, target);
    }

    @Test
    void resolveTargetLevel_singleStep() {
        int target = GuildLevelUpgradePlanner.resolveTargetLevel(
                1, 5000, 10,
                level -> level == 1 ? 5000 : 10000);
        assertEquals(2, target);
    }

    @Test
    void resolveTargetLevel_skipsMultipleLevelsInOneDeposit() {
        int target = GuildLevelUpgradePlanner.resolveTargetLevel(
                1, 15_000, 10,
                level -> switch (level) {
                    case 1 -> 5000;
                    case 2 -> 10_000;
                    case 3 -> 20_000;
                    default -> Double.MAX_VALUE;
                });
        assertEquals(3, target);
    }

    @Test
    void resolveTargetLevel_respectsMaxLevel() {
        int target = GuildLevelUpgradePlanner.resolveTargetLevel(9, 1_000_000, 10, level -> 1000);
        assertEquals(10, target);
    }
}