package com.guild.core.utils;

import com.guild.core.language.LanguageConfigMerge;
import com.guild.models.GuildMember;
import org.bukkit.configuration.file.FileConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlaceholderRoleLabelTest {

    @Test
    void getRoleDisplayName_prefersPlaceholderKeyOverGuildRole() {
        FileConfiguration cfg = LanguageConfigMerge.loadYaml("""
                placeholder.role-officer: "副会长"
                guild-role.officer: "&e官员"
                """);
        String label = MessageResolverRoleProbe.resolveRoleLabel(cfg, GuildMember.Role.OFFICER);
        assertEquals("副会长", label);
    }

    @Test
    void getRoleDisplayName_fallsBackToGuildRoleWhenPlaceholderMissing() {
        FileConfiguration cfg = LanguageConfigMerge.loadYaml("""
                guild-role.officer: "&e副会长"
                """);
        String label = MessageResolverRoleProbe.resolveRoleLabel(cfg, GuildMember.Role.OFFICER);
        assertEquals("副会长", label);
    }

    /** Mirrors {@link PlaceholderUtils#getRoleDisplayName} lookup without Bukkit plugin bootstrap. */
    private static final class MessageResolverRoleProbe {
        static String resolveRoleLabel(FileConfiguration cfg, GuildMember.Role role) {
            String key = role.name().toLowerCase();
            String fromPlaceholder = com.guild.core.language.MessageResolver.resolve(cfg, "placeholder.role-" + key, null);
            if (fromPlaceholder != null && !fromPlaceholder.isEmpty()) {
                return ColorUtils.stripColor(fromPlaceholder);
            }
            String fromGuildRole = com.guild.core.language.MessageResolver.resolve(cfg, "guild-role." + key, "Officer");
            return ColorUtils.stripColor(fromGuildRole != null ? fromGuildRole : "Officer");
        }
    }
}