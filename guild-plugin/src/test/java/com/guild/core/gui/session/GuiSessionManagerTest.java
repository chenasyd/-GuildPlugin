package com.guild.core.gui.session;

import com.guild.core.gui.GUI;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class GuiSessionManagerTest {

    private GuiSessionManager sessions;

    @BeforeEach
    void setUp() {
        sessions = new GuiSessionManager();
    }

    @Test
    void track_ignoresNull() {
        sessions.track(null, Mockito.mock(GUI.class));
        sessions.track(mockPlayer(UUID.randomUUID()), null);
        assertEquals(0, sessions.count());
    }

    @Test
    void trackAndGet_roundTrip() {
        Player player = mockPlayer(UUID.randomUUID());
        GUI gui = Mockito.mock(GUI.class);
        sessions.track(player, gui);
        assertTrue(sessions.isOpen(player));
        assertEquals(gui, sessions.get(player));
        assertEquals(gui, sessions.get(player.getUniqueId()));
    }

    @Test
    void trackBedrockForm_marksBedrockSession() {
        Player player = mockPlayer(UUID.randomUUID());
        GUI gui = Mockito.mock(GUI.class);
        sessions.trackBedrockForm(player, gui);
        assertTrue(sessions.isBedrockFormSession(player));
        assertEquals(gui, sessions.get(player));
    }

    @Test
    void holdBedrockOpenUntilSend_andTake() {
        UUID id = UUID.randomUUID();
        Player player = mockPlayer(id);
        GUI gui = Mockito.mock(GUI.class);
        sessions.holdBedrockOpenUntilSend(player, gui);
        assertTrue(sessions.isAwaitingBedrockSend(player));
        assertEquals(gui, sessions.peekBedrockOpenAwaitingSend(id));
        assertEquals(gui, sessions.takeBedrockOpenAwaitingSend(player));
        assertFalse(sessions.isAwaitingBedrockSend(player));
        assertNull(sessions.takeBedrockOpenAwaitingSend(id));
    }

    @Test
    void takeBedrockOpenAwaitingSend_byUuid() {
        UUID id = UUID.randomUUID();
        GUI gui = Mockito.mock(GUI.class);
        sessions.holdBedrockOpenUntilSend(mockPlayer(id), gui);
        assertEquals(gui, sessions.takeBedrockOpenAwaitingSend(id));
    }

    @Test
    void bedrockAwaiting_nullSafe() {
        assertFalse(sessions.isAwaitingBedrockSend(null));
        assertNull(sessions.takeBedrockOpenAwaitingSend((Player) null));
        assertNull(sessions.takeBedrockOpenAwaitingSend((UUID) null));
        assertNull(sessions.peekBedrockOpenAwaitingSend(null));
        sessions.holdBedrockOpenUntilSend(null, Mockito.mock(GUI.class));
        sessions.holdBedrockOpenUntilSend(mockPlayer(UUID.randomUUID()), null);
        assertEquals(0, sessions.count());
    }

    @Test
    void clearBedrockFormSession_doesNotRemoveOpenGui() {
        Player player = mockPlayer(UUID.randomUUID());
        GUI gui = Mockito.mock(GUI.class);
        sessions.trackBedrockForm(player, gui);
        sessions.clearBedrockFormSession(player);
        assertFalse(sessions.isBedrockFormSession(player));
        assertEquals(gui, sessions.get(player));
    }

    @Test
    void remove_clearsBedrockFlagAndGui() {
        Player player = mockPlayer(UUID.randomUUID());
        GUI gui = Mockito.mock(GUI.class);
        sessions.trackBedrockForm(player, gui);
        assertEquals(gui, sessions.remove(player));
        assertFalse(sessions.isOpen(player));
        assertFalse(sessions.isBedrockFormSession(player));
        assertNull(sessions.remove(player));
        assertNull(sessions.remove((Player) null));
    }

    @Test
    void clear_emptiesAllState() {
        Player player = mockPlayer(UUID.randomUUID());
        sessions.trackBedrockForm(player, Mockito.mock(GUI.class));
        sessions.holdBedrockOpenUntilSend(player, Mockito.mock(GUI.class));
        sessions.clear();
        assertEquals(0, sessions.count());
        assertFalse(sessions.isBedrockFormSession(player));
        assertFalse(sessions.isAwaitingBedrockSend(player));
        assertTrue(sessions.snapshotPlayerIds().isEmpty());
    }

    @Test
    void get_andIsOpen_nullSafe() {
        assertNull(sessions.get((Player) null));
        assertNull(sessions.get((UUID) null));
        assertFalse(sessions.isOpen(null));
        assertFalse(sessions.isBedrockFormSession(null));
        sessions.clearBedrockFormSession(null);
    }

    private static Player mockPlayer(UUID uuid) {
        Player player = Mockito.mock(Player.class);
        when(player.getUniqueId()).thenReturn(uuid);
        return player;
    }
}