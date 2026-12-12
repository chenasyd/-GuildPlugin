package com.guild.core.gui.session;

import com.guild.core.gui.GUI;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 跟踪玩家当前打开的 GUI 会话（内存索引，不含打开/关闭 Bukkit Inventory 逻辑）。
 */
public final class GuiSessionManager {

    private final Map<UUID, GUI> openGuis = new HashMap<>();
    /** 仅用 Cumulus 表单、未打开箱子界面 — 忽略玩家背包开关触发的 InventoryCloseEvent */
    private final Set<UUID> bedrockFormSessions = ConcurrentHashMap.newKeySet();
    /** 延迟发送表单时暂存 GUI，成功后再 {@link #trackBedrockForm} */
    private final Map<UUID, GUI> bedrockOpenAwaitingSend = new ConcurrentHashMap<>();

    public void track(Player player, GUI gui) {
        if (player == null || gui == null) {
            return;
        }
        openGuis.put(player.getUniqueId(), gui);
    }

    public void trackBedrockForm(Player player, GUI gui) {
        track(player, gui);
        if (player != null) {
            bedrockFormSessions.add(player.getUniqueId());
        }
    }

    public void holdBedrockOpenUntilSend(Player player, GUI gui) {
        if (player != null && gui != null) {
            bedrockOpenAwaitingSend.put(player.getUniqueId(), gui);
        }
    }

    public boolean isAwaitingBedrockSend(Player player) {
        return player != null && bedrockOpenAwaitingSend.containsKey(player.getUniqueId());
    }

    public GUI takeBedrockOpenAwaitingSend(Player player) {
        return player == null ? null : takeBedrockOpenAwaitingSend(player.getUniqueId());
    }

    public GUI takeBedrockOpenAwaitingSend(UUID playerId) {
        return playerId == null ? null : bedrockOpenAwaitingSend.remove(playerId);
    }

    public GUI peekBedrockOpenAwaitingSend(UUID playerId) {
        return playerId == null ? null : bedrockOpenAwaitingSend.get(playerId);
    }

    public boolean isBedrockFormSession(Player player) {
        return player != null && bedrockFormSessions.contains(player.getUniqueId());
    }

    public void clearBedrockFormSession(Player player) {
        if (player != null) {
            bedrockFormSessions.remove(player.getUniqueId());
        }
    }

    public GUI get(Player player) {
        if (player == null) {
            return null;
        }
        return openGuis.get(player.getUniqueId());
    }

    public GUI get(UUID playerId) {
        if (playerId == null) {
            return null;
        }
        return openGuis.get(playerId);
    }

    public boolean isOpen(Player player) {
        return player != null && openGuis.containsKey(player.getUniqueId());
    }

    public GUI remove(Player player) {
        if (player == null) {
            return null;
        }
        bedrockFormSessions.remove(player.getUniqueId());
        return openGuis.remove(player.getUniqueId());
    }

    public int count() {
        return openGuis.size();
    }

    public List<UUID> snapshotPlayerIds() {
        return new ArrayList<>(openGuis.keySet());
    }

    public void clear() {
        openGuis.clear();
        bedrockFormSessions.clear();
        bedrockOpenAwaitingSend.clear();
    }
}
