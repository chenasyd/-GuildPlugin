package com.guild.core.gui.image;

import com.guild.core.geyser.PlayerConnectionService;
import com.guild.core.gui.GUI;
import com.guild.core.hook.ItemsAdderFontHook;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.logging.Logger;

/**
 * ItemsAdder font_image titles for configured GUI types (V1: {@link com.guild.gui.MainGuildGUI}).
 */
public final class ItemsAdderGuiImageBackend {

    private final GuiImageYamlConfig config;
    private final ItemsAdderFontHook hook;
    private final Logger logger;

    public ItemsAdderGuiImageBackend(GuiImageYamlConfig config, ItemsAdderFontHook hook, Logger logger) {
        this.config = config;
        this.hook = hook;
        this.logger = logger;
    }

    public boolean isPluginReady() {
        return hook != null && hook.isAvailable() && config.isItemsAdderEnabled();
    }

    public boolean hasBinding(String guiType) {
        return config.getItemsAdderBinding(guiType) != null;
    }

    public boolean canServe(String guiType) {
        if (!isPluginReady() || !hasBinding(guiType)) {
            return false;
        }
        GuiImageYamlConfig.ItemsAdderBinding binding = config.getItemsAdderBinding(guiType);
        return hook.fontImageExists(binding.fontImageId());
    }

    public Inventory createInventory(Player player, GUI gui, boolean debug) {
        if (player != null && PlayerConnectionService.isBedrockPlayer(player)) {
            return null;
        }
        GuiImageYamlConfig.ItemsAdderBinding binding = config.getItemsAdderBinding(gui.getGuiType());
        if (binding == null) {
            return null;
        }
        String legacyTitle = hook.buildTitle(player, binding.fontImageId(), binding.offsetPixels());
        if (legacyTitle == null || legacyTitle.isEmpty()) {
            return null;
        }
        Inventory inv = Bukkit.createInventory(null, gui.getSize(), legacyTitle);
        if (debug) {
            logger.info("[GuiImage/IA] " + gui.getGuiType() + ": title via " + binding.fontImageId()
                    + " offset=" + binding.offsetPixels());
        }
        return inv;
    }
}