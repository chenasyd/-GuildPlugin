package com.guild.core.gui.image;

import com.guild.GuildPlugin;
import com.guild.core.geyser.PlayerConnectionService;
import com.guild.core.gui.GUI;
import com.guild.core.gui.imago.ImagoGuiIntegration;
import com.guild.core.gui.layout.GuiImageLayoutConfig;
import com.guild.core.hook.ItemsAdderFontHook;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.logging.Logger;

/**
 * Selects ItemsAdder vs ImagoCore vs vanilla chest titles and shared image layout config.
 */
public final class GuiImageFacade {

    private final Logger logger;
    private final ImagoGuiIntegration imagoIntegration;
    private final GuiImageYamlConfig guiImageConfig;
    private final GuiImageLayoutConfig layoutConfig;
    private ItemsAdderGuiImageBackend itemsAdderBackend;

    public GuiImageFacade(GuildPlugin plugin, Logger logger) {
        this.logger = logger;
        this.imagoIntegration = new ImagoGuiIntegration(plugin, logger);
        this.guiImageConfig = new GuiImageYamlConfig(plugin.getDataFolder(), logger);
        this.layoutConfig = new GuiImageLayoutConfig(plugin.getDataFolder(), logger);
    }

    public void initialize() {
        guiImageConfig.load();
        layoutConfig.load();
        imagoIntegration.setImageLayoutConfig(layoutConfig);
        imagoIntegration.initializeImagoHook();
        itemsAdderBackend = new ItemsAdderGuiImageBackend(
                guiImageConfig, ItemsAdderFontHook.detect(logger), logger);
    }

    public void reload() {
        initialize();
    }

    public ImagoGuiIntegration getImagoIntegration() {
        return imagoIntegration;
    }

    public GuiImageLayoutConfig getImageLayoutConfig() {
        return layoutConfig;
    }

    public Inventory createInventory(Player player, GUI gui, boolean debugEnabled) {
        GuiImageProvider provider = guiImageConfig.getProvider();

        if (provider == GuiImageProvider.OFF) {
            return vanilla(gui);
        }
        if (player != null && PlayerConnectionService.isBedrockPlayer(player)) {
            return vanilla(gui);
        }

        if (provider == GuiImageProvider.ITEMSADDER) {
            Inventory inv = tryItemsAdder(player, gui, debugEnabled);
            return inv != null ? inv : vanilla(gui);
        }
        if (provider == GuiImageProvider.IMAGO) {
            return imagoIntegration.createInventory(player, gui, debugEnabled);
        }

        Inventory ia = tryItemsAdder(player, gui, debugEnabled);
        if (ia != null) {
            return ia;
        }
        return imagoIntegration.createInventory(player, gui, debugEnabled);
    }

    private Inventory tryItemsAdder(Player player, GUI gui, boolean debugEnabled) {
        if (itemsAdderBackend == null || !itemsAdderBackend.canServe(gui.getGuiType())) {
            return null;
        }
        return itemsAdderBackend.createInventory(player, gui, debugEnabled);
    }

    private Inventory vanilla(GUI gui) {
        return Bukkit.createInventory(null, gui.getSize(), gui.getTitle());
    }

    public boolean isImageGuiActive(String guiType) {
        return resolveUsesImageBackend(guiType);
    }

    public boolean isImageGuiActive(Player player, String guiType) {
        if (player != null && PlayerConnectionService.isBedrockPlayer(player)) {
            return false;
        }
        return resolveUsesImageBackend(guiType);
    }

    public boolean isImageLayoutActive(String guiType) {
        return isImageGuiActive(guiType) && layoutConfig.hasLayout(guiType);
    }

    public boolean isImageLayoutActive(Player player, String guiType) {
        return isImageGuiActive(player, guiType) && layoutConfig.hasLayout(guiType);
    }

    private boolean resolveUsesImageBackend(String guiType) {
        GuiImageProvider provider = guiImageConfig.getProvider();
        if (provider == GuiImageProvider.OFF) {
            return false;
        }
        if (provider == GuiImageProvider.IMAGO) {
            return imagoIntegration.isImageGuiActive(guiType);
        }
        if (provider == GuiImageProvider.ITEMSADDER) {
            return itemsAdderBackend != null && itemsAdderBackend.canServe(guiType);
        }
        if (itemsAdderBackend != null && itemsAdderBackend.canServe(guiType)) {
            return true;
        }
        return imagoIntegration.isImageGuiActive(guiType);
    }
}