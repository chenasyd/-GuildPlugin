package com.guild.core.economy;

import be.seeseemelk.mockbukkit.MockBukkit;
import com.guild.GuildPlugin;
import net.milkbowl.vault.economy.Economy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EconomyManagerCurrencyNameTest {

    private EconomyManager manager;
    private Economy economy;

    @BeforeEach
    void setUp() throws Exception {
        MockBukkit.mock();
        GuildPlugin plugin = mock(GuildPlugin.class);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("EconomyManagerCurrencyNameTest"));

        manager = new EconomyManager(plugin);
        economy = mock(Economy.class);
        setField("economy", economy);
        setField("vaultAvailable", true);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void getCurrencyName_fallsBackWhenVaultReturnsNull() {
        when(economy.currencyNamePlural()).thenReturn(null);
        when(economy.currencyNameSingular()).thenReturn(null);

        assertEquals("Coins", manager.getCurrencyName());
        assertEquals("Coin", manager.getCurrencyNameSingular());
    }

    @Test
    void getCurrencyName_usesSingularWhenPluralMissing() {
        when(economy.currencyNamePlural()).thenReturn(" ");
        when(economy.currencyNameSingular()).thenReturn("Dollar");

        assertEquals("Dollar", manager.getCurrencyName());
        assertEquals("Dollar", manager.getCurrencyNameSingular());
    }

    @Test
    void format_fallsBackWhenVaultReturnsNull() {
        when(economy.format(12.5)).thenReturn(null);
        assertEquals("12.50", manager.format(12.5));
    }

    private void setField(String name, Object value) throws Exception {
        Field field = EconomyManager.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(manager, value);
    }
}
