package com.guild.services;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GuildLevelPolicyTest {

    @Test
    void reload_readsLevelsAndMembers() {
        GuildLevelPolicy policy = new GuildLevelPolicy();
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("guild.max-level", 5);
        cfg.set("guild.max-members", 40);
        cfg.set("guild.levels.1", 1000.0);
        cfg.set("guild.levels.2", 2000.0);
        cfg.set("guild.members-per-level.1", 8);
        cfg.set("guild.members-per-level.2", 16);
        cfg.set("guild.members-per-level.5", 32);

        policy.reload(cfg, null);

        assertEquals(5, policy.getMaxGuildLevel());
        assertEquals(1000.0, policy.getRequirementForNextLevel(1));
        assertEquals(0, policy.getRequirementForNextLevel(5));
        assertEquals(16, policy.getMaxMembersForLevel(2));
        assertEquals(32, policy.capMembersForLevel(5));
        assertEquals(32, policy.capMembersForLevel(10));
    }

    @Test
    void getEffectiveMaxMembers_respectsGlobalCap() {
        GuildLevelPolicy policy = new GuildLevelPolicy();
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("guild.max-level", 10);
        cfg.set("guild.max-members", 20);
        cfg.set("guild.members-per-level.5", 50);
        policy.reload(cfg, null);

        com.guild.models.Guild guild = new com.guild.models.Guild("G", "t", "d",
                java.util.UUID.randomUUID(), "L");
        guild.setLevel(5);
        guild.setMaxMembers(50);

        assertEquals(20, policy.getEffectiveMaxMembers(guild));
    }
}