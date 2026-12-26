package com.guild.core.utils;

import be.seeseemelk.mockbukkit.MockBukkit;
import com.guild.GuildPlugin;
import com.guild.core.economy.EconomyManager;
import com.guild.core.language.LanguageManager;
import com.guild.models.Guild;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PlaceholderUtilsCurrencyNameTest {

    private GuildPlugin previousInstance;

    @BeforeEach
    void setUp() throws Exception {
        MockBukkit.mock();
        previousInstance = GuildPlugin.getInstance();

        GuildPlugin plugin = mock(GuildPlugin.class);
        EconomyManager economyManager = mock(EconomyManager.class);
        LanguageManager languageManager = mock(LanguageManager.class);

        when(plugin.getEconomyManager()).thenReturn(economyManager);
        when(plugin.getLanguageManager()).thenReturn(languageManager);
        when(plugin.getGuildService()).thenReturn(null);
        when(languageManager.getCoreMessage(anyString(), anyString())).thenReturn("Coins");
        when(languageManager.getCoreMessage(anyString(), anyString(), anyString()))
                .thenAnswer(invocation -> invocation.getArgument(2));
        when(economyManager.isVaultAvailable()).thenReturn(true);
        when(economyManager.getCurrencyName()).thenReturn(null);
        when(economyManager.getCurrencyNameSingular()).thenReturn(null);
        when(economyManager.format(anyDouble())).thenReturn(null);

        setPluginInstance(plugin);
    }

    @AfterEach
    void tearDown() throws Exception {
        setPluginInstance(previousInstance);
        MockBukkit.unmock();
    }

    @Test
    void replaceGuildPlaceholders_nullVaultCurrencyName_doesNotThrow() {
        Guild guild = new Guild("Alpha", "ALP", "desc", UUID.randomUUID(), "Leader");
        guild.setId(1);

        String lore = PlaceholderUtils.replaceGuildPlaceholders(
                "&7Tag: {guild_tag} {guild_currency_name}/{guild_currency_name_singular}",
                guild, null);

        assertNotNull(lore);
        assertFalse(lore.contains("{guild_currency_name}"));
        assertTrue(lore.contains("Coins"));
    }

    @Test
    void replaceGuildPlaceholders_nullPlayerDisplayName_doesNotThrow() {
        Guild guild = new Guild("Alpha", "ALP", "desc", UUID.randomUUID(), "Leader");
        guild.setId(1);
        org.bukkit.entity.Player player = mock(org.bukkit.entity.Player.class);
        when(player.getName()).thenReturn("Steve");
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getDisplayName()).thenReturn(null);

        String lore = PlaceholderUtils.replaceGuildPlaceholders("&7Tag: {guild_tag}", guild, player);
        assertNotNull(lore);
        assertTrue(lore.contains("ALP"));
    }

    private static void setPluginInstance(GuildPlugin plugin) throws Exception {
        Field field = GuildPlugin.class.getDeclaredField("instance");
        field.setAccessible(true);
        field.set(null, plugin);
    }
}
